package com.rarecandy.essentials.service;

import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.kits.KitCategory;
import com.rarecandy.essentials.kits.KitClaimState;
import com.rarecandy.essentials.kits.KitConfigStore;
import com.rarecandy.essentials.kits.KitDefinition;
import com.rarecandy.essentials.kits.KitItemSerializer;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.economy.EconomyHelper;
import com.rarecandy.rarecandyapi.item.ItemUtil;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

public final class KitService {

    public enum ClaimStatus {
        OK,
        ALREADY_CLAIMED,
        ON_COOLDOWN
    }

    public record ClaimCheck(ClaimStatus status, long remainingMillis) {
    }

    public enum ClaimOutcome {
        SUCCESS,
        DISABLED,
        LOCKED_PERMISSION,
        ONE_TIME_CLAIMED,
        ON_COOLDOWN,
        NO_INVENTORY_SPACE,
        INSUFFICIENT_FUNDS,
        PAYMENT_FAILED,
        DELIVERY_FAILED
    }

    public record ClaimResult(ClaimOutcome outcome, long remainingSeconds, BigDecimal cost, String currency) {
        public boolean isSuccess() {
            return outcome == ClaimOutcome.SUCCESS;
        }
    }

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Pattern VALID_NAME = Pattern.compile("^[a-zA-Z0-9_-]{1,32}$");
    private static final AtomicReference<KitConfigStore.Settings> SETTINGS =
            new AtomicReference<>(KitConfigStore.Settings.defaults());
    private static final ConcurrentHashMap<String, KitCategory> CATEGORIES = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, KitDefinition> DEFINITIONS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, EssentialsDatabase.KitRow> KITS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, ConcurrentHashMap<String, EssentialsDatabase.KitClaimRow>> CLAIMS = new ConcurrentHashMap<>();
    private static volatile Path lastConfigRoot;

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

    public static KitClaimState.Evaluation evaluateClaimState(
            KitDefinition kit,
            EssentialsDatabase.KitClaimRow claim,
            long nowMs,
            boolean hasPermission,
            boolean bypassOneTime,
            boolean bypassCooldown,
            boolean bypassCost,
            BigDecimal playerBalance
    ) {
        if (kit == null) {
            return new KitClaimState.Evaluation(KitClaimState.LOCKED_PERMISSION, 0L, BigDecimal.ZERO, "dollars");
        }
        if (!hasPermission) {
            return new KitClaimState.Evaluation(KitClaimState.LOCKED_PERMISSION, 0L, kit.cost(), kit.currency());
        }
        if (claim != null) {
            if (kit.oneTime() && !bypassOneTime && claim.claimCount() > 0) {
                return new KitClaimState.Evaluation(KitClaimState.ONE_TIME_CLAIMED, 0L, kit.cost(), kit.currency());
            }
            if (kit.cooldownSeconds() > 0L && !bypassCooldown) {
                long readyAtMs = claim.lastClaimMs() + (kit.cooldownSeconds() * 1000L);
                if (nowMs < readyAtMs) {
                    long remSec = (long) Math.ceil((readyAtMs - nowMs) / 1000.0);
                    return new KitClaimState.Evaluation(KitClaimState.ON_COOLDOWN, remSec, kit.cost(), kit.currency());
                }
            }
        }
        if (kit.hasCost() && !bypassCost) {
            BigDecimal bal = playerBalance != null ? playerBalance : BigDecimal.ZERO;
            if (bal.compareTo(kit.cost()) < 0) {
                return new KitClaimState.Evaluation(KitClaimState.INSUFFICIENT_FUNDS, 0L, kit.cost(), kit.currency());
            }
        }
        return new KitClaimState.Evaluation(KitClaimState.AVAILABLE, 0L, kit.cost(), kit.currency());
    }

    public static int reload(Path configRootDir) {
        lastConfigRoot = configRootDir;
        Map<String, EssentialsDatabase.KitRow> legacyDbKits = Map.of();
        try {
            legacyDbKits = EssentialsDatabase.loadAllKitsSync();
        } catch (Exception ex) {
            LOGGER.warn("[RareCandyEssentials] Could not load legacy rce_kits rows: {}", ex.getMessage());
        }
        KitConfigStore.LoadedData data = KitConfigStore.loadAll(configRootDir, legacyDbKits);
        applyLoadedData(data);
        return DEFINITIONS.size();
    }

    public static int reloadFromDatabase() {
        Path root = lastConfigRoot != null ? lastConfigRoot : FMLPaths.CONFIGDIR.get();
        return reload(root);
    }

    public static void applyLoadedData(KitConfigStore.LoadedData data) {
        if (data == null) {
            return;
        }
        SETTINGS.set(data.settings());
        CATEGORIES.clear();
        CATEGORIES.putAll(data.categories());
        DEFINITIONS.clear();
        DEFINITIONS.putAll(data.kits());
        KITS.clear();
        for (KitDefinition def : data.kits().values()) {
            KITS.put(def.id(), def.toLegacyRow());
        }
    }

    public static KitConfigStore.Settings getSettings() {
        return SETTINGS.get();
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

    public static Optional<KitDefinition> getDefinition(String name) {
        return name == null ? Optional.empty() : Optional.ofNullable(DEFINITIONS.get(normalizeName(name)));
    }

    public static Optional<EssentialsDatabase.KitRow> getKit(String name) {
        return name == null ? Optional.empty() : Optional.ofNullable(KITS.get(normalizeName(name)));
    }

    public static Optional<KitCategory> getCategory(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(CATEGORIES.get(KitCategory.normalizeId(id)));
    }

    public static List<KitCategory> listCategoriesSorted() {
        List<KitCategory> list = new ArrayList<>(CATEGORIES.values());
        list.sort(Comparator.comparingInt(KitCategory::order).thenComparing(KitCategory::id));
        return list;
    }

    public static List<KitCategory> listAccessibleCategories(ServerPlayer player) {
        List<KitCategory> out = new ArrayList<>();
        for (KitCategory cat : listCategoriesSorted()) {
            if (player == null || EssentialsPermissions.hasCategoryAccess(player, cat.permission())) {
                out.add(cat);
            }
        }
        return out;
    }

    public static List<KitDefinition> listDefinitionsInCategory(String categoryId, ServerPlayer viewer) {
        String normCat = KitCategory.normalizeId(categoryId);
        KitCategory cat = CATEGORIES.get(normCat);
        boolean hideLocked = cat != null && cat.hideLockedKits();
        List<KitDefinition> list = new ArrayList<>();
        for (KitDefinition def : DEFINITIONS.values()) {
            if (!def.category().equals(normCat)) {
                continue;
            }
            if (hideLocked && viewer != null && !hasAccess(viewer, def)) {
                continue;
            }
            list.add(def);
        }
        list.sort(Comparator.comparingInt(KitDefinition::displayOrder).thenComparing(KitDefinition::id));
        return list;
    }

    public static List<KitDefinition> listAllDefinitionsSorted() {
        List<KitDefinition> list = new ArrayList<>(DEFINITIONS.values());
        list.sort(Comparator.comparing(KitDefinition::category)
                .thenComparingInt(KitDefinition::displayOrder)
                .thenComparing(KitDefinition::id));
        return list;
    }

    public static int countClaimableInCategory(ServerPlayer player, String categoryId) {
        if (player == null) {
            return 0;
        }
        int count = 0;
        long now = System.currentTimeMillis();
        boolean bypassOneTime = EssentialsPermissions.hasBypass(player, EssentialsPermissions.KIT_BYPASS);
        boolean bypassCooldown = EssentialsPermissions.hasKitCooldownBypass(player);
        boolean bypassCost = EssentialsPermissions.hasKitCostBypass(player);
        for (KitDefinition def : listDefinitionsInCategory(categoryId, player)) {
            boolean hasPerm = hasAccess(player, def);
            BigDecimal balance = (def.hasCost() && !bypassCost)
                    ? safeBalance(player.getUUID(), def.currency())
                    : BigDecimal.ZERO;
            KitClaimState.Evaluation eval = evaluateClaimState(
                    def,
                    getClaim(player.getUUID(), def.id()).orElse(null),
                    now,
                    hasPerm,
                    bypassOneTime,
                    bypassCooldown,
                    bypassCost,
                    balance
            );
            if (eval.isAvailable()) {
                count++;
            }
        }
        return count;
    }

    public static boolean hasAccess(ServerPlayer player, KitDefinition def) {
        if (player == null || def == null) {
            return false;
        }
        KitCategory cat = CATEGORIES.get(def.category());
        String catPerm = cat != null ? cat.permission() : "";
        return EssentialsPermissions.hasKitAccess(player, def.id(), def.permission(), catPerm);
    }

    public static Map<String, EssentialsDatabase.KitRow> snapshotKits() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(KITS));
    }

    public static Map<String, KitDefinition> snapshotDefinitions() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(DEFINITIONS));
    }

    public static List<EssentialsDatabase.KitRow> listAccessibleKits(ServerPlayer player) {
        List<EssentialsDatabase.KitRow> result = new ArrayList<>();
        for (KitDefinition def : listAllDefinitionsSorted()) {
            if (player == null || hasAccess(player, def)) {
                result.add(def.toLegacyRow());
            }
        }
        return result;
    }

    public static Optional<EssentialsDatabase.KitClaimRow> getClaim(UUID uuid, String kitName) {
        if (uuid == null || kitName == null) {
            return Optional.empty();
        }
        ConcurrentHashMap<String, EssentialsDatabase.KitClaimRow> map = CLAIMS.get(uuid);
        return map == null ? Optional.empty() : Optional.ofNullable(map.get(normalizeName(kitName)));
    }

    public static ClaimResult claimKit(
            ServerPlayer player,
            KitDefinition kit,
            boolean bypassPerm,
            boolean bypassOneTime,
            boolean bypassCooldown,
            boolean bypassCost
    ) {
        if (player == null || kit == null) {
            return new ClaimResult(ClaimOutcome.DELIVERY_FAILED, 0L, BigDecimal.ZERO, "dollars");
        }
        if (!SETTINGS.get().enabled()) {
            return new ClaimResult(ClaimOutcome.DISABLED, 0L, kit.cost(), kit.currency());
        }
        boolean hasPerm = bypassPerm || hasAccess(player, kit);
        boolean charge = kit.hasCost() && !bypassCost;
        BigDecimal balance = charge ? safeBalance(player.getUUID(), kit.currency()) : BigDecimal.ZERO;
        KitClaimState.Evaluation eval = evaluateClaimState(
                kit,
                getClaim(player.getUUID(), kit.id()).orElse(null),
                System.currentTimeMillis(),
                hasPerm,
                bypassOneTime,
                bypassCooldown,
                bypassCost,
                balance
        );
        if (!eval.isAvailable()) {
            ClaimOutcome outcome = switch (eval.state()) {
                case LOCKED_PERMISSION -> ClaimOutcome.LOCKED_PERMISSION;
                case ONE_TIME_CLAIMED -> ClaimOutcome.ONE_TIME_CLAIMED;
                case ON_COOLDOWN -> ClaimOutcome.ON_COOLDOWN;
                case INSUFFICIENT_FUNDS -> ClaimOutcome.INSUFFICIENT_FUNDS;
                default -> ClaimOutcome.DELIVERY_FAILED;
            };
            return new ClaimResult(outcome, eval.remainingSeconds(), kit.cost(), kit.currency());
        }

        List<ItemStack> items = KitItemSerializer.deserializeItems(kit.itemsRaw(), player.registryAccess());
        boolean mustFit = kit.requireInventorySpace() && !kit.dropOverflowItems();
        if (mustFit && !KitItemSerializer.hasInventorySpace(player, items)) {
            return new ClaimResult(ClaimOutcome.NO_INVENTORY_SPACE, 0L, kit.cost(), kit.currency());
        }

        boolean withdrew = false;
        if (charge) {
            try {
                withdrew = EconomyHelper.withdraw(player.getUUID(), kit.currency(), kit.cost());
            } catch (Exception ex) {
                LOGGER.error("[RareCandyEssentials] Economy withdraw error for kit '{}' player {}: {}",
                        kit.id(), player.getGameProfile().getName(), ex.getMessage());
                return new ClaimResult(ClaimOutcome.PAYMENT_FAILED, 0L, kit.cost(), kit.currency());
            }
            if (!withdrew) {
                return new ClaimResult(ClaimOutcome.INSUFFICIENT_FUNDS, 0L, kit.cost(), kit.currency());
            }
        }

        try {
            recordClaim(player.getUUID(), kit.id());
            deliverDecodedItemsAndCommands(player, kit, items);
            return new ClaimResult(ClaimOutcome.SUCCESS, 0L, kit.cost(), kit.currency());
        } catch (Exception ex) {
            LOGGER.error("[RareCandyEssentials] Failed delivering kit '{}' to {}: {}",
                    kit.id(), player.getGameProfile().getName(), ex.getMessage(), ex);
            if (withdrew) {
                try {
                    EconomyHelper.deposit(player.getUUID(), kit.currency(), kit.cost());
                } catch (Exception refundEx) {
                    LOGGER.error("[RareCandyEssentials] Failed refunding {} {} for kit '{}' to {}: {}",
                            kit.cost(), kit.currency(), kit.id(), player.getGameProfile().getName(), refundEx.getMessage());
                }
            }
            return new ClaimResult(ClaimOutcome.DELIVERY_FAILED, 0L, kit.cost(), kit.currency());
        }
    }

    public static boolean giveKitBypassingChecks(ServerPlayer target, KitDefinition kit) {
        if (target == null || kit == null) {
            return false;
        }
        List<ItemStack> items = KitItemSerializer.deserializeItems(kit.itemsRaw(), target.registryAccess());
        deliverDecodedItemsAndCommands(target, kit, items);
        return true;
    }

    public static boolean deliverKit(ServerPlayer target, EssentialsDatabase.KitRow kit, boolean recordClaim) {
        if (target == null || kit == null) {
            return false;
        }
        KitDefinition def = DEFINITIONS.get(normalizeName(kit.name()));
        if (def != null) {
            List<ItemStack> items = KitItemSerializer.deserializeItems(def.itemsRaw(), target.registryAccess());
            if (recordClaim) {
                recordClaim(target.getUUID(), def.id());
            }
            deliverDecodedItemsAndCommands(target, def, items);
            return true;
        }
        List<ItemStack> items = decodeKitItems(kit, target.registryAccess());
        for (ItemStack stack : items) {
            ItemUtil.giveOrDrop(target, stack.copy());
        }
        target.inventoryMenu.broadcastChanges();
        if (recordClaim) {
            recordClaim(target.getUUID(), normalizeName(kit.name()));
        }
        return true;
    }

    private static void deliverDecodedItemsAndCommands(ServerPlayer target, KitDefinition kit, List<ItemStack> items) {
        for (ItemStack stack : items) {
            ItemUtil.giveOrDrop(target, stack.copy());
        }
        target.inventoryMenu.broadcastChanges();
        MinecraftServer server = target.getServer();
        if (server != null && !kit.commands().isEmpty()) {
            String playerName = target.getGameProfile().getName();
            UUID uuid = target.getUUID();
            for (String rawCmd : kit.commands()) {
                String formatted = KitItemSerializer.formatCommand(rawCmd, playerName, uuid, kit.id());
                if (formatted.isBlank()) {
                    continue;
                }
                Runnable exec = () -> {
                    try {
                        server.getCommands().performPrefixedCommand(
                                server.createCommandSourceStack().withPermission(4).withSuppressedOutput(),
                                formatted
                        );
                    } catch (Exception ex) {
                        LOGGER.error("[RareCandyEssentials] Kit '{}' reward command '{}' failed for {}: {}",
                                kit.id(), formatted, playerName, ex.getMessage());
                    }
                };
                if (server.isSameThread()) {
                    exec.run();
                } else {
                    Scheduler.sync(exec);
                }
            }
        }
    }

    private static void recordClaim(UUID uuid, String kitId) {
        long now = System.currentTimeMillis();
        String norm = normalizeName(kitId);
        ConcurrentHashMap<String, EssentialsDatabase.KitClaimRow> map =
                CLAIMS.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>());
        EssentialsDatabase.KitClaimRow prev = map.get(norm);
        int count = prev != null ? prev.claimCount() + 1 : 1;
        EssentialsDatabase.KitClaimRow updated = new EssentialsDatabase.KitClaimRow(uuid, norm, now, count);
        map.put(norm, updated);
        EssentialsDatabase.saveKitClaimAsync(updated);
    }

    public static boolean resetPlayerClaims(UUID uuid, String kitIdOrAll) {
        if (uuid == null || kitIdOrAll == null || kitIdOrAll.isBlank()) {
            return false;
        }
        String norm = normalizeName(kitIdOrAll);
        ConcurrentHashMap<String, EssentialsDatabase.KitClaimRow> map = CLAIMS.get(uuid);
        if ("all".equals(norm)) {
            if (map != null) {
                map.clear();
            }
            EssentialsDatabase.deleteAllKitClaimsForPlayerAsync(uuid);
            return true;
        }
        if (map != null) {
            map.remove(norm);
        }
        EssentialsDatabase.deleteKitClaimAsync(uuid, norm);
        return true;
    }

    public static int createKitFromPlayer(ServerPlayer creator, String name, long cooldownSeconds, boolean oneTime) {
        return createOrUpdateKitFromInventory(creator, name, "starter", cooldownSeconds, oneTime);
    }

    public static int createOrUpdateKitFromInventory(
            ServerPlayer creator,
            String name,
            String categoryId,
            long cooldownSeconds,
            boolean oneTime
    ) {
        if (creator == null || !isValidName(name)) {
            return -1;
        }
        String id = normalizeName(name);
        String normCat = (categoryId == null || categoryId.isBlank()) ? "starter" : KitCategory.normalizeId(categoryId);
        List<String> items = KitItemSerializer.serializeInventory(creator);
        KitConfigStore.Settings settings = SETTINGS.get();
        KitDefinition existing = DEFINITIONS.get(id);
        KitDefinition def;
        if (existing != null) {
            def = new KitDefinition(
                    id, existing.displayName(), normCat, existing.icon(), existing.displayOrder(),
                    existing.description(), existing.permission(), Math.max(0L, cooldownSeconds),
                    oneTime, existing.firstJoin(), existing.cost(), existing.currency(),
                    existing.requireInventorySpace(), existing.dropOverflowItems(), items,
                    existing.commands(), existing.commandDescriptions(),
                    creator.getGameProfile().getName(), System.currentTimeMillis()
            );
        } else {
            def = new KitDefinition(
                    id, "&e" + id, normCat, "minecraft:chest", DEFINITIONS.size() + 1,
                    List.of(), "rarecandyessentials.kit." + id, Math.max(0L, cooldownSeconds),
                    oneTime, false, BigDecimal.ZERO, settings.defaultCurrency(),
                    settings.defaultRequireInventorySpace(), settings.dropOverflowItems(), items,
                    List.of(), List.of(), creator.getGameProfile().getName(), System.currentTimeMillis()
            );
        }
        if (!persistDefinition(def)) {
            return -1;
        }
        return items.size();
    }

    public static int setKitItemsFromInventory(ServerPlayer player, String kitId) {
        KitDefinition existing = DEFINITIONS.get(normalizeName(kitId));
        if (player == null || existing == null) {
            return -1;
        }
        List<String> items = KitItemSerializer.serializeInventory(player);
        KitDefinition updated = existing.withItems(items);
        return persistDefinition(updated) ? items.size() : -1;
    }

    public static boolean updateDefinition(KitDefinition updated) {
        return updated != null && persistDefinition(updated);
    }

    private static boolean persistDefinition(KitDefinition def) {
        DEFINITIONS.put(def.id(), def);
        KITS.put(def.id(), def.toLegacyRow());
        Path root = configRoot();
        return KitConfigStore.saveKit(root, def);
    }

    public static boolean deleteKit(String name) {
        String normalized = normalizeName(name);
        KitDefinition removedDef = DEFINITIONS.remove(normalized);
        EssentialsDatabase.KitRow removedLegacy = KITS.remove(normalized);
        if (removedDef == null && removedLegacy == null) {
            return false;
        }
        KitConfigStore.deleteKitFile(configRoot(), normalized);
        EssentialsDatabase.deleteKitAsync(normalized);
        return true;
    }

    public static boolean createCategory(String rawId, String displayName) {
        String id = KitCategory.normalizeId(rawId);
        if (!isValidName(id)) {
            return false;
        }
        int nextOrder = CATEGORIES.size() + 1;
        KitCategory cat = new KitCategory(
                id,
                (displayName == null || displayName.isBlank()) ? "&e" + id : displayName,
                "minecraft:chest",
                nextOrder,
                List.of("&7Custom kit category."),
                "",
                false
        );
        CATEGORIES.put(id, cat);
        return KitConfigStore.addOrUpdateCategory(configRoot(), cat);
    }

    public static boolean deleteCategory(String rawId) {
        String id = KitCategory.normalizeId(rawId);
        if (id.isEmpty() || CATEGORIES.remove(id) == null) {
            return false;
        }
        return KitConfigStore.deleteCategory(configRoot(), id);
    }

    public static List<ItemStack> decodeKitItems(EssentialsDatabase.KitRow kit, HolderLookup.Provider registries) {
        if (kit == null || registries == null) {
            return List.of();
        }
        KitDefinition def = DEFINITIONS.get(normalizeName(kit.name()));
        if (def != null) {
            return KitItemSerializer.deserializeItems(def.itemsRaw(), registries);
        }
        return ItemUtil.deserializeItemList(kit.itemsSnbt(), registries);
    }

    public static List<ItemStack> decodeKitItems(KitDefinition kit, HolderLookup.Provider registries) {
        if (kit == null || registries == null) {
            return List.of();
        }
        return KitItemSerializer.deserializeItems(kit.itemsRaw(), registries);
    }

    public static void tryGiveFirstJoinKit(ServerPlayer player) {
        if (player == null || !EssentialsConfig.get().isModuleEnabled("kits") || !SETTINGS.get().enabled()) {
            return;
        }
        UUID uuid = player.getUUID();
        for (KitDefinition def : listAllDefinitionsSorted()) {
            if (!def.firstJoin()) {
                continue;
            }
            Optional<EssentialsDatabase.KitClaimRow> claim = getClaim(uuid, def.id());
            if (claim.isPresent() && claim.get().claimCount() > 0) {
                continue;
            }
            recordClaim(uuid, def.id());
            List<ItemStack> items = KitItemSerializer.deserializeItems(def.itemsRaw(), player.registryAccess());
            deliverDecodedItemsAndCommands(player, def, items);
        }
        String legacyFirstJoin = EssentialsConfig.get().firstJoinKit();
        if (legacyFirstJoin != null && !legacyFirstJoin.isBlank()) {
            KitDefinition def = DEFINITIONS.get(normalizeName(legacyFirstJoin));
            if (def != null && !def.firstJoin()) {
                Optional<EssentialsDatabase.KitClaimRow> claim = getClaim(uuid, def.id());
                if (claim.isEmpty() || claim.get().claimCount() == 0) {
                    recordClaim(uuid, def.id());
                    List<ItemStack> items = KitItemSerializer.deserializeItems(def.itemsRaw(), player.registryAccess());
                    deliverDecodedItemsAndCommands(player, def, items);
                }
            }
        }
    }

    private static BigDecimal safeBalance(UUID uuid, String currency) {
        try {
            BigDecimal bal = EconomyHelper.getBalance(uuid, currency);
            return bal != null ? bal : BigDecimal.ZERO;
        } catch (Exception ex) {
            LOGGER.warn("[RareCandyEssentials] Could not read balance for {} ({}): {}", uuid, currency, ex.getMessage());
            return BigDecimal.ZERO;
        }
    }

    private static Path configRoot() {
        return lastConfigRoot != null ? lastConfigRoot : FMLPaths.CONFIGDIR.get();
    }

    public static int size() {
        return DEFINITIONS.size();
    }

    public static int categorySize() {
        return CATEGORIES.size();
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid != null) {
            CLAIMS.remove(uuid);
        }
    }

    public static void clearAll() {
        CATEGORIES.clear();
        DEFINITIONS.clear();
        KITS.clear();
        CLAIMS.clear();
    }
}
