package com.rarecandy.essentials.service;

import com.rarecandy.essentials.storage.EssentialsDatabase;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class IgnoreService {

    private static final ConcurrentHashMap<UUID, Set<UUID>> IGNORES = new ConcurrentHashMap<>();

    private IgnoreService() {
    }

    public static CompletableFuture<Void> loadPlayerAsync(UUID uuid) {
        if (uuid == null) {
            return CompletableFuture.completedFuture(null);
        }
        return EssentialsDatabase.loadIgnoresAsync(uuid).thenAccept(loaded -> {
            Set<UUID> set = ConcurrentHashMap.newKeySet();
            if (loaded != null) {
                set.addAll(loaded);
            }
            IGNORES.put(uuid, set);
        });
    }

    public static boolean isIgnoring(UUID viewer, UUID target) {
        if (viewer == null || target == null) {
            return false;
        }
        Set<UUID> set = IGNORES.get(viewer);
        return set != null && set.contains(target);
    }

    public static boolean toggleIgnore(UUID viewer, UUID target) {
        if (viewer == null || target == null || viewer.equals(target)) {
            return false;
        }
        Set<UUID> set = IGNORES.computeIfAbsent(viewer, k -> ConcurrentHashMap.newKeySet());
        if (set.remove(target)) {
            EssentialsDatabase.removeIgnoreAsync(viewer, target);
            return false;
        }
        set.add(target);
        EssentialsDatabase.addIgnoreAsync(viewer, target, System.currentTimeMillis());
        return true;
    }

    public static Set<UUID> getIgnoredIds(UUID viewer) {
        if (viewer == null) {
            return Set.of();
        }
        Set<UUID> set = IGNORES.get(viewer);
        if (set == null || set.isEmpty()) {
            return Set.of();
        }
        return Collections.unmodifiableSet(new LinkedHashSet<>(set));
    }

    public static void putLocal(UUID viewer, UUID target, boolean ignored) {
        if (viewer == null || target == null) {
            return;
        }
        Set<UUID> set = IGNORES.computeIfAbsent(viewer, k -> ConcurrentHashMap.newKeySet());
        if (ignored) {
            set.add(target);
        } else {
            set.remove(target);
        }
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid != null) {
            IGNORES.remove(uuid);
        }
    }

    public static void clearAll() {
        IGNORES.clear();
    }
}
