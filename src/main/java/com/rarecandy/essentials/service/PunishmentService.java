package com.rarecandy.essentials.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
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
import net.minecraft.server.players.UserBanList;
import net.minecraft.server.players.UserBanListEntry;
import org.slf4j.Logger;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PunishmentService {

    private static final Logger LOGGER = LogUtils.getLogger();

    public record UnbanTarget(UUID uuid, String name) {
    }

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

    public static Optional<UnbanTarget> resolveUnbanTarget(
            String rawQuery,
            Collection<UnbanTarget> dbActiveBans,
            Collection<UnbanTarget> vanillaBans,
            Collection<UnbanTarget> knownUsers
    ) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return Optional.empty();
        }
        String query = rawQuery.trim();
        UUID parsedUuid = null;
        try {
            parsedUuid = UUID.fromString(query);
        } catch (IllegalArgumentException ex) {
            parsedUuid = null;
        }
        Optional<UnbanTarget> match = findMatchingUnbanTarget(query, parsedUuid, dbActiveBans);
        if (match.isPresent()) {
            return match;
        }
        match = findMatchingUnbanTarget(query, parsedUuid, vanillaBans);
        if (match.isPresent()) {
            return match;
        }
        return findMatchingUnbanTarget(query, parsedUuid, knownUsers);
    }

    private static Optional<UnbanTarget> findMatchingUnbanTarget(
            String query,
            UUID parsedUuid,
            Collection<UnbanTarget> candidates
    ) {
        if (candidates == null || candidates.isEmpty()) {
            return Optional.empty();
        }
        for (UnbanTarget candidate : candidates) {
            if (candidate == null) {
                continue;
            }
            if (parsedUuid != null && parsedUuid.equals(candidate.uuid())) {
                return Optional.of(candidate);
            }
            if (candidate.name() != null && candidate.name().equalsIgnoreCase(query)) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    public static void unbanPlayer(MinecraftServer server, GameProfile profile, String actorName) {
        if (profile == null) {
            return;
        }
        unbanPlayer(server, profile.getName(), profile.getId(), actorName);
    }

    public static boolean unbanPlayer(MinecraftServer server, String targetName, UUID targetUuid, String actorName) {
        long now = System.currentTimeMillis();
        String cleanName = targetName != null ? targetName.trim() : "";
        int revoked = 0;
        Map<UUID, String> discordUnbans = new LinkedHashMap<>();

        if (targetUuid != null) {
            revoked += EssentialsDatabase.revokeActivePunishmentsByUuidSync(targetUuid, actorName, now, "BAN", "TEMPBAN");
            discordUnbans.put(targetUuid, cleanName);
        }
        if (!cleanName.isEmpty()) {
            for (EssentialsDatabase.PunishmentRecord rec : EssentialsDatabase.findActiveBansByNameSync(cleanName)) {
                if (rec.targetUuid() != null) {
                    discordUnbans.putIfAbsent(rec.targetUuid(), rec.targetName());
                }
            }
            revoked += EssentialsDatabase.revokeActiveBansByNameSync(cleanName, actorName, now);
        }

        boolean removedVanilla = false;
        if (server != null) {
            UserBanList banList = server.getPlayerList().getBans();
            List<GameProfile> toRemove = new ArrayList<>();
            for (UnbanTarget entry : readVanillaBanTargets(banList)) {
                boolean uuidMatch = targetUuid != null && targetUuid.equals(entry.uuid());
                boolean nameMatch = !cleanName.isEmpty() && entry.name() != null && entry.name().equalsIgnoreCase(cleanName);
                if (uuidMatch || nameMatch) {
                    if (entry.uuid() != null) {
                        toRemove.add(new GameProfile(entry.uuid(), entry.name() != null ? entry.name() : cleanName));
                        discordUnbans.putIfAbsent(entry.uuid(), entry.name());
                    }
                }
            }
            for (GameProfile profile : toRemove) {
                banList.remove(profile);
                removedVanilla = true;
            }
            if (removedVanilla) {
                try {
                    banList.save();
                } catch (IOException ex) {
                    LOGGER.error("[RareCandyEssentials] Failed saving vanilla ban list after unbanning '{}': {}",
                            cleanName, ex.getMessage());
                }
            }
        }

        String displayTarget = !cleanName.isEmpty() ? cleanName : (targetUuid != null ? targetUuid.toString() : "unknown");
        sendWebhookAudit("UNBAN", displayTarget, actorName, "Unbanned", 0L, now, 0x55FF55);
        for (UUID uuid : discordUnbans.keySet()) {
            DiscordBridgeService.syncUnbanToDiscord(uuid);
        }
        return revoked > 0 || removedVanilla;
    }

    public static List<UnbanTarget> readVanillaBanTargets(UserBanList banList) {
        List<UnbanTarget> targets = new ArrayList<>();
        if (banList == null) {
            return targets;
        }
        File file = banList.getFile();
        if (file == null || !file.isFile()) {
            return targets;
        }
        try {
            String raw = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            if (raw.isBlank()) {
                return targets;
            }
            JsonElement parsed = JsonParser.parseString(raw);
            if (!parsed.isJsonArray()) {
                return targets;
            }
            JsonArray arr = parsed.getAsJsonArray();
            for (JsonElement elem : arr) {
                if (!elem.isJsonObject()) {
                    continue;
                }
                JsonObject obj = elem.getAsJsonObject();
                String uuidStr = obj.has("uuid") && !obj.get("uuid").isJsonNull() ? obj.get("uuid").getAsString() : "";
                String name = obj.has("name") && !obj.get("name").isJsonNull() ? obj.get("name").getAsString() : "";
                UUID uuid = null;
                if (!uuidStr.isBlank()) {
                    try {
                        uuid = UUID.fromString(uuidStr.trim());
                    } catch (IllegalArgumentException ex) {
                        LOGGER.warn("[RareCandyEssentials] Skipping malformed UUID '{}' in banned-players.json.", uuidStr);
                    }
                }
                if (uuid != null || !name.isBlank()) {
                    targets.add(new UnbanTarget(uuid, name));
                }
            }
        } catch (Exception ex) {
            LOGGER.warn("[RareCandyEssentials] Failed reading vanilla ban list '{}': {}", file, ex.getMessage());
        }
        return targets;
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
