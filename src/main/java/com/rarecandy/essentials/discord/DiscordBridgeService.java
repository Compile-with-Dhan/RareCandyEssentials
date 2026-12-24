package com.rarecandy.essentials.discord;

import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.config.DiscordConfig;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.service.StaffChatAndBroadcastService;
import com.rarecandy.essentials.service.VanishService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import com.rarecandy.rarecandyapi.permission.PermissionHelper;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import com.rarecandy.rarecandyapi.text.MessageUtil;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import com.rarecandy.rarecandyapi.util.DiscordWebhookHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class DiscordBridgeService {

    private static final Logger LOGGER = LogUtils.getLogger();

    public record PendingLink(UUID uuid, String playerName, long expiresAtMs) {
        public boolean isExpired(long nowMs) {
            return nowMs >= expiresAtMs;
        }
    }

    public record StatusSnapshot(
            boolean moduleEnabled,
            boolean configEnabled,
            boolean tokenConfigured,
            String gatewayState,
            int lastCloseCode,
            String lastDiagnostic,
            int linkedCount,
            boolean consoleAttached
    ) {
    }

    private static final ConcurrentHashMap<UUID, EssentialsDatabase.DiscordLinkRow> LINKS_BY_UUID = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, UUID> UUID_BY_DISCORD_ID = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, PendingLink> PENDING_LINKS = new ConcurrentHashMap<>();

    private static final DiscordRestClient REST_CLIENT = new DiscordRestClient();
    private static final DiscordConsoleAppender CONSOLE_APPENDER = new DiscordConsoleAppender(REST_CLIENT);
    private static final DiscordGatewayClient GATEWAY_CLIENT = new DiscordGatewayClient(new GatewayHandlerImpl());
    private static final ScheduledExecutorService PRESENCE_SCHEDULER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "rce-discord-presence");
        t.setDaemon(true);
        return t;
    });

    private static volatile ScheduledFuture<?> presenceTask;
    private static volatile boolean active = false;
    private static volatile boolean consoleAttached = false;

    private DiscordBridgeService() {
    }

    public static boolean isBridgeEnabled() {
        return EssentialsConfig.get().isModuleEnabled("discord") && DiscordConfig.get().isConnectable();
    }

    public static int reloadLinksFromDatabase() {
        LINKS_BY_UUID.clear();
        UUID_BY_DISCORD_ID.clear();
        if (!DatabaseManager.isAvailable()) {
            return 0;
        }
        List<EssentialsDatabase.DiscordLinkRow> rows = EssentialsDatabase.loadAllDiscordLinksSync();
        for (EssentialsDatabase.DiscordLinkRow row : rows) {
            LINKS_BY_UUID.put(row.uuid(), row);
            UUID_BY_DISCORD_ID.put(row.discordId(), row.uuid());
        }
        return rows.size();
    }

    public static synchronized void start() {
        stopInternal(false);
        if (!isBridgeEnabled()) {
            return;
        }
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        active = true;
        GATEWAY_CLIENT.start(cfg.botToken());
        if (cfg.consoleRelayEnabled() && !cfg.consoleChannelId().isBlank()) {
            CONSOLE_APPENDER.attach(cfg.consoleBatchIntervalMillis());
            consoleAttached = true;
        }
        if (cfg.botPresenceEnabled()) {
            long interval = Math.max(15L, cfg.botPresenceUpdateSeconds());
            presenceTask = PRESENCE_SCHEDULER.scheduleAtFixedRate(
                    DiscordBridgeService::updatePresenceNow, 10L, interval, TimeUnit.SECONDS);
        }
        if (cfg.relayServerStartStop() && !cfg.chatChannelId().isBlank()) {
            REST_CLIENT.sendChannelEmbed(cfg.chatChannelId(), "Server Online", "The server is now online and ready.", 0x55FF55);
        }
        LOGGER.info("[RareCandyEssentials] Pure JDK 21 Discord bridge started (consoleRelay={}).", consoleAttached);
    }

    public static synchronized void reload() {
        stopInternal(false);
        start();
    }

    public static synchronized void stop() {
        stopInternal(true);
    }

    public static synchronized void shutdownExecutors() {
        stopInternal(true);
        GATEWAY_CLIENT.shutdown();
        CONSOLE_APPENDER.shutdown();
        PRESENCE_SCHEDULER.shutdownNow();
    }

    private static void stopInternal(boolean sendStopEmbed) {
        if (sendStopEmbed && active && isBridgeEnabled()) {
            DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
            if (cfg.relayServerStartStop() && !cfg.chatChannelId().isBlank()) {
                REST_CLIENT.sendChannelEmbed(cfg.chatChannelId(), "Server Stopping", "The server is shutting down.", 0xFF5555);
            }
        }
        active = false;
        if (presenceTask != null) {
            presenceTask.cancel(false);
            presenceTask = null;
        }
        if (consoleAttached) {
            CONSOLE_APPENDER.detach();
            consoleAttached = false;
        }
        GATEWAY_CLIENT.stop();
    }

    public static StatusSnapshot getStatusSnapshot() {
        EssentialsConfig.ConfigSnapshot mainCfg = EssentialsConfig.get();
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        return new StatusSnapshot(
                mainCfg.isModuleEnabled("discord"),
                cfg.enabled(),
                cfg.isTokenConfigured(),
                GATEWAY_CLIENT.getState(),
                GATEWAY_CLIENT.getLastCloseCode(),
                GATEWAY_CLIENT.getLastDiagnostic(),
                LINKS_BY_UUID.size(),
                consoleAttached
        );
    }

    public static CompletableFuture<DiscordRestClient.ValidationReport> runDiagnosticsAsync() {
        return REST_CLIENT.validateBotTokenAndChannels(DiscordConfig.get());
    }

    public static boolean isLinked(UUID uuid) {
        return uuid != null && LINKS_BY_UUID.containsKey(uuid);
    }

    public static Optional<EssentialsDatabase.DiscordLinkRow> getLink(UUID uuid) {
        if (uuid == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(LINKS_BY_UUID.get(uuid));
    }

    public static String createLinkCode(UUID uuid, String playerName, long nowMs) {
        PENDING_LINKS.entrySet().removeIf(entry -> entry.getValue().isExpired(nowMs) || entry.getValue().uuid().equals(uuid));
        int expireSec = DiscordConfig.get().linkCodeExpireSeconds();
        String code = DiscordSanitizer.generateLinkCode();
        while (PENDING_LINKS.containsKey(code)) {
            code = DiscordSanitizer.generateLinkCode();
        }
        PENDING_LINKS.put(code, new PendingLink(uuid, playerName, nowMs + (expireSec * 1000L)));
        return code;
    }

    public static Optional<PendingLink> consumeLinkCode(String rawCode, long nowMs) {
        String code = DiscordSanitizer.normalizeLinkCode(rawCode);
        if (code.isEmpty()) {
            return Optional.empty();
        }
        PendingLink pending = PENDING_LINKS.remove(code);
        if (pending == null || pending.isExpired(nowMs)) {
            return Optional.empty();
        }
        return Optional.of(pending);
    }

    public static boolean unlink(UUID uuid) {
        if (uuid == null) {
            return false;
        }
        EssentialsDatabase.DiscordLinkRow removed = LINKS_BY_UUID.remove(uuid);
        if (removed == null) {
            return false;
        }
        UUID_BY_DISCORD_ID.remove(removed.discordId(), uuid);
        DatabaseManager.runAsyncDbTask(() -> EssentialsDatabase.deleteDiscordLinkSync(uuid));
        return true;
    }

    public static void relayChatMessage(ServerPlayer player, String message) {
        if (!active || !isBridgeEnabled() || player == null || message == null || message.isBlank()) {
            return;
        }
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.relayChatMcToDiscord()) {
            return;
        }
        String sanitized = DiscordSanitizer.sanitizeMcToDiscord(message, cfg.sanitizeEveryoneHereMentions());
        if (sanitized.isBlank()) {
            return;
        }
        String username = player.getGameProfile().getName();
        if (DiscordWebhookHelper.isValidHttpsUrl(cfg.chatWebhookUrl())) {
            String avatar = cfg.avatarUrlTemplate()
                    .replace("{uuid}", player.getUUID().toString())
                    .replace("{player}", username);
            REST_CLIENT.sendWebhookMessage(cfg.chatWebhookUrl(), username, avatar, sanitized, cfg.sanitizeEveryoneHereMentions());
            return;
        }
        if (!cfg.chatChannelId().isBlank()) {
            REST_CLIENT.sendChannelMessage(cfg.chatChannelId(), "**" + username + "**: " + sanitized, cfg.sanitizeEveryoneHereMentions());
        }
    }

    public static void relayStaffChat(String senderName, String message) {
        if (!active || !isBridgeEnabled() || message == null || message.isBlank()) {
            return;
        }
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.relayStaffChat() || cfg.staffChatChannelId().isBlank()) {
            return;
        }
        String safeSender = DiscordSanitizer.sanitizeMcToDiscord(senderName != null ? senderName : "Console", true);
        String safeMsg = DiscordSanitizer.sanitizeMcToDiscord(message, cfg.sanitizeEveryoneHereMentions());
        REST_CLIENT.sendChannelMessage(cfg.staffChatChannelId(), "[Staff] **" + safeSender + "**: " + safeMsg, cfg.sanitizeEveryoneHereMentions());
    }

    public static void relayHelpOp(String senderName, String message) {
        if (!active || !isBridgeEnabled() || message == null || message.isBlank()) {
            return;
        }
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.relayHelpOp() || cfg.staffChatChannelId().isBlank()) {
            return;
        }
        String safeSender = DiscordSanitizer.sanitizeMcToDiscord(senderName != null ? senderName : "Console", true);
        String safeMsg = DiscordSanitizer.sanitizeMcToDiscord(message, cfg.sanitizeEveryoneHereMentions());
        REST_CLIENT.sendChannelEmbed(cfg.staffChatChannelId(), "HelpOp from " + safeSender, safeMsg, 0xFF5555);
    }

    public static void relayJoin(ServerPlayer player, boolean firstJoin) {
        if (!active || !isBridgeEnabled() || player == null) {
            return;
        }
        if (VanishService.isVanished(player.getUUID())) {
            return;
        }
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (cfg.relayJoinQuit() && !cfg.chatChannelId().isBlank()) {
            String name = player.getGameProfile().getName();
            String title = firstJoin ? (name + " joined for the first time!") : (name + " joined the server.");
            REST_CLIENT.sendChannelEmbed(cfg.chatChannelId(), title, "", firstJoin ? 0xFFFF55 : 0x55FF55);
        }
        syncRolesForPlayer(player);
    }

    public static void relayQuit(ServerPlayer player) {
        if (!active || !isBridgeEnabled() || player == null) {
            return;
        }
        if (VanishService.isVanished(player.getUUID())) {
            return;
        }
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (cfg.relayJoinQuit() && !cfg.chatChannelId().isBlank()) {
            REST_CLIENT.sendChannelEmbed(cfg.chatChannelId(), player.getGameProfile().getName() + " left the server.", "", 0xFF5555);
        }
    }

    public static void relayDeath(ServerPlayer player, String deathMessage) {
        if (!active || !isBridgeEnabled() || player == null) {
            return;
        }
        if (VanishService.isVanished(player.getUUID())) {
            return;
        }
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.relayDeaths() || cfg.chatChannelId().isBlank()) {
            return;
        }
        String text = (deathMessage == null || deathMessage.isBlank())
                ? player.getGameProfile().getName() + " died."
                : deathMessage;
        REST_CLIENT.sendChannelEmbed(cfg.chatChannelId(), DiscordSanitizer.sanitizeMcToDiscord(text, true), "", 0xAA0000);
    }

    public static void relayAdvancement(ServerPlayer player, String advancementTitle) {
        if (!active || !isBridgeEnabled() || player == null || advancementTitle == null || advancementTitle.isBlank()) {
            return;
        }
        if (VanishService.isVanished(player.getUUID())) {
            return;
        }
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.relayAdvancements() || cfg.chatChannelId().isBlank()) {
            return;
        }
        String title = player.getGameProfile().getName() + " made the advancement [" + advancementTitle + "]";
        REST_CLIENT.sendChannelEmbed(cfg.chatChannelId(), DiscordSanitizer.sanitizeMcToDiscord(title, true), "", 0x55FFFF);
    }

    public static boolean relayModeration(String action, String target, String actor, String reason, String duration, int colorRgb) {
        if (!active || !isBridgeEnabled()) {
            return false;
        }
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (DiscordWebhookHelper.isValidHttpsUrl(cfg.moderationWebhookUrl())) {
            return false;
        }
        if (cfg.moderationChannelId().isBlank()) {
            return false;
        }
        String desc = "Target: " + (target != null ? target : "unknown")
                + "\nActor: " + (actor != null ? actor : "Console")
                + "\nDuration: " + (duration != null ? duration : "Permanent/Instant")
                + "\nReason: " + (reason != null ? reason : "");
        REST_CLIENT.sendChannelEmbed(cfg.moderationChannelId(), action, desc, colorRgb);
        return true;
    }

    public static void syncRolesForPlayer(ServerPlayer player) {
        if (!active || !isBridgeEnabled() || player == null) {
            return;
        }
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (cfg.guildId().isBlank() || cfg.luckPermsGroupToDiscordRoleMap().isEmpty()) {
            return;
        }
        EssentialsDatabase.DiscordLinkRow link = LINKS_BY_UUID.get(player.getUUID());
        if (link == null) {
            return;
        }
        String primaryGroup = PermissionHelper.getPrimaryGroup(player).orElse("default").toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> entry : cfg.luckPermsGroupToDiscordRoleMap().entrySet()) {
            String roleId = entry.getValue();
            if (entry.getKey().equals(primaryGroup)) {
                REST_CLIENT.addGuildMemberRole(cfg.guildId(), link.discordId(), roleId);
            } else {
                REST_CLIENT.removeGuildMemberRole(cfg.guildId(), link.discordId(), roleId);
            }
        }
    }

    private static void updatePresenceNow() {
        if (!active || !isBridgeEnabled()) {
            return;
        }
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
        if (!cfg.botPresenceEnabled()) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        int visible = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!VanishService.isVanished(p.getUUID())) {
                visible++;
            }
        }
        String text = cfg.botPresenceTemplate()
                .replace("{online}", String.valueOf(visible))
                .replace("{max}", String.valueOf(server.getMaxPlayers()));
        GATEWAY_CLIENT.updatePresence(text);
    }

    public static void clearAll() {
        PENDING_LINKS.clear();
        LINKS_BY_UUID.clear();
        UUID_BY_DISCORD_ID.clear();
    }

    private static final class GatewayHandlerImpl implements DiscordGatewayClient.MessageHandler {

        @Override
        public void onReady(String botUserId, String botTag) {
            LOGGER.info("[RareCandyEssentials] Discord Gateway READY as {}.", botTag);
            updatePresenceNow();
        }

        @Override
        public void onMessageCreate(DiscordGatewayClient.InboundMessage msg) {
            if (msg == null || !active || !isBridgeEnabled()) {
                return;
            }
            DiscordConfig.DiscordSnapshot cfg = DiscordConfig.get();
            String content = msg.content() != null ? msg.content().trim() : "";
            if (content.isEmpty()) {
                return;
            }

            if (!cfg.linkChannelId().isBlank() && cfg.linkChannelId().equals(msg.channelId())) {
                handleLinkAttempt(cfg, msg, content);
                return;
            }

            if (!cfg.consoleChannelId().isBlank() && cfg.consoleChannelId().equals(msg.channelId())) {
                handleRemoteConsole(cfg, msg, content);
                return;
            }

            if (!cfg.staffChatChannelId().isBlank() && cfg.staffChatChannelId().equals(msg.channelId())) {
                if (!cfg.relayStaffChat()) {
                    return;
                }
                String safeUser = ColorUtils.stripColors(msg.authorName());
                String safeText = ColorUtils.stripColors(content);
                String formatted = cfg.discordStaffToMcFormat()
                        .replace("{user}", safeUser)
                        .replace("{message}", safeText);
                Component comp = ColorUtils.format(formatted);
                Scheduler.sync(() -> {
                    MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
                    if (server != null) {
                        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                            if (com.rarecandy.essentials.permission.EssentialsPermissions.hasBypass(
                                    player, com.rarecandy.essentials.permission.EssentialsPermissions.CMD_STAFFCHAT)) {
                                MessageUtil.send(player, comp);
                            }
                        }
                        server.sendSystemMessage(comp);
                    }
                });
                return;
            }

            if (!cfg.chatChannelId().isBlank() && cfg.chatChannelId().equals(msg.channelId())) {
                if (!cfg.relayChatDiscordToMc()) {
                    return;
                }
                String safeUser = ColorUtils.stripColors(msg.authorName());
                String safeText = ColorUtils.stripColors(content);
                String formatted = cfg.discordToMcFormat()
                        .replace("{user}", safeUser)
                        .replace("{message}", safeText);
                Scheduler.sync(() -> MessageUtil.broadcast(formatted));
            }
        }

        private void handleLinkAttempt(DiscordConfig.DiscordSnapshot cfg, DiscordGatewayClient.InboundMessage msg, String content) {
            long now = System.currentTimeMillis();
            Optional<PendingLink> pendingOpt = consumeLinkCode(content, now);
            if (pendingOpt.isEmpty()) {
                return;
            }
            PendingLink pending = pendingOpt.get();
            UUID existingOwner = UUID_BY_DISCORD_ID.get(msg.authorId());
            if (existingOwner != null && !existingOwner.equals(pending.uuid())) {
                REST_CLIENT.sendChannelMessage(cfg.linkChannelId(), "That Discord account is already linked to another player.", true);
                return;
            }
            EssentialsDatabase.DiscordLinkRow row = new EssentialsDatabase.DiscordLinkRow(
                    pending.uuid(), msg.authorId(), DiscordSanitizer.truncate(msg.authorName(), 64), now);
            DatabaseManager.runAsyncDbTask(() -> {
                boolean saved = EssentialsDatabase.upsertDiscordLinkSync(row);
                if (!saved) {
                    REST_CLIENT.sendChannelMessage(cfg.linkChannelId(), "Failed to save account link. Check server logs.", true);
                    return;
                }
                LINKS_BY_UUID.put(row.uuid(), row);
                UUID_BY_DISCORD_ID.put(row.discordId(), row.uuid());
                REST_CLIENT.sendChannelMessage(cfg.linkChannelId(),
                        "Successfully linked Discord account to Minecraft player **" + pending.playerName() + "**.", true);
                Scheduler.sync(() -> {
                    MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
                    if (server != null) {
                        ServerPlayer online = server.getPlayerList().getPlayer(row.uuid());
                        if (online != null) {
                            LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                            MessageUtil.send(online, LocaleConfig.withPrefix(locale,
                                    LocaleConfig.render(locale.discordLinkSuccess(), Map.of("tag", row.discordTag()))));
                            syncRolesForPlayer(online);
                        }
                    }
                });
            });
        }

        private void handleRemoteConsole(DiscordConfig.DiscordSnapshot cfg, DiscordGatewayClient.InboundMessage msg, String content) {
            if (!DiscordSanitizer.hasAnyAuthorizedRole(msg.roleIds(), cfg.consoleAdminRoleIds())) {
                REST_CLIENT.sendChannelMessage(cfg.consoleChannelId(), "Permission denied: missing authorized console role.", true);
                return;
            }
            String cmd = content.startsWith("/") ? content.substring(1).trim() : content.trim();
            if (cmd.isEmpty()) {
                return;
            }
            Scheduler.sync(() -> {
                MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
                if (server == null) {
                    return;
                }
                try {
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), cmd);
                    LOGGER.info("[RareCandyEssentials] Discord console command executed by {}: {}", msg.authorName(), cmd);
                    REST_CLIENT.sendChannelMessage(cfg.consoleChannelId(), "Executed command: `" + cmd + "`", true);
                } catch (Exception ex) {
                    LOGGER.warn("[RareCandyEssentials] Discord console command failed ({}): {}", cmd, ex.getMessage());
                    REST_CLIENT.sendChannelMessage(cfg.consoleChannelId(), "Command failed: " + ex.getMessage(), true);
                }
            });
        }
    }
}
