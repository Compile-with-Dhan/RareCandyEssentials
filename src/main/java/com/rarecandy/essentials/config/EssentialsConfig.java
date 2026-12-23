package com.rarecandy.essentials.config;

import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public final class EssentialsConfig {

    public static final String CONFIG_DIR_NAME = "rarecandyessentials";
    public static final String CONFIG_FILE_NAME = "config.json";

    public static final List<String> MODULE_NAMES = List.of(
            "core",
            "spawn",
            "info",
            "teleport",
            "homes",
            "warps",
            "chat",
            "mail",
            "afk",
            "moderation",
            "kits",
            "utility",
            "world",
            "economy",
            "signs"
    );

    private static final AtomicReference<ConfigSnapshot> SNAPSHOT = new AtomicReference<>(ConfigSnapshot.defaults());

    private EssentialsConfig() {
    }

    public static ConfigSnapshot get() {
        return SNAPSHOT.get();
    }

    public static ConfigSnapshot load(Path configRootDir) {
        Path file = resolveConfigFile(configRootDir);
        RawConfig raw = SafeJsonConfigLoader.loadOrCreate(file, RawConfig.class, RawConfig::defaults);
        ConfigSnapshot snapshot = ConfigSnapshot.fromRaw(raw);
        SNAPSHOT.set(snapshot);
        return snapshot;
    }

    public static boolean save(Path configRootDir, ConfigSnapshot snapshot) {
        if (configRootDir == null || snapshot == null) {
            return false;
        }
        Path file = resolveConfigFile(configRootDir);
        boolean ok = SafeJsonConfigLoader.save(file, RawConfig.fromSnapshot(snapshot));
        if (ok) {
            SNAPSHOT.set(snapshot);
        }
        return ok;
    }

    public static boolean isValidModule(String moduleName) {
        if (moduleName == null || moduleName.isBlank()) {
            return false;
        }
        return MODULE_NAMES.contains(moduleName.trim().toLowerCase(Locale.ROOT));
    }

    public static Path resolveModDir(Path configRootDir) {
        return configRootDir.resolve(CONFIG_DIR_NAME);
    }

    public static Path resolveConfigFile(Path configRootDir) {
        return resolveModDir(configRootDir).resolve(CONFIG_FILE_NAME);
    }

    public static Map<String, Boolean> defaultModules() {
        Map<String, Boolean> map = new LinkedHashMap<>();
        map.put("core", true);
        map.put("spawn", true);
        map.put("info", true);
        map.put("teleport", true);
        map.put("homes", true);
        map.put("warps", true);
        map.put("chat", false);
        map.put("mail", false);
        map.put("afk", false);
        map.put("moderation", false);
        map.put("kits", false);
        map.put("utility", false);
        map.put("world", false);
        map.put("economy", false);
        map.put("signs", false);
        return map;
    }

    public static class RawConfig {
        public Map<String, Boolean> modules;
        public Boolean respectEcoBridge;
        public Boolean enableRootEcoCommands;
        public Boolean teleportToSpawnOnFirstJoin;
        public Boolean respawnAtSpawn;
        public Boolean announceFirstJoin;
        public String firstJoinSpawnGroup;
        public Boolean showMotdOnJoin;
        public Integer helpLinesPerPage;
        public Boolean debug;
        public Integer teleportWarmupSeconds;
        public Integer teleportCooldownSeconds;
        public Boolean cancelWarmupOnMove;
        public Boolean cancelWarmupOnDamage;
        public Double warmupMoveThresholdBlocks;
        public Boolean safeTeleportEnabled;
        public Integer safeTeleportSearchRadius;
        public Boolean blockTeleportInBattle;
        public Integer tpaExpireSeconds;
        public Integer defaultMaxHomes;
        public Boolean perWarpPermission;
        public Boolean saveBackOnTeleport;
        public Boolean saveBackOnDeath;
        public Boolean overrideVanillaTp;
        public Integer maxJumpDistance;
        public Integer maxThruDistance;

        public static RawConfig defaults() {
            return fromSnapshot(ConfigSnapshot.defaults());
        }

        public static RawConfig fromSnapshot(ConfigSnapshot snapshot) {
            RawConfig raw = new RawConfig();
            raw.modules = new LinkedHashMap<>(snapshot.modules());
            raw.respectEcoBridge = snapshot.respectEcoBridge();
            raw.enableRootEcoCommands = snapshot.enableRootEcoCommands();
            raw.teleportToSpawnOnFirstJoin = snapshot.teleportToSpawnOnFirstJoin();
            raw.respawnAtSpawn = snapshot.respawnAtSpawn();
            raw.announceFirstJoin = snapshot.announceFirstJoin();
            raw.firstJoinSpawnGroup = snapshot.firstJoinSpawnGroup();
            raw.showMotdOnJoin = snapshot.showMotdOnJoin();
            raw.helpLinesPerPage = snapshot.helpLinesPerPage();
            raw.debug = snapshot.debug();
            raw.teleportWarmupSeconds = snapshot.teleportWarmupSeconds();
            raw.teleportCooldownSeconds = snapshot.teleportCooldownSeconds();
            raw.cancelWarmupOnMove = snapshot.cancelWarmupOnMove();
            raw.cancelWarmupOnDamage = snapshot.cancelWarmupOnDamage();
            raw.warmupMoveThresholdBlocks = snapshot.warmupMoveThresholdBlocks();
            raw.safeTeleportEnabled = snapshot.safeTeleportEnabled();
            raw.safeTeleportSearchRadius = snapshot.safeTeleportSearchRadius();
            raw.blockTeleportInBattle = snapshot.blockTeleportInBattle();
            raw.tpaExpireSeconds = snapshot.tpaExpireSeconds();
            raw.defaultMaxHomes = snapshot.defaultMaxHomes();
            raw.perWarpPermission = snapshot.perWarpPermission();
            raw.saveBackOnTeleport = snapshot.saveBackOnTeleport();
            raw.saveBackOnDeath = snapshot.saveBackOnDeath();
            raw.overrideVanillaTp = snapshot.overrideVanillaTp();
            raw.maxJumpDistance = snapshot.maxJumpDistance();
            raw.maxThruDistance = snapshot.maxThruDistance();
            return raw;
        }
    }

    public record ConfigSnapshot(
            Map<String, Boolean> modules,
            boolean respectEcoBridge,
            boolean enableRootEcoCommands,
            boolean teleportToSpawnOnFirstJoin,
            boolean respawnAtSpawn,
            boolean announceFirstJoin,
            String firstJoinSpawnGroup,
            boolean showMotdOnJoin,
            int helpLinesPerPage,
            boolean debug,
            int teleportWarmupSeconds,
            int teleportCooldownSeconds,
            boolean cancelWarmupOnMove,
            boolean cancelWarmupOnDamage,
            double warmupMoveThresholdBlocks,
            boolean safeTeleportEnabled,
            int safeTeleportSearchRadius,
            boolean blockTeleportInBattle,
            int tpaExpireSeconds,
            int defaultMaxHomes,
            boolean perWarpPermission,
            boolean saveBackOnTeleport,
            boolean saveBackOnDeath,
            boolean overrideVanillaTp,
            int maxJumpDistance,
            int maxThruDistance
    ) {
        public ConfigSnapshot {
            Map<String, Boolean> normalized = defaultModules();
            if (modules != null) {
                for (Map.Entry<String, Boolean> entry : modules.entrySet()) {
                    if (entry.getKey() == null || entry.getValue() == null) {
                        continue;
                    }
                    String key = entry.getKey().trim().toLowerCase(Locale.ROOT);
                    if (MODULE_NAMES.contains(key)) {
                        normalized.put(key, entry.getValue());
                    }
                }
            }
            normalized.put("core", true);
            modules = Collections.unmodifiableMap(normalized);
            firstJoinSpawnGroup = normalizeGroup(firstJoinSpawnGroup);
            helpLinesPerPage = Math.max(1, Math.min(30, helpLinesPerPage));
            teleportWarmupSeconds = Math.max(0, Math.min(60, teleportWarmupSeconds));
            teleportCooldownSeconds = Math.max(0, Math.min(3600, teleportCooldownSeconds));
            warmupMoveThresholdBlocks = Double.isFinite(warmupMoveThresholdBlocks)
                    ? Math.max(0.05, Math.min(5.0, warmupMoveThresholdBlocks))
                    : 0.35;
            safeTeleportSearchRadius = Math.max(0, Math.min(16, safeTeleportSearchRadius));
            tpaExpireSeconds = Math.max(10, Math.min(600, tpaExpireSeconds));
            defaultMaxHomes = Math.max(0, Math.min(1000, defaultMaxHomes));
            maxJumpDistance = Math.max(8, Math.min(256, maxJumpDistance));
            maxThruDistance = Math.max(4, Math.min(128, maxThruDistance));
        }

        public static ConfigSnapshot defaults() {
            return new ConfigSnapshot(
                    defaultModules(),
                    true,
                    false,
                    true,
                    true,
                    true,
                    "default",
                    true,
                    8,
                    false,
                    3,
                    5,
                    true,
                    true,
                    0.35,
                    true,
                    5,
                    true,
                    60,
                    3,
                    false,
                    true,
                    true,
                    false,
                    128,
                    32
            );
        }

        public static ConfigSnapshot fromRaw(RawConfig raw) {
            ConfigSnapshot d = defaults();
            if (raw == null) {
                return d;
            }
            return new ConfigSnapshot(
                    raw.modules,
                    raw.respectEcoBridge != null ? raw.respectEcoBridge : d.respectEcoBridge,
                    raw.enableRootEcoCommands != null ? raw.enableRootEcoCommands : d.enableRootEcoCommands,
                    raw.teleportToSpawnOnFirstJoin != null ? raw.teleportToSpawnOnFirstJoin : d.teleportToSpawnOnFirstJoin,
                    raw.respawnAtSpawn != null ? raw.respawnAtSpawn : d.respawnAtSpawn,
                    raw.announceFirstJoin != null ? raw.announceFirstJoin : d.announceFirstJoin,
                    raw.firstJoinSpawnGroup != null ? raw.firstJoinSpawnGroup : d.firstJoinSpawnGroup,
                    raw.showMotdOnJoin != null ? raw.showMotdOnJoin : d.showMotdOnJoin,
                    raw.helpLinesPerPage != null ? raw.helpLinesPerPage : d.helpLinesPerPage,
                    raw.debug != null ? raw.debug : d.debug,
                    raw.teleportWarmupSeconds != null ? raw.teleportWarmupSeconds : d.teleportWarmupSeconds,
                    raw.teleportCooldownSeconds != null ? raw.teleportCooldownSeconds : d.teleportCooldownSeconds,
                    raw.cancelWarmupOnMove != null ? raw.cancelWarmupOnMove : d.cancelWarmupOnMove,
                    raw.cancelWarmupOnDamage != null ? raw.cancelWarmupOnDamage : d.cancelWarmupOnDamage,
                    raw.warmupMoveThresholdBlocks != null ? raw.warmupMoveThresholdBlocks : d.warmupMoveThresholdBlocks,
                    raw.safeTeleportEnabled != null ? raw.safeTeleportEnabled : d.safeTeleportEnabled,
                    raw.safeTeleportSearchRadius != null ? raw.safeTeleportSearchRadius : d.safeTeleportSearchRadius,
                    raw.blockTeleportInBattle != null ? raw.blockTeleportInBattle : d.blockTeleportInBattle,
                    raw.tpaExpireSeconds != null ? raw.tpaExpireSeconds : d.tpaExpireSeconds,
                    raw.defaultMaxHomes != null ? raw.defaultMaxHomes : d.defaultMaxHomes,
                    raw.perWarpPermission != null ? raw.perWarpPermission : d.perWarpPermission,
                    raw.saveBackOnTeleport != null ? raw.saveBackOnTeleport : d.saveBackOnTeleport,
                    raw.saveBackOnDeath != null ? raw.saveBackOnDeath : d.saveBackOnDeath,
                    raw.overrideVanillaTp != null ? raw.overrideVanillaTp : d.overrideVanillaTp,
                    raw.maxJumpDistance != null ? raw.maxJumpDistance : d.maxJumpDistance,
                    raw.maxThruDistance != null ? raw.maxThruDistance : d.maxThruDistance
            );
        }

        public boolean isModuleEnabled(String moduleName) {
            if (moduleName == null || moduleName.isBlank()) {
                return false;
            }
            String key = moduleName.trim().toLowerCase(Locale.ROOT);
            if ("core".equals(key)) {
                return true;
            }
            return Boolean.TRUE.equals(modules.get(key));
        }

        public ConfigSnapshot withModuleEnabled(String moduleName, boolean enabled) {
            String key = moduleName.trim().toLowerCase(Locale.ROOT);
            Map<String, Boolean> copy = new LinkedHashMap<>(modules);
            copy.put(key, "core".equals(key) || enabled);
            return new ConfigSnapshot(
                    copy,
                    respectEcoBridge,
                    enableRootEcoCommands,
                    teleportToSpawnOnFirstJoin,
                    respawnAtSpawn,
                    announceFirstJoin,
                    firstJoinSpawnGroup,
                    showMotdOnJoin,
                    helpLinesPerPage,
                    debug,
                    teleportWarmupSeconds,
                    teleportCooldownSeconds,
                    cancelWarmupOnMove,
                    cancelWarmupOnDamage,
                    warmupMoveThresholdBlocks,
                    safeTeleportEnabled,
                    safeTeleportSearchRadius,
                    blockTeleportInBattle,
                    tpaExpireSeconds,
                    defaultMaxHomes,
                    perWarpPermission,
                    saveBackOnTeleport,
                    saveBackOnDeath,
                    overrideVanillaTp,
                    maxJumpDistance,
                    maxThruDistance
            );
        }

        public ConfigSnapshot withDebug(boolean newDebug) {
            return new ConfigSnapshot(
                    modules,
                    respectEcoBridge,
                    enableRootEcoCommands,
                    teleportToSpawnOnFirstJoin,
                    respawnAtSpawn,
                    announceFirstJoin,
                    firstJoinSpawnGroup,
                    showMotdOnJoin,
                    helpLinesPerPage,
                    newDebug,
                    teleportWarmupSeconds,
                    teleportCooldownSeconds,
                    cancelWarmupOnMove,
                    cancelWarmupOnDamage,
                    warmupMoveThresholdBlocks,
                    safeTeleportEnabled,
                    safeTeleportSearchRadius,
                    blockTeleportInBattle,
                    tpaExpireSeconds,
                    defaultMaxHomes,
                    perWarpPermission,
                    saveBackOnTeleport,
                    saveBackOnDeath,
                    overrideVanillaTp,
                    maxJumpDistance,
                    maxThruDistance
            );
        }

        private static String normalizeGroup(String group) {
            if (group == null || group.isBlank()) {
                return "default";
            }
            return group.trim().toLowerCase(Locale.ROOT);
        }
    }
}
