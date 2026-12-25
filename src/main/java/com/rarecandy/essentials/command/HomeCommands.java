package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.HomeSafetyValidator;
import com.rarecandy.essentials.service.HomeService;
import com.rarecandy.essentials.service.TeleportService;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.essentials.ui.HomeBrowserGui;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.world.WorldUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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
                .then(Commands.literal("bed")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_HOME_BED))
                        .executes(ctx -> executeHomeBed(ctx.getSource())))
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

        dispatcher.register(Commands.literal("renamehome")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_RENAMEHOME))
                .then(Commands.argument("oldName", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            if (ctx.getSource().getEntity() instanceof ServerPlayer sp) {
                                List<String> names = new ArrayList<>(HomeService.getHomes(sp.getUUID()).keySet());
                                Collections.sort(names);
                                return CommandHelper.suggest(names).getSuggestions(ctx, builder);
                            }
                            return builder.buildFuture();
                        })
                        .then(Commands.argument("newName", StringArgumentType.word())
                                .executes(ctx -> executeRenameHome(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "oldName"),
                                        StringArgumentType.getString(ctx, "newName")
                                )))));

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
                .executes(ctx -> executeHomesDefault(ctx.getSource()))
                .then(Commands.literal("gui")
                        .executes(ctx -> executeHomesGui(ctx.getSource())))
                .then(Commands.literal("list")
                        .executes(ctx -> executeListHomesSelf(ctx.getSource())))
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
        if (EssentialsConfig.get().blockUnsafeSetHome()
                && !EssentialsPermissions.hasBypass(player, EssentialsPermissions.SETHOME_UNSAFE)) {
            HomeSafetyValidator.SafetyResult safety = HomeSafetyValidator.validate(
                    player.serverLevel(), player.getX(), player.getY(), player.getZ(), true);
            if (!safety.safe()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.home_unsafe_set(), Map.of("reason", safety.reason()))));
                return 0;
            }
        }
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

        StoredLocation targetLoc = homeOpt.get();
        if (EssentialsConfig.get().blockUnsafeHomeTeleport()
                && !EssentialsPermissions.hasBypass(player, EssentialsPermissions.HOME_UNSAFE)) {
            Optional<ServerLevel> levelOpt = WorldUtil.getLevelById(source.getServer(), targetLoc.worldId());
            if (levelOpt.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.spawnWorldMissing(), Map.of("world", targetLoc.worldId()))));
                return 0;
            }
            HomeSafetyValidator.SafetyResult safety = HomeSafetyValidator.validate(
                    levelOpt.get(), targetLoc.x(), targetLoc.y(), targetLoc.z(), false);
            if (!safety.safe()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(
                        locale.home_unsafe_teleport(), Map.of("name", displayLabel, "reason", safety.reason()))));
                return 0;
            }
        }

        String finalLabel = displayLabel;
        boolean ok = TeleportService.requestTeleport(player, targetLoc, instant, true, () -> {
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

    private static int executeHomesDefault(CommandSourceStack source) {
        if (EssentialsConfig.get().homesGuiDefault()) {
            return executeHomesGui(source);
        }
        return executeListHomesSelf(source);
    }

    private static int executeHomesGui(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        HomeBrowserGui.open(playerOpt.get());
        return 1;
    }

    private static int executeHomeBed(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        BlockPos respawnPos = player.getRespawnPosition();
        if (respawnPos == null) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.homeBedNotSet()));
            return 0;
        }
        String worldId = player.getRespawnDimension().location().toString();
        StoredLocation dest = new StoredLocation(worldId, respawnPos.getX() + 0.5, respawnPos.getY() + 0.1, respawnPos.getZ() + 0.5, player.getRespawnAngle(), 0.0f);
        boolean ok = TeleportService.requestTeleport(player, dest, false, true, () ->
                CommandHelper.sendSuccess(player.createCommandSourceStack(),
                        LocaleConfig.withPrefix(LocaleConfig.get(), LocaleConfig.get().homeBedTeleport())));
        return ok ? 1 : 0;
    }

    private static int executeRenameHome(CommandSourceStack source, String oldName, String newName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        if (!HomeService.isValidName(oldName)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.homeInvalidName(), Map.of("name", oldName))));
            return 0;
        }
        if (!HomeService.isValidName(newName)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.homeInvalidName(), Map.of("name", newName))));
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        String normOld = HomeService.normalizeName(oldName);
        String normNew = HomeService.normalizeName(newName);
        if (HomeService.getHome(player.getUUID(), normOld).isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.homeNotFound(), Map.of("name", normOld))));
            return 0;
        }
        if (HomeService.getHome(player.getUUID(), normNew).isPresent()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    "&cA home named '" + normNew + "' already exists."));
            return 0;
        }
        if (!HomeService.renameHome(player.getUUID(), normOld, normNew)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cCould not rename home."));
            return 0;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.homeRenamed(), Map.of("old", normOld, "new", normNew))));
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
