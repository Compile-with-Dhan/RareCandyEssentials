package com.rarecandy.essentials.storage;

import com.rarecandy.rarecandyapi.permission.PermissionHelper;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class SpawnService {

    public static final String DEFAULT_GROUP = "default";
    private static final ConcurrentHashMap<String, StoredLocation> SPAWNS = new ConcurrentHashMap<>();

    private SpawnService() {
    }

    public record ResolvedSpawn(String group, StoredLocation location) {
    }

    public static String normalizeGroup(String group) {
        if (group == null || group.isBlank()) {
            return DEFAULT_GROUP;
        }
        return group.trim().toLowerCase(Locale.ROOT);
    }

    public static int reloadFromDatabase() {
        Map<String, StoredLocation> loaded = EssentialsDatabase.loadAllSpawnsSync();
        SPAWNS.clear();
        SPAWNS.putAll(loaded);
        return SPAWNS.size();
    }

    public static void putLocal(String group, StoredLocation location) {
        if (location != null && location.isValid()) {
            SPAWNS.put(normalizeGroup(group), location);
        }
    }

    public static boolean setSpawn(String group, StoredLocation location, String updatedBy) {
        if (location == null || !location.isValid()) {
            return false;
        }
        String normalized = normalizeGroup(group);
        SPAWNS.put(normalized, location);
        EssentialsDatabase.saveSpawnAsync(normalized, location, updatedBy, System.currentTimeMillis());
        return true;
    }

    public static Optional<StoredLocation> getSpawn(String group) {
        return Optional.ofNullable(SPAWNS.get(normalizeGroup(group)));
    }

    public static Optional<ResolvedSpawn> resolveByGroup(String primaryGroup) {
        String normalized = normalizeGroup(primaryGroup);
        StoredLocation exact = SPAWNS.get(normalized);
        if (exact != null && exact.isValid()) {
            return Optional.of(new ResolvedSpawn(normalized, exact));
        }
        if (!DEFAULT_GROUP.equals(normalized)) {
            StoredLocation fallback = SPAWNS.get(DEFAULT_GROUP);
            if (fallback != null && fallback.isValid()) {
                return Optional.of(new ResolvedSpawn(DEFAULT_GROUP, fallback));
            }
        }
        return Optional.empty();
    }

    public static Optional<ResolvedSpawn> resolveSpawn(ServerPlayer player, String requestedGroup) {
        if (requestedGroup != null && !requestedGroup.isBlank()) {
            return resolveByGroup(requestedGroup);
        }
        String primaryGroup = DEFAULT_GROUP;
        if (player != null) {
            primaryGroup = PermissionHelper.getPrimaryGroup(player).orElse(DEFAULT_GROUP);
        }
        return resolveByGroup(primaryGroup);
    }

    public static Map<String, StoredLocation> snapshotAll() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(SPAWNS));
    }

    public static int size() {
        return SPAWNS.size();
    }

    public static void clear() {
        SPAWNS.clear();
    }
}
