package com.rarecandy.essentials.config;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public final class LocaleConfig {

    public static final String LOCALE_FILE_NAME = "messages.json";

    private static final AtomicReference<LocaleSnapshot> SNAPSHOT = new AtomicReference<>(LocaleSnapshot.defaults());

    private LocaleConfig() {
    }

    public static LocaleSnapshot get() {
        return SNAPSHOT.get();
    }

    public static LocaleSnapshot load(Path configRootDir) {
        Path file = resolveLocaleFile(configRootDir);
        RawLocale raw = SafeJsonConfigLoader.loadOrCreate(file, RawLocale.class, RawLocale::defaults);
        LocaleSnapshot snapshot = LocaleSnapshot.fromRaw(raw);
        SNAPSHOT.set(snapshot);
        return snapshot;
    }

    public static Path resolveLocaleFile(Path configRootDir) {
        return EssentialsConfig.resolveModDir(configRootDir).resolve(LOCALE_FILE_NAME);
    }

    public static String render(String template, Map<String, String> placeholders) {
        String out = template != null ? template : "";
        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                String value = entry.getValue() != null ? entry.getValue() : "";
                out = out.replace("{" + entry.getKey() + "}", value);
            }
        }
        return out;
    }

    public static String withPrefix(LocaleSnapshot locale, String body) {
        String prefix = locale != null && locale.prefix() != null ? locale.prefix() : "";
        return prefix + (body != null ? body : "");
    }

    public static class RawLocale {
        public String prefix;
        public String playerOnly;
        public String reloadSuccess;
        public String reloadPartialFailure;
        public String moduleListHeader;
        public String moduleListEntry;
        public String moduleUpdated;
        public String moduleCoreLocked;
        public String moduleUnknown;
        public String debugUpdated;
        public String spawnSet;
        public String spawnTeleportSelf;
        public String spawnTeleportOtherSender;
        public String spawnTeleportOtherTarget;
        public String spawnNotSet;
        public String spawnWorldMissing;
        public String firstJoinBroadcast;
        public String helpHeader;
        public String helpEntry;
        public String helpFooter;
        public String customTextNotFound;
        public String unknownPlayer;
        public String infoHeader;

        public static RawLocale defaults() {
            LocaleSnapshot d = LocaleSnapshot.defaults();
            RawLocale raw = new RawLocale();
            raw.prefix = d.prefix();
            raw.playerOnly = d.playerOnly();
            raw.reloadSuccess = d.reloadSuccess();
            raw.reloadPartialFailure = d.reloadPartialFailure();
            raw.moduleListHeader = d.moduleListHeader();
            raw.moduleListEntry = d.moduleListEntry();
            raw.moduleUpdated = d.moduleUpdated();
            raw.moduleCoreLocked = d.moduleCoreLocked();
            raw.moduleUnknown = d.moduleUnknown();
            raw.debugUpdated = d.debugUpdated();
            raw.spawnSet = d.spawnSet();
            raw.spawnTeleportSelf = d.spawnTeleportSelf();
            raw.spawnTeleportOtherSender = d.spawnTeleportOtherSender();
            raw.spawnTeleportOtherTarget = d.spawnTeleportOtherTarget();
            raw.spawnNotSet = d.spawnNotSet();
            raw.spawnWorldMissing = d.spawnWorldMissing();
            raw.firstJoinBroadcast = d.firstJoinBroadcast();
            raw.helpHeader = d.helpHeader();
            raw.helpEntry = d.helpEntry();
            raw.helpFooter = d.helpFooter();
            raw.customTextNotFound = d.customTextNotFound();
            raw.unknownPlayer = d.unknownPlayer();
            raw.infoHeader = d.infoHeader();
            return raw;
        }
    }

    public record LocaleSnapshot(
            String prefix,
            String playerOnly,
            String reloadSuccess,
            String reloadPartialFailure,
            String moduleListHeader,
            String moduleListEntry,
            String moduleUpdated,
            String moduleCoreLocked,
            String moduleUnknown,
            String debugUpdated,
            String spawnSet,
            String spawnTeleportSelf,
            String spawnTeleportOtherSender,
            String spawnTeleportOtherTarget,
            String spawnNotSet,
            String spawnWorldMissing,
            String firstJoinBroadcast,
            String helpHeader,
            String helpEntry,
            String helpFooter,
            String customTextNotFound,
            String unknownPlayer,
            String infoHeader
    ) {
        public static LocaleSnapshot defaults() {
            return new LocaleSnapshot(
                    "<#33CCFF>[Ess] &r",
                    "&cOnly players can run this command.",
                    "&aReloaded config, locale, text files, and {spawns} spawn(s).",
                    "&eReload completed with warnings: &f{issues}",
                    "<#33CCFF>--- RareCandyEssentials Modules ---",
                    "&7 - &f{module}: {state}",
                    "&aModule &f{module} &aset to &f{state}&a. Restart server to sync command registration.",
                    "&cThe core module cannot be disabled.",
                    "&cUnknown module '&f{module}&c'. Use /ess module list.",
                    "&aDebug logging set to &f{state}&a.",
                    "&aSet spawn group &f{group} &aat &f{world} ({x}, {y}, {z})&a.",
                    "&aTeleported to spawn (&f{group}&a).",
                    "&aTeleported &f{player} &ato spawn (&f{group}&a).",
                    "&aYou were teleported to spawn (&f{group}&a).",
                    "&cNo spawn is configured for group '&f{group}&c' or 'default'.",
                    "&cSpawn world '&f{world}&c' is not loaded.",
                    "<#FFCC00>Welcome &f{player} <#FFCC00>to the server for the first time!",
                    "<#33CCFF>--- Help (Page {page}/{pages}) ---",
                    "&e{command} &7- &f{description}",
                    "&7Use /ehelp <page> to view more commands.",
                    "&cCustom text page '&f{page}&c' was not found.",
                    "&cPlayer '&f{player}&c' is not online.",
                    "<#33CCFF>--- RareCandyEssentials Info ---"
            );
        }

        public static LocaleSnapshot fromRaw(RawLocale raw) {
            LocaleSnapshot d = defaults();
            if (raw == null) {
                return d;
            }
            return new LocaleSnapshot(
                    nonNull(raw.prefix, d.prefix),
                    nonBlank(raw.playerOnly, d.playerOnly),
                    nonBlank(raw.reloadSuccess, d.reloadSuccess),
                    nonBlank(raw.reloadPartialFailure, d.reloadPartialFailure),
                    nonBlank(raw.moduleListHeader, d.moduleListHeader),
                    nonBlank(raw.moduleListEntry, d.moduleListEntry),
                    nonBlank(raw.moduleUpdated, d.moduleUpdated),
                    nonBlank(raw.moduleCoreLocked, d.moduleCoreLocked),
                    nonBlank(raw.moduleUnknown, d.moduleUnknown),
                    nonBlank(raw.debugUpdated, d.debugUpdated),
                    nonBlank(raw.spawnSet, d.spawnSet),
                    nonBlank(raw.spawnTeleportSelf, d.spawnTeleportSelf),
                    nonBlank(raw.spawnTeleportOtherSender, d.spawnTeleportOtherSender),
                    nonBlank(raw.spawnTeleportOtherTarget, d.spawnTeleportOtherTarget),
                    nonBlank(raw.spawnNotSet, d.spawnNotSet),
                    nonBlank(raw.spawnWorldMissing, d.spawnWorldMissing),
                    nonBlank(raw.firstJoinBroadcast, d.firstJoinBroadcast),
                    nonBlank(raw.helpHeader, d.helpHeader),
                    nonBlank(raw.helpEntry, d.helpEntry),
                    nonBlank(raw.helpFooter, d.helpFooter),
                    nonBlank(raw.customTextNotFound, d.customTextNotFound),
                    nonBlank(raw.unknownPlayer, d.unknownPlayer),
                    nonBlank(raw.infoHeader, d.infoHeader)
            );
        }

        private static String nonNull(String value, String fallback) {
            return value != null ? value : fallback;
        }

        private static String nonBlank(String value, String fallback) {
            return (value != null && !value.isBlank()) ? value : fallback;
        }
    }
}
