package com.rarecandy.essentials.storage;

import com.mojang.logging.LogUtils;
import com.rarecandy.rarecandyapi.scheduler.CancellableTask;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public final class UserRepository {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ConcurrentHashMap<UUID, UserData> CACHE = new ConcurrentHashMap<>();
    private static volatile CancellableTask flushTask;

    private UserRepository() {
    }

    public static Optional<UserData> getCached(UUID uuid) {
        if (uuid == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(CACHE.get(uuid));
    }

    public static int getLoadedCount() {
        return CACHE.size();
    }

    public static List<UUID> getCachedUuids() {
        return new ArrayList<>(CACHE.keySet());
    }

    public static void startPeriodicFlush() {
        stopPeriodicFlush();
        flushTask = Scheduler.asyncRepeating(() -> flushDirtyAsync(System.currentTimeMillis()), 60L, 60L, TimeUnit.SECONDS);
    }

    public static void stopPeriodicFlush() {
        CancellableTask task = flushTask;
        if (task != null) {
            task.cancel();
            flushTask = null;
        }
    }

    public static UserData createFromLoadResult(
            EssentialsDatabase.UserLoadResult result,
            UUID uuid,
            String username,
            StoredLocation joinLocation,
            long nowMs
    ) {
        if (result != null && result.status() == EssentialsDatabase.LoadStatus.FOUND && result.userData() != null) {
            UserData existing = result.userData();
            existing.setUsername(username);
            existing.setFirstJoinSession(false);
            existing.startSession(nowMs);
            if (joinLocation != null && joinLocation.isValid()) {
                existing.setLastLocation(joinLocation);
            }
            return existing;
        }

        boolean isConfirmedFirstJoin = result != null && result.status() == EssentialsDatabase.LoadStatus.NOT_FOUND;
        UserData created = new UserData(uuid, username, nowMs);
        created.setFirstJoinSession(isConfirmedFirstJoin);
        created.startSession(nowMs);
        if (joinLocation != null && joinLocation.isValid()) {
            created.setLastLocation(joinLocation);
        }
        if (result == null || result.status() == EssentialsDatabase.LoadStatus.DB_ERROR) {
            LOGGER.warn("[RareCandyEssentials] Database load failed for {} ({}); suppressing first-join trigger.", username, uuid);
        }
        return created;
    }

    public static CompletableFuture<UserData> loadOnLoginAsync(
            UUID uuid,
            String username,
            StoredLocation joinLocation,
            long nowMs
    ) {
        return EssentialsDatabase.loadUserAsync(uuid).thenApply(result -> {
            UserData data = createFromLoadResult(result, uuid, username, joinLocation, nowMs);
            CACHE.put(uuid, data);
            if (result != null && result.status() != EssentialsDatabase.LoadStatus.DB_ERROR) {
                EssentialsDatabase.saveUserAsync(data);
                data.clearDirty();
            }
            return data;
        });
    }

    public static CompletableFuture<Void> recordQuit(UUID uuid, StoredLocation logoutLocation, long nowMs) {
        if (uuid == null) {
            return CompletableFuture.completedFuture(null);
        }
        UserData data = CACHE.remove(uuid);
        if (data == null) {
            return CompletableFuture.completedFuture(null);
        }
        if (logoutLocation != null && logoutLocation.isValid()) {
            data.setLogoutLocation(logoutLocation);
            data.setLastLocation(logoutLocation);
        }
        data.endSession(nowMs);
        data.clearDirty();
        return EssentialsDatabase.saveUserAsync(data);
    }

    public static void flushDirtyAsync(long nowMs) {
        List<UserData> snapshotList = new ArrayList<>();
        for (UserData data : CACHE.values()) {
            data.commitSessionPlaytime(nowMs);
            if (data.isDirty()) {
                data.clearDirty();
                snapshotList.add(data.copySnapshot());
            }
        }
        for (UserData snapshot : snapshotList) {
            EssentialsDatabase.saveUserAsync(snapshot);
        }
    }

    public static int flushAllSync(long nowMs) {
        int saved = 0;
        for (UserData data : CACHE.values()) {
            data.endSession(nowMs);
            data.clearDirty();
            if (EssentialsDatabase.saveUserSync(data)) {
                saved++;
            }
        }
        return saved;
    }

    public static void clearCache() {
        CACHE.clear();
    }

    public static void putForTest(UserData data) {
        if (data != null) {
            CACHE.put(data.getUuid(), data);
        }
    }
}
