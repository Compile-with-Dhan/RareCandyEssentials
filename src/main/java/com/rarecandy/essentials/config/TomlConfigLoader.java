package com.rarecandy.essentials.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableCommentedConfig;
import com.electronwill.nightconfig.core.io.NewlineStyle;
import com.electronwill.nightconfig.core.io.ParsingMode;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.electronwill.nightconfig.toml.TomlParser;
import com.electronwill.nightconfig.toml.TomlWriter;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TomlConfigLoader {

    public static final String DEFAULTS_RESOURCE_PREFIX = "/defaults/rarecandyessentials/";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final TomlParser PARSER = TomlFormat.instance().createParser();

    private TomlConfigLoader() {
    }

    public static Path configDir(Path baseDir) {
        return baseDir.resolve("config");
    }

    public static Path langDir(Path baseDir) {
        return baseDir.resolve("lang");
    }

    public static Path kitsDir(Path baseDir) {
        return baseDir.resolve("kits");
    }

    public static Path dataDir(Path baseDir) {
        return baseDir.resolve("data");
    }

    public static Path dumpsDir(Path baseDir) {
        return baseDir.resolve("dumps");
    }

    public static Path backupsDir(Path baseDir) {
        return baseDir.resolve("backups");
    }

    public static void ensureDirectories(Path baseDir) {
        if (baseDir == null) {
            return;
        }
        try {
            Files.createDirectories(configDir(baseDir));
            Files.createDirectories(langDir(baseDir));
            Files.createDirectories(kitsDir(baseDir));
            Files.createDirectories(dataDir(baseDir));
            Files.createDirectories(dumpsDir(baseDir));
        } catch (IOException ex) {
            LOGGER.error("[RareCandyEssentials] Failed creating base directories in '{}': {}", baseDir, ex.getMessage());
        }
    }

    public static CommentedConfig load(Path targetFile, String relativeResourcePath, Path backupsDir) {
        return load(targetFile, relativeResourcePath, backupsDir, Set.of());
    }

    public static CommentedConfig load(
            Path targetFile,
            String relativeResourcePath,
            Path backupsDir,
            Set<String> skipMergeSections
    ) {
        String resourceText = readDefaultResource(relativeResourcePath);
        CommentedConfig defaults = parseString(resourceText, relativeResourcePath + " (bundled default)");

        if (!Files.exists(targetFile)) {
            if (!resourceText.isEmpty()) {
                writeStringAtomically(targetFile, resourceText);
            } else {
                save(targetFile, defaults);
            }
            return defaults;
        }

        try {
            String userText = Files.readString(targetFile, StandardCharsets.UTF_8);
            if (userText.isBlank()) {
                LOGGER.warn("[RareCandyEssentials] TOML config '{}' was empty; backing up to '{}' and restoring default template.",
                        targetFile, backupsDir);
                backupCorruptFile(targetFile, backupsDir);
                restoreTemplate(targetFile, resourceText, defaults);
                return defaults;
            }
            CommentedConfig loaded = parseString(userText, targetFile.toString());
            boolean changed = mergeMissingDefaults(loaded, defaults, new ArrayList<>(), skipMergeSections);
            if (changed) {
                save(targetFile, loaded);
                LOGGER.info("[RareCandyEssentials] Merged new default keys into '{}'.", targetFile.getFileName());
            }
            return loaded;
        } catch (Exception ex) {
            LOGGER.error("[RareCandyEssentials] Failed to parse TOML config '{}': {}. Backing up to '{}' and restoring default template.",
                    targetFile, ex.getMessage(), backupsDir);
            backupCorruptFile(targetFile, backupsDir);
            restoreTemplate(targetFile, resourceText, defaults);
            return defaults;
        }
    }

    public static boolean save(Path targetFile, CommentedConfig config) {
        if (targetFile == null || config == null) {
            return false;
        }
        try {
            TomlWriter writer = TomlFormat.instance().createWriter();
            writer.setNewline(NewlineStyle.UNIX);
            writer.setIndent("  ");
            writer.setOmitIntermediateLevels(true);
            writer.setWriteTableInlinePredicate(c -> false);
            StringWriter sw = new StringWriter();
            writer.write(config, sw);
            return writeStringAtomically(targetFile, sw.toString());
        } catch (Exception ex) {
            LOGGER.error("[RareCandyEssentials] Failed to save TOML config '{}': {}", targetFile, ex.getMessage());
            return false;
        }
    }

    public static CommentedConfig newOrderedConfig() {
        return TomlFormat.newConfig(LinkedHashMap::new);
    }

    public static CommentedConfig parseString(String tomlText, String label) {
        CommentedConfig config = newOrderedConfig();
        if (tomlText == null || tomlText.isBlank()) {
            return config;
        }
        try (Reader reader = new StringReader(tomlText)) {
            PARSER.parse(reader, config, ParsingMode.REPLACE);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid TOML in " + label + ": " + ex.getMessage(), ex);
        }
        return config;
    }

    public static String readDefaultResource(String fileName) {
        String resourcePath = DEFAULTS_RESOURCE_PREFIX + fileName;
        try (InputStream in = TomlConfigLoader.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                LOGGER.warn("[RareCandyEssentials] Missing bundled default TOML template '{}'.", resourcePath);
                return "";
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException ex) {
            LOGGER.error("[RareCandyEssentials] Failed reading bundled default TOML template '{}': {}", resourcePath, ex.getMessage());
            return "";
        }
    }

    public static Path backupCorruptFile(Path file, Path backupsDir) {
        if (file == null || !Files.exists(file)) {
            return null;
        }
        Path targetDir = backupsDir != null ? backupsDir : file.getParent();
        String backupName = file.getFileName().toString() + ".corrupt-" + System.currentTimeMillis() + ".bak";
        try {
            if (targetDir != null) {
                Files.createDirectories(targetDir);
            }
            Path backupPath = targetDir != null ? targetDir.resolve(backupName) : file.resolveSibling(backupName);
            return Files.move(file, backupPath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            LOGGER.warn("[RareCandyEssentials] Failed to back up corrupt TOML file '{}': {}", file, ex.getMessage());
            return null;
        }
    }

    private static void restoreTemplate(Path targetFile, String resourceText, CommentedConfig defaults) {
        if (!resourceText.isEmpty()) {
            writeStringAtomically(targetFile, resourceText);
        } else {
            save(targetFile, defaults);
        }
    }

    private static boolean mergeMissingDefaults(
            CommentedConfig target,
            UnmodifiableCommentedConfig defaults,
            List<String> prefix,
            Set<String> skipMergeSections
    ) {
        boolean changed = false;
        for (UnmodifiableCommentedConfig.Entry entry : defaults.entrySet()) {
            String key = entry.getKey();
            List<String> path = new ArrayList<>(prefix);
            path.add(key);
            Object defaultValue = entry.getValue();
            String joinedPath = String.join(".", path);

            if (!target.contains(path)) {
                if (defaultValue instanceof UnmodifiableCommentedConfig subDefault) {
                    CommentedConfig subCopy = newOrderedConfig();
                    copyDeep(subDefault, subCopy);
                    target.set(path, subCopy);
                } else if (defaultValue instanceof List<?> list) {
                    target.set(path, new ArrayList<>(list));
                } else {
                    target.set(path, defaultValue);
                }
                if (entry.getComment() != null && !target.containsComment(path)) {
                    target.setComment(path, entry.getComment());
                }
                changed = true;
            } else if (defaultValue instanceof UnmodifiableCommentedConfig subDefault
                    && !skipMergeSections.contains(joinedPath)) {
                Object existing = target.get(path);
                if (existing instanceof CommentedConfig existingSub) {
                    if (mergeMissingDefaults(existingSub, subDefault, List.of(), prefixSkipSet(skipMergeSections, joinedPath))) {
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }

    private static Set<String> prefixSkipSet(Set<String> full, String parentPath) {
        if (full.isEmpty()) {
            return Set.of();
        }
        String prefix = parentPath + ".";
        List<String> matches = new ArrayList<>();
        for (String item : full) {
            if (item.startsWith(prefix)) {
                matches.add(item.substring(prefix.length()));
            }
        }
        return matches.isEmpty() ? Set.of() : Set.copyOf(matches);
    }

    private static void copyDeep(UnmodifiableCommentedConfig src, CommentedConfig dst) {
        for (UnmodifiableCommentedConfig.Entry entry : src.entrySet()) {
            String key = entry.getKey();
            List<String> single = List.of(key);
            Object value = entry.getValue();
            if (value instanceof UnmodifiableCommentedConfig subSrc) {
                CommentedConfig subDst = newOrderedConfig();
                copyDeep(subSrc, subDst);
                dst.set(single, subDst);
            } else if (value instanceof List<?> list) {
                dst.set(single, new ArrayList<>(list));
            } else {
                dst.set(single, value);
            }
            if (entry.getComment() != null) {
                dst.setComment(single, entry.getComment());
            }
        }
    }

    public static boolean writeStringAtomically(Path file, String content) {
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path temp = file.resolveSibling(file.getFileName().toString() + ".tmp");
            Files.writeString(temp, content, StandardCharsets.UTF_8);
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException ex) {
            LOGGER.error("[RareCandyEssentials] Failed to write file '{}': {}", file, ex.getMessage());
            return false;
        }
    }

    public static boolean getBool(CommentedConfig cfg, List<String> path, boolean fallback) {
        Object val = cfg != null ? cfg.get(path) : null;
        return val instanceof Boolean b ? b : fallback;
    }

    public static int getInt(CommentedConfig cfg, List<String> path, int fallback) {
        Object val = cfg != null ? cfg.get(path) : null;
        return val instanceof Number n ? n.intValue() : fallback;
    }

    public static long getLong(CommentedConfig cfg, List<String> path, long fallback) {
        Object val = cfg != null ? cfg.get(path) : null;
        return val instanceof Number n ? n.longValue() : fallback;
    }

    public static double getDouble(CommentedConfig cfg, List<String> path, double fallback) {
        Object val = cfg != null ? cfg.get(path) : null;
        return val instanceof Number n ? n.doubleValue() : fallback;
    }

    public static String getString(CommentedConfig cfg, List<String> path, String fallback) {
        Object val = cfg != null ? cfg.get(path) : null;
        return val instanceof String s ? s : (val != null ? String.valueOf(val) : fallback);
    }

    public static List<String> getStringList(CommentedConfig cfg, List<String> path, List<String> fallback) {
        Object val = cfg != null ? cfg.get(path) : null;
        if (!(val instanceof List<?> rawList)) {
            return fallback;
        }
        List<String> out = new ArrayList<>();
        for (Object item : rawList) {
            if (item != null) {
                out.add(String.valueOf(item));
            }
        }
        return Collections.unmodifiableList(out);
    }

    public static Map<String, String> getStringMap(CommentedConfig cfg, List<String> path, Map<String, String> fallback) {
        Object val = cfg != null ? cfg.get(path) : null;
        if (!(val instanceof com.electronwill.nightconfig.core.UnmodifiableConfig sub)) {
            return fallback;
        }
        Map<String, String> out = new LinkedHashMap<>();
        for (com.electronwill.nightconfig.core.UnmodifiableConfig.Entry entry : sub.entrySet()) {
            Object value = entry.getValue();
            if (value != null) {
                out.put(entry.getKey(), String.valueOf(value));
            }
        }
        return out;
    }

    public static Map<String, Long> getLongMap(CommentedConfig cfg, List<String> path, Map<String, Long> fallback) {
        Object val = cfg != null ? cfg.get(path) : null;
        if (!(val instanceof com.electronwill.nightconfig.core.UnmodifiableConfig sub)) {
            return fallback;
        }
        Map<String, Long> out = new LinkedHashMap<>();
        for (com.electronwill.nightconfig.core.UnmodifiableConfig.Entry entry : sub.entrySet()) {
            if (entry.getValue() instanceof Number n) {
                out.put(entry.getKey(), n.longValue());
            }
        }
        return out;
    }

    public static Map<String, Boolean> getBooleanMap(CommentedConfig cfg, List<String> path, Map<String, Boolean> fallback) {
        Object val = cfg != null ? cfg.get(path) : null;
        if (!(val instanceof com.electronwill.nightconfig.core.UnmodifiableConfig sub)) {
            return fallback;
        }
        Map<String, Boolean> out = new LinkedHashMap<>(fallback);
        for (com.electronwill.nightconfig.core.UnmodifiableConfig.Entry entry : sub.entrySet()) {
            if (entry.getValue() instanceof Boolean b) {
                out.put(entry.getKey(), b);
            }
        }
        return out;
    }
}
