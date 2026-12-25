package com.rarecandy.essentials.kits;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.TomlConfigLoader;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import org.slf4j.Logger;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

public final class KitConfigStore {

    public static final String KITS_CONFIG_FILE = "kits.toml";
    private static final List<String> BUNDLED_EXAMPLE_KITS = List.of(
            "starter.toml",
            "rank_vip.toml",
            "gym_badge_1.toml"
    );
    private static final Logger LOGGER = LogUtils.getLogger();

    public record Settings(
            boolean enabled,
            boolean skipCategoryMenuWhenSingle,
            boolean defaultRequireInventorySpace,
            boolean dropOverflowItems,
            String defaultCurrency
    ) {
        public static Settings defaults() {
            return new Settings(true, false, true, false, "dollars");
        }
    }

    public record LoadedData(
            Settings settings,
            Map<String, KitCategory> categories,
            Map<String, KitDefinition> kits
    ) {
    }

    private KitConfigStore() {
    }

    public static Path resolveConfigFile(Path configRootDir) {
        Path baseDir = EssentialsConfig.resolveModDir(configRootDir);
        return TomlConfigLoader.configDir(baseDir).resolve(KITS_CONFIG_FILE);
    }

    public static Path resolveKitsDir(Path configRootDir) {
        return TomlConfigLoader.kitsDir(EssentialsConfig.resolveModDir(configRootDir));
    }

    public static Path resolveKitFile(Path configRootDir, String kitId) {
        return resolveKitsDir(configRootDir).resolve(KitDefinition.normalizeId(kitId) + ".toml");
    }

    public static LoadedData loadAll(Path configRootDir, Map<String, EssentialsDatabase.KitRow> legacyDbKits) {
        Path baseDir = EssentialsConfig.resolveModDir(configRootDir);
        TomlConfigLoader.ensureDirectories(baseDir);
        Path backupsDir = TomlConfigLoader.backupsDir(baseDir);
        Path cfgFile = resolveConfigFile(configRootDir);
        Path kitsDir = resolveKitsDir(configRootDir);

        CommentedConfig cfg = TomlConfigLoader.load(
                cfgFile,
                "config/" + KITS_CONFIG_FILE,
                backupsDir,
                Set.of("categories")
        );
        Settings settings = readSettings(cfg);
        Map<String, KitCategory> categories = readCategories(cfg);

        boolean directoryFreshOrEmpty = isDirectoryEmptyOfToml(kitsDir);
        boolean hasLegacyKits = legacyDbKits != null && !legacyDbKits.isEmpty();

        if (directoryFreshOrEmpty && !hasLegacyKits) {
            seedBundledExamples(kitsDir);
        }

        if (hasLegacyKits) {
            migrateLegacyDbKits(configRootDir, settings, legacyDbKits);
        }

        Map<String, KitDefinition> kits = readAllKitFiles(kitsDir, backupsDir, settings);
        return new LoadedData(settings, categories, kits);
    }

    private static Settings readSettings(CommentedConfig cfg) {
        boolean enabled = TomlConfigLoader.getBool(cfg, List.of("settings", "enabled"), true);
        boolean skipSingle = TomlConfigLoader.getBool(cfg, List.of("settings", "skip_category_menu_when_single"), false);
        boolean reqSpace = TomlConfigLoader.getBool(cfg, List.of("settings", "default_require_inventory_space"), true);
        boolean dropOverflow = TomlConfigLoader.getBool(cfg, List.of("settings", "drop_overflow_items"), false);
        String defaultCurrency = TomlConfigLoader.getString(cfg, List.of("settings", "default_currency"), "dollars");
        if (defaultCurrency == null || defaultCurrency.isBlank()) {
            defaultCurrency = "dollars";
        }
        return new Settings(enabled, skipSingle, reqSpace, dropOverflow, defaultCurrency.trim().toLowerCase(Locale.ROOT));
    }

    private static Map<String, KitCategory> readCategories(CommentedConfig cfg) {
        Map<String, KitCategory> map = new LinkedHashMap<>();
        Object catsObj = cfg != null ? cfg.get(List.of("categories")) : null;
        if (catsObj instanceof UnmodifiableConfig catsCfg) {
            List<KitCategory> list = new ArrayList<>();
            for (UnmodifiableConfig.Entry entry : catsCfg.entrySet()) {
                if (!(entry.getValue() instanceof UnmodifiableConfig sub)) {
                    continue;
                }
                String id = KitCategory.normalizeId(entry.getKey());
                String displayName = sub.get("display_name") instanceof String s ? s : id;
                String icon = sub.get("icon") instanceof String s ? s : "minecraft:chest";
                int order = sub.get("order") instanceof Number n ? n.intValue() : 100;
                List<String> description = readStringListFromUnmodifiable(sub, "description");
                String permission = sub.get("permission") instanceof String s ? s : "";
                boolean hideLocked = sub.get("hide_locked_kits") instanceof Boolean b && b;
                list.add(new KitCategory(id, displayName, icon, order, description, permission, hideLocked));
            }
            list.sort(Comparator.comparingInt(KitCategory::order).thenComparing(KitCategory::id));
            for (KitCategory cat : list) {
                map.put(cat.id(), cat);
            }
        }
        if (map.isEmpty()) {
            map.put("starter", new KitCategory(
                    "starter",
                    "&aStarter Kits",
                    "minecraft:chest",
                    1,
                    List.of("&7Beginner supplies for new trainers."),
                    "",
                    false
            ));
        }
        return map;
    }

    private static boolean isDirectoryEmptyOfToml(Path kitsDir) {
        if (kitsDir == null || !Files.exists(kitsDir)) {
            return true;
        }
        try (Stream<Path> stream = Files.list(kitsDir)) {
            return stream.noneMatch(p -> Files.isRegularFile(p) && p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".toml"));
        } catch (IOException ex) {
            LOGGER.warn("[RareCandyEssentials] Failed inspecting kits directory '{}': {}", kitsDir, ex.getMessage());
            return false;
        }
    }

    private static void seedBundledExamples(Path kitsDir) {
        try {
            Files.createDirectories(kitsDir);
            for (String fileName : BUNDLED_EXAMPLE_KITS) {
                Path target = kitsDir.resolve(fileName);
                if (Files.exists(target)) {
                    continue;
                }
                String template = TomlConfigLoader.readDefaultResource("kits/" + fileName);
                if (!template.isEmpty()) {
                    TomlConfigLoader.writeStringAtomically(target, template);
                }
            }
            LOGGER.info("[RareCandyEssentials] Seeded {} example kit file(s) into '{}'.", BUNDLED_EXAMPLE_KITS.size(), kitsDir);
        } catch (IOException ex) {
            LOGGER.error("[RareCandyEssentials] Failed seeding example kits into '{}': {}", kitsDir, ex.getMessage());
        }
    }

    private static void migrateLegacyDbKits(
            Path configRootDir,
            Settings settings,
            Map<String, EssentialsDatabase.KitRow> legacyDbKits
    ) {
        int migrated = 0;
        for (EssentialsDatabase.KitRow row : legacyDbKits.values()) {
            String id = KitDefinition.normalizeId(row.name());
            if (id.isEmpty()) {
                continue;
            }
            Path file = resolveKitFile(configRootDir, id);
            if (Files.exists(file)) {
                continue;
            }
            List<String> items = extractLegacySnbtEntries(row.itemsSnbt());
            KitDefinition def = new KitDefinition(
                    id,
                    "&e" + id,
                    "starter",
                    "minecraft:chest",
                    100,
                    List.of("&7Migrated from legacy database kit."),
                    "rarecandyessentials.kit." + id,
                    row.cooldownSeconds(),
                    row.oneTime(),
                    row.firstJoin(),
                    BigDecimal.ZERO,
                    settings.defaultCurrency(),
                    settings.defaultRequireInventorySpace(),
                    settings.dropOverflowItems(),
                    items,
                    List.of(),
                    List.of(),
                    row.createdBy(),
                    row.updatedAtMs()
            );
            if (saveKit(configRootDir, def)) {
                migrated++;
            }
        }
        if (migrated > 0) {
            LOGGER.info("[RareCandyEssentials] Exported {} legacy database kit(s) into kits/*.toml.", migrated);
        }
    }

    public static List<String> extractLegacySnbtEntries(String itemsSnbt) {
        if (itemsSnbt == null || itemsSnbt.isBlank()) {
            return List.of();
        }
        String trimmed = itemsSnbt.trim();
        if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
            return List.of(trimmed);
        }
        List<String> entries = new ArrayList<>();
        int depth = 0;
        int start = -1;
        boolean inQuotes = false;
        boolean escaped = false;
        for (int i = 1; i < trimmed.length() - 1; i++) {
            char c = trimmed.charAt(i);
            if (escaped) {
                escaped = false;
                continue;
            }
            if (c == '\\') {
                escaped = true;
                continue;
            }
            if (c == '"') {
                inQuotes = !inQuotes;
                continue;
            }
            if (inQuotes) {
                continue;
            }
            if (c == '{') {
                if (depth == 0) {
                    start = i;
                }
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0 && start >= 0) {
                    entries.add(trimmed.substring(start, i + 1));
                    start = -1;
                }
            }
        }
        return entries;
    }

    private static Map<String, KitDefinition> readAllKitFiles(Path kitsDir, Path backupsDir, Settings settings) {
        Map<String, KitDefinition> result = new LinkedHashMap<>();
        if (kitsDir == null || !Files.exists(kitsDir)) {
            return result;
        }
        List<Path> files = new ArrayList<>();
        try (Stream<Path> stream = Files.list(kitsDir)) {
            stream.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".toml"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                    .forEach(files::add);
        } catch (IOException ex) {
            LOGGER.error("[RareCandyEssentials] Failed listing kits directory '{}': {}", kitsDir, ex.getMessage());
            return result;
        }

        for (Path file : files) {
            String fileName = file.getFileName().toString();
            String id = KitDefinition.normalizeId(fileName.substring(0, fileName.length() - ".toml".length()));
            if (id.isEmpty()) {
                continue;
            }
            try {
                String text = Files.readString(file);
                CommentedConfig cfg = TomlConfigLoader.parseString(text, file.toString());
                KitDefinition def = parseKitDefinition(id, cfg, settings);
                result.put(def.id(), def);
            } catch (Exception ex) {
                LOGGER.error("[RareCandyEssentials] Failed loading kit file '{}': {}. Backing up to '{}'.",
                        file, ex.getMessage(), backupsDir);
                TomlConfigLoader.backupCorruptFile(file, backupsDir);
            }
        }
        return result;
    }

    private static KitDefinition parseKitDefinition(String id, CommentedConfig cfg, Settings settings) {
        String displayName = TomlConfigLoader.getString(cfg, List.of("display_name"), "&e" + id);
        String category = TomlConfigLoader.getString(cfg, List.of("category"), "starter");
        String icon = TomlConfigLoader.getString(cfg, List.of("icon"), "minecraft:chest");
        int displayOrder = TomlConfigLoader.getInt(cfg, List.of("display_order"), 100);
        List<String> description = TomlConfigLoader.getStringList(cfg, List.of("description"), List.of());
        String permission = TomlConfigLoader.getString(cfg, List.of("permission"), "rarecandyessentials.kit." + id);
        long cooldownSeconds = TomlConfigLoader.getLong(cfg, List.of("cooldown_seconds"), 0L);
        boolean oneTime = TomlConfigLoader.getBool(cfg, List.of("one_time"), false);
        boolean firstJoin = TomlConfigLoader.getBool(cfg, List.of("first_join"), false);
        BigDecimal cost = parseDecimal(TomlConfigLoader.getString(cfg, List.of("cost"), "0"));
        String currency = TomlConfigLoader.getString(cfg, List.of("currency"), settings.defaultCurrency());
        boolean requireSpace = TomlConfigLoader.getBool(cfg, List.of("require_inventory_space"), settings.defaultRequireInventorySpace());
        boolean dropOverflow = TomlConfigLoader.getBool(cfg, List.of("drop_overflow_items"), settings.dropOverflowItems());
        List<String> itemsRaw = TomlConfigLoader.getStringList(cfg, List.of("items"), List.of());
        List<String> commands = TomlConfigLoader.getStringList(cfg, List.of("commands"), List.of());
        List<String> commandDescriptions = TomlConfigLoader.getStringList(cfg, List.of("command_descriptions"), List.of());
        String createdBy = TomlConfigLoader.getString(cfg, List.of("created_by"), "Console");
        long updatedAtMs = TomlConfigLoader.getLong(cfg, List.of("updated_at_ms"), System.currentTimeMillis());

        return new KitDefinition(
                id,
                displayName,
                category,
                icon,
                displayOrder,
                description,
                permission,
                cooldownSeconds,
                oneTime,
                firstJoin,
                cost,
                currency,
                requireSpace,
                dropOverflow,
                itemsRaw,
                commands,
                commandDescriptions,
                createdBy,
                updatedAtMs
        );
    }

    public static boolean saveKit(Path configRootDir, KitDefinition def) {
        if (configRootDir == null || def == null || def.id().isEmpty()) {
            return false;
        }
        Path file = resolveKitFile(configRootDir, def.id());
        CommentedConfig cfg = TomlConfigLoader.newOrderedConfig();
        cfg.set(List.of("config_version"), 1);
        cfg.set(List.of("display_name"), def.displayName());
        cfg.set(List.of("category"), def.category());
        cfg.set(List.of("icon"), def.icon());
        cfg.set(List.of("display_order"), def.displayOrder());
        cfg.set(List.of("description"), new ArrayList<>(def.description()));
        cfg.set(List.of("permission"), def.permission());
        cfg.set(List.of("cooldown_seconds"), def.cooldownSeconds());
        cfg.set(List.of("one_time"), def.oneTime());
        cfg.set(List.of("first_join"), def.firstJoin());
        cfg.set(List.of("cost"), def.cost().stripTrailingZeros().toPlainString());
        cfg.set(List.of("currency"), def.currency());
        cfg.set(List.of("require_inventory_space"), def.requireInventorySpace());
        cfg.set(List.of("drop_overflow_items"), def.dropOverflowItems());
        cfg.set(List.of("items"), new ArrayList<>(def.itemsRaw()));
        cfg.set(List.of("commands"), new ArrayList<>(def.commands()));
        cfg.set(List.of("command_descriptions"), new ArrayList<>(def.commandDescriptions()));
        cfg.set(List.of("created_by"), def.createdBy());
        cfg.set(List.of("updated_at_ms"), def.updatedAtMs());
        return TomlConfigLoader.save(file, cfg);
    }

    public static boolean deleteKitFile(Path configRootDir, String kitId) {
        if (configRootDir == null || kitId == null || kitId.isBlank()) {
            return false;
        }
        Path file = resolveKitFile(configRootDir, kitId);
        try {
            return Files.deleteIfExists(file);
        } catch (IOException ex) {
            LOGGER.error("[RareCandyEssentials] Failed deleting kit file '{}': {}", file, ex.getMessage());
            return false;
        }
    }

    public static boolean addOrUpdateCategory(Path configRootDir, KitCategory category) {
        if (configRootDir == null || category == null || category.id().isEmpty()) {
            return false;
        }
        Path baseDir = EssentialsConfig.resolveModDir(configRootDir);
        Path cfgFile = resolveConfigFile(configRootDir);
        CommentedConfig cfg = TomlConfigLoader.load(
                cfgFile,
                "config/" + KITS_CONFIG_FILE,
                TomlConfigLoader.backupsDir(baseDir),
                Set.of("categories")
        );
        CommentedConfig catCfg = TomlConfigLoader.newOrderedConfig();
        catCfg.set(List.of("display_name"), category.displayName());
        catCfg.set(List.of("icon"), category.icon());
        catCfg.set(List.of("order"), category.order());
        catCfg.set(List.of("description"), new ArrayList<>(category.description()));
        catCfg.set(List.of("permission"), category.permission());
        catCfg.set(List.of("hide_locked_kits"), category.hideLockedKits());
        cfg.set(List.of("categories", category.id()), catCfg);
        return TomlConfigLoader.save(cfgFile, cfg);
    }

    public static boolean deleteCategory(Path configRootDir, String categoryId) {
        if (configRootDir == null || categoryId == null || categoryId.isBlank()) {
            return false;
        }
        String normalized = KitCategory.normalizeId(categoryId);
        Path baseDir = EssentialsConfig.resolveModDir(configRootDir);
        Path cfgFile = resolveConfigFile(configRootDir);
        CommentedConfig cfg = TomlConfigLoader.load(
                cfgFile,
                "config/" + KITS_CONFIG_FILE,
                TomlConfigLoader.backupsDir(baseDir),
                Set.of("categories")
        );
        Object catsObj = cfg.get(List.of("categories"));
        if (!(catsObj instanceof CommentedConfig catsCfg) || !catsCfg.contains(List.of(normalized))) {
            return false;
        }
        catsCfg.remove(List.of(normalized));
        return TomlConfigLoader.save(cfgFile, cfg);
    }

    private static List<String> readStringListFromUnmodifiable(UnmodifiableConfig cfg, String key) {
        Object val = cfg.get(key);
        if (!(val instanceof List<?> rawList)) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (Object item : rawList) {
            if (item != null) {
                out.add(String.valueOf(item));
            }
        }
        return Collections.unmodifiableList(out);
    }

    public static BigDecimal parseDecimal(String raw) {
        if (raw == null || raw.isBlank()) {
            return BigDecimal.ZERO;
        }
        try {
            BigDecimal val = new BigDecimal(raw.trim());
            return val.compareTo(BigDecimal.ZERO) > 0 ? val : BigDecimal.ZERO;
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }
}
