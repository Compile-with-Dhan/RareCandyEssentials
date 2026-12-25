package com.rarecandy.essentials.service;

import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.cooldown.CooldownManager;
import com.rarecandy.rarecandyapi.economy.EconomyHelper;
import com.rarecandy.rarecandyapi.economy.EconomyProvider;
import com.rarecandy.rarecandyapi.economy.EconomyRegistry;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.Collection;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public final class EconomyService {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final BigDecimal THOUSAND = new BigDecimal("1000");
    private static final BigDecimal MILLION = new BigDecimal("1000000");
    private static final BigDecimal BILLION = new BigDecimal("1000000000");
    private static final long CONFIRM_WINDOW_MS = 30_000L;

    public record EconomyPrefs(boolean payToggle, boolean payConfirm) {
        public static EconomyPrefs defaults() {
            return new EconomyPrefs(true, false);
        }
    }

    public record PendingPayConfirm(UUID targetUuid, String currency, BigDecimal amount, long expiresAtMs) {
        public boolean matches(UUID target, String curr, BigDecimal amt, long nowMs) {
            return nowMs <= expiresAtMs
                    && targetUuid.equals(target)
                    && currency.equalsIgnoreCase(curr)
                    && amount.compareTo(amt) == 0;
        }
    }

    public record BaltopEntry(int rank, UUID uuid, String name, BigDecimal balance) {
    }

    public record BaltopSnapshot(String currency, long computedAtMs, BigDecimal totalWealth, List<BaltopEntry> entries) {
    }

    private static final ConcurrentHashMap<UUID, EconomyPrefs> PREFS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, PendingPayConfirm> PENDING_CONFIRMS = new ConcurrentHashMap<>();
    private static final CooldownManager<UUID> PAY_COOLDOWNS = CooldownManager.create();
    private static final AtomicReference<BaltopSnapshot> BALTOP_CACHE = new AtomicReference<>();
    private static final AtomicReference<CompletableFuture<BaltopSnapshot>> BALTOP_IN_FLIGHT = new AtomicReference<>();

    private EconomyService() {
    }

    public static Optional<BigDecimal> parseAmount(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String trimmed = raw.trim().replace(",", "").toLowerCase(Locale.ROOT);
        BigDecimal multiplier = BigDecimal.ONE;
        if (trimmed.endsWith("k")) {
            multiplier = THOUSAND;
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        } else if (trimmed.endsWith("m")) {
            multiplier = MILLION;
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        } else if (trimmed.endsWith("b")) {
            multiplier = BILLION;
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.isEmpty()) {
            return Optional.empty();
        }
        try {
            BigDecimal base = new BigDecimal(trimmed);
            if (base.compareTo(BigDecimal.ZERO) <= 0) {
                return Optional.empty();
            }
            BigDecimal scaled = base.multiply(multiplier);
            if (scaled.scale() > 2) {
                return Optional.empty();
            }
            return Optional.of(scaled);
        } catch (NumberFormatException | ArithmeticException ex) {
            return Optional.empty();
        }
    }

    public static BigDecimal parseConfigDecimal(String raw, BigDecimal fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    public static boolean isWithinPayBounds(BigDecimal amount, BigDecimal min, BigDecimal max) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }
        return amount.compareTo(min) >= 0 && amount.compareTo(max) <= 0;
    }

    public static boolean needsPayConfirmation(boolean payConfirmEnabled, BigDecimal amount, BigDecimal threshold) {
        return payConfirmEnabled && amount != null && threshold != null && amount.compareTo(threshold) >= 0;
    }

    public static String resolveCurrency(String requested) {
        if (requested != null && !requested.isBlank()) {
            return requested.trim().toLowerCase(Locale.ROOT);
        }
        return EssentialsConfig.get().defaultCurrency();
    }

    public static String normalizeCurrencyMatch(String requested, Set<String> registeredKeys, String primaryKey) {
        String candidate = requested != null ? requested.trim().toLowerCase(Locale.ROOT) : "";
        if (registeredKeys != null && !registeredKeys.isEmpty()) {
            if (!candidate.isEmpty()) {
                for (String key : registeredKeys) {
                    if (key != null && key.equalsIgnoreCase(candidate)) {
                        return key;
                    }
                }
                String shortCandidate = stripNamespace(candidate);
                for (String key : registeredKeys) {
                    if (key != null && stripNamespace(key).equalsIgnoreCase(shortCandidate)) {
                        return key;
                    }
                }
            }
        }
        if (!candidate.isEmpty()) {
            return candidate;
        }
        return (primaryKey != null && !primaryKey.isBlank()) ? primaryKey : "dollars";
    }

    private static String stripNamespace(String key) {
        int colon = key.indexOf(':');
        return colon >= 0 && colon + 1 < key.length() ? key.substring(colon + 1) : key;
    }

    public static String resolveEffectiveCurrency(String requested) {
        String base = resolveCurrency(requested);
        try {
            EconomyProvider provider = EconomyRegistry.get("impactor")
                    .filter(EconomyProvider::isAvailable)
                    .orElseGet(EconomyRegistry::getDefault);
            if (provider != null && provider.isAvailable()) {
                Set<String> keys = provider.getCurrencyIds();
                String primary = provider.getPrimaryCurrencyId().orElse(base);
                return normalizeCurrencyMatch(base, keys, primary);
            }
        } catch (Throwable ex) {
            LOGGER.debug("[RareCandyEssentials] Currency resolution fell back to '{}': {}", base, ex.getMessage());
        }
        return base;
    }

    public static BigDecimal getBalance(UUID uuid, String currency) {
        if (uuid == null) {
            return BigDecimal.ZERO;
        }
        return EconomyHelper.getBalance(uuid, resolveCurrency(currency));
    }

    public static boolean hasBalance(UUID uuid, String currency, BigDecimal amount) {
        if (uuid == null || amount == null) {
            return false;
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            return true;
        }
        return EconomyHelper.hasBalance(uuid, resolveCurrency(currency), amount);
    }

    public static boolean withdraw(UUID uuid, String currency, BigDecimal amount) {
        if (uuid == null || amount == null) {
            return false;
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            return true;
        }
        return EconomyHelper.withdraw(uuid, resolveCurrency(currency), amount);
    }

    public static boolean deposit(UUID uuid, String currency, BigDecimal amount) {
        if (uuid == null || amount == null) {
            return false;
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            return true;
        }
        return EconomyHelper.deposit(uuid, resolveCurrency(currency), amount);
    }

    public static String format(String currency, BigDecimal amount) {
        return EconomyHelper.format(resolveCurrency(currency), amount != null ? amount : BigDecimal.ZERO);
    }

    public static boolean transferTransactional(UUID fromUuid, UUID toUuid, String currency, BigDecimal amount) {
        if (fromUuid == null || toUuid == null || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }
        String resolvedCurrency = resolveCurrency(currency);
        if (!EconomyHelper.withdraw(fromUuid, resolvedCurrency, amount)) {
            return false;
        }
        boolean deposited = false;
        try {
            deposited = EconomyHelper.deposit(toUuid, resolvedCurrency, amount);
        } catch (Throwable ex) {
            LOGGER.error("[RareCandyEssentials] Payment deposit threw for {} -> {} ({}): {}",
                    fromUuid, toUuid, amount, ex.getMessage(), ex);
        }
        if (!deposited) {
            boolean refunded = EconomyHelper.deposit(fromUuid, resolvedCurrency, amount);
            LOGGER.error("[RareCandyEssentials] Payment deposit failed for {} -> {} ({}); refund={}",
                    fromUuid, toUuid, amount, refunded);
            return false;
        }
        return true;
    }

    public static String normalizeCostCommand(String rawCommand) {
        return PunishmentService.normalizeCommandName(rawCommand);
    }

    public static Optional<BigDecimal> lookupCommandCost(String rawCommand) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.commandCostsEnabled() || config.commandCosts().isEmpty()) {
            return Optional.empty();
        }
        String normalized = normalizeCostCommand(rawCommand);
        if (normalized.isEmpty()) {
            return Optional.empty();
        }
        String rawCost = config.commandCosts().get(normalized);
        if (rawCost == null || rawCost.isBlank()) {
            return Optional.empty();
        }
        return parseAmount(rawCost);
    }

    public static EconomyPrefs getPrefs(UUID uuid) {
        if (uuid == null) {
            return EconomyPrefs.defaults();
        }
        EconomyPrefs cached = PREFS.get(uuid);
        if (cached != null) {
            return cached;
        }
        return EconomyPrefs.defaults();
    }

    public static boolean togglePayToggle(UUID uuid) {
        EconomyPrefs current = getPrefs(uuid);
        EconomyPrefs updated = new EconomyPrefs(!current.payToggle(), current.payConfirm());
        PREFS.put(uuid, updated);
        EssentialsDatabase.saveUserEconomyAsync(new EssentialsDatabase.UserEconomyRow(
                uuid, updated.payToggle(), updated.payConfirm(), System.currentTimeMillis()
        ));
        return updated.payToggle();
    }

    public static boolean togglePayConfirm(UUID uuid) {
        EconomyPrefs current = getPrefs(uuid);
        EconomyPrefs updated = new EconomyPrefs(current.payToggle(), !current.payConfirm());
        PREFS.put(uuid, updated);
        EssentialsDatabase.saveUserEconomyAsync(new EssentialsDatabase.UserEconomyRow(
                uuid, updated.payToggle(), updated.payConfirm(), System.currentTimeMillis()
        ));
        return updated.payConfirm();
    }

    public static void loadPlayerOnJoin(UUID uuid) {
        if (uuid == null) {
            return;
        }
        EssentialsDatabase.loadUserEconomyAsync(uuid).thenAccept(opt ->
                opt.ifPresent(row -> PREFS.put(uuid, new EconomyPrefs(row.payToggle(), row.payConfirm()))));
    }

    public static long checkAndApplyPayCooldown(UUID uuid) {
        int seconds = EssentialsConfig.get().payCooldownSeconds();
        if (seconds <= 0) {
            return 0L;
        }
        long remaining = PAY_COOLDOWNS.getRemainingMillis(uuid);
        if (remaining > 0L) {
            return remaining;
        }
        PAY_COOLDOWNS.setCooldown(uuid, Duration.ofSeconds(seconds));
        return 0L;
    }

    public static boolean checkOrStageConfirmation(UUID senderUuid, UUID targetUuid, String currency, BigDecimal amount, long nowMs) {
        PendingPayConfirm pending = PENDING_CONFIRMS.get(senderUuid);
        if (pending != null && pending.matches(targetUuid, currency, amount, nowMs)) {
            PENDING_CONFIRMS.remove(senderUuid);
            return true;
        }
        PENDING_CONFIRMS.put(senderUuid, new PendingPayConfirm(targetUuid, currency, amount, nowMs + CONFIRM_WINDOW_MS));
        return false;
    }

    public static BaltopSnapshot buildBaltopSnapshot(
            String currency,
            Map<UUID, String> names,
            Map<UUID, BigDecimal> balances,
            boolean excludeZero,
            long nowMs
    ) {
        List<BaltopEntry> raw = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<UUID, BigDecimal> entry : balances.entrySet()) {
            BigDecimal bal = entry.getValue() != null ? entry.getValue() : BigDecimal.ZERO;
            if (excludeZero && bal.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            if (bal.compareTo(BigDecimal.ZERO) > 0) {
                total = total.add(bal);
            }
            String name = names.getOrDefault(entry.getKey(), entry.getKey().toString());
            raw.add(new BaltopEntry(0, entry.getKey(), name, bal));
        }
        raw.sort(Comparator.comparing(BaltopEntry::balance).reversed()
                .thenComparing(BaltopEntry::name, String.CASE_INSENSITIVE_ORDER));
        List<BaltopEntry> ranked = new ArrayList<>(raw.size());
        for (int i = 0; i < raw.size(); i++) {
            BaltopEntry e = raw.get(i);
            ranked.add(new BaltopEntry(i + 1, e.uuid(), e.name(), e.balance()));
        }
        return new BaltopSnapshot(resolveCurrency(currency), nowMs, total, List.copyOf(ranked));
    }

    public static CompletableFuture<BaltopSnapshot> getOrRefreshBaltopAsync(MinecraftServer server, String currency) {
        return getOrRefreshBaltopAsync(server, currency, false);
    }

    public static CompletableFuture<BaltopSnapshot> getOrRefreshBaltopAsync(MinecraftServer server, String currency, boolean forceRefresh) {
        String resolved = resolveEffectiveCurrency(currency);
        long now = System.currentTimeMillis();
        long cacheMs = EssentialsConfig.get().baltopCacheSeconds() * 1000L;
        BaltopSnapshot cached = BALTOP_CACHE.get();
        if (!forceRefresh && cached != null && cached.currency().equalsIgnoreCase(resolved)
                && (now - cached.computedAtMs()) < cacheMs) {
            return CompletableFuture.completedFuture(cached);
        }
        CompletableFuture<BaltopSnapshot> existing = BALTOP_IN_FLIGHT.get();
        if (!forceRefresh && existing != null && !existing.isDone()) {
            return existing;
        }
        Map<UUID, String> onlineSnapshot = new LinkedHashMap<>();
        if (server != null) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (EssentialsConfig.get().baltopRespectVanish() && VanishService.isVanished(p.getUUID())) {
                    continue;
                }
                onlineSnapshot.put(p.getUUID(), p.getGameProfile().getName());
            }
        }
        CompletableFuture<BaltopSnapshot> future = Scheduler.asyncSupply(() -> {
            Map<UUID, String> names = new LinkedHashMap<>(onlineSnapshot);
            for (EssentialsDatabase.KnownUserEntry known : EssentialsDatabase.loadAllKnownUsersSync()) {
                if (known.uuid() == null) {
                    continue;
                }
                if (EssentialsConfig.get().baltopRespectVanish() && VanishService.isVanished(known.uuid())) {
                    continue;
                }
                if (known.username() != null && !known.username().isBlank()) {
                    names.putIfAbsent(known.uuid(), known.username());
                }
            }
            for (UUID impactorId : queryImpactorAccountUuidsSafe()) {
                if (impactorId == null) {
                    continue;
                }
                if (EssentialsConfig.get().baltopRespectVanish() && VanishService.isVanished(impactorId)) {
                    continue;
                }
                if (!names.containsKey(impactorId)) {
                    String resolvedName = resolveOfflineName(server, impactorId);
                    names.put(impactorId, resolvedName);
                }
            }
            Map<UUID, BigDecimal> balances = new LinkedHashMap<>();
            for (UUID uuid : names.keySet()) {
                try {
                    BigDecimal bal = EconomyHelper.getBalance(uuid, resolved);
                    if (bal == null) {
                        bal = BigDecimal.ZERO;
                    }
                    balances.put(uuid, bal);
                } catch (Throwable ex) {
                    LOGGER.warn("[RareCandyEssentials] Failed balance query for {} ({}): {}", uuid, resolved, ex.getMessage());
                }
            }
            BaltopSnapshot snap = buildBaltopSnapshot(
                    resolved,
                    names,
                    balances,
                    EssentialsConfig.get().baltopExcludeZeroBalances(),
                    System.currentTimeMillis()
            );
            BALTOP_CACHE.set(snap);
            return snap;
        });
        BALTOP_IN_FLIGHT.set(future);
        future.whenComplete((res, err) -> {
            if (err != null) {
                LOGGER.error("[RareCandyEssentials] Baltop refresh failed for '{}': {}", resolved, err.getMessage(), err);
            }
            BALTOP_IN_FLIGHT.compareAndSet(future, null);
        });
        return future;
    }

    private static String resolveOfflineName(MinecraftServer server, UUID uuid) {
        if (server != null && server.getProfileCache() != null) {
            Optional<String> cached = server.getProfileCache().get(uuid).map(p -> p.getName());
            if (cached.isPresent() && !cached.get().isBlank()) {
                return cached.get();
            }
        }
        EssentialsDatabase.UserLoadResult loaded = EssentialsDatabase.loadUserSync(uuid);
        if (loaded.status() == EssentialsDatabase.LoadStatus.FOUND && loaded.userData() != null
                && loaded.userData().getUsername() != null && !loaded.userData().getUsername().isBlank()) {
            return loaded.userData().getUsername();
        }
        return uuid.toString().substring(0, 8);
    }

    private static List<UUID> queryImpactorAccountUuidsSafe() {
        List<UUID> out = new ArrayList<>();
        try {
            Class<?> serviceClass = Class.forName("net.impactdev.impactor.api.economy.EconomyService");
            Method instanceMethod = serviceClass.getMethod("instance");
            Object service = instanceMethod.invoke(null);
            if (service == null) {
                return out;
            }
            Object accountsFutureObj = service.getClass().getMethod("accounts").invoke(service);
            Object accountsObj = accountsFutureObj;
            if (accountsFutureObj instanceof CompletableFuture<?> cf) {
                accountsObj = cf.get(5L, TimeUnit.SECONDS);
            }
            if (accountsObj instanceof Collection<?> accounts) {
                for (Object account : accounts) {
                    if (account == null) {
                        continue;
                    }
                    try {
                        Object ownerObj = account.getClass().getMethod("owner").invoke(account);
                        if (ownerObj instanceof UUID uuid) {
                            out.add(uuid);
                        }
                    } catch (ReflectiveOperationException ex) {
                        LOGGER.debug("[RareCandyEssentials] Skipping Impactor account without owner(): {}", ex.getMessage());
                    }
                }
            }
        } catch (ClassNotFoundException ex) {
            return out;
        } catch (Throwable ex) {
            LOGGER.debug("[RareCandyEssentials] Impactor bulk account listing unavailable; using rce_users fallback: {}", ex.getMessage());
        }
        return out;
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid != null) {
            PREFS.remove(uuid);
            PENDING_CONFIRMS.remove(uuid);
            PAY_COOLDOWNS.resetCooldown(uuid);
        }
    }

    public static void clearAll() {
        PREFS.clear();
        PENDING_CONFIRMS.clear();
        BALTOP_CACHE.set(null);
        BALTOP_IN_FLIGHT.set(null);
    }
}
