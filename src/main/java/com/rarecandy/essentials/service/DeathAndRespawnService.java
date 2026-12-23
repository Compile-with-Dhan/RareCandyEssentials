package com.rarecandy.essentials.service;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DeathAndRespawnService {

    public record SavedXp(int level, float progress, int total) {
    }

    private static final ConcurrentHashMap<UUID, List<ItemStack>> PENDING_INV = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, SavedXp> PENDING_XP = new ConcurrentHashMap<>();

    private DeathAndRespawnService() {
    }

    public static void captureOnDeath(ServerPlayer player) {
        if (player == null) {
            return;
        }
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("world")) {
            return;
        }
        if (player.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            return;
        }
        UUID uuid = player.getUUID();
        if (config.keepInvPermissionEnabled() && EssentialsPermissions.hasBypass(player, EssentialsPermissions.KEEPINV)) {
            int size = player.getInventory().getContainerSize();
            List<ItemStack> copy = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                copy.add(player.getInventory().getItem(i).copy());
            }
            PENDING_INV.put(uuid, copy);
        }
        if (config.keepXpPermissionEnabled() && EssentialsPermissions.hasBypass(player, EssentialsPermissions.KEEPXP)) {
            PENDING_XP.put(uuid, new SavedXp(player.experienceLevel, player.experienceProgress, player.totalExperience));
        }
    }

    public static boolean hasPendingInventory(UUID uuid) {
        return uuid != null && PENDING_INV.containsKey(uuid);
    }

    public static boolean hasPendingXp(UUID uuid) {
        return uuid != null && PENDING_XP.containsKey(uuid);
    }

    public static List<ItemStack> consumePendingInventory(UUID uuid) {
        return uuid == null ? null : PENDING_INV.remove(uuid);
    }

    public static SavedXp consumePendingXp(UUID uuid) {
        return uuid == null ? null : PENDING_XP.remove(uuid);
    }

    public static void restoreOnClone(ServerPlayer newPlayer) {
        if (newPlayer == null) {
            return;
        }
        UUID uuid = newPlayer.getUUID();
        List<ItemStack> invSnapshot = consumePendingInventory(uuid);
        if (invSnapshot != null) {
            int limit = Math.min(invSnapshot.size(), newPlayer.getInventory().getContainerSize());
            for (int i = 0; i < limit; i++) {
                newPlayer.getInventory().setItem(i, invSnapshot.get(i));
            }
            newPlayer.inventoryMenu.broadcastChanges();
        }
        SavedXp xp = consumePendingXp(uuid);
        if (xp != null) {
            newPlayer.experienceLevel = xp.level();
            newPlayer.experienceProgress = xp.progress();
            newPlayer.totalExperience = xp.total();
            if (!newPlayer.hasDisconnected()) {
                newPlayer.connection.send(new ClientboundSetExperiencePacket(xp.progress(), xp.total(), xp.level()));
            }
        }
    }

    public static boolean shouldTeleportToSpawn(String respawnPriority, boolean hasBedOrAnchor, boolean isEndConquered) {
        if (isEndConquered) {
            return false;
        }
        String mode = respawnPriority == null ? "BED_THEN_SPAWN" : respawnPriority;
        return switch (mode) {
            case "SPAWN_ALWAYS" -> true;
            case "VANILLA" -> false;
            default -> !hasBedOrAnchor;
        };
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid != null) {
            PENDING_INV.remove(uuid);
            PENDING_XP.remove(uuid);
        }
    }

    public static void clearAll() {
        PENDING_INV.clear();
        PENDING_XP.clear();
    }
}
