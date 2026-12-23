package com.rarecandy.essentials.service;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.item.ItemUtil;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public final class KitService {

    public enum ClaimStatus {
        OK,
        ALREADY_CLAIMED,
        ON_COOLDOWN
    }

    public record ClaimCheck(ClaimStatus status, long remainingMillis) {
    }

    private static final Pattern VALID_NAME = Pattern.compile("^[a-zA-Z0-9_-]{1,32}$");
    private static final ConcurrentHashMap<String, EssentialsDatabase.KitRow> KITS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, ConcurrentHashMap<String, EssentialsDatabase.KitClaimRow>> CLAIMS = new ConcurrentHashMap<>();

    private KitService() {
    }

    public static boolean isValidName(String name) {
        return name != null && VALID_NAME.matcher(name.trim()).matches();
    }

    public static String normalizeName(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    public static ClaimCheck evaluateClaim(
            EssentialsDatabase.KitRow kit,
            EssentialsDatabase.KitClaimRow claim,
            long nowMs,
            boolean bypassOneTime,
            boolean bypassCooldown
    ) {
        if (kit == null || claim == null) {
            return new ClaimCheck(ClaimStatus.OK, 0L);
        }
        if (kit.oneTime() && !bypassOneTime && claim.claimCount() > 0) {
            return new ClaimCheck(ClaimStatus.ALREADY_CLAIMED, 0L);
        }
        if (kit.cooldownSeconds() > 0L && !bypassCooldown) {
            long readyAtMs = claim.lastClaimMs() + (kit.cooldownSeconds() * 1000L);
            if (nowMs < readyAtMs) {
                return new ClaimCheck(ClaimStatus.ON_COOLDOWN, readyAtMs - nowMs);
            }
        }
        return new ClaimCheck(ClaimStatus.OK, 0L);
    }

    public static int reloadFromDatabase() {
        Map<String, EssentialsDatabase.KitRow> loaded = EssentialsDatabase.loadAllKitsSync();
        KITS.clear();
        KITS.putAll(loaded);
        return KITS.size();
    }

    public static CompletableFuture<Void> loadPlayerClaimsAsync(UUID uuid) {
        if (uuid == null) {
            return CompletableFuture.completedFuture(null);
        }
        return EssentialsDatabase.loadKitClaimsAsync(uuid).thenAccept(map -> {
            ConcurrentHashMap<String, EssentialsDatabase.KitClaimRow> entry = new ConcurrentHashMap<>();
            if (map != null) {
                entry.putAll(map);
            }
            CLAIMS.put(uuid, entry);
        });
    }

    public static Optional<EssentialsDatabase.KitRow> getKit(String name) {
        return name == null ? Optional.empty() : Optional.ofNullable(KITS.get(normalizeName(name)));
    }

    public static Map<String, EssentialsDatabase.KitRow> snapshotKits() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(KITS));
    }

    public static List<EssentialsDatabase.KitRow> listAccessibleKits(ServerPlayer player) {
        List<EssentialsDatabase.KitRow> result = new ArrayList<>();
        for (EssentialsDatabase.KitRow row : KITS.values()) {
            if (player == null || EssentialsPermissions.hasKitAccess(player, row.name())) {
                result.add(row);
            }
        }
        result.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        return result;
    }

    public static Optional<EssentialsDatabase.KitClaimRow> getClaim(UUID uuid, String kitName) {
        if (uuid == null || kitName == null) {
            return Optional.empty();
        }
        ConcurrentHashMap<String, EssentialsDatabase.KitClaimRow> map = CLAIMS.get(uuid);
        return map == null ? Optional.empty() : Optional.ofNullable(map.get(normalizeName(kitName)));
    }

    public static int createKitFromPlayer(ServerPlayer creator, String name, long cooldownSeconds, boolean oneTime) {
        if (creator == null || !isValidName(name)) {
            return -1;
        }
        List<ItemStack> items = new ArrayList<>();
        int size = creator.getInventory().getContainerSize();
        for (int i = 0; i < size; i++) {
            ItemStack stack = creator.getInventory().getItem(i);
            if (!stack.isEmpty()) {
                items.add(stack.copy());
            }
        }
        String normalized = normalizeName(name);
        String snbt = ItemUtil.serializeItemList(items, creator.registryAccess());
        EssentialsDatabase.KitRow row = new EssentialsDatabase.KitRow(
                normalized,
                Math.max(0L, cooldownSeconds),
                oneTime,
                false,
                snbt,
                creator.getGameProfile().getName(),
                System.currentTimeMillis()
        );
        KITS.put(normalized, row);
        EssentialsDatabase.saveKitAsync(row);
        return items.size();
    }

    public static boolean deleteKit(String name) {
        String normalized = normalizeName(name);
        if (KITS.remove(normalized) == null) {
            return false;
        }
        EssentialsDatabase.deleteKitAsync(normalized);
        return true;
    }

    public static List<ItemStack> decodeKitItems(EssentialsDatabase.KitRow kit, HolderLookup.Provider registries) {
        if (kit == null || registries == null) {
            return List.of();
        }
        return ItemUtil.deserializeItemList(kit.itemsSnbt(), registries);
    }

    public static boolean deliverKit(ServerPlayer target, EssentialsDatabase.KitRow kit, boolean recordClaim) {
        if (target == null || kit == null) {
            return false;
        }
        List<ItemStack> items = decodeKitItems(kit, target.registryAccess());
        for (ItemStack stack : items) {
            ItemUtil.giveOrDrop(target, stack.copy());
        }
        target.inventoryMenu.broadcastChanges();
        if (recordClaim) {
            long now = System.currentTimeMillis();
            UUID uuid = target.getUUID();
            ConcurrentHashMap<String, EssentialsDatabase.KitClaimRow> map =
                    CLAIMS.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>());
            EssentialsDatabase.KitClaimRow prev = map.get(kit.name());
            int count = prev != null ? prev.claimCount() + 1 : 1;
            EssentialsDatabase.KitClaimRow updated = new EssentialsDatabase.KitClaimRow(uuid, kit.name(), now, count);
            map.put(kit.name(), updated);
            EssentialsDatabase.saveKitClaimAsync(updated);
        }
        return true;
    }

    public static void tryGiveFirstJoinKit(ServerPlayer player) {
        if (player == null || !EssentialsConfig.get().isModuleEnabled("kits")) {
            return;
        }
        String firstJoinName = EssentialsConfig.get().firstJoinKit();
        if (firstJoinName == null || firstJoinName.isBlank()) {
            return;
        }
        getKit(firstJoinName).ifPresent(kit -> deliverKit(player, kit, true));
    }

    public static int size() {
        return KITS.size();
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid != null) {
            CLAIMS.remove(uuid);
        }
    }

    public static void clearAll() {
        KITS.clear();
        CLAIMS.clear();
    }
}
