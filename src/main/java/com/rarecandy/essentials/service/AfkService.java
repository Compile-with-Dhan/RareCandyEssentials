package com.rarecandy.essentials.service;

import com.rarecandy.essentials.chat.TablistService;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.rarecandyapi.text.MessageUtil;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

public final class AfkService {

    public static final double MOVE_THRESHOLD_SQ = 0.25 * 0.25;

    private static volatile Predicate<UUID> vanishChecker = uuid -> false;
    private static final ConcurrentHashMap<UUID, AfkState> STATES = new ConcurrentHashMap<>();

    public static final class AfkState {
        volatile long lastActivityMs;
        volatile boolean afk;
        volatile long afkSinceMs;
        volatile String reason;
        volatile String lastWorldId;
        volatile double lastX;
        volatile double lastY;
        volatile double lastZ;

        AfkState(long nowMs, String worldId, double x, double y, double z) {
            this.lastActivityMs = nowMs;
            this.afk = false;
            this.afkSinceMs = 0L;
            this.reason = null;
            this.lastWorldId = worldId;
            this.lastX = x;
            this.lastY = y;
            this.lastZ = z;
        }

        public boolean isAfk() {
            return afk;
        }

        public long getAfkSinceMs() {
            return afkSinceMs;
        }

        public String getReason() {
            return reason;
        }
    }

    private AfkService() {
    }

    public static void setVanishChecker(Predicate<UUID> checker) {
        vanishChecker = checker != null ? checker : uuid -> false;
    }

    public static boolean isVanished(UUID uuid) {
        return uuid != null && vanishChecker.test(uuid);
    }

    public static boolean hasMovedSignificantly(
            double x1,
            double y1,
            double z1,
            double x2,
            double y2,
            double z2
    ) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double dz = z2 - z1;
        return ((dx * dx) + (dy * dy) + (dz * dz)) > MOVE_THRESHOLD_SQ;
    }

    public static boolean shouldAutoAfk(long lastActivityMs, long nowMs, int afkAutoSeconds, boolean alreadyAfk) {
        if (alreadyAfk || afkAutoSeconds <= 0) {
            return false;
        }
        return (nowMs - lastActivityMs) >= (afkAutoSeconds * 1000L);
    }

    public static boolean shouldAutoKick(long afkSinceMs, long nowMs, int afkAutoKickSeconds, boolean isAfk, boolean kickExempt) {
        if (!isAfk || kickExempt || afkAutoKickSeconds <= 0 || afkSinceMs <= 0L) {
            return false;
        }
        return (nowMs - afkSinceMs) >= (afkAutoKickSeconds * 1000L);
    }

    public static void initPlayer(UUID uuid, String worldId, double x, double y, double z, long nowMs) {
        if (uuid != null) {
            STATES.put(uuid, new AfkState(nowMs, worldId, x, y, z));
        }
    }

    public static Optional<AfkState> getState(UUID uuid) {
        return uuid == null ? Optional.empty() : Optional.ofNullable(STATES.get(uuid));
    }

    public static boolean isAfk(UUID uuid) {
        AfkState state = uuid != null ? STATES.get(uuid) : null;
        return state != null && state.afk;
    }

    public static boolean setAfk(UUID uuid, boolean afk, String reason, long nowMs) {
        if (uuid == null) {
            return false;
        }
        AfkState state = STATES.computeIfAbsent(uuid, k -> new AfkState(nowMs, null, 0.0, 0.0, 0.0));
        if (state.afk == afk && (!afk || (reason == null ? state.reason == null : reason.equals(state.reason)))) {
            return false;
        }
        state.afk = afk;
        if (afk) {
            state.afkSinceMs = nowMs;
            state.reason = (reason != null && !reason.isBlank()) ? reason.trim() : null;
        } else {
            state.afkSinceMs = 0L;
            state.reason = null;
            state.lastActivityMs = nowMs;
        }
        return true;
    }

    public static void recordActivity(ServerPlayer player, long nowMs, boolean fromMove) {
        if (player == null) {
            return;
        }
        UUID uuid = player.getUUID();
        AfkState state = STATES.computeIfAbsent(uuid, k -> new AfkState(
                nowMs,
                player.serverLevel().dimension().location().toString(),
                player.getX(),
                player.getY(),
                player.getZ()
        ));
        state.lastActivityMs = nowMs;
        state.lastWorldId = player.serverLevel().dimension().location().toString();
        state.lastX = player.getX();
        state.lastY = player.getY();
        state.lastZ = player.getZ();

        if (state.afk && (!fromMove || EssentialsConfig.get().afkCancelOnMove())) {
            boolean changed = setAfk(uuid, false, null, nowMs);
            if (changed) {
                broadcastAfkExit(player);
                TablistService.refreshPlayer(player);
            }
        }
    }

    public static void sweepOnlinePlayers(MinecraftServer server, long nowMs) {
        if (server == null) {
            return;
        }
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("afk")) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            UUID uuid = player.getUUID();
            String worldId = player.serverLevel().dimension().location().toString();
            double x = player.getX();
            double y = player.getY();
            double z = player.getZ();

            AfkState state = STATES.computeIfAbsent(uuid, k -> new AfkState(nowMs, worldId, x, y, z));
            boolean worldChanged = state.lastWorldId != null && !state.lastWorldId.equals(worldId);
            boolean moved = worldChanged || hasMovedSignificantly(state.lastX, state.lastY, state.lastZ, x, y, z);

            if (moved) {
                if (state.afk && config.afkFreezeOnAfk()) {
                    player.teleportTo(player.serverLevel(), state.lastX, state.lastY, state.lastZ, player.getYRot(), player.getXRot());
                } else {
                    state.lastWorldId = worldId;
                    state.lastX = x;
                    state.lastY = y;
                    state.lastZ = z;
                    state.lastActivityMs = nowMs;
                    if (state.afk && config.afkCancelOnMove()) {
                        setAfk(uuid, false, null, nowMs);
                        broadcastAfkExit(player);
                        TablistService.refreshPlayer(player);
                    }
                }
            } else if (shouldAutoAfk(state.lastActivityMs, nowMs, config.afkAutoSeconds(), state.afk)) {
                setAfk(uuid, true, null, nowMs);
                broadcastAfkEnter(player, null);
                TablistService.refreshPlayer(player);
            }

            boolean kickExempt = EssentialsPermissions.hasBypass(player, EssentialsPermissions.AFK_KICKEXEMPT);
            if (shouldAutoKick(state.afkSinceMs, nowMs, config.afkAutoKickSeconds(), state.afk, kickExempt)) {
                player.connection.disconnect(ColorUtils.format(LocaleConfig.get().afkKick()));
            }
        }
    }

    public static void broadcastAfkEnter(ServerPlayer player, String reason) {
        if (player == null || !EssentialsConfig.get().afkBroadcast() || isVanished(player.getUUID())) {
            return;
        }
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        String name = player.getGameProfile().getName();
        String msg = (reason != null && !reason.isBlank())
                ? LocaleConfig.render(locale.afkEnterReason(), Map.of("player", name, "reason", reason))
                : LocaleConfig.render(locale.afkEnter(), Map.of("player", name));
        MessageUtil.broadcast(msg);
    }

    public static void broadcastAfkExit(ServerPlayer player) {
        if (player == null || !EssentialsConfig.get().afkBroadcast() || isVanished(player.getUUID())) {
            return;
        }
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        String msg = LocaleConfig.render(locale.afkExit(), Map.of("player", player.getGameProfile().getName()));
        MessageUtil.broadcast(msg);
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid != null) {
            STATES.remove(uuid);
        }
    }

    public static void clearAll() {
        STATES.clear();
    }
}
