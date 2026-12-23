package com.rarecandy.essentials.service;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.StoredLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public final class WarpService {

    private static final Pattern VALID_NAME = Pattern.compile("^[a-zA-Z0-9_-]{1,32}$");
    private static final ConcurrentHashMap<String, StoredLocation> WARPS = new ConcurrentHashMap<>();

    private WarpService() {
    }

    public static boolean isValidName(String name) {
        return name != null && VALID_NAME.matcher(name.trim()).matches();
    }

    public static String normalizeName(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    public static int reloadFromDatabase() {
        Map<String, StoredLocation> loaded = EssentialsDatabase.loadAllWarpsSync();
        WARPS.clear();
        WARPS.putAll(loaded);
        return WARPS.size();
    }

    public static void putLocal(String name, StoredLocation location) {
        if (isValidName(name) && location != null && location.isValid()) {
            WARPS.put(normalizeName(name), location);
        }
    }

    public static boolean setWarp(String name, StoredLocation location, String createdBy) {
        if (!isValidName(name) || location == null || !location.isValid()) {
            return false;
        }
        String normalized = normalizeName(name);
        WARPS.put(normalized, location);
        EssentialsDatabase.saveWarpAsync(normalized, location, createdBy, System.currentTimeMillis());
        return true;
    }

    public static boolean deleteWarp(String name) {
        String normalized = normalizeName(name);
        StoredLocation removed = WARPS.remove(normalized);
        if (removed == null) {
            return false;
        }
        EssentialsDatabase.deleteWarpAsync(normalized);
        return true;
    }

    public static Optional<StoredLocation> getWarp(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(WARPS.get(normalizeName(name)));
    }

    public static List<String> listAccessibleWarpNames(ServerPlayer player) {
        boolean perWarp = EssentialsConfig.get().perWarpPermission();
        List<String> names = new ArrayList<>();
        for (String name : WARPS.keySet()) {
            if (player == null || EssentialsPermissions.hasWarpAccess(player, name, perWarp)) {
                names.add(name);
            }
        }
        Collections.sort(names);
        return names;
    }

    public static Map<String, StoredLocation> snapshotAll() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(WARPS));
    }

    public static int size() {
        return WARPS.size();
    }

    public static void clearAll() {
        WARPS.clear();
    }
}
