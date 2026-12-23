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
        map.put("teleport", false);
        map.put("homes", false);
        map.put("warps", false);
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
            boolean debug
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
                    false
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
                    raw.debug != null ? raw.debug : d.debug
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
                    debug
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
                    newDebug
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
