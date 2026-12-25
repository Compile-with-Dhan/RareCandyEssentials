package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.discord.DiscordBridgeService;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.SocialUtilityService;
import com.rarecandy.essentials.service.VanishService;
import com.rarecandy.essentials.storage.UserRepository;
import com.rarecandy.essentials.util.PlayerLookupService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import com.rarecandy.rarecandyapi.text.MessageUtil;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import com.rarecandy.rarecandyapi.world.WorldUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class SocialCommands {

    private static final Logger LOGGER = LogUtils.getLogger();

    private SocialCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(buildBroadcastTree("broadcast"));
        dispatcher.register(buildBroadcastTree("bc"));

        dispatcher.register(Commands.literal("broadcastworld")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_BROADCASTWORLD))
                .then(Commands.argument("world", StringArgumentType.word())
                        .then(Commands.argument("message", StringArgumentType.greedyString())
                                .executes(ctx -> executeBroadcastWorld(
                                        ctx.getSource(),
                                        StringArgumentType.getString(ctx, "world"),
                                        StringArgumentType.getString(ctx, "message")
                                )))));

        dispatcher.register(buildMeTree("eme"));
        if (EssentialsConfig.get().overrideVanillaMe()) {
            dispatcher.register(buildMeTree("me"));
        }

        dispatcher.register(buildHelpOpTree("helpop"));
        dispatcher.register(buildHelpOpTree("ac"));

        dispatcher.register(Commands.literal("seen")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SEEN))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeSeen(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        dispatcher.register(Commands.literal("list")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_LIST))
                .executes(ctx -> executeList(ctx.getSource())));

        dispatcher.register(Commands.literal("whois")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_WHOIS))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeWhois(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        dispatcher.register(Commands.literal("ping")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_PING))
                .executes(ctx -> executePingSelf(ctx.getSource()))
                .then(Commands.argument("player", StringArgumentType.word())
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_PING_OTHERS))
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executePingOther(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        dispatcher.register(Commands.literal("near")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_NEAR))
                .executes(ctx -> executeNear(ctx.getSource(), EssentialsConfig.get().nearDefaultRadius()))
                .then(Commands.argument("radius", IntegerArgumentType.integer(1))
                        .executes(ctx -> executeNear(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radius")))));

        dispatcher.register(Commands.literal("suicide")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SUICIDE))
                .executes(ctx -> executeSuicide(ctx.getSource())));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildBroadcastTree(String literal) {
        return Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_BROADCAST))
                .then(Commands.argument("message", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            String msg = EssentialsConfig.get().broadcastPrefix() + StringArgumentType.getString(ctx, "message");
                            MessageUtil.broadcast(msg);
                            return 1;
                        }));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildMeTree(String literal) {
        return Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_ME))
                .then(Commands.argument("action", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                            Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(
                                    ctx.getSource(), LocaleConfig.withPrefix(locale, locale.playerOnly()));
                            if (playerOpt.isEmpty()) {
                                return 0;
                            }
                            ServerPlayer player = playerOpt.get();
                            String action = StringArgumentType.getString(ctx, "action");
                            if (!EssentialsPermissions.hasBypass(player, EssentialsPermissions.CHAT_COLOR)) {
                                action = ColorUtils.stripColors(action);
                            }
                            MessageUtil.broadcast("&7* " + player.getGameProfile().getName() + " " + action);
                            return 1;
                        }));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildHelpOpTree(String literal) {
        return Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_HELPOP))
                .then(Commands.argument("message", StringArgumentType.greedyString())
                        .executes(ctx -> executeHelpOp(ctx.getSource(), StringArgumentType.getString(ctx, "message"))));
    }

    private static int executeBroadcastWorld(CommandSourceStack source, String worldId, String message) {
        Optional<ServerLevel> levelOpt = WorldUtil.getLevelById(source.getServer(), worldId);
        if (levelOpt.isEmpty()) {
            LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.spawnWorldMissing(), Map.of("world", worldId))));
            return 0;
        }
        String line = EssentialsConfig.get().broadcastPrefix() + message;
        for (ServerPlayer player : levelOpt.get().players()) {
            MessageUtil.send(player, line);
        }
        CommandHelper.sendSuccess(source, line);
        return 1;
    }

    private static int executeHelpOp(CommandSourceStack source, String message) {
        String senderName = source.getEntity() instanceof ServerPlayer sp ? sp.getGameProfile().getName() : "Console";
        String formatted = EssentialsConfig.get().helpopPrefix() + "&e" + senderName + "&7: &f" + message;
        LOGGER.info("[RareCandyEssentials] [HelpOp] {}: {}", senderName, message);
        DiscordBridgeService.relayHelpOp(senderName, message);
        MinecraftServer server = source.getServer();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (EssentialsPermissions.has(player, EssentialsPermissions.HELPOP_RECEIVE)) {
                MessageUtil.send(player, formatted);
            }
        }
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.helpopSent()));
        return 1;
    }

    private static int executeSeen(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        long now = System.currentTimeMillis();
        PlayerLookupService.LookupResult lookup = PlayerLookupService.resolve(source.getServer(), targetName);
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
        if (lookup.isOnline()) {
            ServerPlayer online = source.getServer().getPlayerList().getPlayer(lookup.uuid());
            if (online != null && VanishService.canViewerSee(source.getEntity() instanceof ServerPlayer sp ? sp : null, online)) {
                long loginMs = UserRepository.getCached(online.getUUID()).map(u -> u.getLastJoinMs()).orElse(now);
                String duration = TimeUtil.formatDuration(Math.max(0L, now - loginMs));
                CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.seenOnline(), Map.of(
                                "player", online.getGameProfile().getName(),
                                "duration", duration
                        ))));
                return 1;
            }
        }
        boolean extra = EssentialsPermissions.has(source, EssentialsPermissions.SEEN_EXTRA);
        Optional<String> detail = SocialUtilityService.buildSeenOfflineDetail(lookup.uuid(), extra, now);
        if (detail.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.player_never_joined(), Map.of("player", lookup.name()))));
            return 0;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.seenOffline(), Map.of(
                        "player", lookup.name(),
                        "duration", detail.get()
                ))));
        return 1;
    }

    private static int executeList(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        MinecraftServer server = source.getServer();
        boolean includeVanished = EssentialsPermissions.has(source, EssentialsPermissions.VANISH_SEE);
        Map<String, List<String>> grouped = SocialUtilityService.groupVisiblePlayers(server, includeVanished);
        int visibleCount = grouped.values().stream().mapToInt(List::size).sum();
        CommandHelper.sendSuccess(source, LocaleConfig.render(locale.listHeader(), Map.of(
                "online", String.valueOf(visibleCount),
                "max", String.valueOf(server.getMaxPlayers())
        )));
        for (Map.Entry<String, List<String>> entry : grouped.entrySet()) {
            CommandHelper.sendSuccess(source, "&e" + entry.getKey() + "&7: &f" + String.join(", ", entry.getValue()));
        }
        return 1;
    }

    private static int executeWhois(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        PlayerLookupService.LookupResult lookup = PlayerLookupService.resolve(source.getServer(), targetName);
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
        if (lookup.isOffline()) {
            boolean extra = EssentialsPermissions.has(source, EssentialsPermissions.SEEN_EXTRA);
            Optional<String> detail = SocialUtilityService.buildSeenOfflineDetail(lookup.uuid(), extra, System.currentTimeMillis());
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                    "&e" + lookup.name() + " &7is currently &coffline&7"
                            + (detail.isPresent() ? " (last seen " + detail.get() + " ago)." : ".")));
            return 1;
        }
        ServerPlayer target = source.getServer().getPlayerList().getPlayer(lookup.uuid());
        if (target == null) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", lookup.name()))));
            return 0;
        }
        for (String line : SocialUtilityService.buildWhoisLines(target, System.currentTimeMillis())) {
            CommandHelper.sendSuccess(source, line);
        }
        return 1;
    }

    private static int executePingSelf(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        int ping = playerOpt.get().connection.latency();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.pingSelf(), Map.of("ping", String.valueOf(ping)))));
        return 1;
    }

    private static int executePingOther(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(source.getServer(), targetName);
        if (targetOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        int ping = target.connection.latency();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.pingOther(), Map.of(
                        "player", target.getGameProfile().getName(),
                        "ping", String.valueOf(ping)
                ))));
        return 1;
    }

    private static int executeNear(CommandSourceStack source, int requestedRadius) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        int maxRadius = EssentialsConfig.get().nearMaxRadius();
        int radius = Math.max(1, Math.min(maxRadius, requestedRadius));
        boolean includeVanished = EssentialsPermissions.has(source, EssentialsPermissions.VANISH_SEE);
        List<SocialUtilityService.NearbyEntry> entries = SocialUtilityService.findNearbyPlayers(playerOpt.get(), radius, includeVanished);
        if (entries.isEmpty()) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.nearNone(), Map.of("radius", String.valueOf(radius)))));
            return 1;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.render(locale.nearHeader(), Map.of("radius", String.valueOf(radius))));
        for (SocialUtilityService.NearbyEntry entry : entries) {
            CommandHelper.sendSuccess(source, LocaleConfig.render(locale.nearEntry(), Map.of(
                    "player", entry.name(),
                    "distance", String.format(Locale.ROOT, "%.1f", entry.distance())
            )));
        }
        return 1;
    }

    private static int executeSuicide(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.suicideDone()));
        player.kill();
        return 1;
    }
}
