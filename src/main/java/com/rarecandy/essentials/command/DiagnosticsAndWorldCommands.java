package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.DiagnosticsAndWorldService;
import com.rarecandy.essentials.service.TeleportService;
import com.rarecandy.essentials.service.WorkstationAndMiscService;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import com.rarecandy.rarecandyapi.text.TextBuilder;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class DiagnosticsAndWorldCommands {

    private DiagnosticsAndWorldCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        for (String alias : List.of("gc", "lag", "mem")) {
            dispatcher.register(Commands.literal(alias)
                    .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_GC))
                    .executes(ctx -> executeGc(ctx.getSource())));
        }

        dispatcher.register(Commands.literal("itemdb")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_ITEMDB))
                .executes(ctx -> executeItemDb(ctx.getSource(), null))
                .then(Commands.argument("item", StringArgumentType.word())
                        .executes(ctx -> executeItemDb(ctx.getSource(), StringArgumentType.getString(ctx, "item")))));

        dispatcher.register(Commands.literal("worlds")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_WORLDS))
                .executes(ctx -> executeWorlds(ctx.getSource())));

        dispatcher.register(Commands.literal("world")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_WORLD))
                .then(Commands.argument("dimension", StringArgumentType.word())
                        .suggests(CommandHelper.suggest(List.of("overworld", "nether", "end", "ultra_space")))
                        .executes(ctx -> executeWorld(ctx.getSource(), StringArgumentType.getString(ctx, "dimension"), null))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_WORLD_OTHERS))
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .executes(ctx -> executeWorld(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "dimension"),
                                        StringArgumentType.getString(ctx, "player"))))));
    }

    private static int executeGc(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        MinecraftServer server = source.getServer();
        long avgNanos = server.getAverageTickTimeNanos();
        double mspt = DiagnosticsAndWorldService.computeMspt(avgNanos);
        double tps = DiagnosticsAndWorldService.computeTps(avgNanos);
        Runtime rt = Runtime.getRuntime();
        long maxMb = rt.maxMemory() / (1024L * 1024L);
        long totalMb = rt.totalMemory() / (1024L * 1024L);
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        String uptime = TimeUtil.formatDuration(DiagnosticsAndWorldService.getUptimeMillis());

        CommandHelper.sendSuccess(source, locale.gcHeader());
        CommandHelper.sendSuccess(source, "&7Uptime: &f" + uptime);
        CommandHelper.sendSuccess(source, "&7TPS: &a" + String.format(Locale.ROOT, "%.2f", tps)
                + " &7| MSPT: &f" + String.format(Locale.ROOT, "%.2f", mspt) + "ms");
        CommandHelper.sendSuccess(source, "&7Memory: &f" + usedMb + "MB / " + totalMb + "MB &7(max " + maxMb + "MB)");
        CommandHelper.sendSuccess(source, "&7Online Players: &f" + server.getPlayerCount() + "/" + server.getMaxPlayers());
        for (ServerLevel level : server.getAllLevels()) {
            int chunks = level.getChunkSource().getLoadedChunksCount();
            int entities = DiagnosticsAndWorldService.countEntities(level);
            CommandHelper.sendSuccess(source, "&7 - &e" + level.dimension().location()
                    + "&7: chunks=&f" + chunks + "&7, entities=&f" + entities + "&7, players=&f" + level.players().size());
        }
        return 1;
    }

    private static int executeItemDb(CommandSourceStack source, String rawItem) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        ItemStack stack;
        if (rawItem == null) {
            Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
            if (playerOpt.isEmpty()) {
                return 0;
            }
            stack = playerOpt.get().getMainHandItem();
            if (stack.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cHold an item or pass an item ID."));
                return 0;
            }
        } else {
            Optional<Item> opt = WorkstationAndMiscService.resolveItem(rawItem);
            if (opt.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cUnknown item '" + rawItem + "'."));
                return 0;
            }
            stack = new ItemStack(opt.get());
        }
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        int enchantCount = stack.getAllEnchantments(
                source.getServer().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
        ).size();
        int componentCount = stack.getComponentsPatch().size();
        CommandHelper.sendSuccess(source, locale.itemDbHeader());
        CommandHelper.sendSuccess(source, "&7ID: &f" + id);
        CommandHelper.sendSuccess(source, "&7Name: &f" + stack.getHoverName().getString());
        CommandHelper.sendSuccess(source, "&7Max Stack: &f" + stack.getMaxStackSize()
                + " &7| Durability: &f" + (stack.isDamageableItem() ? (stack.getMaxDamage() - stack.getDamageValue()) + "/" + stack.getMaxDamage() : "n/a"));
        CommandHelper.sendSuccess(source, "&7Enchantments: &f" + enchantCount + " &7| Custom Components: &f" + componentCount);
        return 1;
    }

    private static int executeWorlds(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        List<ServerLevel> levels = new ArrayList<>();
        for (ServerLevel level : source.getServer().getAllLevels()) {
            levels.add(level);
        }
        boolean canTeleport = source.getPlayer() != null && EssentialsPermissions.has(source.getPlayer(), EssentialsPermissions.CMD_WORLD);
        CommandHelper.sendSuccess(source, LocaleConfig.render(locale.worldsHeader(), Map.of("count", String.valueOf(levels.size()))));
        for (ServerLevel level : levels) {
            String dim = level.dimension().location().toString();
            String weather = level.isThundering() ? "thunder" : (level.isRaining() ? "rain" : "clear");
            String summary = "&e" + dim + " &7(players=" + level.players().size()
                    + ", chunks=" + level.getChunkSource().getLoadedChunksCount()
                    + ", time=" + (level.getDayTime() % 24000L)
                    + ", weather=" + weather + ") ";
            if (canTeleport) {
                Component line = TextBuilder.of(summary)
                        .append(TextBuilder.of("&a[Teleport]")
                                .clickRunCommand("/world " + dim)
                                .hoverText("&7Teleport to " + dim)
                                .build())
                        .build();
                source.sendSuccess(() -> line, false);
            } else {
                CommandHelper.sendSuccess(source, summary);
            }
        }
        return 1;
    }

    private static int executeWorld(CommandSourceStack source, String rawDim, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerLevel> levelOpt = DiagnosticsAndWorldService.resolveWorld(source.getServer(), rawDim);
        if (levelOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.worldNotFound(), Map.of("world", rawDim))));
            return 0;
        }
        ServerPlayer target;
        if (targetName == null) {
            Optional<ServerPlayer> selfOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
            if (selfOpt.isEmpty()) {
                return 0;
            }
            target = selfOpt.get();
        } else {
            Optional<ServerPlayer> opt = PlayerUtil.resolveOnline(source.getServer(), targetName);
            if (opt.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
                return 0;
            }
            target = opt.get();
        }
        ServerLevel dest = levelOpt.get();
        BlockPos spawn = dest.getSharedSpawnPos();
        StoredLocation loc = new StoredLocation(
                dest.dimension().location().toString(),
                spawn.getX() + 0.5,
                Math.min(spawn.getY(), dest.getMaxBuildHeight() - 2),
                spawn.getZ() + 0.5,
                target.getYRot(),
                target.getXRot()
        );
        boolean ok = TeleportService.executeTeleportNow(target, loc, true, true, null);
        if (!ok) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.teleportUnsafe()));
            return 0;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.worldTeleported(), Map.of(
                "player", target.getGameProfile().getName(),
                "world", dest.dimension().location().toString()
        ))));
        return 1;
    }
}
