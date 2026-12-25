package com.rarecandy.essentials.customcmd;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.TomlConfigLoader;
import org.slf4j.Logger;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

public final class CustomCommandConfig {

    public static final String FILE_NAME = "custom_commands.toml";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final AtomicReference<Snapshot> SNAPSHOT = new AtomicReference<>(Snapshot.defaults());

    public enum RunAs {
        CONSOLE,
        PLAYER;

        public static RunAs parse(String raw) {
            if (raw != null && raw.trim().equalsIgnoreCase("PLAYER")) {
                return PLAYER;
            }
            return CONSOLE;
        }
    }

    public record CustomCommandDef(
            String name,
            boolean enabled,
            List<String> aliases,
            String permission,
            RunAs runAs,
            long cooldownSeconds,
            BigDecimal cost,
            String currency,
            boolean blockInBattle,
            boolean allowSelectors,
            boolean forwardOutput,
            List<String> args,
            List<String> execute,
            String successMessage
    ) {
        public CustomCommandDef {
            name = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
            aliases = aliases == null ? List.of() : List.copyOf(aliases);
            permission = (permission == null || permission.isBlank())
                    ? "rarecandyessentials.custom." + name
                    : permission.trim();
            runAs = runAs == null ? RunAs.CONSOLE : runAs;
            cooldownSeconds = Math.max(0L, cooldownSeconds);
            cost = (cost == null || cost.compareTo(BigDecimal.ZERO) < 0) ? BigDecimal.ZERO : cost;
            currency = (currency == null || currency.isBlank()) ? "dollars" : currency.trim().toLowerCase(Locale.ROOT);
            args = args == null ? List.of() : List.copyOf(args);
            execute = execute == null ? List.of() : List.copyOf(execute);
            successMessage = successMessage == null ? "" : successMessage;
        }

        public boolean hasCost() {
            return cost.compareTo(BigDecimal.ZERO) > 0;
        }
    }

    public record Snapshot(
            boolean enabled,
            boolean auditConsoleExecutions,
            Map<String, CustomCommandDef> commands
    ) {
        public static Snapshot defaults() {
            return new Snapshot(true, true, Map.of());
        }
    }

    private CustomCommandConfig() {
    }

    public static Snapshot get() {
        return SNAPSHOT.get();
    }

    public static void setForTesting(Snapshot snapshot) {
        SNAPSHOT.set(snapshot != null ? snapshot : Snapshot.defaults());
    }

    public static Path resolveFile(Path configRootDir) {
        Path baseDir = EssentialsConfig.resolveModDir(configRootDir);
        return TomlConfigLoader.configDir(baseDir).resolve(FILE_NAME);
    }

    public static Snapshot load(Path configRootDir) {
        Path baseDir = EssentialsConfig.resolveModDir(configRootDir);
        TomlConfigLoader.ensureDirectories(baseDir);
        Path file = resolveFile(configRootDir);
        CommentedConfig cfg = TomlConfigLoader.load(
                file,
                "config/" + FILE_NAME,
                TomlConfigLoader.backupsDir(baseDir),
                Set.of("commands")
        );
        boolean enabled = TomlConfigLoader.getBool(cfg, List.of("settings", "enabled"), true);
        boolean audit = TomlConfigLoader.getBool(cfg, List.of("settings", "audit_console_executions"), true);
        Map<String, CustomCommandDef> commands = new LinkedHashMap<>();

        Object cmdsObj = cfg != null ? cfg.get(List.of("commands")) : null;
        if (cmdsObj instanceof UnmodifiableConfig cmdsCfg) {
            for (UnmodifiableConfig.Entry entry : cmdsCfg.entrySet()) {
                String rawName = entry.getKey();
                if (!CustomCommandValidator.isValidCommandName(rawName)) {
                    LOGGER.warn("[RareCandyEssentials] Skipping invalid custom command name '{}'.", rawName);
                    continue;
                }
                if (!(entry.getValue() instanceof UnmodifiableConfig sub)) {
                    continue;
                }
                String name = rawName.trim().toLowerCase(Locale.ROOT);
                boolean cmdEnabled = sub.get("enabled") instanceof Boolean b && b;
                List<String> aliases = readStringList(sub, "aliases");
                String permission = sub.get("permission") instanceof String s ? s : "rarecandyessentials.custom." + name;
                RunAs runAs = RunAs.parse(sub.get("run_as") instanceof String s ? s : "CONSOLE");
                long cooldown = sub.get("cooldown_seconds") instanceof Number n ? n.longValue() : 0L;
                Object rawCostVal = sub.get("cost");
                BigDecimal cost = parseDecimal(rawCostVal != null ? String.valueOf(rawCostVal) : "0");
                String currency = sub.get("currency") instanceof String s ? s : "dollars";
                boolean blockInBattle = sub.get("block_in_battle") instanceof Boolean b && b;
                boolean allowSelectors = sub.get("allow_selectors") instanceof Boolean b && b;
                boolean forwardOutput = sub.get("forward_output") instanceof Boolean b && b;
                List<String> args = readStringList(sub, "args");
                List<String> execute = readStringList(sub, "execute");
                String successMessage = sub.get("success_message") instanceof String s ? s : "";

                commands.put(name, new CustomCommandDef(
                        name, cmdEnabled, aliases, permission, runAs, cooldown, cost, currency,
                        blockInBattle, allowSelectors, forwardOutput, args, execute, successMessage
                ));
            }
        }

        Snapshot snapshot = new Snapshot(enabled, audit, Collections.unmodifiableMap(commands));
        SNAPSHOT.set(snapshot);
        return snapshot;
    }

    private static List<String> readStringList(UnmodifiableConfig cfg, String key) {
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
        return List.copyOf(out);
    }

    private static BigDecimal parseDecimal(String raw) {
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
