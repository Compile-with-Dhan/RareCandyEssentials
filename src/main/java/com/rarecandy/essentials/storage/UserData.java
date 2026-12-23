package com.rarecandy.essentials.storage;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

public final class UserData {

    private final UUID uuid;
    private volatile String username;
    private volatile long firstJoinMs;
    private volatile long lastJoinMs;
    private volatile long lastQuitMs;
    private volatile long playtimeMs;
    private volatile StoredLocation lastLocation;
    private volatile StoredLocation logoutLocation;
    private volatile String nickname;
    private volatile boolean afk;
    private volatile boolean vanished;
    private volatile long mutedUntilMs;
    private volatile String metadataJson;
    private volatile long sessionStartMs;
    private volatile boolean firstJoinSession;
    private final AtomicBoolean dirty = new AtomicBoolean(false);

    public UserData(UUID uuid, String username, long nowMs) {
        this.uuid = Objects.requireNonNull(uuid, "uuid must not be null");
        this.username = username != null && !username.isBlank() ? username : "Unknown";
        this.firstJoinMs = nowMs;
        this.lastJoinMs = nowMs;
        this.lastQuitMs = 0L;
        this.playtimeMs = 0L;
        this.sessionStartMs = 0L;
        this.firstJoinSession = false;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        if (username != null && !username.isBlank() && !username.equals(this.username)) {
            this.username = username;
            markDirty();
        }
    }

    public long getFirstJoinMs() {
        return firstJoinMs;
    }

    public void setFirstJoinMs(long firstJoinMs) {
        this.firstJoinMs = firstJoinMs;
    }

    public long getLastJoinMs() {
        return lastJoinMs;
    }

    public void setLastJoinMs(long lastJoinMs) {
        this.lastJoinMs = lastJoinMs;
    }

    public long getLastQuitMs() {
        return lastQuitMs;
    }

    public void setLastQuitMs(long lastQuitMs) {
        this.lastQuitMs = lastQuitMs;
    }

    public synchronized long getPlaytimeMs() {
        return playtimeMs;
    }

    public synchronized void setPlaytimeMs(long playtimeMs) {
        this.playtimeMs = Math.max(0L, playtimeMs);
    }

    public synchronized void startSession(long nowMs) {
        this.lastJoinMs = nowMs;
        this.sessionStartMs = nowMs;
        markDirty();
    }

    public synchronized long computeTotalPlaytimeMs(long nowMs) {
        long activeDelta = sessionStartMs > 0L ? Math.max(0L, nowMs - sessionStartMs) : 0L;
        return playtimeMs + activeDelta;
    }

    public synchronized void commitSessionPlaytime(long nowMs) {
        if (sessionStartMs > 0L) {
            long activeDelta = Math.max(0L, nowMs - sessionStartMs);
            if (activeDelta > 0L) {
                playtimeMs += activeDelta;
                markDirty();
            }
            sessionStartMs = nowMs;
        }
    }

    public synchronized void endSession(long nowMs) {
        commitSessionPlaytime(nowMs);
        sessionStartMs = 0L;
        lastQuitMs = nowMs;
        markDirty();
    }

    public StoredLocation getLastLocation() {
        return lastLocation;
    }

    public void setLastLocation(StoredLocation lastLocation) {
        this.lastLocation = lastLocation;
        markDirty();
    }

    public StoredLocation getLogoutLocation() {
        return logoutLocation;
    }

    public void setLogoutLocation(StoredLocation logoutLocation) {
        this.logoutLocation = logoutLocation;
        markDirty();
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
        markDirty();
    }

    public boolean isAfk() {
        return afk;
    }

    public void setAfk(boolean afk) {
        this.afk = afk;
        markDirty();
    }

    public boolean isVanished() {
        return vanished;
    }

    public void setVanished(boolean vanished) {
        this.vanished = vanished;
        markDirty();
    }

    public long getMutedUntilMs() {
        return mutedUntilMs;
    }

    public void setMutedUntilMs(long mutedUntilMs) {
        this.mutedUntilMs = mutedUntilMs;
        markDirty();
    }

    public String getMetadataJson() {
        return metadataJson;
    }

    public void setMetadataJson(String metadataJson) {
        this.metadataJson = metadataJson;
        markDirty();
    }

    public boolean isFirstJoinSession() {
        return firstJoinSession;
    }

    public void setFirstJoinSession(boolean firstJoinSession) {
        this.firstJoinSession = firstJoinSession;
    }

    public boolean isDirty() {
        return dirty.get();
    }

    public void markDirty() {
        dirty.set(true);
    }

    public boolean clearDirty() {
        return dirty.getAndSet(false);
    }

    public UserData copySnapshot() {
        UserData copy = new UserData(uuid, username, firstJoinMs);
        copy.lastJoinMs = lastJoinMs;
        copy.lastQuitMs = lastQuitMs;
        synchronized (this) {
            copy.playtimeMs = playtimeMs;
        }
        copy.lastLocation = lastLocation;
        copy.logoutLocation = logoutLocation;
        copy.nickname = nickname;
        copy.afk = afk;
        copy.vanished = vanished;
        copy.mutedUntilMs = mutedUntilMs;
        copy.metadataJson = metadataJson;
        copy.firstJoinSession = firstJoinSession;
        return copy;
    }
}
