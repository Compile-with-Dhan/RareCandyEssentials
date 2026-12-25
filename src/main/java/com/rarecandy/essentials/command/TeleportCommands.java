package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.IgnoreService;
import com.rarecandy.essentials.service.TeleportService;
import com.rarecandy.essentials.service.TpaService;
import com.rarecandy.essentials.service.VanishService;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.essentials.util.PlayerLookupService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import com.rarecandy.rarecandyapi.text.MessageUtil;
import com.rarecandy.rarecandyapi.text.TextBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class TeleportCommands {

    private TeleportCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("back")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_BACK))
                .executes(ctx -> executeBack(ctx.getSource())));

        dispatcher.register(Commands.literal("tpa")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TPA))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeTpaSend(ctx.getSource(), StringArgumentType.getString(ctx, "player"), TpaService.RequestType.TPA))));

        dispatcher.register(Commands.literal("tpahere")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TPAHERE))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeTpaSend(ctx.getSource(), StringArgumentType.getString(ctx, "player"), TpaService.RequestType.TPA_HERE))));

        dispatcher.register(Commands.literal("tpaccept")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TPACCEPT))
                .executes(ctx -> executeTpaAccept(ctx.getSource(), null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeTpaAccept(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        dispatcher.register(Commands.literal("tpdeny")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TPDENY))
                .executes(ctx -> executeTpaDeny(ctx.getSource(), null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeTpaDeny(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        dispatcher.register(Commands.literal("tpcancel")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TPCANCEL))
                .executes(ctx -> executeTpaCancel(ctx.getSource(), null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeTpaCancel(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        dispatcher.register(Commands.literal("tptoggle")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TPTOGGLE))
                .executes(ctx -> executeTpToggle(ctx.getSource())));

        dispatcher.register(Commands.literal("tpauto")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TPAUTO))
                .executes(ctx -> executeTpAuto(ctx.getSource())));

        dispatcher.register(buildAdminTpTree("etp", EssentialsPermissions.CMD_TP));
        if (EssentialsConfig.get().overrideVanillaTp()) {
            dispatcher.register(buildAdminTpTree("tp", EssentialsPermissions.CMD_TP));
        }
        dispatcher.register(buildAdminTpTree("tpo", EssentialsPermissions.CMD_TPO));

        dispatcher.register(buildBringTree("tphere", EssentialsPermissions.CMD_TPHERE));
        dispatcher.register(buildBringTree("tpohere", EssentialsPermissions.CMD_TPOHERE));

        dispatcher.register(Commands.literal("tppos")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TPPOS))
                .then(Commands.argument("x", DoubleArgumentType.doubleArg())
                        .then(Commands.argument("y", DoubleArgumentType.doubleArg())
                                .then(Commands.argument("z", DoubleArgumentType.doubleArg())
                                        .executes(ctx -> executeTpPos(
                                                ctx.getSource(),
                                                DoubleArgumentType.getDouble(ctx, "x"),
                                                DoubleArgumentType.getDouble(ctx, "y"),
                                                DoubleArgumentType.getDouble(ctx, "z"),
                                                null,
                                                null,
                                                null
                                        ))
                                        .then(Commands.argument("yaw", FloatArgumentType.floatArg())
                                                .then(Commands.argument("pitch", FloatArgumentType.floatArg())
                                                        .executes(ctx -> executeTpPos(
                                                                ctx.getSource(),
                                                                DoubleArgumentType.getDouble(ctx, "x"),
                                                                DoubleArgumentType.getDouble(ctx, "y"),
                                                                DoubleArgumentType.getDouble(ctx, "z"),
                                                                FloatArgumentType.getFloat(ctx, "yaw"),
                                                                FloatArgumentType.getFloat(ctx, "pitch"),
                                                                null
                                                        ))
                                                        .then(Commands.argument("world", StringArgumentType.greedyString())
                                                                .executes(ctx -> executeTpPos(
                                                                        ctx.getSource(),
                                                                        DoubleArgumentType.getDouble(ctx, "x"),
                                                                        DoubleArgumentType.getDouble(ctx, "y"),
                                                                        DoubleArgumentType.getDouble(ctx, "z"),
                                                                        FloatArgumentType.getFloat(ctx, "yaw"),
                                                                        FloatArgumentType.getFloat(ctx, "pitch"),
                                                                        StringArgumentType.getString(ctx, "world")
                                                                )))))))));

        dispatcher.register(Commands.literal("tpall")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TPALL))
                .executes(ctx -> executeTpAll(ctx.getSource(), null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeTpAll(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildAdminTpTree(String literal, String permission) {
        return Commands.literal(literal)
                .requires(EssentialsPermissions.require(permission))
                .then(Commands.argument("target", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeAdminTpSelf(ctx.getSource(), StringArgumentType.getString(ctx, "target")))
                        .then(Commands.argument("destination", StringArgumentType.word())
                                .suggests(CommandHelper.suggestOnlinePlayers())
                                .executes(ctx -> executeAdminTpOther(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "target"),
                                        StringArgumentType.getString(ctx, "destination")
                                ))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildBringTree(String literal, String permission) {
        return Commands.literal(literal)
                .requires(EssentialsPermissions.require(permission))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeBring(ctx.getSource(), StringArgumentType.getString(ctx, "player"))));
    }

    public static boolean canUseBack(
            boolean splitBackPermissions,
            TeleportService.BackReason reason,
            boolean hasTeleportBackPerm,
            boolean hasDeathBackPerm
    ) {
        if (!splitBackPermissions) {
            return true;
        }
        return reason == TeleportService.BackReason.DEATH ? hasDeathBackPerm : hasTeleportBackPerm;
    }

    private static int executeBack(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        Optional<StoredLocation> backOpt = TeleportService.getBackLocation(player.getUUID());
        if (backOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.backEmpty()));
            return 0;
        }
        TeleportService.BackReason reason = TeleportService.getBackReason(player.getUUID());
        boolean hasTpBack = EssentialsPermissions.has(player, EssentialsPermissions.BACK_ON_TELEPORT);
        boolean hasDeathBack = EssentialsPermissions.has(player, EssentialsPermissions.BACK_ON_DEATH);
        if (!canUseBack(EssentialsConfig.get().splitBackPermissions(), reason, hasTpBack, hasDeathBack)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.backNoDeathPerm()));
            return 0;
        }
        boolean ok = TeleportService.requestTeleport(player, backOpt.get(), false, true, () -> {
            CommandHelper.sendSuccess(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(LocaleConfig.get(), LocaleConfig.get().backTeleport()));
        });
        return ok ? 1 : 0;
    }

    private static int executeTpaSend(CommandSourceStack source, String targetName, TpaService.RequestType type) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> senderOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (senderOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer sender = senderOpt.get();
        PlayerLookupService.LookupResult lookup = PlayerLookupService.resolveOnlineOnly(source.getServer(), targetName);
        if (lookup.isAmbiguous()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(
                    locale.player_lookup_ambiguous(),
                    Map.of("input", targetName, "matches", PlayerLookupService.formatMatches(lookup.ambiguousMatches())))));
            return 0;
        }
        if (lookup.isNeverJoined()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.player_never_joined(), Map.of("player", targetName))));
            return 0;
        }
        ServerPlayer target = lookup.isOnline() ? source.getServer().getPlayerList().getPlayer(lookup.uuid()) : null;
        if (target == null || !VanishService.canViewerSee(senderOpt.get(), target)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", lookup.name()))));
            return 0;
        }
        if (!EssentialsPermissions.hasBypass(sender, EssentialsPermissions.IGNORE_EXEMPT)
                && IgnoreService.isIgnoring(target.getUUID(), sender.getUUID())) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.ignoreBlocked(), Map.of("player", target.getGameProfile().getName()))));
            return 0;
        }
        int expireSeconds = EssentialsConfig.get().tpaExpireSeconds();
        TpaService.SendResult result = TpaService.sendRequest(
                sender.getUUID(),
                sender.getGameProfile().getName(),
                target.getUUID(),
                target.getGameProfile().getName(),
                type,
                expireSeconds,
                System.currentTimeMillis()
        );

        switch (result.status()) {
            case SELF_REQUEST -> {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.tpaSelf()));
                return 0;
            }
            case TARGET_TOGGLED -> {
                String msg = LocaleConfig.render(locale.tpaTargetToggled(), Map.of("player", target.getGameProfile().getName()));
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
                return 0;
            }
            case AUTO_ACCEPTED -> {
                String msg = LocaleConfig.render(locale.tpaAutoAccepted(), Map.of("player", sender.getGameProfile().getName()));
                CommandHelper.sendSuccess(target.createCommandSourceStack(), LocaleConfig.withPrefix(locale, msg));
                performTpaTeleport(sender, target, type);
                return 1;
            }
            case SENT -> {
                String sentTemplate = type == TpaService.RequestType.TPA ? locale.tpaSent() : locale.tpahereSent();
                String sentMsg = LocaleConfig.render(sentTemplate, Map.of(
                        "player", target.getGameProfile().getName(),
                        "seconds", String.valueOf(expireSeconds)
                ));
                CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, sentMsg));

                String recvTemplate = type == TpaService.RequestType.TPA ? locale.tpaReceived() : locale.tpahereReceived();
                String recvBody = LocaleConfig.render(recvTemplate, Map.of("player", sender.getGameProfile().getName()));
                Component clickable = TextBuilder.create()
                        .text(LocaleConfig.withPrefix(locale, recvBody))
                        .text(locale.tpaButtonAccept())
                        .clickRunCommand("/tpaccept " + sender.getGameProfile().getName())
                        .hoverText("&aClick to accept teleport request")
                        .text(" ")
                        .text(locale.tpaButtonDeny())
                        .clickRunCommand("/tpdeny " + sender.getGameProfile().getName())
                        .hoverText("&cClick to deny teleport request")
                        .build();
                MessageUtil.send(target, clickable);
                return 1;
            }
        }
        return 0;
    }

    private static int executeTpaAccept(CommandSourceStack source, String optionalSenderName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (targetOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        UUID senderFilter = null;
        if (optionalSenderName != null && !optionalSenderName.isBlank()) {
            Optional<ServerPlayer> filterOpt = PlayerUtil.resolveOnline(source.getServer(), optionalSenderName);
            if (filterOpt.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.unknownPlayer(), Map.of("player", optionalSenderName))));
                return 0;
            }
            senderFilter = filterOpt.get().getUUID();
        }
        Optional<TpaService.TpaRequest> reqOpt = TpaService.consumeRequest(target.getUUID(), senderFilter, System.currentTimeMillis());
        if (reqOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.tpaNonePending()));
            return 0;
        }
        TpaService.TpaRequest req = reqOpt.get();
        Optional<ServerPlayer> senderOpt = PlayerUtil.resolveOnline(source.getServer(), req.senderId());
        if (senderOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", req.senderName()))));
            return 0;
        }
        ServerPlayer sender = senderOpt.get();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.tpaAcceptedSender(), Map.of("player", sender.getGameProfile().getName()))));
        CommandHelper.sendSuccess(sender.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.tpaAcceptedTarget(), Map.of("player", target.getGameProfile().getName()))));
        performTpaTeleport(sender, target, req.type());
        return 1;
    }

    private static int executeTpaDeny(CommandSourceStack source, String optionalSenderName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (targetOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        UUID senderFilter = null;
        if (optionalSenderName != null && !optionalSenderName.isBlank()) {
            Optional<ServerPlayer> filterOpt = PlayerUtil.resolveOnline(source.getServer(), optionalSenderName);
            if (filterOpt.isPresent()) {
                senderFilter = filterOpt.get().getUUID();
            } else {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.unknownPlayer(), Map.of("player", optionalSenderName))));
                return 0;
            }
        }
        Optional<TpaService.TpaRequest> reqOpt = TpaService.consumeRequest(target.getUUID(), senderFilter, System.currentTimeMillis());
        if (reqOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.tpaNonePending()));
            return 0;
        }
        TpaService.TpaRequest req = reqOpt.get();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.tpaDeniedSender(), Map.of("player", req.senderName()))));
        PlayerUtil.resolveOnline(source.getServer(), req.senderId()).ifPresent(sender ->
                CommandHelper.sendError(sender.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.tpaDeniedTarget(), Map.of("player", target.getGameProfile().getName())))));
        return 1;
    }

    private static int executeTpaCancel(CommandSourceStack source, String optionalTargetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> senderOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (senderOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer sender = senderOpt.get();
        UUID targetFilter = null;
        if (optionalTargetName != null && !optionalTargetName.isBlank()) {
            Optional<ServerPlayer> filterOpt = PlayerUtil.resolveOnline(source.getServer(), optionalTargetName);
            if (filterOpt.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.unknownPlayer(), Map.of("player", optionalTargetName))));
                return 0;
            }
            targetFilter = filterOpt.get().getUUID();
        }
        Optional<TpaService.TpaRequest> cancelled = TpaService.cancelOutgoing(sender.getUUID(), targetFilter, System.currentTimeMillis());
        if (cancelled.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.tpaNonePending()));
            return 0;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.tpaCancelled(), Map.of("player", cancelled.get().targetName()))));
        return 1;
    }

    private static int executeTpToggle(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        boolean blocked = TpaService.toggleRequests(playerOpt.get().getUUID());
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                blocked ? locale.tpaToggleOn() : locale.tpaToggleOff()));
        return 1;
    }

    private static int executeTpAuto(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        boolean enabled = TpaService.toggleAutoAccept(playerOpt.get().getUUID());
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                enabled ? locale.tpaAutoOn() : locale.tpaAutoOff()));
        return 1;
    }

    private static void performTpaTeleport(ServerPlayer sender, ServerPlayer target, TpaService.RequestType type) {
        ServerPlayer mover = type == TpaService.RequestType.TPA ? sender : target;
        ServerPlayer anchor = type == TpaService.RequestType.TPA ? target : sender;
        StoredLocation dest = TeleportService.captureLocation(anchor);
        TeleportService.requestTeleport(mover, dest, false, true, () -> {
            LocaleConfig.LocaleSnapshot l = LocaleConfig.get();
            CommandHelper.sendSuccess(mover.createCommandSourceStack(),
                    LocaleConfig.withPrefix(l, LocaleConfig.render(l.tpSelf(), Map.of("target", anchor.getGameProfile().getName()))));
        });
    }

    private static int executeAdminTpSelf(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> senderOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (senderOpt.isEmpty()) {
            return 0;
        }
        PlayerLookupService.LookupResult lookup = PlayerLookupService.resolveOnlineOnly(source.getServer(), targetName);
        if (lookup.isAmbiguous()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(
                    locale.player_lookup_ambiguous(),
                    Map.of("input", targetName, "matches", PlayerLookupService.formatMatches(lookup.ambiguousMatches())))));
            return 0;
        }
        if (lookup.isNeverJoined()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.player_never_joined(), Map.of("player", targetName))));
            return 0;
        }
        ServerPlayer destPlayer = lookup.isOnline() ? source.getServer().getPlayerList().getPlayer(lookup.uuid()) : null;
        if (destPlayer == null) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", lookup.name()))));
            return 0;
        }
        ServerPlayer sender = senderOpt.get();
        boolean ok = TeleportService.executeTeleportNow(sender, TeleportService.captureLocation(destPlayer), true, false, () -> {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(LocaleConfig.get(),
                    LocaleConfig.render(LocaleConfig.get().tpSelf(), Map.of("target", destPlayer.getGameProfile().getName()))));
        });
        return ok ? 1 : 0;
    }

    private static int executeAdminTpOther(CommandSourceStack source, String targetName, String destName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        MinecraftServer server = source.getServer();
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(server, targetName);
        if (targetOpt.isEmpty() || !VanishService.canViewerSee(source.getEntity() instanceof ServerPlayer sp ? sp : null, targetOpt.get())) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        Optional<ServerPlayer> destOpt = PlayerUtil.resolveOnline(server, destName);
        if (destOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", destName))));
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        ServerPlayer destPlayer = destOpt.get();
        boolean ok = TeleportService.executeTeleportNow(target, TeleportService.captureLocation(destPlayer), true, false, () -> {
            String msg = LocaleConfig.render(LocaleConfig.get().tpOther(), Map.of(
                    "player", target.getGameProfile().getName(),
                    "target", destPlayer.getGameProfile().getName()
            ));
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(LocaleConfig.get(), msg));
        });
        return ok ? 1 : 0;
    }

    private static int executeBring(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> senderOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (senderOpt.isEmpty()) {
            return 0;
        }
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(source.getServer(), targetName);
        if (targetOpt.isEmpty() || !VanishService.canViewerSee(senderOpt.get(), targetOpt.get())) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        ServerPlayer sender = senderOpt.get();
        ServerPlayer target = targetOpt.get();
        boolean ok = TeleportService.executeTeleportNow(target, TeleportService.captureLocation(sender), true, false, () -> {
            String msg = LocaleConfig.render(LocaleConfig.get().tpOther(), Map.of(
                    "player", target.getGameProfile().getName(),
                    "target", sender.getGameProfile().getName()
            ));
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(LocaleConfig.get(), msg));
        });
        return ok ? 1 : 0;
    }

    private static int executeTpPos(
            CommandSourceStack source,
            double x,
            double y,
            double z,
            Float yaw,
            Float pitch,
            String worldId
    ) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        String targetWorld = (worldId != null && !worldId.isBlank())
                ? worldId.trim()
                : player.serverLevel().dimension().location().toString();
        StoredLocation dest = new StoredLocation(
                targetWorld,
                x,
                y,
                z,
                yaw != null ? yaw : player.getYRot(),
                pitch != null ? pitch : player.getXRot()
        );
        boolean ok = TeleportService.executeTeleportNow(player, dest, true, false, () -> {
            String msg = LocaleConfig.render(LocaleConfig.get().tpPos(), Map.of(
                    "world", dest.worldId(),
                    "x", dest.formatX(),
                    "y", dest.formatY(),
                    "z", dest.formatZ()
            ));
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(LocaleConfig.get(), msg));
        });
        return ok ? 1 : 0;
    }

    private static int executeTpAll(CommandSourceStack source, String optionalTargetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        MinecraftServer server = source.getServer();
        ServerPlayer anchor;
        if (optionalTargetName != null && !optionalTargetName.isBlank()) {
            Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(server, optionalTargetName);
            if (targetOpt.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.unknownPlayer(), Map.of("player", optionalTargetName))));
                return 0;
            }
            anchor = targetOpt.get();
        } else {
            Optional<ServerPlayer> senderOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
            if (senderOpt.isEmpty()) {
                return 0;
            }
            anchor = senderOpt.get();
        }

        StoredLocation dest = TeleportService.captureLocation(anchor);
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        int moved = 0;
        for (ServerPlayer player : players) {
            if (player.getUUID().equals(anchor.getUUID())) {
                continue;
            }
            if (TeleportService.executeTeleportNow(player, dest, true, false, null)) {
                moved++;
            }
        }
        String msg = LocaleConfig.render(locale.tpAll(), Map.of(
                "count", String.valueOf(moved),
                "target", anchor.getGameProfile().getName()
        ));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, msg));
        return 1;
    }
}
