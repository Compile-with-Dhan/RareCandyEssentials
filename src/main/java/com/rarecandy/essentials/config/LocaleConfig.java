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
        public String msgSent;
        public String msgReceived;
        public String msgReplyEmpty;
        public String msgToggleOn;
        public String msgToggleOff;
        public String msgTargetToggled;
        public String msgSelf;
        public String ignoreAdded;
        public String ignoreRemoved;
        public String ignoreSelf;
        public String ignoreExempt;
        public String ignoreBlocked;
        public String ignoreListHeader;
        public String ignoreListEmpty;
        public String socialSpyOn;
        public String socialSpyOff;
        public String socialSpyFormat;
        public String nickSet;
        public String nickSetOther;
        public String nickReset;
        public String nickResetOther;
        public String nickInvalidLength;
        public String nickBlacklisted;
        public String nickImpersonation;
        public String realnameHeader;
        public String realnameEmpty;
        public String realnameEntry;
        public String afkEnter;
        public String afkEnterReason;
        public String afkExit;
        public String afkKick;
        public String mailSent;
        public String mailTooLong;
        public String mailInboxFull;
        public String mailEmpty;
        public String mailHeader;
        public String mailEntry;
        public String mailCleared;
        public String mailSendAll;
        public String mailLoginNotice;
        public String mailLoginButton;
        public String helpopSent;
        public String pingSelf;
        public String pingOther;
        public String nearNone;
        public String nearHeader;
        public String nearEntry;
        public String seenOnline;
        public String seenOffline;
        public String listHeader;
        public String suicideDone;
        public String banBroadcast;
        public String tempbanBroadcast;
        public String unbanSuccess;
        public String banIpBroadcast;
        public String unbanIpSuccess;
        public String invalidIp;
        public String invalidDuration;
        public String kickBroadcast;
        public String kickAllDone;
        public String muteBroadcast;
        public String muteNoticePerm;
        public String muteNoticeTemp;
        public String muteBlockedChat;
        public String muteBlockedCmd;
        public String unmuteSuccess;
        public String punishmentExempt;
        public String historyHeader;
        public String historyEmpty;
        public String historyEntry;
        public String jailSet;
        public String jailDeleted;
        public String jailNotFound;
        public String jailListHeader;
        public String jailListEmpty;
        public String jailBroadcast;
        public String jailBlockedAction;
        public String jailReleased;
        public String vanishEnabled;
        public String vanishDisabled;
        public String vanishEnabledOther;
        public String vanishDisabledOther;
        public String clearDone;
        public String sudoDone;
        public String sudoExempt;
        public String kitCreated;
        public String kitDeleted;
        public String kitNotFound;
        public String kitNoPermission;
        public String kitAlreadyClaimed;
        public String kitCooldown;
        public String kitGivenSelf;
        public String kitGivenOther;
        public String kitListHeader;
        public String kitListEmpty;
        public String healSelf;
        public String healOther;
        public String feedSelf;
        public String feedOther;
        public String utilityCooldown;
        public String flyToggle;
        public String godToggle;
        public String speedSet;
        public String gamemodeSet;
        public String extDone;
        public String burnDone;
        public String expUpdated;
        public String restDone;
        public String repairDone;
        public String repairNone;
        public String hatDone;
        public String renameDone;
        public String renameCleared;
        public String loreUpdated;
        public String enchantDone;
        public String enchantRemoved;
        public String enchantUnsafeDenied;
        public String enchantIncompatible;
        public String giveDone;
        public String moreDone;
        public String skullDone;
        public String condenseDone;
        public String condenseNone;
        public String bookUnlocked;
        public String breakDone;
        public String breakUnbreakable;
        public String compassInfo;
        public String depthInfo;
        public String posInfo;
        public String powerToolBound;
        public String powerToolCleared;
        public String powerToolToggle;
        public String unlimitedUpdated;
        public String worldTimeSet;
        public String worldWeatherSet;
        public String worldNotFound;
        public String ptimeSet;
        public String ptimeReset;
        public String pweatherSet;
        public String pweatherReset;
        public String killDone;
        public String killExempt;
        public String killAllDone;
        public String spawnMobDone;
        public String spawnMobInvalid;
        public String lightningDone;
        public String fireballDone;
        public String nukeDone;
        public String antiochDone;
        public String kittyCannonDone;
        public String beezookaDone;
        public String spawnerSet;
        public String spawnerNotFound;
        public String treePlaced;
        public String treeFailed;
        public String iceDone;
        public String snowDone;
        public String gcHeader;
        public String itemDbHeader;
        public String worldsHeader;
        public String worldTeleported;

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
            raw.msgSent = d.msgSent();
            raw.msgReceived = d.msgReceived();
            raw.msgReplyEmpty = d.msgReplyEmpty();
            raw.msgToggleOn = d.msgToggleOn();
            raw.msgToggleOff = d.msgToggleOff();
            raw.msgTargetToggled = d.msgTargetToggled();
            raw.msgSelf = d.msgSelf();
            raw.ignoreAdded = d.ignoreAdded();
            raw.ignoreRemoved = d.ignoreRemoved();
            raw.ignoreSelf = d.ignoreSelf();
            raw.ignoreExempt = d.ignoreExempt();
            raw.ignoreBlocked = d.ignoreBlocked();
            raw.ignoreListHeader = d.ignoreListHeader();
            raw.ignoreListEmpty = d.ignoreListEmpty();
            raw.socialSpyOn = d.socialSpyOn();
            raw.socialSpyOff = d.socialSpyOff();
            raw.socialSpyFormat = d.socialSpyFormat();
            raw.nickSet = d.nickSet();
            raw.nickSetOther = d.nickSetOther();
            raw.nickReset = d.nickReset();
            raw.nickResetOther = d.nickResetOther();
            raw.nickInvalidLength = d.nickInvalidLength();
            raw.nickBlacklisted = d.nickBlacklisted();
            raw.nickImpersonation = d.nickImpersonation();
            raw.realnameHeader = d.realnameHeader();
            raw.realnameEmpty = d.realnameEmpty();
            raw.realnameEntry = d.realnameEntry();
            raw.afkEnter = d.afkEnter();
            raw.afkEnterReason = d.afkEnterReason();
            raw.afkExit = d.afkExit();
            raw.afkKick = d.afkKick();
            raw.mailSent = d.mailSent();
            raw.mailTooLong = d.mailTooLong();
            raw.mailInboxFull = d.mailInboxFull();
            raw.mailEmpty = d.mailEmpty();
            raw.mailHeader = d.mailHeader();
            raw.mailEntry = d.mailEntry();
            raw.mailCleared = d.mailCleared();
            raw.mailSendAll = d.mailSendAll();
            raw.mailLoginNotice = d.mailLoginNotice();
            raw.mailLoginButton = d.mailLoginButton();
            raw.helpopSent = d.helpopSent();
            raw.pingSelf = d.pingSelf();
            raw.pingOther = d.pingOther();
            raw.nearNone = d.nearNone();
            raw.nearHeader = d.nearHeader();
            raw.nearEntry = d.nearEntry();
            raw.seenOnline = d.seenOnline();
            raw.seenOffline = d.seenOffline();
            raw.listHeader = d.listHeader();
            raw.suicideDone = d.suicideDone();
            raw.banBroadcast = d.banBroadcast();
            raw.tempbanBroadcast = d.tempbanBroadcast();
            raw.unbanSuccess = d.unbanSuccess();
            raw.banIpBroadcast = d.banIpBroadcast();
            raw.unbanIpSuccess = d.unbanIpSuccess();
            raw.invalidIp = d.invalidIp();
            raw.invalidDuration = d.invalidDuration();
            raw.kickBroadcast = d.kickBroadcast();
            raw.kickAllDone = d.kickAllDone();
            raw.muteBroadcast = d.muteBroadcast();
            raw.muteNoticePerm = d.muteNoticePerm();
            raw.muteNoticeTemp = d.muteNoticeTemp();
            raw.muteBlockedChat = d.muteBlockedChat();
            raw.muteBlockedCmd = d.muteBlockedCmd();
            raw.unmuteSuccess = d.unmuteSuccess();
            raw.punishmentExempt = d.punishmentExempt();
            raw.historyHeader = d.historyHeader();
            raw.historyEmpty = d.historyEmpty();
            raw.historyEntry = d.historyEntry();
            raw.jailSet = d.jailSet();
            raw.jailDeleted = d.jailDeleted();
            raw.jailNotFound = d.jailNotFound();
            raw.jailListHeader = d.jailListHeader();
            raw.jailListEmpty = d.jailListEmpty();
            raw.jailBroadcast = d.jailBroadcast();
            raw.jailBlockedAction = d.jailBlockedAction();
            raw.jailReleased = d.jailReleased();
            raw.vanishEnabled = d.vanishEnabled();
            raw.vanishDisabled = d.vanishDisabled();
            raw.vanishEnabledOther = d.vanishEnabledOther();
            raw.vanishDisabledOther = d.vanishDisabledOther();
            raw.clearDone = d.clearDone();
            raw.sudoDone = d.sudoDone();
            raw.sudoExempt = d.sudoExempt();
            raw.kitCreated = d.kitCreated();
            raw.kitDeleted = d.kitDeleted();
            raw.kitNotFound = d.kitNotFound();
            raw.kitNoPermission = d.kitNoPermission();
            raw.kitAlreadyClaimed = d.kitAlreadyClaimed();
            raw.kitCooldown = d.kitCooldown();
            raw.kitGivenSelf = d.kitGivenSelf();
            raw.kitGivenOther = d.kitGivenOther();
            raw.kitListHeader = d.kitListHeader();
            raw.kitListEmpty = d.kitListEmpty();
            raw.healSelf = d.healSelf();
            raw.healOther = d.healOther();
            raw.feedSelf = d.feedSelf();
            raw.feedOther = d.feedOther();
            raw.utilityCooldown = d.utilityCooldown();
            raw.flyToggle = d.flyToggle();
            raw.godToggle = d.godToggle();
            raw.speedSet = d.speedSet();
            raw.gamemodeSet = d.gamemodeSet();
            raw.extDone = d.extDone();
            raw.burnDone = d.burnDone();
            raw.expUpdated = d.expUpdated();
            raw.restDone = d.restDone();
            raw.repairDone = d.repairDone();
            raw.repairNone = d.repairNone();
            raw.hatDone = d.hatDone();
            raw.renameDone = d.renameDone();
            raw.renameCleared = d.renameCleared();
            raw.loreUpdated = d.loreUpdated();
            raw.enchantDone = d.enchantDone();
            raw.enchantRemoved = d.enchantRemoved();
            raw.enchantUnsafeDenied = d.enchantUnsafeDenied();
            raw.enchantIncompatible = d.enchantIncompatible();
            raw.giveDone = d.giveDone();
            raw.moreDone = d.moreDone();
            raw.skullDone = d.skullDone();
            raw.condenseDone = d.condenseDone();
            raw.condenseNone = d.condenseNone();
            raw.bookUnlocked = d.bookUnlocked();
            raw.breakDone = d.breakDone();
            raw.breakUnbreakable = d.breakUnbreakable();
            raw.compassInfo = d.compassInfo();
            raw.depthInfo = d.depthInfo();
            raw.posInfo = d.posInfo();
            raw.powerToolBound = d.powerToolBound();
            raw.powerToolCleared = d.powerToolCleared();
            raw.powerToolToggle = d.powerToolToggle();
            raw.unlimitedUpdated = d.unlimitedUpdated();
            raw.worldTimeSet = d.worldTimeSet();
            raw.worldWeatherSet = d.worldWeatherSet();
            raw.worldNotFound = d.worldNotFound();
            raw.ptimeSet = d.ptimeSet();
            raw.ptimeReset = d.ptimeReset();
            raw.pweatherSet = d.pweatherSet();
            raw.pweatherReset = d.pweatherReset();
            raw.killDone = d.killDone();
            raw.killExempt = d.killExempt();
            raw.killAllDone = d.killAllDone();
            raw.spawnMobDone = d.spawnMobDone();
            raw.spawnMobInvalid = d.spawnMobInvalid();
            raw.lightningDone = d.lightningDone();
            raw.fireballDone = d.fireballDone();
            raw.nukeDone = d.nukeDone();
            raw.antiochDone = d.antiochDone();
            raw.kittyCannonDone = d.kittyCannonDone();
            raw.beezookaDone = d.beezookaDone();
            raw.spawnerSet = d.spawnerSet();
            raw.spawnerNotFound = d.spawnerNotFound();
            raw.treePlaced = d.treePlaced();
            raw.treeFailed = d.treeFailed();
            raw.iceDone = d.iceDone();
            raw.snowDone = d.snowDone();
            raw.gcHeader = d.gcHeader();
            raw.itemDbHeader = d.itemDbHeader();
            raw.worldsHeader = d.worldsHeader();
            raw.worldTeleported = d.worldTeleported();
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
            String navNoWall,
            String msgSent,
            String msgReceived,
            String msgReplyEmpty,
            String msgToggleOn,
            String msgToggleOff,
            String msgTargetToggled,
            String msgSelf,
            String ignoreAdded,
            String ignoreRemoved,
            String ignoreSelf,
            String ignoreExempt,
            String ignoreBlocked,
            String ignoreListHeader,
            String ignoreListEmpty,
            String socialSpyOn,
            String socialSpyOff,
            String socialSpyFormat,
            String nickSet,
            String nickSetOther,
            String nickReset,
            String nickResetOther,
            String nickInvalidLength,
            String nickBlacklisted,
            String nickImpersonation,
            String realnameHeader,
            String realnameEmpty,
            String realnameEntry,
            String afkEnter,
            String afkEnterReason,
            String afkExit,
            String afkKick,
            String mailSent,
            String mailTooLong,
            String mailInboxFull,
            String mailEmpty,
            String mailHeader,
            String mailEntry,
            String mailCleared,
            String mailSendAll,
            String mailLoginNotice,
            String mailLoginButton,
            String helpopSent,
            String pingSelf,
            String pingOther,
            String nearNone,
            String nearHeader,
            String nearEntry,
            String seenOnline,
            String seenOffline,
            String listHeader,
            String suicideDone,
            String banBroadcast,
            String tempbanBroadcast,
            String unbanSuccess,
            String banIpBroadcast,
            String unbanIpSuccess,
            String invalidIp,
            String invalidDuration,
            String kickBroadcast,
            String kickAllDone,
            String muteBroadcast,
            String muteNoticePerm,
            String muteNoticeTemp,
            String muteBlockedChat,
            String muteBlockedCmd,
            String unmuteSuccess,
            String punishmentExempt,
            String historyHeader,
            String historyEmpty,
            String historyEntry,
            String jailSet,
            String jailDeleted,
            String jailNotFound,
            String jailListHeader,
            String jailListEmpty,
            String jailBroadcast,
            String jailBlockedAction,
            String jailReleased,
            String vanishEnabled,
            String vanishDisabled,
            String vanishEnabledOther,
            String vanishDisabledOther,
            String clearDone,
            String sudoDone,
            String sudoExempt,
            String kitCreated,
            String kitDeleted,
            String kitNotFound,
            String kitNoPermission,
            String kitAlreadyClaimed,
            String kitCooldown,
            String kitGivenSelf,
            String kitGivenOther,
            String kitListHeader,
            String kitListEmpty,
            String healSelf,
            String healOther,
            String feedSelf,
            String feedOther,
            String utilityCooldown,
            String flyToggle,
            String godToggle,
            String speedSet,
            String gamemodeSet,
            String extDone,
            String burnDone,
            String expUpdated,
            String restDone,
            String repairDone,
            String repairNone,
            String hatDone,
            String renameDone,
            String renameCleared,
            String loreUpdated,
            String enchantDone,
            String enchantRemoved,
            String enchantUnsafeDenied,
            String enchantIncompatible,
            String giveDone,
            String moreDone,
            String skullDone,
            String condenseDone,
            String condenseNone,
            String bookUnlocked,
            String breakDone,
            String breakUnbreakable,
            String compassInfo,
            String depthInfo,
            String posInfo,
            String powerToolBound,
            String powerToolCleared,
            String powerToolToggle,
            String unlimitedUpdated,
            String worldTimeSet,
            String worldWeatherSet,
            String worldNotFound,
            String ptimeSet,
            String ptimeReset,
            String pweatherSet,
            String pweatherReset,
            String killDone,
            String killExempt,
            String killAllDone,
            String spawnMobDone,
            String spawnMobInvalid,
            String lightningDone,
            String fireballDone,
            String nukeDone,
            String antiochDone,
            String kittyCannonDone,
            String beezookaDone,
            String spawnerSet,
            String spawnerNotFound,
            String treePlaced,
            String treeFailed,
            String iceDone,
            String snowDone,
            String gcHeader,
            String itemDbHeader,
            String worldsHeader,
            String worldTeleported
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
                    "&cNo passable space found beyond that wall.",
                    "&6[me -> {target}] &f{message}",
                    "&6[{sender} -> me] &f{message}",
                    "&cYou have no one to reply to.",
                    "&ePrivate messages: &cblocked&e.",
                    "&ePrivate messages: &aallowed&e.",
                    "&c{player} is currently blocking private messages.",
                    "&cYou cannot message yourself.",
                    "&eNow ignoring &f{player}&e.",
                    "&eNo longer ignoring &f{player}&e.",
                    "&cYou cannot ignore yourself.",
                    "&c{player} cannot be ignored.",
                    "&c{player} is ignoring you.",
                    "<#33CCFF>--- Ignored Players ({count}) ---",
                    "&7You are not ignoring anyone.",
                    "&eSocialSpy: &aenabled&e.",
                    "&eSocialSpy: &cdisabled&e.",
                    "{prefix}{sender} -> {target}: {message}",
                    "&aYour nickname is now &f{nick}&a.",
                    "&aSet &f{player}&a's nickname to &f{nick}&a.",
                    "&aYour nickname has been reset.",
                    "&aReset &f{player}&a's nickname.",
                    "&cNickname must be between {min} and {max} visible characters.",
                    "&cThat nickname contains a blocked word.",
                    "&cThat nickname matches another player's username.",
                    "<#33CCFF>--- Realname Matches for '{query}' ---",
                    "&7No players matched '{query}'.",
                    "&f{nick} &7-> &e{realname}",
                    "&7* {player} is now AFK.",
                    "&7* {player} is now AFK: {reason}",
                    "&7* {player} is no longer AFK.",
                    "You were kicked for being AFK too long.",
                    "&aMail sent to &f{player}&a.",
                    "&cMail message exceeds max length ({max} chars).",
                    "&c{player}'s mailbox is full ({max} messages).",
                    "&7Your mailbox is empty.",
                    "<#33CCFF>--- Mail (Page {page}/{pages}) ---",
                    "&7[{age}] &e{sender}&7: &f{message}",
                    "&aCleared &f{count} &amail message(s).",
                    "&aQueued mail to &f{count} &aplayer(s).",
                    "&eYou have &f{count} &eunread mail message(s). ",
                    "&a[Click to Read Mail]",
                    "&aYour message has been sent to online staff.",
                    "&7Your ping: &a{ping}ms",
                    "&7{player}'s ping: &a{ping}ms",
                    "&7No players found within &f{radius} &7blocks.",
                    "<#33CCFF>--- Nearby Players ({radius}m) ---",
                    "&f{player} &7- &e{distance}m",
                    "&a{player} &7is currently &aonline &7(for {duration}).",
                    "&e{player} &7was last seen &f{duration} &7ago.",
                    "<#33CCFF>--- Online Players ({online}/{max}) ---",
                    "&7Goodbye, cruel world.",
                    "&c{actor} &7banned &f{target}&7: &e{reason}",
                    "&c{actor} &7temp-banned &f{target} &7for &f{duration}&7: &e{reason}",
                    "&aUnbanned &f{target}&a.",
                    "&c{actor} &7IP-banned &f{ip}&7: &e{reason}",
                    "&aUnbanned IP &f{ip}&a.",
                    "&cInvalid IP address '&f{ip}&c'.",
                    "&cInvalid duration '&f{input}&c'. Use e.g. 30m, 2h, 1d12h.",
                    "&c{actor} &7kicked &f{target}&7: &e{reason}",
                    "&aKicked &f{count} &aplayer(s): &e{reason}",
                    "&c{actor} &7muted &f{target} &7({duration}): &e{reason}",
                    "&cYou are permanently muted: &e{reason}",
                    "&cYou are muted for &f{remaining}&c: &e{reason}",
                    "&cYou cannot speak while muted ({remaining}).",
                    "&cYou cannot use that command while muted.",
                    "&aUnmuted &f{target}&a.",
                    "&c{target} is exempt from that action.",
                    "<#33CCFF>--- Punishment History: {target} (Page {page}/{pages}) ---",
                    "&7No punishment history found for {target}.",
                    "&7[#{id}] &c{type} &7({status}) &eby {actor} &7- &f{reason} &8[{age}]",
                    "&aJail '&f{name}&a' set at &f{world} ({x}, {y}, {z})&a.",
                    "&aDeleted jail '&f{name}&a'.",
                    "&cJail '&f{name}&c' was not found.",
                    "<#33CCFF>--- Jails ({count}) ---",
                    "&7No jails configured.",
                    "&c{actor} &7jailed &f{target} &7in &f{jail} &7({duration}): &e{reason}",
                    "&cYou cannot do that while jailed.",
                    "&aReleased &f{target} &afrom jail.",
                    "&aVanish enabled. You are now hidden from players.",
                    "&eVanish disabled. You are now visible.",
                    "&aEnabled vanish for &f{player}&a.",
                    "&eDisabled vanish for &f{player}&e.",
                    "&aCleared &f{count} &aitem(s) from &f{player}&a.",
                    "&aExecuted sudo action as &f{player}&a.",
                    "&c{player} is exempt from sudo.",
                    "&aCreated kit '&f{name}&a' ({items} item(s), cooldown={cooldown}, oneTime={oneTime}).",
                    "&aDeleted kit '&f{name}&a'.",
                    "&cKit '&f{name}&c' was not found.",
                    "&cYou do not have permission to claim kit '&f{name}&c'.",
                    "&cYou have already claimed one-time kit '&f{name}&c'.",
                    "&cKit '&f{name}&c' is on cooldown for &f{remaining}&c.",
                    "&aReceived kit '&f{name}&a'.",
                    "&aGave kit '&f{name}&a' to &f{player}&a.",
                    "<#33CCFF>--- Kits ({count}) ---",
                    "&7No kits configured.",
                    "&aYou have been healed.",
                    "&aHealed &f{player}&a.",
                    "&aYour appetite has been sated.",
                    "&aFed &f{player}&a.",
                    "&cWait &f{remaining} &cbefore using that again.",
                    "&aFlight mode for &f{player}&a: &f{state}&a.",
                    "&aGod mode for &f{player}&a: &f{state}&a.",
                    "&aSet &f{type} &aspeed for &f{player}&a to &f{value}&a.",
                    "&aSet gamemode for &f{player}&a to &f{mode}&a.",
                    "&aExtinguished &f{player}&a.",
                    "&aSet &f{player} &aon fire for &f{seconds}s&a.",
                    "&aUpdated experience for &f{player}&a (level={level}, total={total}).",
                    "&aReset insomnia timer for &f{player}&a.",
                    "&aRepaired &f{count} &aitem(s).",
                    "&cNo damaged repairable items found.",
                    "&aEnjoy your new hat!",
                    "&aRenamed item to &r{name}&a.",
                    "&aCleared custom item name.",
                    "&aUpdated item lore ({lines} line(s)).",
                    "&aApplied &f{enchant} {level} &ato held item.",
                    "&aRemoved &f{enchant} &afrom held item.",
                    "&cUnsafe enchantment levels are not permitted.",
                    "&cThat enchantment cannot be applied to the held item.",
                    "&aGave &f{amount}x {item} &ato &f{player}&a.",
                    "&aFilled held stack to &f{amount}&a.",
                    "&aGave player head for &f{player}&a.",
                    "&aCondensed &f{consumed} &aitem(s) into &f{created} &ablock(s).",
                    "&7No plain condensable items found.",
                    "&aConverted written book back to editable book.",
                    "&aBroke block at &f{x}, {y}, {z}&a.",
                    "&cYou cannot break that block.",
                    "&7Facing: &e{dir} &7({yaw} deg)",
                    "&7Depth: &fY={y} &7({diff} relative to sea level 63)",
                    "&7Position of &f{player}&7: &f{world} ({x}, {y}, {z}) &8yaw={yaw} pitch={pitch} chunk=({cx},{cz})",
                    "&aBound '&f{command}&a' to &f{item}&a.",
                    "&aCleared powertool binding on &f{item}&a.",
                    "&ePowerTools: &f{state}",
                    "&aUnlimited mode for &f{item}&a: &f{state}&a.",
                    "&aSet time in &f{world} &ato &f{time}&a.",
                    "&aSet weather in &f{world} &ato &f{weather}&a.",
                    "&cWorld '&f{world}&c' is not loaded.",
                    "&aSet personal time for &f{player} &ato &f{time}&a.",
                    "&aReset personal time for &f{player}&a.",
                    "&aSet personal weather for &f{player} &ato &f{weather}&a.",
                    "&aReset personal weather for &f{player}&a.",
                    "&aKilled &f{player}&a.",
                    "&c{player} is exempt from /ekill.",
                    "&aRemoved &f{count} &aentity/entities matching '&f{target}&a'.",
                    "&aSpawned &f{count}x {entity}&a.",
                    "&cInvalid or non-summonable entity '&f{entity}&c'.",
                    "&aStruck lightning at &f{target}&a.",
                    "&aLaunched fireball.",
                    "&aSpawned TNT ring above &f{target}&a.",
                    "&aSpawned TNT at target block.",
                    "&aLaunched kitty cannon!",
                    "&aLaunched beezooka!",
                    "&aUpdated spawner to &f{entity}&a.",
                    "&cLook directly at a mob spawner block.",
                    "&aPlaced &f{type} &atree.",
                    "&cCould not grow &f{type} &ctree at that spot.",
                    "&aConverted &f{count} &awater block(s) to ice.",
                    "&aPlaced &f{count} &asnow layer(s).",
                    "<#33CCFF>--- Server Performance (/gc) ---",
                    "<#33CCFF>--- Item Database (/itemdb) ---",
                    "<#33CCFF>--- Loaded Worlds ({count}) ---",
                    "&aTeleported &f{player} &ato world &f{world}&a."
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
                    nonBlank(raw.navNoWall, d.navNoWall),
                    nonBlank(raw.msgSent, d.msgSent),
                    nonBlank(raw.msgReceived, d.msgReceived),
                    nonBlank(raw.msgReplyEmpty, d.msgReplyEmpty),
                    nonBlank(raw.msgToggleOn, d.msgToggleOn),
                    nonBlank(raw.msgToggleOff, d.msgToggleOff),
                    nonBlank(raw.msgTargetToggled, d.msgTargetToggled),
                    nonBlank(raw.msgSelf, d.msgSelf),
                    nonBlank(raw.ignoreAdded, d.ignoreAdded),
                    nonBlank(raw.ignoreRemoved, d.ignoreRemoved),
                    nonBlank(raw.ignoreSelf, d.ignoreSelf),
                    nonBlank(raw.ignoreExempt, d.ignoreExempt),
                    nonBlank(raw.ignoreBlocked, d.ignoreBlocked),
                    nonBlank(raw.ignoreListHeader, d.ignoreListHeader),
                    nonBlank(raw.ignoreListEmpty, d.ignoreListEmpty),
                    nonBlank(raw.socialSpyOn, d.socialSpyOn),
                    nonBlank(raw.socialSpyOff, d.socialSpyOff),
                    nonBlank(raw.socialSpyFormat, d.socialSpyFormat),
                    nonBlank(raw.nickSet, d.nickSet),
                    nonBlank(raw.nickSetOther, d.nickSetOther),
                    nonBlank(raw.nickReset, d.nickReset),
                    nonBlank(raw.nickResetOther, d.nickResetOther),
                    nonBlank(raw.nickInvalidLength, d.nickInvalidLength),
                    nonBlank(raw.nickBlacklisted, d.nickBlacklisted),
                    nonBlank(raw.nickImpersonation, d.nickImpersonation),
                    nonBlank(raw.realnameHeader, d.realnameHeader),
                    nonBlank(raw.realnameEmpty, d.realnameEmpty),
                    nonBlank(raw.realnameEntry, d.realnameEntry),
                    nonBlank(raw.afkEnter, d.afkEnter),
                    nonBlank(raw.afkEnterReason, d.afkEnterReason),
                    nonBlank(raw.afkExit, d.afkExit),
                    nonBlank(raw.afkKick, d.afkKick),
                    nonBlank(raw.mailSent, d.mailSent),
                    nonBlank(raw.mailTooLong, d.mailTooLong),
                    nonBlank(raw.mailInboxFull, d.mailInboxFull),
                    nonBlank(raw.mailEmpty, d.mailEmpty),
                    nonBlank(raw.mailHeader, d.mailHeader),
                    nonBlank(raw.mailEntry, d.mailEntry),
                    nonBlank(raw.mailCleared, d.mailCleared),
                    nonBlank(raw.mailSendAll, d.mailSendAll),
                    nonBlank(raw.mailLoginNotice, d.mailLoginNotice),
                    nonBlank(raw.mailLoginButton, d.mailLoginButton),
                    nonBlank(raw.helpopSent, d.helpopSent),
                    nonBlank(raw.pingSelf, d.pingSelf),
                    nonBlank(raw.pingOther, d.pingOther),
                    nonBlank(raw.nearNone, d.nearNone),
                    nonBlank(raw.nearHeader, d.nearHeader),
                    nonBlank(raw.nearEntry, d.nearEntry),
                    nonBlank(raw.seenOnline, d.seenOnline),
                    nonBlank(raw.seenOffline, d.seenOffline),
                    nonBlank(raw.listHeader, d.listHeader),
                    nonBlank(raw.suicideDone, d.suicideDone),
                    nonBlank(raw.banBroadcast, d.banBroadcast),
                    nonBlank(raw.tempbanBroadcast, d.tempbanBroadcast),
                    nonBlank(raw.unbanSuccess, d.unbanSuccess),
                    nonBlank(raw.banIpBroadcast, d.banIpBroadcast),
                    nonBlank(raw.unbanIpSuccess, d.unbanIpSuccess),
                    nonBlank(raw.invalidIp, d.invalidIp),
                    nonBlank(raw.invalidDuration, d.invalidDuration),
                    nonBlank(raw.kickBroadcast, d.kickBroadcast),
                    nonBlank(raw.kickAllDone, d.kickAllDone),
                    nonBlank(raw.muteBroadcast, d.muteBroadcast),
                    nonBlank(raw.muteNoticePerm, d.muteNoticePerm),
                    nonBlank(raw.muteNoticeTemp, d.muteNoticeTemp),
                    nonBlank(raw.muteBlockedChat, d.muteBlockedChat),
                    nonBlank(raw.muteBlockedCmd, d.muteBlockedCmd),
                    nonBlank(raw.unmuteSuccess, d.unmuteSuccess),
                    nonBlank(raw.punishmentExempt, d.punishmentExempt),
                    nonBlank(raw.historyHeader, d.historyHeader),
                    nonBlank(raw.historyEmpty, d.historyEmpty),
                    nonBlank(raw.historyEntry, d.historyEntry),
                    nonBlank(raw.jailSet, d.jailSet),
                    nonBlank(raw.jailDeleted, d.jailDeleted),
                    nonBlank(raw.jailNotFound, d.jailNotFound),
                    nonBlank(raw.jailListHeader, d.jailListHeader),
                    nonBlank(raw.jailListEmpty, d.jailListEmpty),
                    nonBlank(raw.jailBroadcast, d.jailBroadcast),
                    nonBlank(raw.jailBlockedAction, d.jailBlockedAction),
                    nonBlank(raw.jailReleased, d.jailReleased),
                    nonBlank(raw.vanishEnabled, d.vanishEnabled),
                    nonBlank(raw.vanishDisabled, d.vanishDisabled),
                    nonBlank(raw.vanishEnabledOther, d.vanishEnabledOther),
                    nonBlank(raw.vanishDisabledOther, d.vanishDisabledOther),
                    nonBlank(raw.clearDone, d.clearDone),
                    nonBlank(raw.sudoDone, d.sudoDone),
                    nonBlank(raw.sudoExempt, d.sudoExempt),
                    nonBlank(raw.kitCreated, d.kitCreated),
                    nonBlank(raw.kitDeleted, d.kitDeleted),
                    nonBlank(raw.kitNotFound, d.kitNotFound),
                    nonBlank(raw.kitNoPermission, d.kitNoPermission),
                    nonBlank(raw.kitAlreadyClaimed, d.kitAlreadyClaimed),
                    nonBlank(raw.kitCooldown, d.kitCooldown),
                    nonBlank(raw.kitGivenSelf, d.kitGivenSelf),
                    nonBlank(raw.kitGivenOther, d.kitGivenOther),
                    nonBlank(raw.kitListHeader, d.kitListHeader),
                    nonBlank(raw.kitListEmpty, d.kitListEmpty),
                    nonBlank(raw.healSelf, d.healSelf),
                    nonBlank(raw.healOther, d.healOther),
                    nonBlank(raw.feedSelf, d.feedSelf),
                    nonBlank(raw.feedOther, d.feedOther),
                    nonBlank(raw.utilityCooldown, d.utilityCooldown),
                    nonBlank(raw.flyToggle, d.flyToggle),
                    nonBlank(raw.godToggle, d.godToggle),
                    nonBlank(raw.speedSet, d.speedSet),
                    nonBlank(raw.gamemodeSet, d.gamemodeSet),
                    nonBlank(raw.extDone, d.extDone),
                    nonBlank(raw.burnDone, d.burnDone),
                    nonBlank(raw.expUpdated, d.expUpdated),
                    nonBlank(raw.restDone, d.restDone),
                    nonBlank(raw.repairDone, d.repairDone),
                    nonBlank(raw.repairNone, d.repairNone),
                    nonBlank(raw.hatDone, d.hatDone),
                    nonBlank(raw.renameDone, d.renameDone),
                    nonBlank(raw.renameCleared, d.renameCleared),
                    nonBlank(raw.loreUpdated, d.loreUpdated),
                    nonBlank(raw.enchantDone, d.enchantDone),
                    nonBlank(raw.enchantRemoved, d.enchantRemoved),
                    nonBlank(raw.enchantUnsafeDenied, d.enchantUnsafeDenied),
                    nonBlank(raw.enchantIncompatible, d.enchantIncompatible),
                    nonBlank(raw.giveDone, d.giveDone),
                    nonBlank(raw.moreDone, d.moreDone),
                    nonBlank(raw.skullDone, d.skullDone),
                    nonBlank(raw.condenseDone, d.condenseDone),
                    nonBlank(raw.condenseNone, d.condenseNone),
                    nonBlank(raw.bookUnlocked, d.bookUnlocked),
                    nonBlank(raw.breakDone, d.breakDone),
                    nonBlank(raw.breakUnbreakable, d.breakUnbreakable),
                    nonBlank(raw.compassInfo, d.compassInfo),
                    nonBlank(raw.depthInfo, d.depthInfo),
                    nonBlank(raw.posInfo, d.posInfo),
                    nonBlank(raw.powerToolBound, d.powerToolBound),
                    nonBlank(raw.powerToolCleared, d.powerToolCleared),
                    nonBlank(raw.powerToolToggle, d.powerToolToggle),
                    nonBlank(raw.unlimitedUpdated, d.unlimitedUpdated),
                    nonBlank(raw.worldTimeSet, d.worldTimeSet),
                    nonBlank(raw.worldWeatherSet, d.worldWeatherSet),
                    nonBlank(raw.worldNotFound, d.worldNotFound),
                    nonBlank(raw.ptimeSet, d.ptimeSet),
                    nonBlank(raw.ptimeReset, d.ptimeReset),
                    nonBlank(raw.pweatherSet, d.pweatherSet),
                    nonBlank(raw.pweatherReset, d.pweatherReset),
                    nonBlank(raw.killDone, d.killDone),
                    nonBlank(raw.killExempt, d.killExempt),
                    nonBlank(raw.killAllDone, d.killAllDone),
                    nonBlank(raw.spawnMobDone, d.spawnMobDone),
                    nonBlank(raw.spawnMobInvalid, d.spawnMobInvalid),
                    nonBlank(raw.lightningDone, d.lightningDone),
                    nonBlank(raw.fireballDone, d.fireballDone),
                    nonBlank(raw.nukeDone, d.nukeDone),
                    nonBlank(raw.antiochDone, d.antiochDone),
                    nonBlank(raw.kittyCannonDone, d.kittyCannonDone),
                    nonBlank(raw.beezookaDone, d.beezookaDone),
                    nonBlank(raw.spawnerSet, d.spawnerSet),
                    nonBlank(raw.spawnerNotFound, d.spawnerNotFound),
                    nonBlank(raw.treePlaced, d.treePlaced),
                    nonBlank(raw.treeFailed, d.treeFailed),
                    nonBlank(raw.iceDone, d.iceDone),
                    nonBlank(raw.snowDone, d.snowDone),
                    nonBlank(raw.gcHeader, d.gcHeader),
                    nonBlank(raw.itemDbHeader, d.itemDbHeader),
                    nonBlank(raw.worldsHeader, d.worldsHeader),
                    nonBlank(raw.worldTeleported, d.worldTeleported)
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
