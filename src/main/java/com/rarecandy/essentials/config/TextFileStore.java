package com.rarecandy.essentials.config;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

public final class TextFileStore {

    private static final Logger LOGGER = LogUtils.getLogger();
    public static final String MOTD_FILE = "motd.txt";
    public static final String RULES_FILE = "rules.txt";
    public static final String INFO_FILE = "info.txt";
    public static final String CUSTOM_TEXT_DIR = "customtext";

    private static final List<String> DEFAULT_MOTD = List.of(
            "<#33CCFF>Welcome to the server, &f{player}<#33CCFF>!",
            "&7Online: &f{online}&7/&f{max_players} &7| World: &f{world}",
            "&7Type &e/rules &7for rules or &e/ehelp &7for commands."
    );

    private static final List<String> DEFAULT_RULES = List.of(
            "<#33CCFF>--- Server Rules ---",
            "&71. Respect all players and staff.",
            "&72. No exploits, duping, or unfair automation.",
            "&73. Follow all trading and economy guidelines."
    );

    private static final List<String> DEFAULT_INFO = List.of(
            "<#33CCFF>--- Server Info ---",
            "&7Powered by &fRareCandyEssentials &7on NeoForge 1.21.1.",
            "&7Current world: &f{world} &7| Players online: &f{online}&7/&f{max_players}",
            "&7Use &e/ehelp &7to browse available commands."
    );

    private static final List<String> DEFAULT_CUSTOM_GUIDE = List.of(
            "<#33CCFF>--- Getting Started ---",
            "&7Use &e/spawn &7to return to spawn at any time.",
            "&7Use &e/rules &7and &e/motd &7for server info."
    );

    private static final AtomicReference<TextSnapshot> SNAPSHOT = new AtomicReference<>(
            new TextSnapshot(DEFAULT_MOTD, DEFAULT_RULES, DEFAULT_INFO, Map.of("guide", DEFAULT_CUSTOM_GUIDE))
    );

    private TextFileStore() {
    }

    public static TextSnapshot get() {
        return SNAPSHOT.get();
    }

    public static TextSnapshot load(Path configRootDir) {
        Path modDir = EssentialsConfig.resolveModDir(configRootDir);
        try {
            Files.createDirectories(modDir);
            Files.createDirectories(modDir.resolve(CUSTOM_TEXT_DIR));
        } catch (IOException ex) {
            LOGGER.error("[RareCandyEssentials] Failed to create text store directories in '{}': {}", modDir, ex.getMessage());
        }

        List<String> motd = loadOrCreateFile(modDir.resolve(MOTD_FILE), DEFAULT_MOTD);
        List<String> rules = loadOrCreateFile(modDir.resolve(RULES_FILE), DEFAULT_RULES);
        List<String> info = loadOrCreateFile(modDir.resolve(INFO_FILE), DEFAULT_INFO);

        Path customDir = modDir.resolve(CUSTOM_TEXT_DIR);
        Path defaultGuide = customDir.resolve("guide.txt");
        if (!Files.exists(defaultGuide)) {
            writeLines(defaultGuide, DEFAULT_CUSTOM_GUIDE);
        }

        Map<String, List<String>> customPages = new LinkedHashMap<>();
        if (Files.isDirectory(customDir)) {
            try (Stream<Path> stream = Files.list(customDir)) {
                List<Path> files = stream
                        .filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".txt"))
                        .sorted()
                        .toList();
                for (Path file : files) {
                    String fileName = file.getFileName().toString();
                    String key = fileName.substring(0, fileName.length() - 4).toLowerCase(Locale.ROOT);
                    customPages.put(key, readLines(file, List.of()));
                }
            } catch (IOException ex) {
                LOGGER.error("[RareCandyEssentials] Failed to scan custom text directory '{}': {}", customDir, ex.getMessage());
            }
        }

        TextSnapshot snapshot = new TextSnapshot(motd, rules, info, customPages);
        SNAPSHOT.set(snapshot);
        return snapshot;
    }

    public static String applyPlaceholders(String line, String playerName, int online, int maxPlayers, String worldName) {
        String out = line != null ? line : "";
        out = out.replace("{player}", playerName != null ? playerName : "Console");
        out = out.replace("{online}", String.valueOf(Math.max(0, online)));
        out = out.replace("{max_players}", String.valueOf(Math.max(0, maxPlayers)));
        out = out.replace("{world}", worldName != null ? worldName : "unknown");
        return out;
    }

    public static <T> PageResult<T> paginate(List<T> items, int requestedPage, int pageSize) {
        List<T> safeItems = items != null ? items : List.of();
        int safeSize = Math.max(1, pageSize);
        int totalPages = Math.max(1, (int) Math.ceil((double) safeItems.size() / (double) safeSize));
        int currentPage = Math.max(1, Math.min(totalPages, requestedPage));
        int fromIndex = (currentPage - 1) * safeSize;
        int toIndex = Math.min(safeItems.size(), fromIndex + safeSize);
        List<T> slice = fromIndex < safeItems.size()
                ? Collections.unmodifiableList(new ArrayList<>(safeItems.subList(fromIndex, toIndex)))
                : List.of();
        return new PageResult<>(slice, currentPage, totalPages, safeItems.size());
    }

    public static boolean isSafePageKey(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        String trimmed = key.trim();
        return !trimmed.contains("..") && !trimmed.contains("/") && !trimmed.contains("\\");
    }

    private static List<String> loadOrCreateFile(Path file, List<String> defaults) {
        if (!Files.exists(file)) {
            writeLines(file, defaults);
            return List.copyOf(defaults);
        }
        return readLines(file, defaults);
    }

    private static List<String> readLines(Path file, List<String> fallback) {
        try {
            return Collections.unmodifiableList(Files.readAllLines(file, StandardCharsets.UTF_8));
        } catch (IOException ex) {
            LOGGER.error("[RareCandyEssentials] Failed to read text file '{}': {}", file, ex.getMessage());
            return List.copyOf(fallback);
        }
    }

    private static void writeLines(Path file, List<String> lines) {
        try {
            Path parent = file.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            LOGGER.error("[RareCandyEssentials] Failed to write default text file '{}': {}", file, ex.getMessage());
        }
    }

    public record PageResult<T>(List<T> items, int page, int totalPages, int totalItems) {
    }

    public record TextSnapshot(
            List<String> motd,
            List<String> rules,
            List<String> info,
            Map<String, List<String>> customPages
    ) {
        public TextSnapshot {
            motd = motd != null ? List.copyOf(motd) : List.of();
            rules = rules != null ? List.copyOf(rules) : List.of();
            info = info != null ? List.copyOf(info) : List.of();
            Map<String, List<String>> copy = new LinkedHashMap<>();
            if (customPages != null) {
                for (Map.Entry<String, List<String>> entry : customPages.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() != null) {
                        copy.put(entry.getKey().toLowerCase(Locale.ROOT), List.copyOf(entry.getValue()));
                    }
                }
            }
            customPages = Collections.unmodifiableMap(copy);
        }

        public List<String> getCustomPage(String key) {
            if (!isSafePageKey(key)) {
                return null;
            }
            return customPages.get(key.trim().toLowerCase(Locale.ROOT));
        }

        public Set<String> customPageNames() {
            return customPages.keySet();
        }
    }
}
