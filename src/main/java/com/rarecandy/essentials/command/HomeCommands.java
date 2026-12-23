package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.HomeService;
import com.rarecandy.essentials.service.TeleportService;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class HomeCommands {

    private HomeCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("sethome")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SETHOME))
                .executes(ctx -> executeSetHome(ctx.getSource(), HomeService.DEFAULT_HOME))
                .then(Commands.argument("name", StringArgumentType.word())
                        .executes(ctx -> executeSetHome(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));

        dispatcher.register(Commands.literal("home")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_HOME))
                .executes(ctx -> executeHome(ctx.getSource(), HomeService.DEFAULT_HOME))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            if (ctx.getSource().getEntity() instanceof ServerPlayer sp) {
                                List<String> names = new ArrayList<>(HomeService.getHomes(sp.getUUID()).keySet());
                                Collections.sort(names);
                                return CommandHelper.suggest(names).getSuggestions(ctx, builder);
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> executeHome(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));

        dispatcher.register(Commands.literal("delhome")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_DELHOME))
                .then(Commands.argument("name", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            if (ctx.getSource().getEntity() instanceof ServerPlayer sp) {
                                List<String> names = new ArrayList<>(HomeService.getHomes(sp.getUUID()).keySet());
                                Collections.sort(names);
                                return CommandHelper.suggest(names).getSuggestions(ctx, builder);
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> executeDelHome(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));

        dispatcher.register(Commands.literal("homes")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_HOMES))
                .executes(ctx -> executeListHomesSelf(ctx.getSource()))
                .then(Commands.argument("player", StringArgumentType.word())
                        .requires(EssentialsPermissions.require(EssentialsPermissions.HOMES_OTHERS))
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeListHomesOther(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));
    }

    private static int executeSetHome(CommandSourceStack source, String rawName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        if (!HomeService.isValidName(rawName)) {
            String msg = LocaleConfig.render(locale.homeInvalidName(), Map.of("name", rawName));
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
            return 0;
        }
        String name = HomeService.normalizeName(rawName);
        int maxHomes = HomeService.resolveMaxHomes(player);
        Map<String, StoredLocation> current = HomeService.getHomes(player.getUUID());
        StoredLocation location = TeleportService.captureLocation(player);
        if (!HomeService.setHome(player.getUUID(), name, location, maxHomes)) {
            String maxLabel = maxHomes == Integer.MAX_VALUE ? "unlimited" : String.valueOf(maxHomes);
            String msg = LocaleConfig.render(locale.homeLimitReached(), Map.of(
                    "count", String.valueOf(current.size()),
                    "max", maxLabel
            ));
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
            return 0;
        }
        int newCount = HomeService.getHomes(player.getUUID()).size();
        String maxLabel = maxHomes == Integer.MAX_VALUE ? "unlimited" : String.valueOf(maxHomes);
        String msg = LocaleConfig.render(locale.homeSet(), Map.of(
                "name", name,
                "count", String.valueOf(newCount),
                "max", maxLabel
        ));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, msg));
        return 1;
    }

    private static int executeHome(CommandSourceStack source, String rawRef) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        HomeService.HomeRef ref = HomeService.parseHomeReference(rawRef);
        UUID ownerId = player.getUUID();
        String displayLabel = ref.homeName();
        boolean instant = false;

        if (ref.isOtherPlayer()) {
            if (!EssentialsPermissions.has(player, EssentialsPermissions.HOME_OTHERS)) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cYou do not have permission to visit other players' homes."));
                return 0;
            }
            Optional<UUID> resolved = HomeService.resolvePlayerUuid(source.getServer(), ref.ownerName());
            if (resolved.isEmpty()) {
                String msg = LocaleConfig.render(locale.unknownPlayer(), Map.of("player", ref.ownerName()));
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
                return 0;
            }
            ownerId = resolved.get();
            displayLabel = ref.ownerName() + ":" + ref.homeName();
            instant = true;
        }

        Optional<StoredLocation> homeOpt = HomeService.getHome(ownerId, ref.homeName());
        if (homeOpt.isEmpty()) {
            String msg = LocaleConfig.render(locale.homeNotFound(), Map.of("name", displayLabel));
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
            return 0;
        }

        String finalLabel = displayLabel;
        boolean ok = TeleportService.requestTeleport(player, homeOpt.get(), instant, true, () -> {
            String msg = LocaleConfig.render(LocaleConfig.get().homeTeleport(), Map.of("name", finalLabel));
            CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(LocaleConfig.get(), msg));
        });
        return ok ? 1 : 0;
    }

    private static int executeDelHome(CommandSourceStack source, String rawRef) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        HomeService.HomeRef ref = HomeService.parseHomeReference(rawRef);
        UUID ownerId;
        String displayLabel = ref.homeName();

        if (ref.isOtherPlayer()) {
            if (!EssentialsPermissions.has(source, EssentialsPermissions.DELHOME_OTHERS)) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cYou do not have permission to delete other players' homes."));
                return 0;
            }
            Optional<UUID> resolved = HomeService.resolvePlayerUuid(source.getServer(), ref.ownerName());
            if (resolved.isEmpty()) {
                String msg = LocaleConfig.render(locale.unknownPlayer(), Map.of("player", ref.ownerName()));
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
                return 0;
            }
            ownerId = resolved.get();
            displayLabel = ref.ownerName() + ":" + ref.homeName();
        } else {
            Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
            if (playerOpt.isEmpty()) {
                return 0;
            }
            ownerId = playerOpt.get().getUUID();
        }

        if (!HomeService.deleteHome(ownerId, ref.homeName())) {
            String msg = LocaleConfig.render(locale.homeNotFound(), Map.of("name", displayLabel));
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
            return 0;
        }
        String msg = LocaleConfig.render(locale.homeDeleted(), Map.of("name", displayLabel));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, msg));
        return 1;
    }

    private static int executeListHomesSelf(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        return sendHomeList(source, player.getGameProfile().getName(), HomeService.getHomes(player.getUUID()));
    }

    private static int executeListHomesOther(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<UUID> resolved = HomeService.resolvePlayerUuid(source.getServer(), targetName);
        if (resolved.isEmpty()) {
            String msg = LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName));
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
            return 0;
        }
        return sendHomeList(source, targetName, HomeService.getHomes(resolved.get()));
    }

    private static int sendHomeList(CommandSourceStack source, String ownerName, Map<String, StoredLocation> homes) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        String header = LocaleConfig.render(locale.homeListHeader(), Map.of(
                "player", ownerName,
                "count", String.valueOf(homes.size())
        ));
        CommandHelper.sendSuccess(source, header);
        if (homes.isEmpty()) {
            CommandHelper.sendSuccess(source, locale.homeListEmpty());
            return 1;
        }
        List<String> keys = new ArrayList<>(homes.keySet());
        Collections.sort(keys);
        for (String key : keys) {
            StoredLocation loc = homes.get(key);
            String line = LocaleConfig.render(locale.homeListEntry(), Map.of(
                    "name", key,
                    "world", loc.worldId(),
                    "x", loc.formatX(),
                    "y", loc.formatY(),
                    "z", loc.formatZ()
            ));
            CommandHelper.sendSuccess(source, line);
        }
        return 1;
    }
}
