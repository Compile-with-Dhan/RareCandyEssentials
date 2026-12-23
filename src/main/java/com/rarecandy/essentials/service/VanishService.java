package com.rarecandy.essentials.service;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class VanishService {

    private static final Set<UUID> VANISHED = ConcurrentHashMap.newKeySet();

    private VanishService() {
    }

    public static boolean isVanished(UUID uuid) {
        return uuid != null && VANISHED.contains(uuid);
    }

    public static boolean canSee(boolean viewerHasSeePerm, UUID viewerId, UUID targetId, boolean targetVanished) {
        if (!targetVanished) {
            return true;
        }
        if (viewerId != null && viewerId.equals(targetId)) {
            return true;
        }
        return viewerHasSeePerm;
    }

    public static boolean canViewerSee(ServerPlayer viewer, ServerPlayer target) {
        if (target == null) {
            return false;
        }
        boolean targetVanished = isVanished(target.getUUID());
        if (!targetVanished) {
            return true;
        }
        if (viewer == null) {
            return true;
        }
        boolean hasSee = EssentialsPermissions.hasBypass(viewer, EssentialsPermissions.VANISH_SEE);
        return canSee(hasSee, viewer.getUUID(), target.getUUID(), true);
    }

    public static void setVanished(ServerPlayer target, boolean vanished, boolean persist) {
        if (target == null) {
            return;
        }
        UUID uuid = target.getUUID();
        if (vanished) {
            VANISHED.add(uuid);
            target.setInvisible(true);
            hideFromAllNonSeers(target);
        } else {
            VANISHED.remove(uuid);
            target.setInvisible(false);
            showToAll(target);
        }
        if (persist && EssentialsConfig.get().vanishPersistAcrossRelog()) {
            EssentialsDatabase.saveVanishStateAsync(uuid, vanished, System.currentTimeMillis());
        }
    }

    public static void loadVanishOnJoin(ServerPlayer player) {
        if (player == null) {
            return;
        }
        applyAllVanishedToViewer(player);
        if (!EssentialsConfig.get().vanishPersistAcrossRelog() || !DatabaseManager.isAvailable()) {
            return;
        }
        UUID uuid = player.getUUID();
        EssentialsDatabase.loadVanishStateAsync(uuid).thenAccept(shouldVanish -> {
            if (Boolean.TRUE.equals(shouldVanish)) {
                Scheduler.sync(() -> {
                    if (!player.hasDisconnected()) {
                        setVanished(player, true, false);
                    }
                });
            }
        });
    }

    public static void applyAllVanishedToViewer(ServerPlayer viewer) {
        if (viewer == null || viewer.getServer() == null) {
            return;
        }
        for (ServerPlayer candidate : viewer.getServer().getPlayerList().getPlayers()) {
            if (candidate.getUUID().equals(viewer.getUUID())) {
                continue;
            }
            if (isVanished(candidate.getUUID()) && !canViewerSee(viewer, candidate)) {
                hideFromViewer(viewer, candidate);
            }
        }
    }

    public static void hideFromAllNonSeers(ServerPlayer vanished) {
        MinecraftServer server = vanished.getServer();
        if (server == null) {
            return;
        }
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
            if (viewer.getUUID().equals(vanished.getUUID())) {
                continue;
            }
            if (!canViewerSee(viewer, vanished)) {
                hideFromViewer(viewer, vanished);
            }
        }
    }

    public static void showToAll(ServerPlayer target) {
        MinecraftServer server = target.getServer();
        if (server == null) {
            return;
        }
        ClientboundPlayerInfoUpdatePacket infoPacket = ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(target));
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
            if (viewer.getUUID().equals(target.getUUID())) {
                continue;
            }
            viewer.connection.send(infoPacket);
        }
        target.serverLevel().getChunkSource().removeEntity(target);
        target.serverLevel().getChunkSource().addEntity(target);
    }

    public static void hideFromViewer(ServerPlayer viewer, ServerPlayer vanished) {
        if (viewer == null || vanished == null) {
            return;
        }
        if (EssentialsConfig.get().vanishHideFromTabList()) {
            viewer.connection.send(new ClientboundPlayerInfoRemovePacket(List.of(vanished.getUUID())));
        }
        viewer.connection.send(new ClientboundRemoveEntitiesPacket(vanished.getId()));
    }

    public static void putLocal(UUID uuid, boolean vanished) {
        if (uuid == null) {
            return;
        }
        if (vanished) {
            VANISHED.add(uuid);
        } else {
            VANISHED.remove(uuid);
        }
    }

    public static int getVanishedCount() {
        return VANISHED.size();
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid != null && !EssentialsConfig.get().vanishPersistAcrossRelog()) {
            VANISHED.remove(uuid);
        } else if (uuid != null) {
            VANISHED.remove(uuid);
        }
    }

    public static void clearAll() {
        VANISHED.clear();
    }
}
