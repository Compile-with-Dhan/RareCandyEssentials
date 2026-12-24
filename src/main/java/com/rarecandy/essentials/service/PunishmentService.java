package com.rarecandy.essentials.service;

import com.mojang.authlib.GameProfile;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.discord.DiscordBridgeService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import com.rarecandy.rarecandyapi.text.MessageUtil;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import com.rarecandy.rarecandyapi.util.DiscordWebhookHelper;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.IpBanListEntry;
import net.minecraft.server.players.UserBanListEntry;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PunishmentService {

    public record ActiveMute(UUID uuid, long expiresAtMs, String reason) {
        public boolean isExpired(long nowMs) {
            return expiresAtMs > 0L && nowMs >= expiresAtMs;
        }
    }

    private static final ConcurrentHashMap<UUID, ActiveMute> ACTIVE_MUTES = new ConcurrentHashMap<>();

    private PunishmentService() {
    }

    public static String normalizeCommandName(String rawCommand) {
        if (rawCommand == null) {
            return "";
        }
        String trimmed = rawCommand.trim();
        while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1).trim();
        }
        if (trimmed.isEmpty()) {
            return "";
        }
        int space = trimmed.indexOf(' ');
        String head = space > 0 ? trimmed.substring(0, space) : trimmed;
        int colon = head.indexOf(':');
        if (colon >= 0 && colon + 1 < head.length()) {
            head = head.substring(colon + 1);
        }
        return head.toLowerCase(Locale.ROOT);
    }

    public static boolean isCommandBlockedWhileMuted(String rawCommand, List<String> blockedCommands) {
        if (blockedCommands == null || blockedCommands.isEmpty()) {
            return false;
        }
        String normalized = normalizeCommandName(rawCommand);
        if (normalized.isEmpty()) {
            return false;
        }
        return blockedCommands.contains(normalized);
    }

    public static boolean isExpired(long expiresAtMs, long nowMs) {
        return expiresAtMs > 0L && nowMs >= expiresAtMs;
    }

    public static boolean isValidIp(String input) {
        if (input == null || input.isBlank()) {
            return false;
        }
        String trimmed = input.trim();
        String[] ipv4 = trimmed.split("\\.", -1);
        if (ipv4.length == 4) {
            for (String octet : ipv4) {
                if (octet.isEmpty() || octet.length() > 3) {
                    return false;
                }
                for (int i = 0; i < octet.length(); i++) {
                    if (!Character.isDigit(octet.charAt(i))) {
                        return false;
                    }
                }
                int value = Integer.parseInt(octet);
                if (value < 0 || value > 255) {
                    return false;
                }
            }
            return true;
        }
        return trimmed.contains(":") && trimmed.matches("^[0-9a-fA-F:]{2,39}$");
    }

    public static void loadMuteOnJoin(UUID uuid, long nowMs) {
        if (uuid == null || !DatabaseManager.isAvailable()) {
            return;
        }
        DatabaseManager.runAsyncDbTask(() -> {
            Optional<EssentialsDatabase.PunishmentRecord> muteOpt = EssentialsDatabase.findActiveByTypeForUuidSync(uuid, "MUTE");
            if (muteOpt.isEmpty()) {
                ACTIVE_MUTES.remove(uuid);
                return;
            }
            EssentialsDatabase.PunishmentRecord rec = muteOpt.get();
            if (isExpired(rec.expiresAtMs(), nowMs)) {
                EssentialsDatabase.deactivatePunishmentByIdSync(rec.id(), "expired", nowMs);
                ACTIVE_MUTES.remove(uuid);
                return;
            }
            ACTIVE_MUTES.put(uuid, new ActiveMute(uuid, rec.expiresAtMs(), rec.reason()));
        });
    }

    public static Optional<ActiveMute> getActiveMute(UUID uuid, long nowMs) {
        if (uuid == null) {
            return Optional.empty();
        }
        ActiveMute mute = ACTIVE_MUTES.get(uuid);
        if (mute == null) {
            return Optional.empty();
        }
        if (mute.isExpired(nowMs)) {
            ACTIVE_MUTES.remove(uuid, mute);
            DatabaseManager.runAsyncDbTask(() ->
                    EssentialsDatabase.revokeActivePunishmentsByUuidSync(uuid, "expired", nowMs, "MUTE"));
            return Optional.empty();
        }
        return Optional.of(mute);
    }

    public static void applyMuteCache(UUID uuid, long expiresAtMs, String reason) {
        if (uuid != null) {
            ACTIVE_MUTES.put(uuid, new ActiveMute(uuid, expiresAtMs, reason));
        }
    }

    public static void removeMuteCache(UUID uuid) {
        if (uuid != null) {
            ACTIVE_MUTES.remove(uuid);
        }
    }

    public static void banPlayer(
            MinecraftServer server,
            GameProfile profile,
            String targetIp,
            UUID actorUuid,
            String actorName,
            String reason,
            long expiresAtMs
    ) {
        long now = System.currentTimeMillis();
        String safeReason = (reason == null || reason.isBlank()) ? EssentialsConfig.get().defaultBanReason() : reason.trim();
        String type = expiresAtMs > 0L ? "TEMPBAN" : "BAN";
        EssentialsDatabase.revokeActivePunishmentsByUuidSync(profile.getId(), actorName, now, "BAN", "TEMPBAN");
        EssentialsDatabase.insertPunishmentSync(
                type, profile.getId(), profile.getName(), targetIp, actorUuid, actorName, safeReason, now, expiresAtMs, true, null
        );
        if (server != null) {
            Date expiresDate = expiresAtMs > 0L ? new Date(expiresAtMs) : null;
            server.getPlayerList().getBans().add(new UserBanListEntry(profile, new Date(now), actorName, expiresDate, safeReason));
            ServerPlayer online = server.getPlayerList().getPlayer(profile.getId());
            if (online != null) {
                online.connection.disconnect(ColorUtils.format(formatBanScreen(safeReason, expiresAtMs, now)));
            }
        }
        sendWebhookAudit(type, profile.getName(), actorName, safeReason, expiresAtMs, now, 0xFF5555);
        DiscordBridgeService.syncBanToDiscord(profile.getId(), safeReason);
    }

    public static void unbanPlayer(MinecraftServer server, GameProfile profile, String actorName) {
        long now = System.currentTimeMillis();
        EssentialsDatabase.revokeActivePunishmentsByUuidSync(profile.getId(), actorName, now, "BAN", "TEMPBAN");
        if (server != null) {
            server.getPlayerList().getBans().remove(profile);
        }
        sendWebhookAudit("UNBAN", profile.getName(), actorName, "Unbanned", 0L, now, 0x55FF55);
        DiscordBridgeService.syncUnbanToDiscord(profile.getId());
    }

    public static void banIp(
            MinecraftServer server,
            String ip,
            UUID targetUuid,
            String targetName,
            UUID actorUuid,
            String actorName,
            String reason
    ) {
        long now = System.currentTimeMillis();
        String safeReason = (reason == null || reason.isBlank()) ? EssentialsConfig.get().defaultBanReason() : reason.trim();
        EssentialsDatabase.revokeActiveIpBanSync(ip, actorName, now);
        EssentialsDatabase.insertPunishmentSync(
                "BANIP", targetUuid, targetName, ip, actorUuid, actorName, safeReason, now, 0L, true, null
        );
        if (server != null) {
            server.getPlayerList().getIpBans().add(new IpBanListEntry(ip, new Date(now), actorName, null, safeReason));
            for (ServerPlayer online : server.getPlayerList().getPlayers()) {
                if (ip.equals(online.getIpAddress())) {
                    online.connection.disconnect(ColorUtils.format(formatBanScreen(safeReason, 0L, now)));
                }
            }
        }
        sendWebhookAudit("BANIP", targetName + " (" + ip + ")", actorName, safeReason, 0L, now, 0xAA0000);
    }

    public static void unbanIp(MinecraftServer server, String ip, String actorName) {
        long now = System.currentTimeMillis();
        EssentialsDatabase.revokeActiveIpBanSync(ip, actorName, now);
        if (server != null) {
            server.getPlayerList().getIpBans().remove(ip);
        }
        sendWebhookAudit("UNBANIP", ip, actorName, "IP unbanned", 0L, now, 0x55FF55);
    }

    public static void recordKick(UUID targetUuid, String targetName, UUID actorUuid, String actorName, String reason) {
        long now = System.currentTimeMillis();
        String safeReason = (reason == null || reason.isBlank()) ? EssentialsConfig.get().defaultKickReason() : reason.trim();
        DatabaseManager.runAsyncDbTask(() -> EssentialsDatabase.insertPunishmentSync(
                "KICK", targetUuid, targetName, null, actorUuid, actorName, safeReason, now, 0L, false, null
        ));
        sendWebhookAudit("KICK", targetName, actorName, safeReason, 0L, now, 0xFFAA00);
    }

    public static void mutePlayer(
            UUID targetUuid,
            String targetName,
            UUID actorUuid,
            String actorName,
            String reason,
            long expiresAtMs
    ) {
        long now = System.currentTimeMillis();
        String safeReason = (reason == null || reason.isBlank()) ? EssentialsConfig.get().defaultMuteReason() : reason.trim();
        EssentialsDatabase.revokeActivePunishmentsByUuidSync(targetUuid, actorName, now, "MUTE");
        EssentialsDatabase.insertPunishmentSync(
                "MUTE", targetUuid, targetName, null, actorUuid, actorName, safeReason, now, expiresAtMs, true, null
        );
        applyMuteCache(targetUuid, expiresAtMs, safeReason);
        sendWebhookAudit("MUTE", targetName, actorName, safeReason, expiresAtMs, now, 0xFFFF55);
    }

    public static void unmutePlayer(UUID targetUuid, String targetName, String actorName) {
        long now = System.currentTimeMillis();
        EssentialsDatabase.revokeActivePunishmentsByUuidSync(targetUuid, actorName, now, "MUTE");
        removeMuteCache(targetUuid);
        sendWebhookAudit("UNMUTE", targetName, actorName, "Unmuted", 0L, now, 0x55FF55);
    }

    public static Optional<String> checkLoginBan(ServerPlayer player, long nowMs) {
        if (player == null || !DatabaseManager.isAvailable()) {
            return Optional.empty();
        }
        Optional<EssentialsDatabase.PunishmentRecord> banOpt = EssentialsDatabase.findActiveBanForUuidSync(player.getUUID());
        if (banOpt.isPresent()) {
            EssentialsDatabase.PunishmentRecord rec = banOpt.get();
            if (isExpired(rec.expiresAtMs(), nowMs)) {
                EssentialsDatabase.deactivatePunishmentByIdSync(rec.id(), "expired", nowMs);
                if (player.getServer() != null) {
                    player.getServer().getPlayerList().getBans().remove(player.getGameProfile());
                }
            } else {
                return Optional.of(formatBanScreen(rec.reason(), rec.expiresAtMs(), nowMs));
            }
        }
        String ip = player.getIpAddress();
        if (ip != null && !ip.isBlank()) {
            Optional<EssentialsDatabase.PunishmentRecord> ipBanOpt = EssentialsDatabase.findActiveIpBanSync(ip);
            if (ipBanOpt.isPresent()) {
                return Optional.of(formatBanScreen(ipBanOpt.get().reason(), 0L, nowMs));
            }
        }
        return Optional.empty();
    }

    public static void sweepExpiredMutes(long nowMs) {
        for (Map.Entry<UUID, ActiveMute> entry : ACTIVE_MUTES.entrySet()) {
            if (entry.getValue().isExpired(nowMs)) {
                UUID uuid = entry.getKey();
                ACTIVE_MUTES.remove(uuid, entry.getValue());
                DatabaseManager.runAsyncDbTask(() ->
                        EssentialsDatabase.revokeActivePunishmentsByUuidSync(uuid, "expired", nowMs, "MUTE"));
            }
        }
    }

    public static String formatBanScreen(String reason, long expiresAtMs, long nowMs) {
        if (expiresAtMs > 0L) {
            String remaining = TimeUtil.formatDuration(Math.max(0L, expiresAtMs - nowMs));
            return "&cYou are temporarily banned.\n&7Reason: &f" + reason + "\n&7Expires in: &e" + remaining;
        }
        return "&cYou are permanently banned.\n&7Reason: &f" + reason;
    }

    public static void broadcastIfEnabled(String message) {
        if (EssentialsConfig.get().broadcastPunishments()) {
            MessageUtil.broadcast(message);
        }
    }

    public static void sendWebhookAudit(
            String action,
            String target,
            String actor,
            String reason,
            long expiresAtMs,
            long nowMs,
            int colorRgb
    ) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        String duration = expiresAtMs > 0L ? TimeUtil.formatDuration(Math.max(0L, expiresAtMs - nowMs)) : "Permanent/Instant";
        if (DiscordBridgeService.relayModeration(action, target, actor, reason, duration, colorRgb)) {
            return;
        }
        String webhookUrl = DiscordBridgeService.isBridgeEnabled()
                && DiscordWebhookHelper.isValidHttpsUrl(com.rarecandy.essentials.config.DiscordConfig.get().moderationWebhookUrl())
                ? com.rarecandy.essentials.config.DiscordConfig.get().moderationWebhookUrl()
                : (config.moderationWebhookEnabled() ? config.moderationWebhookUrl() : "");
        if (!DiscordWebhookHelper.isValidHttpsUrl(webhookUrl)) {
            return;
        }
        DiscordWebhookHelper.sendEmbedAsync(
                webhookUrl,
                "RareCandyEssentials",
                action,
                "Moderation action recorded.",
                colorRgb,
                "RareCandyEssentials Audit",
                Instant.ofEpochMilli(nowMs),
                List.of(
                        new DiscordWebhookHelper.EmbedField("Target", target != null ? target : "unknown", true),
                        new DiscordWebhookHelper.EmbedField("Actor", actor != null ? actor : "Console", true),
                        new DiscordWebhookHelper.EmbedField("Duration", duration, true),
                        new DiscordWebhookHelper.EmbedField("Reason", reason != null ? reason : "", false)
                )
        );
    }

    public static String formatDurationLabel(long expiresAtMs, long nowMs) {
        return expiresAtMs > 0L ? TimeUtil.formatDuration(Math.max(0L, expiresAtMs - nowMs)) : "permanent";
    }

    public static int getActiveMuteCount() {
        return ACTIVE_MUTES.size();
    }

    public static void unloadPlayer(UUID uuid) {
        ACTIVE_MUTES.remove(uuid);
    }

    public static void clearAll() {
        ACTIVE_MUTES.clear();
    }
}
