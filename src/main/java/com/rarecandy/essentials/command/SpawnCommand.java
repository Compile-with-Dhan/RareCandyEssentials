package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.TeleportService;
import com.rarecandy.essentials.storage.SpawnService;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import com.rarecandy.rarecandyapi.world.WorldUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.Optional;

public final class SpawnCommand {

    private SpawnCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("setspawn")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SETSPAWN))
                .executes(ctx -> executeSetSpawn(ctx.getSource(), SpawnService.DEFAULT_GROUP))
                .then(Commands.argument("group", StringArgumentType.word())
                        .suggests(CommandHelper.suggest(() -> SpawnService.snapshotAll().keySet()))
                        .executes(ctx -> executeSetSpawn(ctx.getSource(), StringArgumentType.getString(ctx, "group")))));

        dispatcher.register(Commands.literal("spawn")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SPAWN))
                .executes(ctx -> executeSpawnSelf(ctx.getSource(), null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SPAWN_OTHERS))
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeSpawnOther(ctx.getSource(), StringArgumentType.getString(ctx, "player"), null))
                        .then(Commands.argument("group", StringArgumentType.word())
                                .suggests(CommandHelper.suggest(() -> SpawnService.snapshotAll().keySet()))
                                .executes(ctx -> executeSpawnOther(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "player"),
                                        StringArgumentType.getString(ctx, "group")
                                )))));
    }

    private static int executeSetSpawn(CommandSourceStack source, String rawGroup) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        String group = SpawnService.normalizeGroup(rawGroup);
        StoredLocation location = new StoredLocation(
                player.serverLevel().dimension().location().toString(),
                player.getX(),
                player.getY(),
                player.getZ(),
                player.getYRot(),
                player.getXRot()
        );
        boolean saved = SpawnService.setSpawn(group, location, player.getGameProfile().getName());
        if (!saved) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cFailed to store invalid spawn coordinates."));
            return 0;
        }
        String msg = LocaleConfig.render(locale.spawnSet(), Map.of(
                "group", group,
                "world", location.worldId(),
                "x", location.formatX(),
                "y", location.formatY(),
                "z", location.formatZ()
        ));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, msg));
        return 1;
    }

    private static int executeSpawnSelf(CommandSourceStack source, String requestedGroup) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        return teleportPlayerToSpawn(source, player, requestedGroup, false);
    }

    private static int executeSpawnOther(CommandSourceStack source, String targetName, String requestedGroup) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        MinecraftServer server = source.getServer();
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(server, targetName);
        if (targetOpt.isEmpty()) {
            String msg = LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName));
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        boolean isOther = !(source.getEntity() instanceof ServerPlayer sp) || !sp.getUUID().equals(target.getUUID());
        return teleportPlayerToSpawn(source, target, requestedGroup, isOther);
    }

    public static boolean teleportToResolvedSpawn(ServerPlayer player, SpawnService.ResolvedSpawn resolved) {
        if (player == null || resolved == null || resolved.location() == null || !resolved.location().isValid()) {
            return false;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return false;
        }
        StoredLocation loc = resolved.location();
        Optional<ServerLevel> levelOpt = WorldUtil.getLevelById(server, loc.worldId());
        if (levelOpt.isEmpty()) {
            return false;
        }
        PlayerUtil.teleport(player, levelOpt.get(), loc.x(), loc.y(), loc.z(), loc.yaw(), loc.pitch());
        return true;
    }

    private static int teleportPlayerToSpawn(CommandSourceStack source, ServerPlayer target, String requestedGroup, boolean notifySenderAsOther) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        String displayGroup = SpawnService.normalizeGroup(requestedGroup);
        Optional<SpawnService.ResolvedSpawn> resolvedOpt = SpawnService.resolveSpawn(target, requestedGroup);
        if (resolvedOpt.isEmpty()) {
            String msg = LocaleConfig.render(locale.spawnNotSet(), Map.of("group", displayGroup));
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
            return 0;
        }
        SpawnService.ResolvedSpawn resolved = resolvedOpt.get();
        boolean isDefaultGroup = SpawnService.DEFAULT_GROUP.equalsIgnoreCase(resolved.group());
        if (notifySenderAsOther) {
            boolean ok = TeleportService.executeTeleportNow(target, resolved.location(), true, true, () -> {
                LocaleConfig.LocaleSnapshot l = LocaleConfig.get();
                String senderMsg = isDefaultGroup
                        ? LocaleConfig.render(l.spawnTeleportOtherSenderDefault(), Map.of("player", target.getGameProfile().getName()))
                        : LocaleConfig.render(l.spawnTeleportOtherSender(), Map.of(
                                "player", target.getGameProfile().getName(),
                                "group", resolved.group()
                        ));
                String targetMsg = isDefaultGroup
                        ? l.spawnTeleportOtherTargetDefault()
                        : LocaleConfig.render(l.spawnTeleportOtherTarget(), Map.of("group", resolved.group()));
                CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(l, senderMsg));
                CommandHelper.sendSuccess(target.createCommandSourceStack(), LocaleConfig.withPrefix(l, targetMsg));
            });
            return ok ? 1 : 0;
        }
        int spawnWarmup = EssentialsConfig.get().spawnWarmupSeconds();
        boolean ok = TeleportService.requestTeleportWithWarmup(target, resolved.location(), spawnWarmup, false, true, () -> {
            LocaleConfig.LocaleSnapshot l = LocaleConfig.get();
            String msg = isDefaultGroup
                    ? l.spawnTeleportSelfDefault()
                    : LocaleConfig.render(l.spawnTeleportSelf(), Map.of("group", resolved.group()));
            CommandHelper.sendSuccess(target.createCommandSourceStack(), LocaleConfig.withPrefix(l, msg));
        });
        return ok ? 1 : 0;
    }
}
