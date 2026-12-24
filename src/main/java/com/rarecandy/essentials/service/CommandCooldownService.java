package com.rarecandy.essentials.service;

import com.rarecandy.essentials.config.EssentialsConfig;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CommandCooldownService {

    private static final ConcurrentHashMap<UUID, ConcurrentHashMap<String, Long>> EXPIRIES = new ConcurrentHashMap<>();

    private CommandCooldownService() {
    }

    public static String normalizeLabel(String rawCommand) {
        return PunishmentService.normalizeCommandName(rawCommand);
    }

    public static long getConfiguredCooldownSeconds(String label) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.commandCooldownsEnabled() || label == null || label.isBlank()) {
            return 0L;
        }
        Long val = config.commandCooldowns().get(label);
        return val != null && val > 0L ? val : 0L;
    }

    public static long checkRemainingMillis(UUID uuid, String label, long nowMs) {
        if (uuid == null || label == null) {
            return 0L;
        }
        Map<String, Long> map = EXPIRIES.get(uuid);
        if (map == null) {
            return 0L;
        }
        Long expiresAt = map.get(label);
        if (expiresAt == null || nowMs >= expiresAt) {
            return 0L;
        }
        return expiresAt - nowMs;
    }

    public static void applyCooldown(UUID uuid, String label, long cooldownSeconds, long nowMs) {
        if (uuid == null || label == null || cooldownSeconds <= 0L) {
            return;
        }
        EXPIRIES.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>())
                .put(label, nowMs + (cooldownSeconds * 1000L));
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid != null) {
            EXPIRIES.remove(uuid);
        }
    }

    public static void clearAll() {
        EXPIRIES.clear();
    }
}
