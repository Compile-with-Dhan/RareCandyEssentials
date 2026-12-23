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
        public String teleportWarmupStart;
        public String teleportWarmupTick;
        public String teleportCancelledMove;
        public String teleportCancelledDamage;
        public String teleportCancelledOther;
        public String teleportCooldown;
        public String teleportBlockedBattle;
        public String teleportUnsafe;
        public String homeSet;
        public String homeDeleted;
        public String homeLimitReached;
        public String homeNotFound;
        public String homeInvalidName;
        public String homeListHeader;
        public String homeListEmpty;
        public String homeListEntry;
        public String homeTeleport;
        public String warpSet;
        public String warpDeleted;
        public String warpNotFound;
        public String warpInvalidName;
        public String warpNoPermission;
        public String warpListHeader;
        public String warpListEmpty;
        public String warpListEntry;
        public String warpTeleportSelf;
        public String warpTeleportOtherSender;
        public String warpTeleportOtherTarget;
        public String backEmpty;
        public String backTeleport;
        public String backDeathSaved;
        public String tpaSent;
        public String tpahereSent;
        public String tpaReceived;
        public String tpahereReceived;
        public String tpaButtonAccept;
        public String tpaButtonDeny;
        public String tpaAcceptedSender;
        public String tpaAcceptedTarget;
        public String tpaDeniedSender;
        public String tpaDeniedTarget;
        public String tpaCancelled;
        public String tpaExpired;
        public String tpaNonePending;
        public String tpaSelf;
        public String tpaToggleOn;
        public String tpaToggleOff;
        public String tpaTargetToggled;
        public String tpaAutoOn;
        public String tpaAutoOff;
        public String tpaAutoAccepted;
        public String tpSelf;
        public String tpOther;
        public String tpPos;
        public String tpAll;
        public String navSuccess;
        public String navNoSpot;
        public String navNoWall;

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
            raw.teleportWarmupStart = d.teleportWarmupStart();
            raw.teleportWarmupTick = d.teleportWarmupTick();
            raw.teleportCancelledMove = d.teleportCancelledMove();
            raw.teleportCancelledDamage = d.teleportCancelledDamage();
            raw.teleportCancelledOther = d.teleportCancelledOther();
            raw.teleportCooldown = d.teleportCooldown();
            raw.teleportBlockedBattle = d.teleportBlockedBattle();
            raw.teleportUnsafe = d.teleportUnsafe();
            raw.homeSet = d.homeSet();
            raw.homeDeleted = d.homeDeleted();
            raw.homeLimitReached = d.homeLimitReached();
            raw.homeNotFound = d.homeNotFound();
            raw.homeInvalidName = d.homeInvalidName();
            raw.homeListHeader = d.homeListHeader();
            raw.homeListEmpty = d.homeListEmpty();
            raw.homeListEntry = d.homeListEntry();
            raw.homeTeleport = d.homeTeleport();
            raw.warpSet = d.warpSet();
            raw.warpDeleted = d.warpDeleted();
            raw.warpNotFound = d.warpNotFound();
            raw.warpInvalidName = d.warpInvalidName();
            raw.warpNoPermission = d.warpNoPermission();
            raw.warpListHeader = d.warpListHeader();
            raw.warpListEmpty = d.warpListEmpty();
            raw.warpListEntry = d.warpListEntry();
            raw.warpTeleportSelf = d.warpTeleportSelf();
            raw.warpTeleportOtherSender = d.warpTeleportOtherSender();
            raw.warpTeleportOtherTarget = d.warpTeleportOtherTarget();
            raw.backEmpty = d.backEmpty();
            raw.backTeleport = d.backTeleport();
            raw.backDeathSaved = d.backDeathSaved();
            raw.tpaSent = d.tpaSent();
            raw.tpahereSent = d.tpahereSent();
            raw.tpaReceived = d.tpaReceived();
            raw.tpahereReceived = d.tpahereReceived();
            raw.tpaButtonAccept = d.tpaButtonAccept();
            raw.tpaButtonDeny = d.tpaButtonDeny();
            raw.tpaAcceptedSender = d.tpaAcceptedSender();
            raw.tpaAcceptedTarget = d.tpaAcceptedTarget();
            raw.tpaDeniedSender = d.tpaDeniedSender();
            raw.tpaDeniedTarget = d.tpaDeniedTarget();
            raw.tpaCancelled = d.tpaCancelled();
            raw.tpaExpired = d.tpaExpired();
            raw.tpaNonePending = d.tpaNonePending();
            raw.tpaSelf = d.tpaSelf();
            raw.tpaToggleOn = d.tpaToggleOn();
            raw.tpaToggleOff = d.tpaToggleOff();
            raw.tpaTargetToggled = d.tpaTargetToggled();
            raw.tpaAutoOn = d.tpaAutoOn();
            raw.tpaAutoOff = d.tpaAutoOff();
            raw.tpaAutoAccepted = d.tpaAutoAccepted();
            raw.tpSelf = d.tpSelf();
            raw.tpOther = d.tpOther();
            raw.tpPos = d.tpPos();
            raw.tpAll = d.tpAll();
            raw.navSuccess = d.navSuccess();
            raw.navNoSpot = d.navNoSpot();
            raw.navNoWall = d.navNoWall();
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
            String infoHeader,
            String teleportWarmupStart,
            String teleportWarmupTick,
            String teleportCancelledMove,
            String teleportCancelledDamage,
            String teleportCancelledOther,
            String teleportCooldown,
            String teleportBlockedBattle,
            String teleportUnsafe,
            String homeSet,
            String homeDeleted,
            String homeLimitReached,
            String homeNotFound,
            String homeInvalidName,
            String homeListHeader,
            String homeListEmpty,
            String homeListEntry,
            String homeTeleport,
            String warpSet,
            String warpDeleted,
            String warpNotFound,
            String warpInvalidName,
            String warpNoPermission,
            String warpListHeader,
            String warpListEmpty,
            String warpListEntry,
            String warpTeleportSelf,
            String warpTeleportOtherSender,
            String warpTeleportOtherTarget,
            String backEmpty,
            String backTeleport,
            String backDeathSaved,
            String tpaSent,
            String tpahereSent,
            String tpaReceived,
            String tpahereReceived,
            String tpaButtonAccept,
            String tpaButtonDeny,
            String tpaAcceptedSender,
            String tpaAcceptedTarget,
            String tpaDeniedSender,
            String tpaDeniedTarget,
            String tpaCancelled,
            String tpaExpired,
            String tpaNonePending,
            String tpaSelf,
            String tpaToggleOn,
            String tpaToggleOff,
            String tpaTargetToggled,
            String tpaAutoOn,
            String tpaAutoOff,
            String tpaAutoAccepted,
            String tpSelf,
            String tpOther,
            String tpPos,
            String tpAll,
            String navSuccess,
            String navNoSpot,
            String navNoWall
    ) {
        public static LocaleSnapshot defaults() {
            return new LocaleSnapshot(
                    "<#33CCFF>[Ess] &r",
                    "&cOnly players can run this command.",
                    "&aReloaded config, locale, text files, {spawns} spawn(s), and {warps} warp(s).",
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
                    "<#33CCFF>--- RareCandyEssentials Info ---",
                    "&eTeleporting in &f{seconds}s&e. Do not move or take damage.",
                    "&7Teleporting in &f{seconds}s&7...",
                    "&cTeleport cancelled because you moved.",
                    "&cTeleport cancelled because you took damage.",
                    "&cTeleport cancelled.",
                    "&cYou must wait &f{remaining} &cbefore teleporting again.",
                    "&cYou cannot teleport while in a Pokemon battle.",
                    "&cNo safe landing location was found near the destination.",
                    "&aHome '&f{name}&a' set ({count}/{max}).",
                    "&aDeleted home '&f{name}&a'.",
                    "&cHome limit reached (&f{count}/{max}&c).",
                    "&cHome '&f{name}&c' was not found.",
                    "&cInvalid home name '&f{name}&c'. Use 1-32 letters, numbers, '_' or '-'.",
                    "<#33CCFF>--- Homes for {player} ({count}) ---",
                    "&7No homes set.",
                    "&f{name} &7({world} {x}, {y}, {z})",
                    "&aTeleported to home '&f{name}&a'.",
                    "&aWarp '&f{name}&a' set at &f{world} ({x}, {y}, {z})&a.",
                    "&aDeleted warp '&f{name}&a'.",
                    "&cWarp '&f{name}&c' was not found.",
                    "&cInvalid warp name '&f{name}&c'. Use 1-32 letters, numbers, '_' or '-'.",
                    "&cYou do not have permission to use warp '&f{name}&c'.",
                    "<#33CCFF>--- Warps ({count}) ---",
                    "&7No warps configured.",
                    "&e{name}",
                    "&aTeleported to warp '&f{name}&a'.",
                    "&aTeleported &f{player} &ato warp '&f{name}&a'.",
                    "&aYou were teleported to warp '&f{name}&a'.",
                    "&cYou have no previous location to return to.",
                    "&aReturned to your previous location.",
                    "&7Use &e/back &7to return to your death location.",
                    "&aSent teleport request to &f{player}&a. Expires in &f{seconds}s&a.",
                    "&aSent teleport-here request to &f{player}&a. Expires in &f{seconds}s&a.",
                    "&e{player} &7wants to teleport to you. ",
                    "&e{player} &7wants you to teleport to them. ",
                    "&a[Accept]",
                    "&c[Deny]",
                    "&aTeleport request from &f{player} &aaccepted.",
                    "&a{player} &aaccepted your teleport request.",
                    "&eDenied teleport request from &f{player}&e.",
                    "&c{player} &cdenied your teleport request.",
                    "&eCancelled your pending teleport request to &f{player}&e.",
                    "&cTeleport request expired.",
                    "&cNo pending teleport request found.",
                    "&cYou cannot send a teleport request to yourself.",
                    "&eIncoming teleport requests: &cblocked&e.",
                    "&eIncoming teleport requests: &aallowed&e.",
                    "&c{player} is currently blocking teleport requests.",
                    "&eAuto-accept teleport requests: &aenabled&e.",
                    "&eAuto-accept teleport requests: &cdisabled&e.",
                    "&aAuto-accepted teleport request from &f{player}&a.",
                    "&aTeleported to &f{target}&a.",
                    "&aTeleported &f{player} &ato &f{target}&a.",
                    "&aTeleported to &f{world} ({x}, {y}, {z})&a.",
                    "&aTeleported &f{count} &aplayer(s) to &f{target}&a.",
                    "&aMoved to &f{world} ({x}, {y}, {z})&a.",
                    "&cNo safe destination found.",
                    "&cNo passable space found beyond that wall."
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
                    nonBlank(raw.infoHeader, d.infoHeader),
                    nonBlank(raw.teleportWarmupStart, d.teleportWarmupStart),
                    nonBlank(raw.teleportWarmupTick, d.teleportWarmupTick),
                    nonBlank(raw.teleportCancelledMove, d.teleportCancelledMove),
                    nonBlank(raw.teleportCancelledDamage, d.teleportCancelledDamage),
                    nonBlank(raw.teleportCancelledOther, d.teleportCancelledOther),
                    nonBlank(raw.teleportCooldown, d.teleportCooldown),
                    nonBlank(raw.teleportBlockedBattle, d.teleportBlockedBattle),
                    nonBlank(raw.teleportUnsafe, d.teleportUnsafe),
                    nonBlank(raw.homeSet, d.homeSet),
                    nonBlank(raw.homeDeleted, d.homeDeleted),
                    nonBlank(raw.homeLimitReached, d.homeLimitReached),
                    nonBlank(raw.homeNotFound, d.homeNotFound),
                    nonBlank(raw.homeInvalidName, d.homeInvalidName),
                    nonBlank(raw.homeListHeader, d.homeListHeader),
                    nonBlank(raw.homeListEmpty, d.homeListEmpty),
                    nonBlank(raw.homeListEntry, d.homeListEntry),
                    nonBlank(raw.homeTeleport, d.homeTeleport),
                    nonBlank(raw.warpSet, d.warpSet),
                    nonBlank(raw.warpDeleted, d.warpDeleted),
                    nonBlank(raw.warpNotFound, d.warpNotFound),
                    nonBlank(raw.warpInvalidName, d.warpInvalidName),
                    nonBlank(raw.warpNoPermission, d.warpNoPermission),
                    nonBlank(raw.warpListHeader, d.warpListHeader),
                    nonBlank(raw.warpListEmpty, d.warpListEmpty),
                    nonBlank(raw.warpListEntry, d.warpListEntry),
                    nonBlank(raw.warpTeleportSelf, d.warpTeleportSelf),
                    nonBlank(raw.warpTeleportOtherSender, d.warpTeleportOtherSender),
                    nonBlank(raw.warpTeleportOtherTarget, d.warpTeleportOtherTarget),
                    nonBlank(raw.backEmpty, d.backEmpty),
                    nonBlank(raw.backTeleport, d.backTeleport),
                    nonBlank(raw.backDeathSaved, d.backDeathSaved),
                    nonBlank(raw.tpaSent, d.tpaSent),
                    nonBlank(raw.tpahereSent, d.tpahereSent),
                    nonBlank(raw.tpaReceived, d.tpaReceived),
                    nonBlank(raw.tpahereReceived, d.tpahereReceived),
                    nonBlank(raw.tpaButtonAccept, d.tpaButtonAccept),
                    nonBlank(raw.tpaButtonDeny, d.tpaButtonDeny),
                    nonBlank(raw.tpaAcceptedSender, d.tpaAcceptedSender),
                    nonBlank(raw.tpaAcceptedTarget, d.tpaAcceptedTarget),
                    nonBlank(raw.tpaDeniedSender, d.tpaDeniedSender),
                    nonBlank(raw.tpaDeniedTarget, d.tpaDeniedTarget),
                    nonBlank(raw.tpaCancelled, d.tpaCancelled),
                    nonBlank(raw.tpaExpired, d.tpaExpired),
                    nonBlank(raw.tpaNonePending, d.tpaNonePending),
                    nonBlank(raw.tpaSelf, d.tpaSelf),
                    nonBlank(raw.tpaToggleOn, d.tpaToggleOn),
                    nonBlank(raw.tpaToggleOff, d.tpaToggleOff),
                    nonBlank(raw.tpaTargetToggled, d.tpaTargetToggled),
                    nonBlank(raw.tpaAutoOn, d.tpaAutoOn),
                    nonBlank(raw.tpaAutoOff, d.tpaAutoOff),
                    nonBlank(raw.tpaAutoAccepted, d.tpaAutoAccepted),
                    nonBlank(raw.tpSelf, d.tpSelf),
                    nonBlank(raw.tpOther, d.tpOther),
                    nonBlank(raw.tpPos, d.tpPos),
                    nonBlank(raw.tpAll, d.tpAll),
                    nonBlank(raw.navSuccess, d.navSuccess),
                    nonBlank(raw.navNoSpot, d.navNoSpot),
                    nonBlank(raw.navNoWall, d.navNoWall)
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
