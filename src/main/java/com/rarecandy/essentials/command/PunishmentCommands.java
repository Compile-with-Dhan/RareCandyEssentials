package com.rarecandy.essentials.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.config.TextFileStore;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.HomeService;
import com.rarecandy.essentials.service.PunishmentService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.util.PlayerLookupService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

public final class PunishmentCommands {

    private PunishmentCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        boolean override = EssentialsConfig.get().overrideVanillaModeration();

        dispatcher.register(buildBanTree("eban"));
        if (override) {
            dispatcher.register(buildBanTree("ban"));
        }

        dispatcher.register(buildTempBanTree("tempban"));
        dispatcher.register(buildTempBanTree("etempban"));

        dispatcher.register(buildUnbanTree("eunban"));
        dispatcher.register(buildUnbanTree("unban"));
        if (override) {
            dispatcher.register(buildUnbanTree("pardon"));
        }

        dispatcher.register(buildBanIpTree("ebanip"));
        if (override) {
            dispatcher.register(buildBanIpTree("ban-ip"));
        }

        dispatcher.register(buildUnbanIpTree("eunbanip"));
        if (override) {
            dispatcher.register(buildUnbanIpTree("pardon-ip"));
        }

        dispatcher.register(buildKickTree("ekick"));
        if (override) {
            dispatcher.register(buildKickTree("kick"));
        }

        dispatcher.register(Commands.literal("kickall")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_KICKALL))
                .executes(ctx -> executeKickAll(ctx.getSource(), null))
                .then(Commands.argument("reason", StringArgumentType.greedyString())
                        .executes(ctx -> executeKickAll(ctx.getSource(), StringArgumentType.getString(ctx, "reason")))));

        dispatcher.register(Commands.literal("mute")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_MUTE))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeMute(ctx.getSource(), StringArgumentType.getString(ctx, "player"), null, null))
                        .then(Commands.argument("durationOrReason", StringArgumentType.greedyString())
                                .executes(ctx -> executeMuteRaw(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "player"),
                                        StringArgumentType.getString(ctx, "durationOrReason")
                                )))));

        dispatcher.register(Commands.literal("unmute")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_UNMUTE))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeUnmute(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        dispatcher.register(Commands.literal("history")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_HISTORY))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeHistory(ctx.getSource(), StringArgumentType.getString(ctx, "player"), 1))
                        .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                .executes(ctx -> executeHistory(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "player"),
                                        IntegerArgumentType.getInteger(ctx, "page")
                                )))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildBanTree(String literal) {
        return Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_BAN))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeBan(ctx.getSource(), StringArgumentType.getString(ctx, "player"), 0L, null))
                        .then(Commands.argument("reason", StringArgumentType.greedyString())
                                .executes(ctx -> executeBan(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "player"),
                                        0L,
                                        StringArgumentType.getString(ctx, "reason")
                                ))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildTempBanTree(String literal) {
        return Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_TEMPBAN))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .then(Commands.argument("duration", StringArgumentType.word())
                                .executes(ctx -> executeTempBan(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "player"),
                                        StringArgumentType.getString(ctx, "duration"),
                                        null
                                ))
                                .then(Commands.argument("reason", StringArgumentType.greedyString())
                                        .executes(ctx -> executeTempBan(
                                                ctx.getSource(),
                                                StringArgumentType.getString(ctx, "player"),
                                                StringArgumentType.getString(ctx, "duration"),
                                                StringArgumentType.getString(ctx, "reason")
                                        )))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildUnbanTree(String literal) {
        return Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_UNBAN))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            MinecraftServer server = ctx.getSource().getServer();
                            if (server != null) {
                                for (String name : server.getPlayerList().getBans().getUserList()) {
                                    if (name != null && !name.isBlank()) {
                                        builder.suggest(name);
                                    }
                                }
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> executeUnban(ctx.getSource(), StringArgumentType.getString(ctx, "player"))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildBanIpTree(String literal) {
        return Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_BANIP))
                .then(Commands.argument("target", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeBanIp(ctx.getSource(), StringArgumentType.getString(ctx, "target"), null))
                        .then(Commands.argument("reason", StringArgumentType.greedyString())
                                .executes(ctx -> executeBanIp(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "target"),
                                        StringArgumentType.getString(ctx, "reason")
                                ))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildUnbanIpTree(String literal) {
        return Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_UNBANIP))
                .then(Commands.argument("ip", StringArgumentType.word())
                        .executes(ctx -> executeUnbanIp(ctx.getSource(), StringArgumentType.getString(ctx, "ip"))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildKickTree(String literal) {
        return Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_KICK))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeKick(ctx.getSource(), StringArgumentType.getString(ctx, "player"), null))
                        .then(Commands.argument("reason", StringArgumentType.greedyString())
                                .executes(ctx -> executeKick(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "player"),
                                        StringArgumentType.getString(ctx, "reason")
                                ))));
    }

    private static int executeTempBan(CommandSourceStack source, String targetName, String durationInput, String reason) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        OptionalLong millisOpt = TimeUtil.parseDurationMillis(durationInput);
        if (millisOpt.isEmpty() || millisOpt.getAsLong() <= 0L) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.invalidDuration(), Map.of("input", durationInput))));
            return 0;
        }
        return executeBan(source, targetName, millisOpt.getAsLong(), reason);
    }

    private static int executeBan(CommandSourceStack source, String targetName, long durationMs, String reason) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        MinecraftServer server = source.getServer();
        ServerPlayer actor = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        String actorName = actor != null ? actor.getGameProfile().getName() : "Console";
        UUID actorUuid = actor != null ? actor.getUUID() : null;

        Optional<ServerPlayer> onlineOpt = PlayerUtil.resolveOnline(server, targetName);
        if (onlineOpt.isPresent() && actor != null && EssentialsPermissions.hasBypass(onlineOpt.get(), EssentialsPermissions.BAN_EXEMPT)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.punishmentExempt(), Map.of("target", targetName))));
            return 0;
        }

        Optional<GameProfile> profileOpt = resolveProfile(server, targetName);
        if (profileOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        GameProfile profile = profileOpt.get();
        String ip = onlineOpt.map(ServerPlayer::getIpAddress).orElse(null);
        String safeReason = (reason == null || reason.isBlank()) ? EssentialsConfig.get().defaultBanReason() : reason.trim();
        long now = System.currentTimeMillis();
        long expiresAt = durationMs > 0L ? now + durationMs : 0L;

        PunishmentService.banPlayer(server, profile, ip, actorUuid, actorName, safeReason, expiresAt);
        if (expiresAt > 0L) {
            String msg = LocaleConfig.render(locale.tempbanBroadcast(), Map.of(
                    "actor", actorName,
                    "target", profile.getName(),
                    "duration", TimeUtil.formatDuration(durationMs),
                    "reason", safeReason
            ));
            PunishmentService.broadcastIfEnabled(msg);
            CommandHelper.sendSuccess(source, msg);
        } else {
            String msg = LocaleConfig.render(locale.banBroadcast(), Map.of(
                    "actor", actorName,
                    "target", profile.getName(),
                    "reason", safeReason
            ));
            PunishmentService.broadcastIfEnabled(msg);
            CommandHelper.sendSuccess(source, msg);
        }
        return 1;
    }

    private static int executeUnban(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        MinecraftServer server = source.getServer();
        String trimmed = targetName != null ? targetName.trim() : "";

        List<PunishmentService.UnbanTarget> dbBans = new ArrayList<>();
        for (EssentialsDatabase.PunishmentRecord rec : EssentialsDatabase.findActiveBansByNameSync(trimmed)) {
            dbBans.add(new PunishmentService.UnbanTarget(rec.targetUuid(), rec.targetName()));
        }

        List<PunishmentService.UnbanTarget> vanillaBans = server != null
                ? PunishmentService.readVanillaBanTargets(server.getPlayerList().getBans())
                : List.of();

        List<PunishmentService.UnbanTarget> knownUsers = new ArrayList<>();
        PlayerLookupService.LookupResult lookup = PlayerLookupService.resolve(server, trimmed);
        if (lookup.isFound()) {
            knownUsers.add(new PunishmentService.UnbanTarget(lookup.uuid(), lookup.name()));
        }
        resolveProfile(server, trimmed).ifPresent(p -> knownUsers.add(new PunishmentService.UnbanTarget(p.getId(), p.getName())));

        Optional<PunishmentService.UnbanTarget> targetOpt =
                PunishmentService.resolveUnbanTarget(trimmed, dbBans, vanillaBans, knownUsers);
        if (targetOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.player_never_joined(), Map.of("player", trimmed))));
            return 0;
        }

        PunishmentService.UnbanTarget target = targetOpt.get();
        String displayName = (target.name() != null && !target.name().isBlank()) ? target.name() : trimmed;
        String actorName = source.getEntity() instanceof ServerPlayer sp ? sp.getGameProfile().getName() : "Console";
        PunishmentService.unbanPlayer(server, displayName, target.uuid(), actorName);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.unbanSuccess(), Map.of("target", displayName))));
        return 1;
    }

    private static int executeBanIp(CommandSourceStack source, String targetOrIp, String reason) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        MinecraftServer server = source.getServer();
        ServerPlayer actor = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        String actorName = actor != null ? actor.getGameProfile().getName() : "Console";
        UUID actorUuid = actor != null ? actor.getUUID() : null;

        String ip;
        UUID targetUuid = null;
        String targetName = targetOrIp;
        if (PunishmentService.isValidIp(targetOrIp)) {
            ip = targetOrIp.trim();
        } else {
            Optional<ServerPlayer> onlineOpt = PlayerUtil.resolveOnline(server, targetOrIp);
            if (onlineOpt.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.invalidIp(), Map.of("ip", targetOrIp))));
                return 0;
            }
            ServerPlayer online = onlineOpt.get();
            if (actor != null && EssentialsPermissions.hasBypass(online, EssentialsPermissions.BAN_EXEMPT)) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.punishmentExempt(), Map.of("target", online.getGameProfile().getName()))));
                return 0;
            }
            ip = online.getIpAddress();
            targetUuid = online.getUUID();
            targetName = online.getGameProfile().getName();
        }
        if (!PunishmentService.isValidIp(ip)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.invalidIp(), Map.of("ip", ip != null ? ip : ""))));
            return 0;
        }
        String safeReason = (reason == null || reason.isBlank()) ? EssentialsConfig.get().defaultBanReason() : reason.trim();
        PunishmentService.banIp(server, ip, targetUuid, targetName, actorUuid, actorName, safeReason);
        String msg = LocaleConfig.render(locale.banIpBroadcast(), Map.of(
                "actor", actorName,
                "ip", ip,
                "reason", safeReason
        ));
        PunishmentService.broadcastIfEnabled(msg);
        CommandHelper.sendSuccess(source, msg);
        return 1;
    }

    private static int executeUnbanIp(CommandSourceStack source, String ip) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (!PunishmentService.isValidIp(ip)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.invalidIp(), Map.of("ip", ip))));
            return 0;
        }
        String actorName = source.getEntity() instanceof ServerPlayer sp ? sp.getGameProfile().getName() : "Console";
        PunishmentService.unbanIp(source.getServer(), ip.trim(), actorName);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.unbanIpSuccess(), Map.of("ip", ip.trim()))));
        return 1;
    }

    private static int executeKick(CommandSourceStack source, String targetName, String reason) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        ServerPlayer actor = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        String actorName = actor != null ? actor.getGameProfile().getName() : "Console";
        UUID actorUuid = actor != null ? actor.getUUID() : null;
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(source.getServer(), targetName);
        if (targetOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        if (actor != null && EssentialsPermissions.hasBypass(target, EssentialsPermissions.KICK_EXEMPT)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.punishmentExempt(), Map.of("target", target.getGameProfile().getName()))));
            return 0;
        }
        String safeReason = (reason == null || reason.isBlank()) ? EssentialsConfig.get().defaultKickReason() : reason.trim();
        PunishmentService.recordKick(target.getUUID(), target.getGameProfile().getName(), actorUuid, actorName, safeReason);
        target.connection.disconnect(ColorUtils.format("&cKicked: &f" + safeReason));
        String msg = LocaleConfig.render(locale.kickBroadcast(), Map.of(
                "actor", actorName,
                "target", target.getGameProfile().getName(),
                "reason", safeReason
        ));
        PunishmentService.broadcastIfEnabled(msg);
        CommandHelper.sendSuccess(source, msg);
        return 1;
    }

    private static int executeKickAll(CommandSourceStack source, String reason) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        ServerPlayer actor = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        UUID actorUuid = actor != null ? actor.getUUID() : null;
        String actorName = actor != null ? actor.getGameProfile().getName() : "Console";
        String safeReason = (reason == null || reason.isBlank()) ? EssentialsConfig.get().defaultKickReason() : reason.trim();
        List<ServerPlayer> players = new ArrayList<>(source.getServer().getPlayerList().getPlayers());
        int kicked = 0;
        for (ServerPlayer target : players) {
            if (actor != null && target.getUUID().equals(actor.getUUID())) {
                continue;
            }
            if (EssentialsPermissions.hasBypass(target, EssentialsPermissions.KICK_EXEMPT)) {
                continue;
            }
            PunishmentService.recordKick(target.getUUID(), target.getGameProfile().getName(), actorUuid, actorName, safeReason);
            target.connection.disconnect(ColorUtils.format("&cKicked: &f" + safeReason));
            kicked++;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.kickAllDone(), Map.of("count", String.valueOf(kicked), "reason", safeReason))));
        return 1;
    }

    private static int executeMuteRaw(CommandSourceStack source, String targetName, String tail) {
        String trimmed = tail != null ? tail.trim() : "";
        int space = trimmed.indexOf(' ');
        String first = space > 0 ? trimmed.substring(0, space) : trimmed;
        String rest = space > 0 ? trimmed.substring(space + 1).trim() : null;
        if (TimeUtil.parseDurationMillis(first).isPresent()) {
            return executeMute(source, targetName, first, rest);
        }
        return executeMute(source, targetName, null, trimmed);
    }

    private static int executeMute(CommandSourceStack source, String targetName, String durationInput, String reason) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        ServerPlayer actor = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        UUID actorUuid = actor != null ? actor.getUUID() : null;
        String actorName = actor != null ? actor.getGameProfile().getName() : "Console";

        Optional<UUID> targetUuidOpt = HomeService.resolvePlayerUuid(source.getServer(), targetName);
        if (targetUuidOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        UUID targetUuid = targetUuidOpt.get();
        Optional<ServerPlayer> onlineOpt = PlayerUtil.resolveOnline(source.getServer(), targetUuid);
        if (onlineOpt.isPresent() && actor != null && EssentialsPermissions.hasBypass(onlineOpt.get(), EssentialsPermissions.MUTE_EXEMPT)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.punishmentExempt(), Map.of("target", targetName))));
            return 0;
        }
        long now = System.currentTimeMillis();
        long expiresAt = 0L;
        if (durationInput != null && !durationInput.isBlank()) {
            OptionalLong dur = TimeUtil.parseDurationMillis(durationInput);
            if (dur.isEmpty() || dur.getAsLong() <= 0L) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.invalidDuration(), Map.of("input", durationInput))));
                return 0;
            }
            expiresAt = now + dur.getAsLong();
        }
        String safeReason = (reason == null || reason.isBlank()) ? EssentialsConfig.get().defaultMuteReason() : reason.trim();
        String finalName = onlineOpt.map(p -> p.getGameProfile().getName()).orElse(targetName);
        PunishmentService.mutePlayer(targetUuid, finalName, actorUuid, actorName, safeReason, expiresAt);

        String durationLabel = PunishmentService.formatDurationLabel(expiresAt, now);
        String msg = LocaleConfig.render(locale.muteBroadcast(), Map.of(
                "actor", actorName,
                "target", finalName,
                "duration", durationLabel,
                "reason", safeReason
        ));
        PunishmentService.broadcastIfEnabled(msg);
        CommandHelper.sendSuccess(source, msg);
        if (onlineOpt.isPresent()) {
            String notice = expiresAt > 0L
                    ? LocaleConfig.render(locale.muteNoticeTemp(), Map.of("remaining", durationLabel, "reason", safeReason))
                    : LocaleConfig.render(locale.muteNoticePerm(), Map.of("reason", safeReason));
            CommandHelper.sendError(onlineOpt.get().createCommandSourceStack(), LocaleConfig.withPrefix(locale, notice));
        }
        return 1;
    }

    private static int executeUnmute(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<UUID> targetUuidOpt = HomeService.resolvePlayerUuid(source.getServer(), targetName);
        if (targetUuidOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        String actorName = source.getEntity() instanceof ServerPlayer sp ? sp.getGameProfile().getName() : "Console";
        PunishmentService.unmutePlayer(targetUuidOpt.get(), targetName, actorName);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.unmuteSuccess(), Map.of("target", targetName))));
        return 1;
    }

    private static int executeHistory(CommandSourceStack source, String targetName, int requestedPage) {
        Optional<UUID> uuidOpt = HomeService.resolvePlayerUuid(source.getServer(), targetName);
        UUID targetUuid = uuidOpt.orElse(null);
        long now = System.currentTimeMillis();
        DatabaseManager.supplyAsyncDbTask(
                () -> EssentialsDatabase.loadPunishmentHistorySync(targetUuid, targetName),
                List.<EssentialsDatabase.PunishmentRecord>of()
        ).thenAccept(records -> Scheduler.sync(() -> {
            LocaleConfig.LocaleSnapshot l = LocaleConfig.get();
            if (records.isEmpty()) {
                CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(l,
                        LocaleConfig.render(l.historyEmpty(), Map.of("target", targetName))));
                return;
            }
            int perPage = EssentialsConfig.get().historyEntriesPerPage();
            TextFileStore.PageResult<EssentialsDatabase.PunishmentRecord> page = TextFileStore.paginate(records, requestedPage, perPage);
            CommandHelper.sendSuccess(source, LocaleConfig.render(l.historyHeader(), Map.of(
                    "target", targetName,
                    "page", String.valueOf(page.page()),
                    "pages", String.valueOf(page.totalPages())
            )));
            for (EssentialsDatabase.PunishmentRecord rec : page.items()) {
                String age = TimeUtil.formatCompact(Math.max(0L, now - rec.createdAtMs()));
                String status = rec.active() ? "active" : (rec.revokedBy() != null ? "revoked:" + rec.revokedBy() : "done");
                CommandHelper.sendSuccess(source, LocaleConfig.render(l.historyEntry(), Map.of(
                        "id", String.valueOf(rec.id()),
                        "type", rec.punishmentType(),
                        "status", status,
                        "actor", rec.actorName(),
                        "reason", rec.reason(),
                        "age", age
                )));
            }
        }));
        return 1;
    }

    private static Optional<GameProfile> resolveProfile(MinecraftServer server, String targetName) {
        if (server == null || targetName == null || targetName.isBlank()) {
            return Optional.empty();
        }
        Optional<ServerPlayer> online = PlayerUtil.resolveOnline(server, targetName);
        if (online.isPresent()) {
            return Optional.of(online.get().getGameProfile());
        }
        if (server.getProfileCache() != null) {
            Optional<GameProfile> cached = server.getProfileCache().get(targetName.trim());
            if (cached.isPresent()) {
                return cached;
            }
        }
        Optional<UUID> fromDb = EssentialsDatabase.findUserUuidByNameSync(targetName);
        return fromDb.map(uuid -> new GameProfile(uuid, targetName.trim()));
    }
}
