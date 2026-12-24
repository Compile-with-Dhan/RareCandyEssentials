package com.rarecandy.essentials.service;

import com.mojang.authlib.GameProfile;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import com.rarecandy.rarecandyapi.permission.PermissionHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public final class HomeService {

    public static final String DEFAULT_HOME = "home";
    private static final Pattern VALID_NAME = Pattern.compile("^[a-zA-Z0-9_-]{1,32}$");
    private static final ConcurrentHashMap<UUID, ConcurrentHashMap<String, StoredLocation>> CACHE = new ConcurrentHashMap<>();

    private HomeService() {
    }

    public record HomeRef(String ownerName, String homeName) {
        public boolean isOtherPlayer() {
            return ownerName != null && !ownerName.isBlank();
        }
    }

    public static boolean isValidName(String name) {
        return name != null && VALID_NAME.matcher(name.trim()).matches();
    }

    public static String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            return DEFAULT_HOME;
        }
        return name.trim().toLowerCase(Locale.ROOT);
    }

    public static HomeRef parseHomeReference(String raw) {
        if (raw == null || raw.isBlank()) {
            return new HomeRef(null, DEFAULT_HOME);
        }
        String trimmed = raw.trim();
        int colon = trimmed.indexOf(':');
        if (colon < 0) {
            return new HomeRef(null, normalizeName(trimmed));
        }
        String owner = trimmed.substring(0, colon).trim();
        String home = trimmed.substring(colon + 1).trim();
        if (owner.isEmpty()) {
            return new HomeRef(null, normalizeName(home));
        }
        return new HomeRef(owner, normalizeName(home));
    }

    public static int computeMaxHomes(boolean unlimited, int defaultMaxHomes, double numericPermission) {
        if (unlimited) {
            return Integer.MAX_VALUE;
        }
        int safeDefault = Math.max(0, defaultMaxHomes);
        int fromPerm = Double.isFinite(numericPermission) ? (int) Math.floor(numericPermission) : safeDefault;
        return Math.max(safeDefault, fromPerm);
    }

    public static int resolveMaxHomes(ServerPlayer player) {
        int defaultMax = EssentialsConfig.get().defaultMaxHomes();
        if (player == null) {
            return defaultMax;
        }
        boolean unlimited = EssentialsPermissions.hasBypass(player, EssentialsPermissions.HOME_UNLIMITED);
        if (unlimited) {
            return Integer.MAX_VALUE;
        }
        double numeric = PermissionHelper.getHighestNumericPermission(
                player,
                EssentialsPermissions.HOME_MULTIPLE_PREFIX,
                defaultMax
        );
        return computeMaxHomes(false, defaultMax, numeric);
    }

    public static CompletableFuture<Void> loadUserHomesAsync(UUID uuid) {
        if (uuid == null) {
            return CompletableFuture.completedFuture(null);
        }
        return EssentialsDatabase.loadHomesForUserAsync(uuid).thenAccept(map -> {
            ConcurrentHashMap<String, StoredLocation> entry = new ConcurrentHashMap<>();
            if (map != null) {
                entry.putAll(map);
            }
            CACHE.put(uuid, entry);
        });
    }

    public static Map<String, StoredLocation> getHomes(UUID uuid) {
        if (uuid == null) {
            return Map.of();
        }
        ConcurrentHashMap<String, StoredLocation> cached = CACHE.get(uuid);
        if (cached != null) {
            return Collections.unmodifiableMap(new LinkedHashMap<>(cached));
        }
        Map<String, StoredLocation> loaded = EssentialsDatabase.loadHomesForUserSync(uuid);
        return Collections.unmodifiableMap(new LinkedHashMap<>(loaded));
    }

    public static Optional<StoredLocation> getHome(UUID uuid, String homeName) {
        if (uuid == null) {
            return Optional.empty();
        }
        String normalized = normalizeName(homeName);
        ConcurrentHashMap<String, StoredLocation> cached = CACHE.get(uuid);
        if (cached != null) {
            return Optional.ofNullable(cached.get(normalized));
        }
        return Optional.ofNullable(EssentialsDatabase.loadHomesForUserSync(uuid).get(normalized));
    }

    public static boolean setHome(UUID uuid, String homeName, StoredLocation location, int maxHomes) {
        if (uuid == null || !isValidName(homeName) || location == null || !location.isValid()) {
            return false;
        }
        String normalized = normalizeName(homeName);
        ConcurrentHashMap<String, StoredLocation> map = CACHE.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>());
        if (!map.containsKey(normalized) && map.size() >= maxHomes) {
            return false;
        }
        map.put(normalized, location);
        EssentialsDatabase.saveHomeAsync(uuid, normalized, location, System.currentTimeMillis());
        return true;
    }

    public static boolean deleteHome(UUID uuid, String homeName) {
        if (uuid == null || homeName == null || homeName.isBlank()) {
            return false;
        }
        String normalized = normalizeName(homeName);
        ConcurrentHashMap<String, StoredLocation> map = CACHE.get(uuid);
        if (map != null) {
            StoredLocation removed = map.remove(normalized);
            if (removed == null) {
                return false;
            }
            EssentialsDatabase.deleteHomeAsync(uuid, normalized);
            return true;
        }
        return EssentialsDatabase.deleteHomeSync(uuid, normalized);
    }

    public static boolean renameHome(UUID uuid, String oldName, String newName) {
        if (uuid == null || !isValidName(oldName) || !isValidName(newName)) {
            return false;
        }
        String normOld = normalizeName(oldName);
        String normNew = normalizeName(newName);
        if (normOld.equals(normNew)) {
            return false;
        }
        ConcurrentHashMap<String, StoredLocation> map = CACHE.get(uuid);
        if (map != null) {
            if (!map.containsKey(normOld) || map.containsKey(normNew)) {
                return false;
            }
            StoredLocation loc = map.remove(normOld);
            if (loc == null) {
                return false;
            }
            map.put(normNew, loc);
            long now = System.currentTimeMillis();
            DatabaseManager.runAsyncDbTask(() -> EssentialsDatabase.renameHomeSync(uuid, normOld, normNew, now));
            return true;
        }
        Map<String, StoredLocation> loaded = EssentialsDatabase.loadHomesForUserSync(uuid);
        if (!loaded.containsKey(normOld) || loaded.containsKey(normNew)) {
            return false;
        }
        return EssentialsDatabase.renameHomeSync(uuid, normOld, normNew, System.currentTimeMillis());
    }

    public static Optional<UUID> resolvePlayerUuid(MinecraftServer server, String nameOrUuid) {
        if (nameOrUuid == null || nameOrUuid.isBlank()) {
            return Optional.empty();
        }
        String trimmed = nameOrUuid.trim();
        if (server != null) {
            ServerPlayer online = server.getPlayerList().getPlayerByName(trimmed);
            if (online != null) {
                return Optional.of(online.getUUID());
            }
        }
        try {
            return Optional.of(UUID.fromString(trimmed));
        } catch (IllegalArgumentException ex) {
            if (server != null && server.getProfileCache() != null) {
                Optional<UUID> cached = server.getProfileCache().get(trimmed).map(GameProfile::getId);
                if (cached.isPresent()) {
                    return cached;
                }
            }
        }
        return EssentialsDatabase.findUserUuidByNameSync(trimmed);
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid != null) {
            CACHE.remove(uuid);
        }
    }

    public static void clearAll() {
        CACHE.clear();
    }
}
