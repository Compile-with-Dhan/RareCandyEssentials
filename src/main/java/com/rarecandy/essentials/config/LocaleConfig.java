package com.rarecandy.essentials.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public final class LocaleConfig {

    public static final String LOCALE_FILE_NAME = "messages.toml";
    private static final Gson GSON = new Gson();
    private static final List<String> SECTION_ORDER = List.of(
            "general",
            "teleport",
            "homes_and_warps",
            "rtp",
            "chat",
            "moderation",
            "kits",
            "utility",
            "world",
            "economy",
            "signs",
            "discord",
            "custom_commands"
    );

    private static final AtomicReference<LocaleSnapshot> SNAPSHOT = new AtomicReference<>(LocaleSnapshot.defaults());

    private LocaleConfig() {
    }

    public static LocaleSnapshot get() {
        return SNAPSHOT.get();
    }

    public static LocaleSnapshot load(Path configRootDir) {
        Path baseDir = EssentialsConfig.resolveModDir(configRootDir);
        TomlConfigLoader.ensureDirectories(baseDir);
        Path file = resolveLocaleFile(configRootDir);
        CommentedConfig cfg = TomlConfigLoader.load(file, "lang/" + LOCALE_FILE_NAME, TomlConfigLoader.backupsDir(baseDir));
        RawLocale raw = fromToml(cfg);
        LocaleSnapshot snapshot = LocaleSnapshot.fromRaw(raw);
        SNAPSHOT.set(snapshot);
        return snapshot;
    }

    public static Path resolveLocaleFile(Path configRootDir) {
        return EssentialsConfig.resolveLangDir(configRootDir).resolve(LOCALE_FILE_NAME);
    }

    private static RawLocale fromToml(CommentedConfig cfg) {
        JsonObject merged = GSON.toJsonTree(RawLocale.defaults()).getAsJsonObject();
        if (cfg != null) {
            for (String sec : SECTION_ORDER) {
                Object subObj = cfg.get(List.of(sec));
                if (subObj instanceof UnmodifiableConfig sub) {
                    for (UnmodifiableConfig.Entry entry : sub.entrySet()) {
                        Object value = entry.getValue();
                        if (value != null) {
                            merged.addProperty(entry.getKey(), String.valueOf(value));
                        }
                    }
                }
            }
        }
        RawLocale parsed = GSON.fromJson(merged, RawLocale.class);
        return parsed != null ? parsed : RawLocale.defaults();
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
        public String balanceSelf;
        public String balanceOther;
        public String baltopHeader;
        public String baltopEntry;
        public String baltopFooter;
        public String baltopEmpty;
        public String paySent;
        public String payReceived;
        public String payConfirmRequired;
        public String paySelf;
        public String payTargetToggled;
        public String payInsufficient;
        public String payInvalidAmount;
        public String payOutOfBounds;
        public String payRefunded;
        public String payToggleUpdated;
        public String payConfirmUpdated;
        public String worthFound;
        public String worthNone;
        public String worthSet;
        public String worthRemoved;
        public String sellSuccess;
        public String sellNothing;
        public String sellProtectedSkipped;
        public String sellGuiTitle;
        public String commandCostCharged;
        public String commandCostInsufficient;
        public String signCreated;
        public String signRemoved;
        public String signDisabled;
        public String signInvalidFormat;
        public String signNoPermission;
        public String signProtected;
        public String signCooldown;
        public String commandCooldownActive;
        public String discordDisabled;
        public String discordNotLinked;
        public String discordAlreadyLinked;
        public String discordLinkCodeCreated;
        public String discordLinkSuccess;
        public String discordUnlinked;
        public String discordStatusHeader;
        public String rtpStart;
        public String rtpSuccess;
        public String rtpFailed;
        public String rtpCooldown;
        public String rtpWorldDisallowed;
        public String rtpInsufficientFunds;
        public String rtpCenterSet;
        public String homeRenamed;
        public String homeBedNotSet;
        public String homeBedTeleport;
        public String backNoDeathPerm;
        public String ciConfirmOn;
        public String ciConfirmOff;
        public String ciConfirmRequired;
        public String dumpCreated;
        public String discordBroadcastSent;
        public String discordResyncDone;
        public String kitNoSpace;
        public String kitInsufficientFunds;
        public String kitCategoryNotFound;
        public String kitResetDone;
        public String customCmdDisabled;
        public String customCmdNoPermission;
        public String customCmdCooldown;
        public String customCmdInvalidArg;
        public String customCmdRefunded;
        public String staffChatToggleOn;
        public String staffChatToggleOff;
        public String playtimeSelf;
        public String playtimeOther;
        public String tpOfflineMissing;
        public String tpOfflineDone;
        public String tpaAllSent;
        public String editSignNotFound;
        public String editSignProtected;
        public String editSignDone;
        public String nightVisionToggle;
        public String tradeStocked;
        public String tradeCollected;
        public String tradeOutOfStock;
        public String tradeSuccess;
        public String spawnTeleportSelfDefault;
        public String spawnTeleportOtherSenderDefault;
        public String spawnTeleportOtherTargetDefault;
        public String home_unsafe_set;
        public String home_unsafe_teleport;
        public String player_never_joined;
        public String player_lookup_ambiguous;
        public String tpoff_success;
        public String tpoff_no_location;
        public String staff_chat_toggled_on;
        public String staff_chat_toggled_off;

        public static RawLocale defaults() {
            return fromSnapshot(LocaleSnapshot.defaults());
        }

        public static RawLocale fromSnapshot(LocaleSnapshot d) {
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
            raw.balanceSelf = d.balanceSelf();
            raw.balanceOther = d.balanceOther();
            raw.baltopHeader = d.baltopHeader();
            raw.baltopEntry = d.baltopEntry();
            raw.baltopFooter = d.baltopFooter();
            raw.baltopEmpty = d.baltopEmpty();
            raw.paySent = d.paySent();
            raw.payReceived = d.payReceived();
            raw.payConfirmRequired = d.payConfirmRequired();
            raw.paySelf = d.paySelf();
            raw.payTargetToggled = d.payTargetToggled();
            raw.payInsufficient = d.payInsufficient();
            raw.payInvalidAmount = d.payInvalidAmount();
            raw.payOutOfBounds = d.payOutOfBounds();
            raw.payRefunded = d.payRefunded();
            raw.payToggleUpdated = d.payToggleUpdated();
            raw.payConfirmUpdated = d.payConfirmUpdated();
            raw.worthFound = d.worthFound();
            raw.worthNone = d.worthNone();
            raw.worthSet = d.worthSet();
            raw.worthRemoved = d.worthRemoved();
            raw.sellSuccess = d.sellSuccess();
            raw.sellNothing = d.sellNothing();
            raw.sellProtectedSkipped = d.sellProtectedSkipped();
            raw.sellGuiTitle = d.sellGuiTitle();
            raw.commandCostCharged = d.commandCostCharged();
            raw.commandCostInsufficient = d.commandCostInsufficient();
            raw.signCreated = d.signCreated();
            raw.signRemoved = d.signRemoved();
            raw.signDisabled = d.signDisabled();
            raw.signInvalidFormat = d.signInvalidFormat();
            raw.signNoPermission = d.signNoPermission();
            raw.signProtected = d.signProtected();
            raw.signCooldown = d.signCooldown();
            raw.commandCooldownActive = d.commandCooldownActive();
            raw.discordDisabled = d.discordDisabled();
            raw.discordNotLinked = d.discordNotLinked();
            raw.discordAlreadyLinked = d.discordAlreadyLinked();
            raw.discordLinkCodeCreated = d.discordLinkCodeCreated();
            raw.discordLinkSuccess = d.discordLinkSuccess();
            raw.discordUnlinked = d.discordUnlinked();
            raw.discordStatusHeader = d.discordStatusHeader();
            raw.rtpStart = d.rtpStart();
            raw.rtpSuccess = d.rtpSuccess();
            raw.rtpFailed = d.rtpFailed();
            raw.rtpCooldown = d.rtpCooldown();
            raw.rtpWorldDisallowed = d.rtpWorldDisallowed();
            raw.rtpInsufficientFunds = d.rtpInsufficientFunds();
            raw.rtpCenterSet = d.rtpCenterSet();
            raw.homeRenamed = d.homeRenamed();
            raw.homeBedNotSet = d.homeBedNotSet();
            raw.homeBedTeleport = d.homeBedTeleport();
            raw.backNoDeathPerm = d.backNoDeathPerm();
            raw.ciConfirmOn = d.ciConfirmOn();
            raw.ciConfirmOff = d.ciConfirmOff();
            raw.ciConfirmRequired = d.ciConfirmRequired();
            raw.dumpCreated = d.dumpCreated();
            raw.discordBroadcastSent = d.discordBroadcastSent();
            raw.discordResyncDone = d.discordResyncDone();
            raw.kitNoSpace = d.kitNoSpace();
            raw.kitInsufficientFunds = d.kitInsufficientFunds();
            raw.kitCategoryNotFound = d.kitCategoryNotFound();
            raw.kitResetDone = d.kitResetDone();
            raw.customCmdDisabled = d.customCmdDisabled();
            raw.customCmdNoPermission = d.customCmdNoPermission();
            raw.customCmdCooldown = d.customCmdCooldown();
            raw.customCmdInvalidArg = d.customCmdInvalidArg();
            raw.customCmdRefunded = d.customCmdRefunded();
            raw.staffChatToggleOn = d.staffChatToggleOn();
            raw.staffChatToggleOff = d.staffChatToggleOff();
            raw.playtimeSelf = d.playtimeSelf();
            raw.playtimeOther = d.playtimeOther();
            raw.tpOfflineMissing = d.tpOfflineMissing();
            raw.tpOfflineDone = d.tpOfflineDone();
            raw.tpaAllSent = d.tpaAllSent();
            raw.editSignNotFound = d.editSignNotFound();
            raw.editSignProtected = d.editSignProtected();
            raw.editSignDone = d.editSignDone();
            raw.nightVisionToggle = d.nightVisionToggle();
            raw.tradeStocked = d.tradeStocked();
            raw.tradeCollected = d.tradeCollected();
            raw.tradeOutOfStock = d.tradeOutOfStock();
            raw.tradeSuccess = d.tradeSuccess();
            raw.spawnTeleportSelfDefault = d.spawnTeleportSelfDefault();
            raw.spawnTeleportOtherSenderDefault = d.spawnTeleportOtherSenderDefault();
            raw.spawnTeleportOtherTargetDefault = d.spawnTeleportOtherTargetDefault();
            raw.home_unsafe_set = d.home_unsafe_set();
            raw.home_unsafe_teleport = d.home_unsafe_teleport();
            raw.player_never_joined = d.player_never_joined();
            raw.player_lookup_ambiguous = d.player_lookup_ambiguous();
            raw.tpoff_success = d.tpoff_success();
            raw.tpoff_no_location = d.tpoff_no_location();
            raw.staff_chat_toggled_on = d.staff_chat_toggled_on();
            raw.staff_chat_toggled_off = d.staff_chat_toggled_off();
            return raw;
        }
    }

    public static final class LocaleSnapshot {
        private final String prefix;
        private final String playerOnly;
        private final String reloadSuccess;
        private final String reloadPartialFailure;
        private final String moduleListHeader;
        private final String moduleListEntry;
        private final String moduleUpdated;
        private final String moduleCoreLocked;
        private final String moduleUnknown;
        private final String debugUpdated;
        private final String spawnSet;
        private final String spawnTeleportSelf;
        private final String spawnTeleportOtherSender;
        private final String spawnTeleportOtherTarget;
        private final String spawnNotSet;
        private final String spawnWorldMissing;
        private final String firstJoinBroadcast;
        private final String helpHeader;
        private final String helpEntry;
        private final String helpFooter;
        private final String customTextNotFound;
        private final String unknownPlayer;
        private final String infoHeader;
        private final String teleportWarmupStart;
        private final String teleportWarmupTick;
        private final String teleportCancelledMove;
        private final String teleportCancelledDamage;
        private final String teleportCancelledOther;
        private final String teleportCooldown;
        private final String teleportBlockedBattle;
        private final String teleportUnsafe;
        private final String homeSet;
        private final String homeDeleted;
        private final String homeLimitReached;
        private final String homeNotFound;
        private final String homeInvalidName;
        private final String homeListHeader;
        private final String homeListEmpty;
        private final String homeListEntry;
        private final String homeTeleport;
        private final String warpSet;
        private final String warpDeleted;
        private final String warpNotFound;
        private final String warpInvalidName;
        private final String warpNoPermission;
        private final String warpListHeader;
        private final String warpListEmpty;
        private final String warpListEntry;
        private final String warpTeleportSelf;
        private final String warpTeleportOtherSender;
        private final String warpTeleportOtherTarget;
        private final String backEmpty;
        private final String backTeleport;
        private final String backDeathSaved;
        private final String tpaSent;
        private final String tpahereSent;
        private final String tpaReceived;
        private final String tpahereReceived;
        private final String tpaButtonAccept;
        private final String tpaButtonDeny;
        private final String tpaAcceptedSender;
        private final String tpaAcceptedTarget;
        private final String tpaDeniedSender;
        private final String tpaDeniedTarget;
        private final String tpaCancelled;
        private final String tpaExpired;
        private final String tpaNonePending;
        private final String tpaSelf;
        private final String tpaToggleOn;
        private final String tpaToggleOff;
        private final String tpaTargetToggled;
        private final String tpaAutoOn;
        private final String tpaAutoOff;
        private final String tpaAutoAccepted;
        private final String tpSelf;
        private final String tpOther;
        private final String tpPos;
        private final String tpAll;
        private final String navSuccess;
        private final String navNoSpot;
        private final String navNoWall;
        private final String msgSent;
        private final String msgReceived;
        private final String msgReplyEmpty;
        private final String msgToggleOn;
        private final String msgToggleOff;
        private final String msgTargetToggled;
        private final String msgSelf;
        private final String ignoreAdded;
        private final String ignoreRemoved;
        private final String ignoreSelf;
        private final String ignoreExempt;
        private final String ignoreBlocked;
        private final String ignoreListHeader;
        private final String ignoreListEmpty;
        private final String socialSpyOn;
        private final String socialSpyOff;
        private final String socialSpyFormat;
        private final String nickSet;
        private final String nickSetOther;
        private final String nickReset;
        private final String nickResetOther;
        private final String nickInvalidLength;
        private final String nickBlacklisted;
        private final String nickImpersonation;
        private final String realnameHeader;
        private final String realnameEmpty;
        private final String realnameEntry;
        private final String afkEnter;
        private final String afkEnterReason;
        private final String afkExit;
        private final String afkKick;
        private final String mailSent;
        private final String mailTooLong;
        private final String mailInboxFull;
        private final String mailEmpty;
        private final String mailHeader;
        private final String mailEntry;
        private final String mailCleared;
        private final String mailSendAll;
        private final String mailLoginNotice;
        private final String mailLoginButton;
        private final String helpopSent;
        private final String pingSelf;
        private final String pingOther;
        private final String nearNone;
        private final String nearHeader;
        private final String nearEntry;
        private final String seenOnline;
        private final String seenOffline;
        private final String listHeader;
        private final String suicideDone;
        private final String banBroadcast;
        private final String tempbanBroadcast;
        private final String unbanSuccess;
        private final String banIpBroadcast;
        private final String unbanIpSuccess;
        private final String invalidIp;
        private final String invalidDuration;
        private final String kickBroadcast;
        private final String kickAllDone;
        private final String muteBroadcast;
        private final String muteNoticePerm;
        private final String muteNoticeTemp;
        private final String muteBlockedChat;
        private final String muteBlockedCmd;
        private final String unmuteSuccess;
        private final String punishmentExempt;
        private final String historyHeader;
        private final String historyEmpty;
        private final String historyEntry;
        private final String jailSet;
        private final String jailDeleted;
        private final String jailNotFound;
        private final String jailListHeader;
        private final String jailListEmpty;
        private final String jailBroadcast;
        private final String jailBlockedAction;
        private final String jailReleased;
        private final String vanishEnabled;
        private final String vanishDisabled;
        private final String vanishEnabledOther;
        private final String vanishDisabledOther;
        private final String clearDone;
        private final String sudoDone;
        private final String sudoExempt;
        private final String kitCreated;
        private final String kitDeleted;
        private final String kitNotFound;
        private final String kitNoPermission;
        private final String kitAlreadyClaimed;
        private final String kitCooldown;
        private final String kitGivenSelf;
        private final String kitGivenOther;
        private final String kitListHeader;
        private final String kitListEmpty;
        private final String healSelf;
        private final String healOther;
        private final String feedSelf;
        private final String feedOther;
        private final String utilityCooldown;
        private final String flyToggle;
        private final String godToggle;
        private final String speedSet;
        private final String gamemodeSet;
        private final String extDone;
        private final String burnDone;
        private final String expUpdated;
        private final String restDone;
        private final String repairDone;
        private final String repairNone;
        private final String hatDone;
        private final String renameDone;
        private final String renameCleared;
        private final String loreUpdated;
        private final String enchantDone;
        private final String enchantRemoved;
        private final String enchantUnsafeDenied;
        private final String enchantIncompatible;
        private final String giveDone;
        private final String moreDone;
        private final String skullDone;
        private final String condenseDone;
        private final String condenseNone;
        private final String bookUnlocked;
        private final String breakDone;
        private final String breakUnbreakable;
        private final String compassInfo;
        private final String depthInfo;
        private final String posInfo;
        private final String powerToolBound;
        private final String powerToolCleared;
        private final String powerToolToggle;
        private final String unlimitedUpdated;
        private final String worldTimeSet;
        private final String worldWeatherSet;
        private final String worldNotFound;
        private final String ptimeSet;
        private final String ptimeReset;
        private final String pweatherSet;
        private final String pweatherReset;
        private final String killDone;
        private final String killExempt;
        private final String killAllDone;
        private final String spawnMobDone;
        private final String spawnMobInvalid;
        private final String lightningDone;
        private final String fireballDone;
        private final String nukeDone;
        private final String antiochDone;
        private final String kittyCannonDone;
        private final String beezookaDone;
        private final String spawnerSet;
        private final String spawnerNotFound;
        private final String treePlaced;
        private final String treeFailed;
        private final String iceDone;
        private final String snowDone;
        private final String gcHeader;
        private final String itemDbHeader;
        private final String worldsHeader;
        private final String worldTeleported;
        private final String balanceSelf;
        private final String balanceOther;
        private final String baltopHeader;
        private final String baltopEntry;
        private final String baltopFooter;
        private final String baltopEmpty;
        private final String paySent;
        private final String payReceived;
        private final String payConfirmRequired;
        private final String paySelf;
        private final String payTargetToggled;
        private final String payInsufficient;
        private final String payInvalidAmount;
        private final String payOutOfBounds;
        private final String payRefunded;
        private final String payToggleUpdated;
        private final String payConfirmUpdated;
        private final String worthFound;
        private final String worthNone;
        private final String worthSet;
        private final String worthRemoved;
        private final String sellSuccess;
        private final String sellNothing;
        private final String sellProtectedSkipped;
        private final String sellGuiTitle;
        private final String commandCostCharged;
        private final String commandCostInsufficient;
        private final String signCreated;
        private final String signRemoved;
        private final String signDisabled;
        private final String signInvalidFormat;
        private final String signNoPermission;
        private final String signProtected;
        private final String signCooldown;
        private final String commandCooldownActive;
        private final String discordDisabled;
        private final String discordNotLinked;
        private final String discordAlreadyLinked;
        private final String discordLinkCodeCreated;
        private final String discordLinkSuccess;
        private final String discordUnlinked;
        private final String discordStatusHeader;
        private final String rtpStart;
        private final String rtpSuccess;
        private final String rtpFailed;
        private final String rtpCooldown;
        private final String rtpWorldDisallowed;
        private final String rtpInsufficientFunds;
        private final String rtpCenterSet;
        private final String homeRenamed;
        private final String homeBedNotSet;
        private final String homeBedTeleport;
        private final String backNoDeathPerm;
        private final String ciConfirmOn;
        private final String ciConfirmOff;
        private final String ciConfirmRequired;
        private final String dumpCreated;
        private final String discordBroadcastSent;
        private final String discordResyncDone;
        private final String kitNoSpace;
        private final String kitInsufficientFunds;
        private final String kitCategoryNotFound;
        private final String kitResetDone;
        private final String customCmdDisabled;
        private final String customCmdNoPermission;
        private final String customCmdCooldown;
        private final String customCmdInvalidArg;
        private final String customCmdRefunded;
        private final String staffChatToggleOn;
        private final String staffChatToggleOff;
        private final String playtimeSelf;
        private final String playtimeOther;
        private final String tpOfflineMissing;
        private final String tpOfflineDone;
        private final String tpaAllSent;
        private final String editSignNotFound;
        private final String editSignProtected;
        private final String editSignDone;
        private final String nightVisionToggle;
        private final String tradeStocked;
        private final String tradeCollected;
        private final String tradeOutOfStock;
        private final String tradeSuccess;
        private final String spawnTeleportSelfDefault;
        private final String spawnTeleportOtherSenderDefault;
        private final String spawnTeleportOtherTargetDefault;
        private final String home_unsafe_set;
        private final String home_unsafe_teleport;
        private final String player_never_joined;
        private final String player_lookup_ambiguous;
        private final String tpoff_success;
        private final String tpoff_no_location;
        private final String staff_chat_toggled_on;
        private final String staff_chat_toggled_off;

        private LocaleSnapshot(RawLocale src) {
            this.prefix = src.prefix;
            this.playerOnly = src.playerOnly;
            this.reloadSuccess = src.reloadSuccess;
            this.reloadPartialFailure = src.reloadPartialFailure;
            this.moduleListHeader = src.moduleListHeader;
            this.moduleListEntry = src.moduleListEntry;
            this.moduleUpdated = src.moduleUpdated;
            this.moduleCoreLocked = src.moduleCoreLocked;
            this.moduleUnknown = src.moduleUnknown;
            this.debugUpdated = src.debugUpdated;
            this.spawnSet = src.spawnSet;
            this.spawnTeleportSelf = src.spawnTeleportSelf;
            this.spawnTeleportOtherSender = src.spawnTeleportOtherSender;
            this.spawnTeleportOtherTarget = src.spawnTeleportOtherTarget;
            this.spawnNotSet = src.spawnNotSet;
            this.spawnWorldMissing = src.spawnWorldMissing;
            this.firstJoinBroadcast = src.firstJoinBroadcast;
            this.helpHeader = src.helpHeader;
            this.helpEntry = src.helpEntry;
            this.helpFooter = src.helpFooter;
            this.customTextNotFound = src.customTextNotFound;
            this.unknownPlayer = src.unknownPlayer;
            this.infoHeader = src.infoHeader;
            this.teleportWarmupStart = src.teleportWarmupStart;
            this.teleportWarmupTick = src.teleportWarmupTick;
            this.teleportCancelledMove = src.teleportCancelledMove;
            this.teleportCancelledDamage = src.teleportCancelledDamage;
            this.teleportCancelledOther = src.teleportCancelledOther;
            this.teleportCooldown = src.teleportCooldown;
            this.teleportBlockedBattle = src.teleportBlockedBattle;
            this.teleportUnsafe = src.teleportUnsafe;
            this.homeSet = src.homeSet;
            this.homeDeleted = src.homeDeleted;
            this.homeLimitReached = src.homeLimitReached;
            this.homeNotFound = src.homeNotFound;
            this.homeInvalidName = src.homeInvalidName;
            this.homeListHeader = src.homeListHeader;
            this.homeListEmpty = src.homeListEmpty;
            this.homeListEntry = src.homeListEntry;
            this.homeTeleport = src.homeTeleport;
            this.warpSet = src.warpSet;
            this.warpDeleted = src.warpDeleted;
            this.warpNotFound = src.warpNotFound;
            this.warpInvalidName = src.warpInvalidName;
            this.warpNoPermission = src.warpNoPermission;
            this.warpListHeader = src.warpListHeader;
            this.warpListEmpty = src.warpListEmpty;
            this.warpListEntry = src.warpListEntry;
            this.warpTeleportSelf = src.warpTeleportSelf;
            this.warpTeleportOtherSender = src.warpTeleportOtherSender;
            this.warpTeleportOtherTarget = src.warpTeleportOtherTarget;
            this.backEmpty = src.backEmpty;
            this.backTeleport = src.backTeleport;
            this.backDeathSaved = src.backDeathSaved;
            this.tpaSent = src.tpaSent;
            this.tpahereSent = src.tpahereSent;
            this.tpaReceived = src.tpaReceived;
            this.tpahereReceived = src.tpahereReceived;
            this.tpaButtonAccept = src.tpaButtonAccept;
            this.tpaButtonDeny = src.tpaButtonDeny;
            this.tpaAcceptedSender = src.tpaAcceptedSender;
            this.tpaAcceptedTarget = src.tpaAcceptedTarget;
            this.tpaDeniedSender = src.tpaDeniedSender;
            this.tpaDeniedTarget = src.tpaDeniedTarget;
            this.tpaCancelled = src.tpaCancelled;
            this.tpaExpired = src.tpaExpired;
            this.tpaNonePending = src.tpaNonePending;
            this.tpaSelf = src.tpaSelf;
            this.tpaToggleOn = src.tpaToggleOn;
            this.tpaToggleOff = src.tpaToggleOff;
            this.tpaTargetToggled = src.tpaTargetToggled;
            this.tpaAutoOn = src.tpaAutoOn;
            this.tpaAutoOff = src.tpaAutoOff;
            this.tpaAutoAccepted = src.tpaAutoAccepted;
            this.tpSelf = src.tpSelf;
            this.tpOther = src.tpOther;
            this.tpPos = src.tpPos;
            this.tpAll = src.tpAll;
            this.navSuccess = src.navSuccess;
            this.navNoSpot = src.navNoSpot;
            this.navNoWall = src.navNoWall;
            this.msgSent = src.msgSent;
            this.msgReceived = src.msgReceived;
            this.msgReplyEmpty = src.msgReplyEmpty;
            this.msgToggleOn = src.msgToggleOn;
            this.msgToggleOff = src.msgToggleOff;
            this.msgTargetToggled = src.msgTargetToggled;
            this.msgSelf = src.msgSelf;
            this.ignoreAdded = src.ignoreAdded;
            this.ignoreRemoved = src.ignoreRemoved;
            this.ignoreSelf = src.ignoreSelf;
            this.ignoreExempt = src.ignoreExempt;
            this.ignoreBlocked = src.ignoreBlocked;
            this.ignoreListHeader = src.ignoreListHeader;
            this.ignoreListEmpty = src.ignoreListEmpty;
            this.socialSpyOn = src.socialSpyOn;
            this.socialSpyOff = src.socialSpyOff;
            this.socialSpyFormat = src.socialSpyFormat;
            this.nickSet = src.nickSet;
            this.nickSetOther = src.nickSetOther;
            this.nickReset = src.nickReset;
            this.nickResetOther = src.nickResetOther;
            this.nickInvalidLength = src.nickInvalidLength;
            this.nickBlacklisted = src.nickBlacklisted;
            this.nickImpersonation = src.nickImpersonation;
            this.realnameHeader = src.realnameHeader;
            this.realnameEmpty = src.realnameEmpty;
            this.realnameEntry = src.realnameEntry;
            this.afkEnter = src.afkEnter;
            this.afkEnterReason = src.afkEnterReason;
            this.afkExit = src.afkExit;
            this.afkKick = src.afkKick;
            this.mailSent = src.mailSent;
            this.mailTooLong = src.mailTooLong;
            this.mailInboxFull = src.mailInboxFull;
            this.mailEmpty = src.mailEmpty;
            this.mailHeader = src.mailHeader;
            this.mailEntry = src.mailEntry;
            this.mailCleared = src.mailCleared;
            this.mailSendAll = src.mailSendAll;
            this.mailLoginNotice = src.mailLoginNotice;
            this.mailLoginButton = src.mailLoginButton;
            this.helpopSent = src.helpopSent;
            this.pingSelf = src.pingSelf;
            this.pingOther = src.pingOther;
            this.nearNone = src.nearNone;
            this.nearHeader = src.nearHeader;
            this.nearEntry = src.nearEntry;
            this.seenOnline = src.seenOnline;
            this.seenOffline = src.seenOffline;
            this.listHeader = src.listHeader;
            this.suicideDone = src.suicideDone;
            this.banBroadcast = src.banBroadcast;
            this.tempbanBroadcast = src.tempbanBroadcast;
            this.unbanSuccess = src.unbanSuccess;
            this.banIpBroadcast = src.banIpBroadcast;
            this.unbanIpSuccess = src.unbanIpSuccess;
            this.invalidIp = src.invalidIp;
            this.invalidDuration = src.invalidDuration;
            this.kickBroadcast = src.kickBroadcast;
            this.kickAllDone = src.kickAllDone;
            this.muteBroadcast = src.muteBroadcast;
            this.muteNoticePerm = src.muteNoticePerm;
            this.muteNoticeTemp = src.muteNoticeTemp;
            this.muteBlockedChat = src.muteBlockedChat;
            this.muteBlockedCmd = src.muteBlockedCmd;
            this.unmuteSuccess = src.unmuteSuccess;
            this.punishmentExempt = src.punishmentExempt;
            this.historyHeader = src.historyHeader;
            this.historyEmpty = src.historyEmpty;
            this.historyEntry = src.historyEntry;
            this.jailSet = src.jailSet;
            this.jailDeleted = src.jailDeleted;
            this.jailNotFound = src.jailNotFound;
            this.jailListHeader = src.jailListHeader;
            this.jailListEmpty = src.jailListEmpty;
            this.jailBroadcast = src.jailBroadcast;
            this.jailBlockedAction = src.jailBlockedAction;
            this.jailReleased = src.jailReleased;
            this.vanishEnabled = src.vanishEnabled;
            this.vanishDisabled = src.vanishDisabled;
            this.vanishEnabledOther = src.vanishEnabledOther;
            this.vanishDisabledOther = src.vanishDisabledOther;
            this.clearDone = src.clearDone;
            this.sudoDone = src.sudoDone;
            this.sudoExempt = src.sudoExempt;
            this.kitCreated = src.kitCreated;
            this.kitDeleted = src.kitDeleted;
            this.kitNotFound = src.kitNotFound;
            this.kitNoPermission = src.kitNoPermission;
            this.kitAlreadyClaimed = src.kitAlreadyClaimed;
            this.kitCooldown = src.kitCooldown;
            this.kitGivenSelf = src.kitGivenSelf;
            this.kitGivenOther = src.kitGivenOther;
            this.kitListHeader = src.kitListHeader;
            this.kitListEmpty = src.kitListEmpty;
            this.healSelf = src.healSelf;
            this.healOther = src.healOther;
            this.feedSelf = src.feedSelf;
            this.feedOther = src.feedOther;
            this.utilityCooldown = src.utilityCooldown;
            this.flyToggle = src.flyToggle;
            this.godToggle = src.godToggle;
            this.speedSet = src.speedSet;
            this.gamemodeSet = src.gamemodeSet;
            this.extDone = src.extDone;
            this.burnDone = src.burnDone;
            this.expUpdated = src.expUpdated;
            this.restDone = src.restDone;
            this.repairDone = src.repairDone;
            this.repairNone = src.repairNone;
            this.hatDone = src.hatDone;
            this.renameDone = src.renameDone;
            this.renameCleared = src.renameCleared;
            this.loreUpdated = src.loreUpdated;
            this.enchantDone = src.enchantDone;
            this.enchantRemoved = src.enchantRemoved;
            this.enchantUnsafeDenied = src.enchantUnsafeDenied;
            this.enchantIncompatible = src.enchantIncompatible;
            this.giveDone = src.giveDone;
            this.moreDone = src.moreDone;
            this.skullDone = src.skullDone;
            this.condenseDone = src.condenseDone;
            this.condenseNone = src.condenseNone;
            this.bookUnlocked = src.bookUnlocked;
            this.breakDone = src.breakDone;
            this.breakUnbreakable = src.breakUnbreakable;
            this.compassInfo = src.compassInfo;
            this.depthInfo = src.depthInfo;
            this.posInfo = src.posInfo;
            this.powerToolBound = src.powerToolBound;
            this.powerToolCleared = src.powerToolCleared;
            this.powerToolToggle = src.powerToolToggle;
            this.unlimitedUpdated = src.unlimitedUpdated;
            this.worldTimeSet = src.worldTimeSet;
            this.worldWeatherSet = src.worldWeatherSet;
            this.worldNotFound = src.worldNotFound;
            this.ptimeSet = src.ptimeSet;
            this.ptimeReset = src.ptimeReset;
            this.pweatherSet = src.pweatherSet;
            this.pweatherReset = src.pweatherReset;
            this.killDone = src.killDone;
            this.killExempt = src.killExempt;
            this.killAllDone = src.killAllDone;
            this.spawnMobDone = src.spawnMobDone;
            this.spawnMobInvalid = src.spawnMobInvalid;
            this.lightningDone = src.lightningDone;
            this.fireballDone = src.fireballDone;
            this.nukeDone = src.nukeDone;
            this.antiochDone = src.antiochDone;
            this.kittyCannonDone = src.kittyCannonDone;
            this.beezookaDone = src.beezookaDone;
            this.spawnerSet = src.spawnerSet;
            this.spawnerNotFound = src.spawnerNotFound;
            this.treePlaced = src.treePlaced;
            this.treeFailed = src.treeFailed;
            this.iceDone = src.iceDone;
            this.snowDone = src.snowDone;
            this.gcHeader = src.gcHeader;
            this.itemDbHeader = src.itemDbHeader;
            this.worldsHeader = src.worldsHeader;
            this.worldTeleported = src.worldTeleported;
            this.balanceSelf = src.balanceSelf;
            this.balanceOther = src.balanceOther;
            this.baltopHeader = src.baltopHeader;
            this.baltopEntry = src.baltopEntry;
            this.baltopFooter = src.baltopFooter;
            this.baltopEmpty = src.baltopEmpty;
            this.paySent = src.paySent;
            this.payReceived = src.payReceived;
            this.payConfirmRequired = src.payConfirmRequired;
            this.paySelf = src.paySelf;
            this.payTargetToggled = src.payTargetToggled;
            this.payInsufficient = src.payInsufficient;
            this.payInvalidAmount = src.payInvalidAmount;
            this.payOutOfBounds = src.payOutOfBounds;
            this.payRefunded = src.payRefunded;
            this.payToggleUpdated = src.payToggleUpdated;
            this.payConfirmUpdated = src.payConfirmUpdated;
            this.worthFound = src.worthFound;
            this.worthNone = src.worthNone;
            this.worthSet = src.worthSet;
            this.worthRemoved = src.worthRemoved;
            this.sellSuccess = src.sellSuccess;
            this.sellNothing = src.sellNothing;
            this.sellProtectedSkipped = src.sellProtectedSkipped;
            this.sellGuiTitle = src.sellGuiTitle;
            this.commandCostCharged = src.commandCostCharged;
            this.commandCostInsufficient = src.commandCostInsufficient;
            this.signCreated = src.signCreated;
            this.signRemoved = src.signRemoved;
            this.signDisabled = src.signDisabled;
            this.signInvalidFormat = src.signInvalidFormat;
            this.signNoPermission = src.signNoPermission;
            this.signProtected = src.signProtected;
            this.signCooldown = src.signCooldown;
            this.commandCooldownActive = src.commandCooldownActive;
            this.discordDisabled = src.discordDisabled;
            this.discordNotLinked = src.discordNotLinked;
            this.discordAlreadyLinked = src.discordAlreadyLinked;
            this.discordLinkCodeCreated = src.discordLinkCodeCreated;
            this.discordLinkSuccess = src.discordLinkSuccess;
            this.discordUnlinked = src.discordUnlinked;
            this.discordStatusHeader = src.discordStatusHeader;
            this.rtpStart = src.rtpStart;
            this.rtpSuccess = src.rtpSuccess;
            this.rtpFailed = src.rtpFailed;
            this.rtpCooldown = src.rtpCooldown;
            this.rtpWorldDisallowed = src.rtpWorldDisallowed;
            this.rtpInsufficientFunds = src.rtpInsufficientFunds;
            this.rtpCenterSet = src.rtpCenterSet;
            this.homeRenamed = src.homeRenamed;
            this.homeBedNotSet = src.homeBedNotSet;
            this.homeBedTeleport = src.homeBedTeleport;
            this.backNoDeathPerm = src.backNoDeathPerm;
            this.ciConfirmOn = src.ciConfirmOn;
            this.ciConfirmOff = src.ciConfirmOff;
            this.ciConfirmRequired = src.ciConfirmRequired;
            this.dumpCreated = src.dumpCreated;
            this.discordBroadcastSent = src.discordBroadcastSent;
            this.discordResyncDone = src.discordResyncDone;
            this.kitNoSpace = src.kitNoSpace;
            this.kitInsufficientFunds = src.kitInsufficientFunds;
            this.kitCategoryNotFound = src.kitCategoryNotFound;
            this.kitResetDone = src.kitResetDone;
            this.customCmdDisabled = src.customCmdDisabled;
            this.customCmdNoPermission = src.customCmdNoPermission;
            this.customCmdCooldown = src.customCmdCooldown;
            this.customCmdInvalidArg = src.customCmdInvalidArg;
            this.customCmdRefunded = src.customCmdRefunded;
            this.staffChatToggleOn = src.staffChatToggleOn;
            this.staffChatToggleOff = src.staffChatToggleOff;
            this.playtimeSelf = src.playtimeSelf;
            this.playtimeOther = src.playtimeOther;
            this.tpOfflineMissing = src.tpOfflineMissing;
            this.tpOfflineDone = src.tpOfflineDone;
            this.tpaAllSent = src.tpaAllSent;
            this.editSignNotFound = src.editSignNotFound;
            this.editSignProtected = src.editSignProtected;
            this.editSignDone = src.editSignDone;
            this.nightVisionToggle = src.nightVisionToggle;
            this.tradeStocked = src.tradeStocked;
            this.tradeCollected = src.tradeCollected;
            this.tradeOutOfStock = src.tradeOutOfStock;
            this.tradeSuccess = src.tradeSuccess;
            this.spawnTeleportSelfDefault = src.spawnTeleportSelfDefault;
            this.spawnTeleportOtherSenderDefault = src.spawnTeleportOtherSenderDefault;
            this.spawnTeleportOtherTargetDefault = src.spawnTeleportOtherTargetDefault;
            this.home_unsafe_set = src.home_unsafe_set;
            this.home_unsafe_teleport = src.home_unsafe_teleport;
            this.player_never_joined = src.player_never_joined;
            this.player_lookup_ambiguous = src.player_lookup_ambiguous;
            this.tpoff_success = src.tpoff_success;
            this.tpoff_no_location = src.tpoff_no_location;
            this.staff_chat_toggled_on = src.staff_chat_toggled_on;
            this.staff_chat_toggled_off = src.staff_chat_toggled_off;
        }

        public String prefix() { return prefix; }
        public String playerOnly() { return playerOnly; }
        public String reloadSuccess() { return reloadSuccess; }
        public String reloadPartialFailure() { return reloadPartialFailure; }
        public String moduleListHeader() { return moduleListHeader; }
        public String moduleListEntry() { return moduleListEntry; }
        public String moduleUpdated() { return moduleUpdated; }
        public String moduleCoreLocked() { return moduleCoreLocked; }
        public String moduleUnknown() { return moduleUnknown; }
        public String debugUpdated() { return debugUpdated; }
        public String spawnSet() { return spawnSet; }
        public String spawnTeleportSelf() { return spawnTeleportSelf; }
        public String spawnTeleportOtherSender() { return spawnTeleportOtherSender; }
        public String spawnTeleportOtherTarget() { return spawnTeleportOtherTarget; }
        public String spawnNotSet() { return spawnNotSet; }
        public String spawnWorldMissing() { return spawnWorldMissing; }
        public String firstJoinBroadcast() { return firstJoinBroadcast; }
        public String helpHeader() { return helpHeader; }
        public String helpEntry() { return helpEntry; }
        public String helpFooter() { return helpFooter; }
        public String customTextNotFound() { return customTextNotFound; }
        public String unknownPlayer() { return unknownPlayer; }
        public String infoHeader() { return infoHeader; }
        public String teleportWarmupStart() { return teleportWarmupStart; }
        public String teleportWarmupTick() { return teleportWarmupTick; }
        public String teleportCancelledMove() { return teleportCancelledMove; }
        public String teleportCancelledDamage() { return teleportCancelledDamage; }
        public String teleportCancelledOther() { return teleportCancelledOther; }
        public String teleportCooldown() { return teleportCooldown; }
        public String teleportBlockedBattle() { return teleportBlockedBattle; }
        public String teleportUnsafe() { return teleportUnsafe; }
        public String homeSet() { return homeSet; }
        public String homeDeleted() { return homeDeleted; }
        public String homeLimitReached() { return homeLimitReached; }
        public String homeNotFound() { return homeNotFound; }
        public String homeInvalidName() { return homeInvalidName; }
        public String homeListHeader() { return homeListHeader; }
        public String homeListEmpty() { return homeListEmpty; }
        public String homeListEntry() { return homeListEntry; }
        public String homeTeleport() { return homeTeleport; }
        public String warpSet() { return warpSet; }
        public String warpDeleted() { return warpDeleted; }
        public String warpNotFound() { return warpNotFound; }
        public String warpInvalidName() { return warpInvalidName; }
        public String warpNoPermission() { return warpNoPermission; }
        public String warpListHeader() { return warpListHeader; }
        public String warpListEmpty() { return warpListEmpty; }
        public String warpListEntry() { return warpListEntry; }
        public String warpTeleportSelf() { return warpTeleportSelf; }
        public String warpTeleportOtherSender() { return warpTeleportOtherSender; }
        public String warpTeleportOtherTarget() { return warpTeleportOtherTarget; }
        public String backEmpty() { return backEmpty; }
        public String backTeleport() { return backTeleport; }
        public String backDeathSaved() { return backDeathSaved; }
        public String tpaSent() { return tpaSent; }
        public String tpahereSent() { return tpahereSent; }
        public String tpaReceived() { return tpaReceived; }
        public String tpahereReceived() { return tpahereReceived; }
        public String tpaButtonAccept() { return tpaButtonAccept; }
        public String tpaButtonDeny() { return tpaButtonDeny; }
        public String tpaAcceptedSender() { return tpaAcceptedSender; }
        public String tpaAcceptedTarget() { return tpaAcceptedTarget; }
        public String tpaDeniedSender() { return tpaDeniedSender; }
        public String tpaDeniedTarget() { return tpaDeniedTarget; }
        public String tpaCancelled() { return tpaCancelled; }
        public String tpaExpired() { return tpaExpired; }
        public String tpaNonePending() { return tpaNonePending; }
        public String tpaSelf() { return tpaSelf; }
        public String tpaToggleOn() { return tpaToggleOn; }
        public String tpaToggleOff() { return tpaToggleOff; }
        public String tpaTargetToggled() { return tpaTargetToggled; }
        public String tpaAutoOn() { return tpaAutoOn; }
        public String tpaAutoOff() { return tpaAutoOff; }
        public String tpaAutoAccepted() { return tpaAutoAccepted; }
        public String tpSelf() { return tpSelf; }
        public String tpOther() { return tpOther; }
        public String tpPos() { return tpPos; }
        public String tpAll() { return tpAll; }
        public String navSuccess() { return navSuccess; }
        public String navNoSpot() { return navNoSpot; }
        public String navNoWall() { return navNoWall; }
        public String msgSent() { return msgSent; }
        public String msgReceived() { return msgReceived; }
        public String msgReplyEmpty() { return msgReplyEmpty; }
        public String msgToggleOn() { return msgToggleOn; }
        public String msgToggleOff() { return msgToggleOff; }
        public String msgTargetToggled() { return msgTargetToggled; }
        public String msgSelf() { return msgSelf; }
        public String ignoreAdded() { return ignoreAdded; }
        public String ignoreRemoved() { return ignoreRemoved; }
        public String ignoreSelf() { return ignoreSelf; }
        public String ignoreExempt() { return ignoreExempt; }
        public String ignoreBlocked() { return ignoreBlocked; }
        public String ignoreListHeader() { return ignoreListHeader; }
        public String ignoreListEmpty() { return ignoreListEmpty; }
        public String socialSpyOn() { return socialSpyOn; }
        public String socialSpyOff() { return socialSpyOff; }
        public String socialSpyFormat() { return socialSpyFormat; }
        public String nickSet() { return nickSet; }
        public String nickSetOther() { return nickSetOther; }
        public String nickReset() { return nickReset; }
        public String nickResetOther() { return nickResetOther; }
        public String nickInvalidLength() { return nickInvalidLength; }
        public String nickBlacklisted() { return nickBlacklisted; }
        public String nickImpersonation() { return nickImpersonation; }
        public String realnameHeader() { return realnameHeader; }
        public String realnameEmpty() { return realnameEmpty; }
        public String realnameEntry() { return realnameEntry; }
        public String afkEnter() { return afkEnter; }
        public String afkEnterReason() { return afkEnterReason; }
        public String afkExit() { return afkExit; }
        public String afkKick() { return afkKick; }
        public String mailSent() { return mailSent; }
        public String mailTooLong() { return mailTooLong; }
        public String mailInboxFull() { return mailInboxFull; }
        public String mailEmpty() { return mailEmpty; }
        public String mailHeader() { return mailHeader; }
        public String mailEntry() { return mailEntry; }
        public String mailCleared() { return mailCleared; }
        public String mailSendAll() { return mailSendAll; }
        public String mailLoginNotice() { return mailLoginNotice; }
        public String mailLoginButton() { return mailLoginButton; }
        public String helpopSent() { return helpopSent; }
        public String pingSelf() { return pingSelf; }
        public String pingOther() { return pingOther; }
        public String nearNone() { return nearNone; }
        public String nearHeader() { return nearHeader; }
        public String nearEntry() { return nearEntry; }
        public String seenOnline() { return seenOnline; }
        public String seenOffline() { return seenOffline; }
        public String listHeader() { return listHeader; }
        public String suicideDone() { return suicideDone; }
        public String banBroadcast() { return banBroadcast; }
        public String tempbanBroadcast() { return tempbanBroadcast; }
        public String unbanSuccess() { return unbanSuccess; }
        public String banIpBroadcast() { return banIpBroadcast; }
        public String unbanIpSuccess() { return unbanIpSuccess; }
        public String invalidIp() { return invalidIp; }
        public String invalidDuration() { return invalidDuration; }
        public String kickBroadcast() { return kickBroadcast; }
        public String kickAllDone() { return kickAllDone; }
        public String muteBroadcast() { return muteBroadcast; }
        public String muteNoticePerm() { return muteNoticePerm; }
        public String muteNoticeTemp() { return muteNoticeTemp; }
        public String muteBlockedChat() { return muteBlockedChat; }
        public String muteBlockedCmd() { return muteBlockedCmd; }
        public String unmuteSuccess() { return unmuteSuccess; }
        public String punishmentExempt() { return punishmentExempt; }
        public String historyHeader() { return historyHeader; }
        public String historyEmpty() { return historyEmpty; }
        public String historyEntry() { return historyEntry; }
        public String jailSet() { return jailSet; }
        public String jailDeleted() { return jailDeleted; }
        public String jailNotFound() { return jailNotFound; }
        public String jailListHeader() { return jailListHeader; }
        public String jailListEmpty() { return jailListEmpty; }
        public String jailBroadcast() { return jailBroadcast; }
        public String jailBlockedAction() { return jailBlockedAction; }
        public String jailReleased() { return jailReleased; }
        public String vanishEnabled() { return vanishEnabled; }
        public String vanishDisabled() { return vanishDisabled; }
        public String vanishEnabledOther() { return vanishEnabledOther; }
        public String vanishDisabledOther() { return vanishDisabledOther; }
        public String clearDone() { return clearDone; }
        public String sudoDone() { return sudoDone; }
        public String sudoExempt() { return sudoExempt; }
        public String kitCreated() { return kitCreated; }
        public String kitDeleted() { return kitDeleted; }
        public String kitNotFound() { return kitNotFound; }
        public String kitNoPermission() { return kitNoPermission; }
        public String kitAlreadyClaimed() { return kitAlreadyClaimed; }
        public String kitCooldown() { return kitCooldown; }
        public String kitGivenSelf() { return kitGivenSelf; }
        public String kitGivenOther() { return kitGivenOther; }
        public String kitListHeader() { return kitListHeader; }
        public String kitListEmpty() { return kitListEmpty; }
        public String healSelf() { return healSelf; }
        public String healOther() { return healOther; }
        public String feedSelf() { return feedSelf; }
        public String feedOther() { return feedOther; }
        public String utilityCooldown() { return utilityCooldown; }
        public String flyToggle() { return flyToggle; }
        public String godToggle() { return godToggle; }
        public String speedSet() { return speedSet; }
        public String gamemodeSet() { return gamemodeSet; }
        public String extDone() { return extDone; }
        public String burnDone() { return burnDone; }
        public String expUpdated() { return expUpdated; }
        public String restDone() { return restDone; }
        public String repairDone() { return repairDone; }
        public String repairNone() { return repairNone; }
        public String hatDone() { return hatDone; }
        public String renameDone() { return renameDone; }
        public String renameCleared() { return renameCleared; }
        public String loreUpdated() { return loreUpdated; }
        public String enchantDone() { return enchantDone; }
        public String enchantRemoved() { return enchantRemoved; }
        public String enchantUnsafeDenied() { return enchantUnsafeDenied; }
        public String enchantIncompatible() { return enchantIncompatible; }
        public String giveDone() { return giveDone; }
        public String moreDone() { return moreDone; }
        public String skullDone() { return skullDone; }
        public String condenseDone() { return condenseDone; }
        public String condenseNone() { return condenseNone; }
        public String bookUnlocked() { return bookUnlocked; }
        public String breakDone() { return breakDone; }
        public String breakUnbreakable() { return breakUnbreakable; }
        public String compassInfo() { return compassInfo; }
        public String depthInfo() { return depthInfo; }
        public String posInfo() { return posInfo; }
        public String powerToolBound() { return powerToolBound; }
        public String powerToolCleared() { return powerToolCleared; }
        public String powerToolToggle() { return powerToolToggle; }
        public String unlimitedUpdated() { return unlimitedUpdated; }
        public String worldTimeSet() { return worldTimeSet; }
        public String worldWeatherSet() { return worldWeatherSet; }
        public String worldNotFound() { return worldNotFound; }
        public String ptimeSet() { return ptimeSet; }
        public String ptimeReset() { return ptimeReset; }
        public String pweatherSet() { return pweatherSet; }
        public String pweatherReset() { return pweatherReset; }
        public String killDone() { return killDone; }
        public String killExempt() { return killExempt; }
        public String killAllDone() { return killAllDone; }
        public String spawnMobDone() { return spawnMobDone; }
        public String spawnMobInvalid() { return spawnMobInvalid; }
        public String lightningDone() { return lightningDone; }
        public String fireballDone() { return fireballDone; }
        public String nukeDone() { return nukeDone; }
        public String antiochDone() { return antiochDone; }
        public String kittyCannonDone() { return kittyCannonDone; }
        public String beezookaDone() { return beezookaDone; }
        public String spawnerSet() { return spawnerSet; }
        public String spawnerNotFound() { return spawnerNotFound; }
        public String treePlaced() { return treePlaced; }
        public String treeFailed() { return treeFailed; }
        public String iceDone() { return iceDone; }
        public String snowDone() { return snowDone; }
        public String gcHeader() { return gcHeader; }
        public String itemDbHeader() { return itemDbHeader; }
        public String worldsHeader() { return worldsHeader; }
        public String worldTeleported() { return worldTeleported; }
        public String balanceSelf() { return balanceSelf; }
        public String balanceOther() { return balanceOther; }
        public String baltopHeader() { return baltopHeader; }
        public String baltopEntry() { return baltopEntry; }
        public String baltopFooter() { return baltopFooter; }
        public String baltopEmpty() { return baltopEmpty; }
        public String paySent() { return paySent; }
        public String payReceived() { return payReceived; }
        public String payConfirmRequired() { return payConfirmRequired; }
        public String paySelf() { return paySelf; }
        public String payTargetToggled() { return payTargetToggled; }
        public String payInsufficient() { return payInsufficient; }
        public String payInvalidAmount() { return payInvalidAmount; }
        public String payOutOfBounds() { return payOutOfBounds; }
        public String payRefunded() { return payRefunded; }
        public String payToggleUpdated() { return payToggleUpdated; }
        public String payConfirmUpdated() { return payConfirmUpdated; }
        public String worthFound() { return worthFound; }
        public String worthNone() { return worthNone; }
        public String worthSet() { return worthSet; }
        public String worthRemoved() { return worthRemoved; }
        public String sellSuccess() { return sellSuccess; }
        public String sellNothing() { return sellNothing; }
        public String sellProtectedSkipped() { return sellProtectedSkipped; }
        public String sellGuiTitle() { return sellGuiTitle; }
        public String commandCostCharged() { return commandCostCharged; }
        public String commandCostInsufficient() { return commandCostInsufficient; }
        public String signCreated() { return signCreated; }
        public String signRemoved() { return signRemoved; }
        public String signDisabled() { return signDisabled; }
        public String signInvalidFormat() { return signInvalidFormat; }
        public String signNoPermission() { return signNoPermission; }
        public String signProtected() { return signProtected; }
        public String signCooldown() { return signCooldown; }
        public String commandCooldownActive() { return commandCooldownActive; }
        public String discordDisabled() { return discordDisabled; }
        public String discordNotLinked() { return discordNotLinked; }
        public String discordAlreadyLinked() { return discordAlreadyLinked; }
        public String discordLinkCodeCreated() { return discordLinkCodeCreated; }
        public String discordLinkSuccess() { return discordLinkSuccess; }
        public String discordUnlinked() { return discordUnlinked; }
        public String discordStatusHeader() { return discordStatusHeader; }
        public String rtpStart() { return rtpStart; }
        public String rtpSuccess() { return rtpSuccess; }
        public String rtpFailed() { return rtpFailed; }
        public String rtpCooldown() { return rtpCooldown; }
        public String rtpWorldDisallowed() { return rtpWorldDisallowed; }
        public String rtpInsufficientFunds() { return rtpInsufficientFunds; }
        public String rtpCenterSet() { return rtpCenterSet; }
        public String homeRenamed() { return homeRenamed; }
        public String homeBedNotSet() { return homeBedNotSet; }
        public String homeBedTeleport() { return homeBedTeleport; }
        public String backNoDeathPerm() { return backNoDeathPerm; }
        public String ciConfirmOn() { return ciConfirmOn; }
        public String ciConfirmOff() { return ciConfirmOff; }
        public String ciConfirmRequired() { return ciConfirmRequired; }
        public String dumpCreated() { return dumpCreated; }
        public String discordBroadcastSent() { return discordBroadcastSent; }
        public String discordResyncDone() { return discordResyncDone; }
        public String kitNoSpace() { return kitNoSpace; }
        public String kitInsufficientFunds() { return kitInsufficientFunds; }
        public String kitCategoryNotFound() { return kitCategoryNotFound; }
        public String kitResetDone() { return kitResetDone; }
        public String customCmdDisabled() { return customCmdDisabled; }
        public String customCmdNoPermission() { return customCmdNoPermission; }
        public String customCmdCooldown() { return customCmdCooldown; }
        public String customCmdInvalidArg() { return customCmdInvalidArg; }
        public String customCmdRefunded() { return customCmdRefunded; }
        public String staffChatToggleOn() { return staffChatToggleOn; }
        public String staffChatToggleOff() { return staffChatToggleOff; }
        public String playtimeSelf() { return playtimeSelf; }
        public String playtimeOther() { return playtimeOther; }
        public String tpOfflineMissing() { return tpOfflineMissing; }
        public String tpOfflineDone() { return tpOfflineDone; }
        public String tpaAllSent() { return tpaAllSent; }
        public String editSignNotFound() { return editSignNotFound; }
        public String editSignProtected() { return editSignProtected; }
        public String editSignDone() { return editSignDone; }
        public String nightVisionToggle() { return nightVisionToggle; }
        public String tradeStocked() { return tradeStocked; }
        public String tradeCollected() { return tradeCollected; }
        public String tradeOutOfStock() { return tradeOutOfStock; }
        public String tradeSuccess() { return tradeSuccess; }
        public String spawnTeleportSelfDefault() { return spawnTeleportSelfDefault; }
        public String spawnTeleportOtherSenderDefault() { return spawnTeleportOtherSenderDefault; }
        public String spawnTeleportOtherTargetDefault() { return spawnTeleportOtherTargetDefault; }
        public String home_unsafe_set() { return home_unsafe_set; }
        public String home_unsafe_teleport() { return home_unsafe_teleport; }
        public String player_never_joined() { return player_never_joined; }
        public String player_lookup_ambiguous() { return player_lookup_ambiguous; }
        public String tpoff_success() { return tpoff_success; }
        public String tpoff_no_location() { return tpoff_no_location; }
        public String staff_chat_toggled_on() { return staff_chat_toggled_on; }
        public String staff_chat_toggled_off() { return staff_chat_toggled_off; }

        public static LocaleSnapshot defaults() {
            RawLocale d = new RawLocale();
            d.prefix = "<#33CCFF>[Ess] &r";
            d.playerOnly = "&cOnly players can run this command.";
            d.reloadSuccess = "&aReloaded config, locale, text files, {spawns} spawn(s), and {warps} warp(s).";
            d.reloadPartialFailure = "&eReload completed with warnings: &f{issues}";
            d.moduleListHeader = "<#33CCFF>--- RareCandyEssentials Modules ---";
            d.moduleListEntry = "&7 - &f{module}: {state}";
            d.moduleUpdated = "&aModule &f{module} &aset to &f{state}&a. Restart server to sync command registration.";
            d.moduleCoreLocked = "&cThe core module cannot be disabled.";
            d.moduleUnknown = "&cUnknown module '&f{module}&c'. Use /ess module list.";
            d.debugUpdated = "&aDebug logging set to &f{state}&a.";
            d.spawnSet = "&aSet spawn group &f{group} &aat &f{world} ({x}, {y}, {z})&a.";
            d.spawnTeleportSelf = "&aTeleported to spawn (&f{group}&a).";
            d.spawnTeleportOtherSender = "&aTeleported &f{player} &ato spawn (&f{group}&a).";
            d.spawnTeleportOtherTarget = "&aYou were teleported to spawn (&f{group}&a).";
            d.spawnNotSet = "&cNo spawn is configured for group '&f{group}&c' or 'default'.";
            d.spawnWorldMissing = "&cSpawn world '&f{world}&c' is not loaded.";
            d.firstJoinBroadcast = "<#FFCC00>Welcome &f{player} <#FFCC00>to the server for the first time!";
            d.helpHeader = "<#33CCFF>--- Help (Page {page}/{pages}) ---";
            d.helpEntry = "&e{command} &7- &f{description}";
            d.helpFooter = "&7Use /ehelp <page> to view more commands.";
            d.customTextNotFound = "&cCustom text page '&f{page}&c' was not found.";
            d.unknownPlayer = "&cPlayer '&f{player}&c' is not online.";
            d.infoHeader = "<#33CCFF>--- RareCandyEssentials Info ---";
            d.teleportWarmupStart = "&eTeleporting in &f{seconds}s&e. Do not move or take damage.";
            d.teleportWarmupTick = "&7Teleporting in &f{seconds}s&7...";
            d.teleportCancelledMove = "&cTeleport cancelled because you moved.";
            d.teleportCancelledDamage = "&cTeleport cancelled because you took damage.";
            d.teleportCancelledOther = "&cTeleport cancelled.";
            d.teleportCooldown = "&cYou must wait &f{remaining} &cbefore teleporting again.";
            d.teleportBlockedBattle = "&cYou cannot teleport while in a Pokemon battle.";
            d.teleportUnsafe = "&cNo safe landing location was found near the destination.";
            d.homeSet = "&aHome '&f{name}&a' set ({count}/{max}).";
            d.homeDeleted = "&aDeleted home '&f{name}&a'.";
            d.homeLimitReached = "&cHome limit reached (&f{count}/{max}&c).";
            d.homeNotFound = "&cHome '&f{name}&c' was not found.";
            d.homeInvalidName = "&cInvalid home name '&f{name}&c'. Use 1-32 letters, numbers, '_' or '-'.";
            d.homeListHeader = "<#33CCFF>--- Homes for {player} ({count}) ---";
            d.homeListEmpty = "&7No homes set.";
            d.homeListEntry = "&f{name} &7({world} {x}, {y}, {z})";
            d.homeTeleport = "&aTeleported to home '&f{name}&a'.";
            d.warpSet = "&aWarp '&f{name}&a' set at &f{world} ({x}, {y}, {z})&a.";
            d.warpDeleted = "&aDeleted warp '&f{name}&a'.";
            d.warpNotFound = "&cWarp '&f{name}&c' was not found.";
            d.warpInvalidName = "&cInvalid warp name '&f{name}&c'. Use 1-32 letters, numbers, '_' or '-'.";
            d.warpNoPermission = "&cYou do not have permission to use warp '&f{name}&c'.";
            d.warpListHeader = "<#33CCFF>--- Warps ({count}) ---";
            d.warpListEmpty = "&7No warps configured.";
            d.warpListEntry = "&e{name}";
            d.warpTeleportSelf = "&aTeleported to warp '&f{name}&a'.";
            d.warpTeleportOtherSender = "&aTeleported &f{player} &ato warp '&f{name}&a'.";
            d.warpTeleportOtherTarget = "&aYou were teleported to warp '&f{name}&a'.";
            d.backEmpty = "&cYou have no previous location to return to.";
            d.backTeleport = "&aReturned to your previous location.";
            d.backDeathSaved = "&7Use &e/back &7to return to your death location.";
            d.tpaSent = "&aSent teleport request to &f{player}&a. Expires in &f{seconds}s&a.";
            d.tpahereSent = "&aSent teleport-here request to &f{player}&a. Expires in &f{seconds}s&a.";
            d.tpaReceived = "&e{player} &7wants to teleport to you. ";
            d.tpahereReceived = "&e{player} &7wants you to teleport to them. ";
            d.tpaButtonAccept = "&a[Accept]";
            d.tpaButtonDeny = "&c[Deny]";
            d.tpaAcceptedSender = "&aTeleport request from &f{player} &aaccepted.";
            d.tpaAcceptedTarget = "&a{player} &aaccepted your teleport request.";
            d.tpaDeniedSender = "&eDenied teleport request from &f{player}&e.";
            d.tpaDeniedTarget = "&c{player} &cdenied your teleport request.";
            d.tpaCancelled = "&eCancelled your pending teleport request to &f{player}&e.";
            d.tpaExpired = "&cTeleport request expired.";
            d.tpaNonePending = "&cNo pending teleport request found.";
            d.tpaSelf = "&cYou cannot send a teleport request to yourself.";
            d.tpaToggleOn = "&eIncoming teleport requests: &cblocked&e.";
            d.tpaToggleOff = "&eIncoming teleport requests: &aallowed&e.";
            d.tpaTargetToggled = "&c{player} is currently blocking teleport requests.";
            d.tpaAutoOn = "&eAuto-accept teleport requests: &aenabled&e.";
            d.tpaAutoOff = "&eAuto-accept teleport requests: &cdisabled&e.";
            d.tpaAutoAccepted = "&aAuto-accepted teleport request from &f{player}&a.";
            d.tpSelf = "&aTeleported to &f{target}&a.";
            d.tpOther = "&aTeleported &f{player} &ato &f{target}&a.";
            d.tpPos = "&aTeleported to &f{world} ({x}, {y}, {z})&a.";
            d.tpAll = "&aTeleported &f{count} &aplayer(s) to &f{target}&a.";
            d.navSuccess = "&aMoved to &f{world} ({x}, {y}, {z})&a.";
            d.navNoSpot = "&cNo safe destination found.";
            d.navNoWall = "&cNo passable space found beyond that wall.";
            d.msgSent = "&6[me -> {target}] &f{message}";
            d.msgReceived = "&6[{sender} -> me] &f{message}";
            d.msgReplyEmpty = "&cYou have no one to reply to.";
            d.msgToggleOn = "&ePrivate messages: &cblocked&e.";
            d.msgToggleOff = "&ePrivate messages: &aallowed&e.";
            d.msgTargetToggled = "&c{player} is currently blocking private messages.";
            d.msgSelf = "&cYou cannot message yourself.";
            d.ignoreAdded = "&eNow ignoring &f{player}&e.";
            d.ignoreRemoved = "&eNo longer ignoring &f{player}&e.";
            d.ignoreSelf = "&cYou cannot ignore yourself.";
            d.ignoreExempt = "&c{player} cannot be ignored.";
            d.ignoreBlocked = "&c{player} is ignoring you.";
            d.ignoreListHeader = "<#33CCFF>--- Ignored Players ({count}) ---";
            d.ignoreListEmpty = "&7You are not ignoring anyone.";
            d.socialSpyOn = "&eSocialSpy: &aenabled&e.";
            d.socialSpyOff = "&eSocialSpy: &cdisabled&e.";
            d.socialSpyFormat = "{prefix}{sender} -> {target}: {message}";
            d.nickSet = "&aYour nickname is now &f{nick}&a.";
            d.nickSetOther = "&aSet &f{player}&a's nickname to &f{nick}&a.";
            d.nickReset = "&aYour nickname has been reset.";
            d.nickResetOther = "&aReset &f{player}&a's nickname.";
            d.nickInvalidLength = "&cNickname must be between {min} and {max} visible characters.";
            d.nickBlacklisted = "&cThat nickname contains a blocked word.";
            d.nickImpersonation = "&cThat nickname matches another player's username.";
            d.realnameHeader = "<#33CCFF>--- Realname Matches for '{query}' ---";
            d.realnameEmpty = "&7No players matched '{query}'.";
            d.realnameEntry = "&f{nick} &7-> &e{realname}";
            d.afkEnter = "&7* {player} is now AFK.";
            d.afkEnterReason = "&7* {player} is now AFK: {reason}";
            d.afkExit = "&7* {player} is no longer AFK.";
            d.afkKick = "You were kicked for being AFK too long.";
            d.mailSent = "&aMail sent to &f{player}&a.";
            d.mailTooLong = "&cMail message exceeds max length ({max} chars).";
            d.mailInboxFull = "&c{player}'s mailbox is full ({max} messages).";
            d.mailEmpty = "&7Your mailbox is empty.";
            d.mailHeader = "<#33CCFF>--- Mail (Page {page}/{pages}) ---";
            d.mailEntry = "&7[{age}] &e{sender}&7: &f{message}";
            d.mailCleared = "&aCleared &f{count} &amail message(s).";
            d.mailSendAll = "&aQueued mail to &f{count} &aplayer(s).";
            d.mailLoginNotice = "&eYou have &f{count} &eunread mail message(s). ";
            d.mailLoginButton = "&a[Click to Read Mail]";
            d.helpopSent = "&aYour message has been sent to online staff.";
            d.pingSelf = "&7Your ping: &a{ping}ms";
            d.pingOther = "&7{player}'s ping: &a{ping}ms";
            d.nearNone = "&7No players found within &f{radius} &7blocks.";
            d.nearHeader = "<#33CCFF>--- Nearby Players ({radius}m) ---";
            d.nearEntry = "&f{player} &7- &e{distance}m";
            d.seenOnline = "&a{player} &7is currently &aonline &7(for {duration}).";
            d.seenOffline = "&e{player} &7was last seen &f{duration} &7ago.";
            d.listHeader = "<#33CCFF>--- Online Players ({online}/{max}) ---";
            d.suicideDone = "&7Goodbye, cruel world.";
            d.banBroadcast = "&c{actor} &7banned &f{target}&7: &e{reason}";
            d.tempbanBroadcast = "&c{actor} &7temp-banned &f{target} &7for &f{duration}&7: &e{reason}";
            d.unbanSuccess = "&aUnbanned &f{target}&a.";
            d.banIpBroadcast = "&c{actor} &7IP-banned &f{ip}&7: &e{reason}";
            d.unbanIpSuccess = "&aUnbanned IP &f{ip}&a.";
            d.invalidIp = "&cInvalid IP address '&f{ip}&c'.";
            d.invalidDuration = "&cInvalid duration '&f{input}&c'. Use e.g. 30m, 2h, 1d12h.";
            d.kickBroadcast = "&c{actor} &7kicked &f{target}&7: &e{reason}";
            d.kickAllDone = "&aKicked &f{count} &aplayer(s): &e{reason}";
            d.muteBroadcast = "&c{actor} &7muted &f{target} &7({duration}): &e{reason}";
            d.muteNoticePerm = "&cYou are permanently muted: &e{reason}";
            d.muteNoticeTemp = "&cYou are muted for &f{remaining}&c: &e{reason}";
            d.muteBlockedChat = "&cYou cannot speak while muted ({remaining}).";
            d.muteBlockedCmd = "&cYou cannot use that command while muted.";
            d.unmuteSuccess = "&aUnmuted &f{target}&a.";
            d.punishmentExempt = "&c{target} is exempt from that action.";
            d.historyHeader = "<#33CCFF>--- Punishment History: {target} (Page {page}/{pages}) ---";
            d.historyEmpty = "&7No punishment history found for {target}.";
            d.historyEntry = "&7[#{id}] &c{type} &7({status}) &eby {actor} &7- &f{reason} &8[{age}]";
            d.jailSet = "&aJail '&f{name}&a' set at &f{world} ({x}, {y}, {z})&a.";
            d.jailDeleted = "&aDeleted jail '&f{name}&a'.";
            d.jailNotFound = "&cJail '&f{name}&c' was not found.";
            d.jailListHeader = "<#33CCFF>--- Jails ({count}) ---";
            d.jailListEmpty = "&7No jails configured.";
            d.jailBroadcast = "&c{actor} &7jailed &f{target} &7in &f{jail} &7({duration}): &e{reason}";
            d.jailBlockedAction = "&cYou cannot do that while jailed.";
            d.jailReleased = "&aReleased &f{target} &afrom jail.";
            d.vanishEnabled = "&aVanish enabled. You are now hidden from players.";
            d.vanishDisabled = "&eVanish disabled. You are now visible.";
            d.vanishEnabledOther = "&aEnabled vanish for &f{player}&a.";
            d.vanishDisabledOther = "&eDisabled vanish for &f{player}&e.";
            d.clearDone = "&aCleared &f{count} &aitem(s) from &f{player}&a.";
            d.sudoDone = "&aExecuted sudo action as &f{player}&a.";
            d.sudoExempt = "&c{player} is exempt from sudo.";
            d.kitCreated = "&aCreated kit '&f{name}&a' ({items} item(s), cooldown={cooldown}, oneTime={oneTime}).";
            d.kitDeleted = "&aDeleted kit '&f{name}&a'.";
            d.kitNotFound = "&cKit '&f{name}&c' was not found.";
            d.kitNoPermission = "&cYou do not have permission to claim kit '&f{name}&c'.";
            d.kitAlreadyClaimed = "&cYou have already claimed one-time kit '&f{name}&c'.";
            d.kitCooldown = "&cKit '&f{name}&c' is on cooldown for &f{remaining}&c.";
            d.kitGivenSelf = "&aReceived kit '&f{name}&a'.";
            d.kitGivenOther = "&aGave kit '&f{name}&a' to &f{player}&a.";
            d.kitListHeader = "<#33CCFF>--- Kits ({count}) ---";
            d.kitListEmpty = "&7No kits configured.";
            d.healSelf = "&aYou have been healed.";
            d.healOther = "&aHealed &f{player}&a.";
            d.feedSelf = "&aYour appetite has been sated.";
            d.feedOther = "&aFed &f{player}&a.";
            d.utilityCooldown = "&cWait &f{remaining} &cbefore using that again.";
            d.flyToggle = "&aFlight mode for &f{player}&a: &f{state}&a.";
            d.godToggle = "&aGod mode for &f{player}&a: &f{state}&a.";
            d.speedSet = "&aSet &f{type} &aspeed for &f{player}&a to &f{value}&a.";
            d.gamemodeSet = "&aSet gamemode for &f{player}&a to &f{mode}&a.";
            d.extDone = "&aExtinguished &f{player}&a.";
            d.burnDone = "&aSet &f{player} &aon fire for &f{seconds}s&a.";
            d.expUpdated = "&aUpdated experience for &f{player}&a (level={level}, total={total}).";
            d.restDone = "&aReset insomnia timer for &f{player}&a.";
            d.repairDone = "&aRepaired &f{count} &aitem(s).";
            d.repairNone = "&cNo damaged repairable items found.";
            d.hatDone = "&aEnjoy your new hat!";
            d.renameDone = "&aRenamed item to &r{name}&a.";
            d.renameCleared = "&aCleared custom item name.";
            d.loreUpdated = "&aUpdated item lore ({lines} line(s)).";
            d.enchantDone = "&aApplied &f{enchant} {level} &ato held item.";
            d.enchantRemoved = "&aRemoved &f{enchant} &afrom held item.";
            d.enchantUnsafeDenied = "&cUnsafe enchantment levels are not permitted.";
            d.enchantIncompatible = "&cThat enchantment cannot be applied to the held item.";
            d.giveDone = "&aGave &f{amount}x {item} &ato &f{player}&a.";
            d.moreDone = "&aFilled held stack to &f{amount}&a.";
            d.skullDone = "&aGave player head for &f{player}&a.";
            d.condenseDone = "&aCondensed &f{consumed} &aitem(s) into &f{created} &ablock(s).";
            d.condenseNone = "&7No plain condensable items found.";
            d.bookUnlocked = "&aConverted written book back to editable book.";
            d.breakDone = "&aBroke block at &f{x}, {y}, {z}&a.";
            d.breakUnbreakable = "&cYou cannot break that block.";
            d.compassInfo = "&7Facing: &e{dir} &7({yaw} deg)";
            d.depthInfo = "&7Depth: &fY={y} &7({diff} relative to sea level 63)";
            d.posInfo = "&7Position of &f{player}&7: &f{world} ({x}, {y}, {z}) &8yaw={yaw} pitch={pitch} chunk=({cx},{cz})";
            d.powerToolBound = "&aBound '&f{command}&a' to &f{item}&a.";
            d.powerToolCleared = "&aCleared powertool binding on &f{item}&a.";
            d.powerToolToggle = "&ePowerTools: &f{state}";
            d.unlimitedUpdated = "&aUnlimited mode for &f{item}&a: &f{state}&a.";
            d.worldTimeSet = "&aSet time in &f{world} &ato &f{time}&a.";
            d.worldWeatherSet = "&aSet weather in &f{world} &ato &f{weather}&a.";
            d.worldNotFound = "&cWorld '&f{world}&c' is not loaded.";
            d.ptimeSet = "&aSet personal time for &f{player} &ato &f{time}&a.";
            d.ptimeReset = "&aReset personal time for &f{player}&a.";
            d.pweatherSet = "&aSet personal weather for &f{player} &ato &f{weather}&a.";
            d.pweatherReset = "&aReset personal weather for &f{player}&a.";
            d.killDone = "&aKilled &f{player}&a.";
            d.killExempt = "&c{player} is exempt from /ekill.";
            d.killAllDone = "&aRemoved &f{count} &aentity/entities matching '&f{target}&a'.";
            d.spawnMobDone = "&aSpawned &f{count}x {entity}&a.";
            d.spawnMobInvalid = "&cInvalid or non-summonable entity '&f{entity}&c'.";
            d.lightningDone = "&aStruck lightning at &f{target}&a.";
            d.fireballDone = "&aLaunched fireball.";
            d.nukeDone = "&aSpawned TNT ring above &f{target}&a.";
            d.antiochDone = "&aSpawned TNT at target block.";
            d.kittyCannonDone = "&aLaunched kitty cannon!";
            d.beezookaDone = "&aLaunched beezooka!";
            d.spawnerSet = "&aUpdated spawner to &f{entity}&a.";
            d.spawnerNotFound = "&cLook directly at a mob spawner block.";
            d.treePlaced = "&aPlaced &f{type} &atree.";
            d.treeFailed = "&cCould not grow &f{type} &ctree at that spot.";
            d.iceDone = "&aConverted &f{count} &awater block(s) to ice.";
            d.snowDone = "&aPlaced &f{count} &asnow layer(s).";
            d.gcHeader = "<#33CCFF>--- Server Performance (/gc) ---";
            d.itemDbHeader = "<#33CCFF>--- Item Database (/itemdb) ---";
            d.worldsHeader = "<#33CCFF>--- Loaded Worlds ({count}) ---";
            d.worldTeleported = "&aTeleported &f{player} &ato world &f{world}&a.";
            d.balanceSelf = "&7Balance: &a{balance}";
            d.balanceOther = "&7Balance of &f{player}&7: &a{balance}";
            d.baltopHeader = "<#33CCFF>--- Balance Top (Page {page}/{pages}) | Total: {total} ---";
            d.baltopEntry = "&e#{rank} &f{player} &7- &a{balance}";
            d.baltopFooter = "&7Your rank: &f#{rank}";
            d.baltopEmpty = "&7No positive balances found.";
            d.paySent = "&aSent &f{amount} &ato &f{player}&a.";
            d.payReceived = "&aReceived &f{amount} &afrom &f{player}&a.";
            d.payConfirmRequired = "&eLarge payment! Repeat &f/pay {player} {amount} &ewithin 30s to confirm.";
            d.paySelf = "&cYou cannot pay yourself.";
            d.payTargetToggled = "&c{player} is not accepting payments.";
            d.payInsufficient = "&cInsufficient funds. Need &f{amount}&c.";
            d.payInvalidAmount = "&cInvalid amount '&f{input}&c'.";
            d.payOutOfBounds = "&cAmount must be between &f{min} &cand &f{max}&c.";
            d.payRefunded = "&cPayment failed; &f{amount} &chas been refunded.";
            d.payToggleUpdated = "&eIncoming payments: &f{state}";
            d.payConfirmUpdated = "&ePayment confirmation prompt: &f{state}";
            d.worthFound = "&7Worth of &f{amount}x {item}&7: &a{total} &7({unit} each)";
            d.worthNone = "&cItem '&f{item}&c' has no configured worth.";
            d.worthSet = "&aSet worth of &f{item} &ato &a{price}&a.";
            d.worthRemoved = "&aRemoved worth entry for &f{item}&a.";
            d.sellSuccess = "&aSold &f{count} &aitem(s) for &a{total}&a.";
            d.sellNothing = "&7No sellable items found.";
            d.sellProtectedSkipped = "&eSkipped &f{count} &eprotected custom item(s).";
            d.sellGuiTitle = "<#33CCFF>Sell Items (Close to Sell)";
            d.commandCostCharged = "&7Charged &f{amount} &7for &f/{command}&7.";
            d.commandCostInsufficient = "&cInsufficient funds (&f{amount}&c required for /{command}).";
            d.signCreated = "&aCreated &f[{type}] &asign.";
            d.signRemoved = "&eRemoved &f[{type}] &esign.";
            d.signDisabled = "&cSign type '&f{type}&c' is disabled.";
            d.signInvalidFormat = "&cInvalid format for &f[{type}] &csign.";
            d.signNoPermission = "&cYou do not have permission for this sign.";
            d.signProtected = "&cSneak while breaking to remove a protected Essentials sign.";
            d.signCooldown = "&cPlease wait briefly before using that sign again.";
            d.commandCooldownActive = "&cCommand /{command} is on cooldown for &f{remaining}&c.";
            d.discordDisabled = "&cDiscord integration is currently disabled.";
            d.discordNotLinked = "&7Your account is not linked to Discord. Use &e/discord link&7.";
            d.discordAlreadyLinked = "&7Your account is already linked to Discord user &f{tag} &7({id}).";
            d.discordLinkCodeCreated = "&aYour Discord link code is &e{code}&a. Post it in the Discord link channel within &f{seconds}s&a.";
            d.discordLinkSuccess = "&aLinked your Minecraft account to Discord user &f{tag}&a.";
            d.discordUnlinked = "&aUnlinked your Minecraft account from Discord.";
            d.discordStatusHeader = "<#33CCFF>--- Discord Bridge Status ---";
            d.rtpStart = "&7Searching for a safe random location in &f{world}&7...";
            d.rtpSuccess = "&aTeleported to &f{x}, {y}, {z} &ain &f{world}&a.";
            d.rtpFailed = "&cCould not find a safe random location after {attempts} attempts.";
            d.rtpCooldown = "&cYou must wait &f{remaining} &cbefore using /rtp again.";
            d.rtpWorldDisallowed = "&cRandom teleport is disabled in &f{world}&c.";
            d.rtpInsufficientFunds = "&cYou need &e{cost} &cto use /rtp.";
            d.rtpCenterSet = "&aSet RTP center for &f{world} &ato &f{x}, {z} &a(radius {min}..{max}).";
            d.homeRenamed = "&aRenamed home &f{old} &ato &f{new}&a.";
            d.homeBedNotSet = "&cYou do not have a valid bed or respawn anchor set.";
            d.homeBedTeleport = "&aTeleported to your bed spawn.";
            d.backNoDeathPerm = "&cYou do not have permission to /back to your death location.";
            d.ciConfirmOn = "&aInventory clear confirmation enabled.";
            d.ciConfirmOff = "&eInventory clear confirmation disabled.";
            d.ciConfirmRequired = "&eRun &f/clearinventory &eagain within &f30s &eto confirm clearing your inventory.";
            d.dumpCreated = "&aDiagnostic dump written to &f{path}&a.";
            d.discordBroadcastSent = "&aSent Discord broadcast to &f{target}&a.";
            d.discordResyncDone = "&aResynced Discord roles/nicknames for &f{count} &alinked player(s).";
            d.kitNoSpace = "&cNot enough free inventory space to claim kit '&f{name}&c'.";
            d.kitInsufficientFunds = "&cYou need &e{cost} &cto claim kit '&f{name}&c'.";
            d.kitCategoryNotFound = "&cKit category '&f{category}&c' was not found.";
            d.kitResetDone = "&aReset kit claim/cooldown '&f{kit}&a' for &f{player}&a.";
            d.customCmdDisabled = "&cCustom command '/{command}' is currently disabled.";
            d.customCmdNoPermission = "&cYou do not have permission to use '/{command}'.";
            d.customCmdCooldown = "&cYou must wait &f{remaining} &cbefore using '/{command}' again.";
            d.customCmdInvalidArg = "&c{reason}";
            d.customCmdRefunded = "&cCommand '/{command}' failed; &f{amount} &chas been refunded.";
            d.staffChatToggleOn = "&bStaff chat mode: &aenabled&b.";
            d.staffChatToggleOff = "&bStaff chat mode: &cdisabled&b.";
            d.playtimeSelf = "&7Your total playtime: &a{duration}";
            d.playtimeOther = "&7Playtime of &f{player}&7: &a{duration}";
            d.tpOfflineMissing = "&cNo offline logout location found for &f{player}&c.";
            d.tpOfflineDone = "&aTeleported to &f{player}&a's last offline location.";
            d.tpaAllSent = "&aSent teleport-here request to &f{count} &aplayer(s).";
            d.editSignNotFound = "&cLook directly at a sign block within 16 blocks.";
            d.editSignProtected = "&cYou cannot edit a registered Essentials sign without break permission.";
            d.editSignDone = "&aUpdated sign line &f{line}&a.";
            d.nightVisionToggle = "&aNight vision for &f{player}&a: &f{state}&a.";
            d.tradeStocked = "&aStocked trade sign (stock=&f{stock}&a).";
            d.tradeCollected = "&aCollected earnings from trade sign.";
            d.tradeOutOfStock = "&cThis trade sign is currently out of stock.";
            d.tradeSuccess = "&aTrade completed!";
            d.spawnTeleportSelfDefault = "&aTeleported to spawn.";
            d.spawnTeleportOtherSenderDefault = "&aTeleported &f{player} &ato spawn.";
            d.spawnTeleportOtherTargetDefault = "&aYou were teleported to spawn.";
            d.home_unsafe_set = "&cCannot set home here: {reason}.";
            d.home_unsafe_teleport = "&cTeleport cancelled: home '&f{name}&c' is unsafe ({reason}).";
            d.player_never_joined = "&cPlayer {player} has never joined this server.";
            d.player_lookup_ambiguous = "&eMultiple players matched '{input}': {matches}. Please type a more specific name.";
            d.tpoff_success = "&aTeleported to &f{player}&a's last location in &f{world} &7({x}, {y}, {z})&a.";
            d.tpoff_no_location = "&cNo saved or playerdata logout location found for &f{player}&c.";
            d.staff_chat_toggled_on = "&bStaff chat mode: &aenabled&b.";
            d.staff_chat_toggled_off = "&bStaff chat mode: &cdisabled&b.";
            return new LocaleSnapshot(d);
        }

        public static LocaleSnapshot fromRaw(RawLocale raw) {
            LocaleSnapshot d = defaults();
            if (raw == null) {
                return d;
            }
            RawLocale out = new RawLocale();
            out.prefix = nonNull(raw.prefix, d.prefix);
            out.playerOnly = nonBlank(raw.playerOnly, d.playerOnly);
            out.reloadSuccess = nonBlank(raw.reloadSuccess, d.reloadSuccess);
            out.reloadPartialFailure = nonBlank(raw.reloadPartialFailure, d.reloadPartialFailure);
            out.moduleListHeader = nonBlank(raw.moduleListHeader, d.moduleListHeader);
            out.moduleListEntry = nonBlank(raw.moduleListEntry, d.moduleListEntry);
            out.moduleUpdated = nonBlank(raw.moduleUpdated, d.moduleUpdated);
            out.moduleCoreLocked = nonBlank(raw.moduleCoreLocked, d.moduleCoreLocked);
            out.moduleUnknown = nonBlank(raw.moduleUnknown, d.moduleUnknown);
            out.debugUpdated = nonBlank(raw.debugUpdated, d.debugUpdated);
            out.spawnSet = nonBlank(raw.spawnSet, d.spawnSet);
            out.spawnTeleportSelf = nonBlank(raw.spawnTeleportSelf, d.spawnTeleportSelf);
            out.spawnTeleportOtherSender = nonBlank(raw.spawnTeleportOtherSender, d.spawnTeleportOtherSender);
            out.spawnTeleportOtherTarget = nonBlank(raw.spawnTeleportOtherTarget, d.spawnTeleportOtherTarget);
            out.spawnNotSet = nonBlank(raw.spawnNotSet, d.spawnNotSet);
            out.spawnWorldMissing = nonBlank(raw.spawnWorldMissing, d.spawnWorldMissing);
            out.firstJoinBroadcast = nonBlank(raw.firstJoinBroadcast, d.firstJoinBroadcast);
            out.helpHeader = nonBlank(raw.helpHeader, d.helpHeader);
            out.helpEntry = nonBlank(raw.helpEntry, d.helpEntry);
            out.helpFooter = nonBlank(raw.helpFooter, d.helpFooter);
            out.customTextNotFound = nonBlank(raw.customTextNotFound, d.customTextNotFound);
            out.unknownPlayer = nonBlank(raw.unknownPlayer, d.unknownPlayer);
            out.infoHeader = nonBlank(raw.infoHeader, d.infoHeader);
            out.teleportWarmupStart = nonBlank(raw.teleportWarmupStart, d.teleportWarmupStart);
            out.teleportWarmupTick = nonBlank(raw.teleportWarmupTick, d.teleportWarmupTick);
            out.teleportCancelledMove = nonBlank(raw.teleportCancelledMove, d.teleportCancelledMove);
            out.teleportCancelledDamage = nonBlank(raw.teleportCancelledDamage, d.teleportCancelledDamage);
            out.teleportCancelledOther = nonBlank(raw.teleportCancelledOther, d.teleportCancelledOther);
            out.teleportCooldown = nonBlank(raw.teleportCooldown, d.teleportCooldown);
            out.teleportBlockedBattle = nonBlank(raw.teleportBlockedBattle, d.teleportBlockedBattle);
            out.teleportUnsafe = nonBlank(raw.teleportUnsafe, d.teleportUnsafe);
            out.homeSet = nonBlank(raw.homeSet, d.homeSet);
            out.homeDeleted = nonBlank(raw.homeDeleted, d.homeDeleted);
            out.homeLimitReached = nonBlank(raw.homeLimitReached, d.homeLimitReached);
            out.homeNotFound = nonBlank(raw.homeNotFound, d.homeNotFound);
            out.homeInvalidName = nonBlank(raw.homeInvalidName, d.homeInvalidName);
            out.homeListHeader = nonBlank(raw.homeListHeader, d.homeListHeader);
            out.homeListEmpty = nonBlank(raw.homeListEmpty, d.homeListEmpty);
            out.homeListEntry = nonBlank(raw.homeListEntry, d.homeListEntry);
            out.homeTeleport = nonBlank(raw.homeTeleport, d.homeTeleport);
            out.warpSet = nonBlank(raw.warpSet, d.warpSet);
            out.warpDeleted = nonBlank(raw.warpDeleted, d.warpDeleted);
            out.warpNotFound = nonBlank(raw.warpNotFound, d.warpNotFound);
            out.warpInvalidName = nonBlank(raw.warpInvalidName, d.warpInvalidName);
            out.warpNoPermission = nonBlank(raw.warpNoPermission, d.warpNoPermission);
            out.warpListHeader = nonBlank(raw.warpListHeader, d.warpListHeader);
            out.warpListEmpty = nonBlank(raw.warpListEmpty, d.warpListEmpty);
            out.warpListEntry = nonBlank(raw.warpListEntry, d.warpListEntry);
            out.warpTeleportSelf = nonBlank(raw.warpTeleportSelf, d.warpTeleportSelf);
            out.warpTeleportOtherSender = nonBlank(raw.warpTeleportOtherSender, d.warpTeleportOtherSender);
            out.warpTeleportOtherTarget = nonBlank(raw.warpTeleportOtherTarget, d.warpTeleportOtherTarget);
            out.backEmpty = nonBlank(raw.backEmpty, d.backEmpty);
            out.backTeleport = nonBlank(raw.backTeleport, d.backTeleport);
            out.backDeathSaved = nonBlank(raw.backDeathSaved, d.backDeathSaved);
            out.tpaSent = nonBlank(raw.tpaSent, d.tpaSent);
            out.tpahereSent = nonBlank(raw.tpahereSent, d.tpahereSent);
            out.tpaReceived = nonBlank(raw.tpaReceived, d.tpaReceived);
            out.tpahereReceived = nonBlank(raw.tpahereReceived, d.tpahereReceived);
            out.tpaButtonAccept = nonBlank(raw.tpaButtonAccept, d.tpaButtonAccept);
            out.tpaButtonDeny = nonBlank(raw.tpaButtonDeny, d.tpaButtonDeny);
            out.tpaAcceptedSender = nonBlank(raw.tpaAcceptedSender, d.tpaAcceptedSender);
            out.tpaAcceptedTarget = nonBlank(raw.tpaAcceptedTarget, d.tpaAcceptedTarget);
            out.tpaDeniedSender = nonBlank(raw.tpaDeniedSender, d.tpaDeniedSender);
            out.tpaDeniedTarget = nonBlank(raw.tpaDeniedTarget, d.tpaDeniedTarget);
            out.tpaCancelled = nonBlank(raw.tpaCancelled, d.tpaCancelled);
            out.tpaExpired = nonBlank(raw.tpaExpired, d.tpaExpired);
            out.tpaNonePending = nonBlank(raw.tpaNonePending, d.tpaNonePending);
            out.tpaSelf = nonBlank(raw.tpaSelf, d.tpaSelf);
            out.tpaToggleOn = nonBlank(raw.tpaToggleOn, d.tpaToggleOn);
            out.tpaToggleOff = nonBlank(raw.tpaToggleOff, d.tpaToggleOff);
            out.tpaTargetToggled = nonBlank(raw.tpaTargetToggled, d.tpaTargetToggled);
            out.tpaAutoOn = nonBlank(raw.tpaAutoOn, d.tpaAutoOn);
            out.tpaAutoOff = nonBlank(raw.tpaAutoOff, d.tpaAutoOff);
            out.tpaAutoAccepted = nonBlank(raw.tpaAutoAccepted, d.tpaAutoAccepted);
            out.tpSelf = nonBlank(raw.tpSelf, d.tpSelf);
            out.tpOther = nonBlank(raw.tpOther, d.tpOther);
            out.tpPos = nonBlank(raw.tpPos, d.tpPos);
            out.tpAll = nonBlank(raw.tpAll, d.tpAll);
            out.navSuccess = nonBlank(raw.navSuccess, d.navSuccess);
            out.navNoSpot = nonBlank(raw.navNoSpot, d.navNoSpot);
            out.navNoWall = nonBlank(raw.navNoWall, d.navNoWall);
            out.msgSent = nonBlank(raw.msgSent, d.msgSent);
            out.msgReceived = nonBlank(raw.msgReceived, d.msgReceived);
            out.msgReplyEmpty = nonBlank(raw.msgReplyEmpty, d.msgReplyEmpty);
            out.msgToggleOn = nonBlank(raw.msgToggleOn, d.msgToggleOn);
            out.msgToggleOff = nonBlank(raw.msgToggleOff, d.msgToggleOff);
            out.msgTargetToggled = nonBlank(raw.msgTargetToggled, d.msgTargetToggled);
            out.msgSelf = nonBlank(raw.msgSelf, d.msgSelf);
            out.ignoreAdded = nonBlank(raw.ignoreAdded, d.ignoreAdded);
            out.ignoreRemoved = nonBlank(raw.ignoreRemoved, d.ignoreRemoved);
            out.ignoreSelf = nonBlank(raw.ignoreSelf, d.ignoreSelf);
            out.ignoreExempt = nonBlank(raw.ignoreExempt, d.ignoreExempt);
            out.ignoreBlocked = nonBlank(raw.ignoreBlocked, d.ignoreBlocked);
            out.ignoreListHeader = nonBlank(raw.ignoreListHeader, d.ignoreListHeader);
            out.ignoreListEmpty = nonBlank(raw.ignoreListEmpty, d.ignoreListEmpty);
            out.socialSpyOn = nonBlank(raw.socialSpyOn, d.socialSpyOn);
            out.socialSpyOff = nonBlank(raw.socialSpyOff, d.socialSpyOff);
            out.socialSpyFormat = nonBlank(raw.socialSpyFormat, d.socialSpyFormat);
            out.nickSet = nonBlank(raw.nickSet, d.nickSet);
            out.nickSetOther = nonBlank(raw.nickSetOther, d.nickSetOther);
            out.nickReset = nonBlank(raw.nickReset, d.nickReset);
            out.nickResetOther = nonBlank(raw.nickResetOther, d.nickResetOther);
            out.nickInvalidLength = nonBlank(raw.nickInvalidLength, d.nickInvalidLength);
            out.nickBlacklisted = nonBlank(raw.nickBlacklisted, d.nickBlacklisted);
            out.nickImpersonation = nonBlank(raw.nickImpersonation, d.nickImpersonation);
            out.realnameHeader = nonBlank(raw.realnameHeader, d.realnameHeader);
            out.realnameEmpty = nonBlank(raw.realnameEmpty, d.realnameEmpty);
            out.realnameEntry = nonBlank(raw.realnameEntry, d.realnameEntry);
            out.afkEnter = nonBlank(raw.afkEnter, d.afkEnter);
            out.afkEnterReason = nonBlank(raw.afkEnterReason, d.afkEnterReason);
            out.afkExit = nonBlank(raw.afkExit, d.afkExit);
            out.afkKick = nonBlank(raw.afkKick, d.afkKick);
            out.mailSent = nonBlank(raw.mailSent, d.mailSent);
            out.mailTooLong = nonBlank(raw.mailTooLong, d.mailTooLong);
            out.mailInboxFull = nonBlank(raw.mailInboxFull, d.mailInboxFull);
            out.mailEmpty = nonBlank(raw.mailEmpty, d.mailEmpty);
            out.mailHeader = nonBlank(raw.mailHeader, d.mailHeader);
            out.mailEntry = nonBlank(raw.mailEntry, d.mailEntry);
            out.mailCleared = nonBlank(raw.mailCleared, d.mailCleared);
            out.mailSendAll = nonBlank(raw.mailSendAll, d.mailSendAll);
            out.mailLoginNotice = nonBlank(raw.mailLoginNotice, d.mailLoginNotice);
            out.mailLoginButton = nonBlank(raw.mailLoginButton, d.mailLoginButton);
            out.helpopSent = nonBlank(raw.helpopSent, d.helpopSent);
            out.pingSelf = nonBlank(raw.pingSelf, d.pingSelf);
            out.pingOther = nonBlank(raw.pingOther, d.pingOther);
            out.nearNone = nonBlank(raw.nearNone, d.nearNone);
            out.nearHeader = nonBlank(raw.nearHeader, d.nearHeader);
            out.nearEntry = nonBlank(raw.nearEntry, d.nearEntry);
            out.seenOnline = nonBlank(raw.seenOnline, d.seenOnline);
            out.seenOffline = nonBlank(raw.seenOffline, d.seenOffline);
            out.listHeader = nonBlank(raw.listHeader, d.listHeader);
            out.suicideDone = nonBlank(raw.suicideDone, d.suicideDone);
            out.banBroadcast = nonBlank(raw.banBroadcast, d.banBroadcast);
            out.tempbanBroadcast = nonBlank(raw.tempbanBroadcast, d.tempbanBroadcast);
            out.unbanSuccess = nonBlank(raw.unbanSuccess, d.unbanSuccess);
            out.banIpBroadcast = nonBlank(raw.banIpBroadcast, d.banIpBroadcast);
            out.unbanIpSuccess = nonBlank(raw.unbanIpSuccess, d.unbanIpSuccess);
            out.invalidIp = nonBlank(raw.invalidIp, d.invalidIp);
            out.invalidDuration = nonBlank(raw.invalidDuration, d.invalidDuration);
            out.kickBroadcast = nonBlank(raw.kickBroadcast, d.kickBroadcast);
            out.kickAllDone = nonBlank(raw.kickAllDone, d.kickAllDone);
            out.muteBroadcast = nonBlank(raw.muteBroadcast, d.muteBroadcast);
            out.muteNoticePerm = nonBlank(raw.muteNoticePerm, d.muteNoticePerm);
            out.muteNoticeTemp = nonBlank(raw.muteNoticeTemp, d.muteNoticeTemp);
            out.muteBlockedChat = nonBlank(raw.muteBlockedChat, d.muteBlockedChat);
            out.muteBlockedCmd = nonBlank(raw.muteBlockedCmd, d.muteBlockedCmd);
            out.unmuteSuccess = nonBlank(raw.unmuteSuccess, d.unmuteSuccess);
            out.punishmentExempt = nonBlank(raw.punishmentExempt, d.punishmentExempt);
            out.historyHeader = nonBlank(raw.historyHeader, d.historyHeader);
            out.historyEmpty = nonBlank(raw.historyEmpty, d.historyEmpty);
            out.historyEntry = nonBlank(raw.historyEntry, d.historyEntry);
            out.jailSet = nonBlank(raw.jailSet, d.jailSet);
            out.jailDeleted = nonBlank(raw.jailDeleted, d.jailDeleted);
            out.jailNotFound = nonBlank(raw.jailNotFound, d.jailNotFound);
            out.jailListHeader = nonBlank(raw.jailListHeader, d.jailListHeader);
            out.jailListEmpty = nonBlank(raw.jailListEmpty, d.jailListEmpty);
            out.jailBroadcast = nonBlank(raw.jailBroadcast, d.jailBroadcast);
            out.jailBlockedAction = nonBlank(raw.jailBlockedAction, d.jailBlockedAction);
            out.jailReleased = nonBlank(raw.jailReleased, d.jailReleased);
            out.vanishEnabled = nonBlank(raw.vanishEnabled, d.vanishEnabled);
            out.vanishDisabled = nonBlank(raw.vanishDisabled, d.vanishDisabled);
            out.vanishEnabledOther = nonBlank(raw.vanishEnabledOther, d.vanishEnabledOther);
            out.vanishDisabledOther = nonBlank(raw.vanishDisabledOther, d.vanishDisabledOther);
            out.clearDone = nonBlank(raw.clearDone, d.clearDone);
            out.sudoDone = nonBlank(raw.sudoDone, d.sudoDone);
            out.sudoExempt = nonBlank(raw.sudoExempt, d.sudoExempt);
            out.kitCreated = nonBlank(raw.kitCreated, d.kitCreated);
            out.kitDeleted = nonBlank(raw.kitDeleted, d.kitDeleted);
            out.kitNotFound = nonBlank(raw.kitNotFound, d.kitNotFound);
            out.kitNoPermission = nonBlank(raw.kitNoPermission, d.kitNoPermission);
            out.kitAlreadyClaimed = nonBlank(raw.kitAlreadyClaimed, d.kitAlreadyClaimed);
            out.kitCooldown = nonBlank(raw.kitCooldown, d.kitCooldown);
            out.kitGivenSelf = nonBlank(raw.kitGivenSelf, d.kitGivenSelf);
            out.kitGivenOther = nonBlank(raw.kitGivenOther, d.kitGivenOther);
            out.kitListHeader = nonBlank(raw.kitListHeader, d.kitListHeader);
            out.kitListEmpty = nonBlank(raw.kitListEmpty, d.kitListEmpty);
            out.healSelf = nonBlank(raw.healSelf, d.healSelf);
            out.healOther = nonBlank(raw.healOther, d.healOther);
            out.feedSelf = nonBlank(raw.feedSelf, d.feedSelf);
            out.feedOther = nonBlank(raw.feedOther, d.feedOther);
            out.utilityCooldown = nonBlank(raw.utilityCooldown, d.utilityCooldown);
            out.flyToggle = nonBlank(raw.flyToggle, d.flyToggle);
            out.godToggle = nonBlank(raw.godToggle, d.godToggle);
            out.speedSet = nonBlank(raw.speedSet, d.speedSet);
            out.gamemodeSet = nonBlank(raw.gamemodeSet, d.gamemodeSet);
            out.extDone = nonBlank(raw.extDone, d.extDone);
            out.burnDone = nonBlank(raw.burnDone, d.burnDone);
            out.expUpdated = nonBlank(raw.expUpdated, d.expUpdated);
            out.restDone = nonBlank(raw.restDone, d.restDone);
            out.repairDone = nonBlank(raw.repairDone, d.repairDone);
            out.repairNone = nonBlank(raw.repairNone, d.repairNone);
            out.hatDone = nonBlank(raw.hatDone, d.hatDone);
            out.renameDone = nonBlank(raw.renameDone, d.renameDone);
            out.renameCleared = nonBlank(raw.renameCleared, d.renameCleared);
            out.loreUpdated = nonBlank(raw.loreUpdated, d.loreUpdated);
            out.enchantDone = nonBlank(raw.enchantDone, d.enchantDone);
            out.enchantRemoved = nonBlank(raw.enchantRemoved, d.enchantRemoved);
            out.enchantUnsafeDenied = nonBlank(raw.enchantUnsafeDenied, d.enchantUnsafeDenied);
            out.enchantIncompatible = nonBlank(raw.enchantIncompatible, d.enchantIncompatible);
            out.giveDone = nonBlank(raw.giveDone, d.giveDone);
            out.moreDone = nonBlank(raw.moreDone, d.moreDone);
            out.skullDone = nonBlank(raw.skullDone, d.skullDone);
            out.condenseDone = nonBlank(raw.condenseDone, d.condenseDone);
            out.condenseNone = nonBlank(raw.condenseNone, d.condenseNone);
            out.bookUnlocked = nonBlank(raw.bookUnlocked, d.bookUnlocked);
            out.breakDone = nonBlank(raw.breakDone, d.breakDone);
            out.breakUnbreakable = nonBlank(raw.breakUnbreakable, d.breakUnbreakable);
            out.compassInfo = nonBlank(raw.compassInfo, d.compassInfo);
            out.depthInfo = nonBlank(raw.depthInfo, d.depthInfo);
            out.posInfo = nonBlank(raw.posInfo, d.posInfo);
            out.powerToolBound = nonBlank(raw.powerToolBound, d.powerToolBound);
            out.powerToolCleared = nonBlank(raw.powerToolCleared, d.powerToolCleared);
            out.powerToolToggle = nonBlank(raw.powerToolToggle, d.powerToolToggle);
            out.unlimitedUpdated = nonBlank(raw.unlimitedUpdated, d.unlimitedUpdated);
            out.worldTimeSet = nonBlank(raw.worldTimeSet, d.worldTimeSet);
            out.worldWeatherSet = nonBlank(raw.worldWeatherSet, d.worldWeatherSet);
            out.worldNotFound = nonBlank(raw.worldNotFound, d.worldNotFound);
            out.ptimeSet = nonBlank(raw.ptimeSet, d.ptimeSet);
            out.ptimeReset = nonBlank(raw.ptimeReset, d.ptimeReset);
            out.pweatherSet = nonBlank(raw.pweatherSet, d.pweatherSet);
            out.pweatherReset = nonBlank(raw.pweatherReset, d.pweatherReset);
            out.killDone = nonBlank(raw.killDone, d.killDone);
            out.killExempt = nonBlank(raw.killExempt, d.killExempt);
            out.killAllDone = nonBlank(raw.killAllDone, d.killAllDone);
            out.spawnMobDone = nonBlank(raw.spawnMobDone, d.spawnMobDone);
            out.spawnMobInvalid = nonBlank(raw.spawnMobInvalid, d.spawnMobInvalid);
            out.lightningDone = nonBlank(raw.lightningDone, d.lightningDone);
            out.fireballDone = nonBlank(raw.fireballDone, d.fireballDone);
            out.nukeDone = nonBlank(raw.nukeDone, d.nukeDone);
            out.antiochDone = nonBlank(raw.antiochDone, d.antiochDone);
            out.kittyCannonDone = nonBlank(raw.kittyCannonDone, d.kittyCannonDone);
            out.beezookaDone = nonBlank(raw.beezookaDone, d.beezookaDone);
            out.spawnerSet = nonBlank(raw.spawnerSet, d.spawnerSet);
            out.spawnerNotFound = nonBlank(raw.spawnerNotFound, d.spawnerNotFound);
            out.treePlaced = nonBlank(raw.treePlaced, d.treePlaced);
            out.treeFailed = nonBlank(raw.treeFailed, d.treeFailed);
            out.iceDone = nonBlank(raw.iceDone, d.iceDone);
            out.snowDone = nonBlank(raw.snowDone, d.snowDone);
            out.gcHeader = nonBlank(raw.gcHeader, d.gcHeader);
            out.itemDbHeader = nonBlank(raw.itemDbHeader, d.itemDbHeader);
            out.worldsHeader = nonBlank(raw.worldsHeader, d.worldsHeader);
            out.worldTeleported = nonBlank(raw.worldTeleported, d.worldTeleported);
            out.balanceSelf = nonBlank(raw.balanceSelf, d.balanceSelf);
            out.balanceOther = nonBlank(raw.balanceOther, d.balanceOther);
            out.baltopHeader = nonBlank(raw.baltopHeader, d.baltopHeader);
            out.baltopEntry = nonBlank(raw.baltopEntry, d.baltopEntry);
            out.baltopFooter = nonBlank(raw.baltopFooter, d.baltopFooter);
            out.baltopEmpty = nonBlank(raw.baltopEmpty, d.baltopEmpty);
            out.paySent = nonBlank(raw.paySent, d.paySent);
            out.payReceived = nonBlank(raw.payReceived, d.payReceived);
            out.payConfirmRequired = nonBlank(raw.payConfirmRequired, d.payConfirmRequired);
            out.paySelf = nonBlank(raw.paySelf, d.paySelf);
            out.payTargetToggled = nonBlank(raw.payTargetToggled, d.payTargetToggled);
            out.payInsufficient = nonBlank(raw.payInsufficient, d.payInsufficient);
            out.payInvalidAmount = nonBlank(raw.payInvalidAmount, d.payInvalidAmount);
            out.payOutOfBounds = nonBlank(raw.payOutOfBounds, d.payOutOfBounds);
            out.payRefunded = nonBlank(raw.payRefunded, d.payRefunded);
            out.payToggleUpdated = nonBlank(raw.payToggleUpdated, d.payToggleUpdated);
            out.payConfirmUpdated = nonBlank(raw.payConfirmUpdated, d.payConfirmUpdated);
            out.worthFound = nonBlank(raw.worthFound, d.worthFound);
            out.worthNone = nonBlank(raw.worthNone, d.worthNone);
            out.worthSet = nonBlank(raw.worthSet, d.worthSet);
            out.worthRemoved = nonBlank(raw.worthRemoved, d.worthRemoved);
            out.sellSuccess = nonBlank(raw.sellSuccess, d.sellSuccess);
            out.sellNothing = nonBlank(raw.sellNothing, d.sellNothing);
            out.sellProtectedSkipped = nonBlank(raw.sellProtectedSkipped, d.sellProtectedSkipped);
            out.sellGuiTitle = nonBlank(raw.sellGuiTitle, d.sellGuiTitle);
            out.commandCostCharged = nonBlank(raw.commandCostCharged, d.commandCostCharged);
            out.commandCostInsufficient = nonBlank(raw.commandCostInsufficient, d.commandCostInsufficient);
            out.signCreated = nonBlank(raw.signCreated, d.signCreated);
            out.signRemoved = nonBlank(raw.signRemoved, d.signRemoved);
            out.signDisabled = nonBlank(raw.signDisabled, d.signDisabled);
            out.signInvalidFormat = nonBlank(raw.signInvalidFormat, d.signInvalidFormat);
            out.signNoPermission = nonBlank(raw.signNoPermission, d.signNoPermission);
            out.signProtected = nonBlank(raw.signProtected, d.signProtected);
            out.signCooldown = nonBlank(raw.signCooldown, d.signCooldown);
            out.commandCooldownActive = nonBlank(raw.commandCooldownActive, d.commandCooldownActive);
            out.discordDisabled = nonBlank(raw.discordDisabled, d.discordDisabled);
            out.discordNotLinked = nonBlank(raw.discordNotLinked, d.discordNotLinked);
            out.discordAlreadyLinked = nonBlank(raw.discordAlreadyLinked, d.discordAlreadyLinked);
            out.discordLinkCodeCreated = nonBlank(raw.discordLinkCodeCreated, d.discordLinkCodeCreated);
            out.discordLinkSuccess = nonBlank(raw.discordLinkSuccess, d.discordLinkSuccess);
            out.discordUnlinked = nonBlank(raw.discordUnlinked, d.discordUnlinked);
            out.discordStatusHeader = nonBlank(raw.discordStatusHeader, d.discordStatusHeader);
            out.rtpStart = nonBlank(raw.rtpStart, d.rtpStart);
            out.rtpSuccess = nonBlank(raw.rtpSuccess, d.rtpSuccess);
            out.rtpFailed = nonBlank(raw.rtpFailed, d.rtpFailed);
            out.rtpCooldown = nonBlank(raw.rtpCooldown, d.rtpCooldown);
            out.rtpWorldDisallowed = nonBlank(raw.rtpWorldDisallowed, d.rtpWorldDisallowed);
            out.rtpInsufficientFunds = nonBlank(raw.rtpInsufficientFunds, d.rtpInsufficientFunds);
            out.rtpCenterSet = nonBlank(raw.rtpCenterSet, d.rtpCenterSet);
            out.homeRenamed = nonBlank(raw.homeRenamed, d.homeRenamed);
            out.homeBedNotSet = nonBlank(raw.homeBedNotSet, d.homeBedNotSet);
            out.homeBedTeleport = nonBlank(raw.homeBedTeleport, d.homeBedTeleport);
            out.backNoDeathPerm = nonBlank(raw.backNoDeathPerm, d.backNoDeathPerm);
            out.ciConfirmOn = nonBlank(raw.ciConfirmOn, d.ciConfirmOn);
            out.ciConfirmOff = nonBlank(raw.ciConfirmOff, d.ciConfirmOff);
            out.ciConfirmRequired = nonBlank(raw.ciConfirmRequired, d.ciConfirmRequired);
            out.dumpCreated = nonBlank(raw.dumpCreated, d.dumpCreated);
            out.discordBroadcastSent = nonBlank(raw.discordBroadcastSent, d.discordBroadcastSent);
            out.discordResyncDone = nonBlank(raw.discordResyncDone, d.discordResyncDone);
            out.kitNoSpace = nonBlank(raw.kitNoSpace, d.kitNoSpace);
            out.kitInsufficientFunds = nonBlank(raw.kitInsufficientFunds, d.kitInsufficientFunds);
            out.kitCategoryNotFound = nonBlank(raw.kitCategoryNotFound, d.kitCategoryNotFound);
            out.kitResetDone = nonBlank(raw.kitResetDone, d.kitResetDone);
            out.customCmdDisabled = nonBlank(raw.customCmdDisabled, d.customCmdDisabled);
            out.customCmdNoPermission = nonBlank(raw.customCmdNoPermission, d.customCmdNoPermission);
            out.customCmdCooldown = nonBlank(raw.customCmdCooldown, d.customCmdCooldown);
            out.customCmdInvalidArg = nonBlank(raw.customCmdInvalidArg, d.customCmdInvalidArg);
            out.customCmdRefunded = nonBlank(raw.customCmdRefunded, d.customCmdRefunded);
            out.staffChatToggleOn = nonBlank(raw.staffChatToggleOn, d.staffChatToggleOn);
            out.staffChatToggleOff = nonBlank(raw.staffChatToggleOff, d.staffChatToggleOff);
            out.playtimeSelf = nonBlank(raw.playtimeSelf, d.playtimeSelf);
            out.playtimeOther = nonBlank(raw.playtimeOther, d.playtimeOther);
            out.tpOfflineMissing = nonBlank(raw.tpOfflineMissing, d.tpOfflineMissing);
            out.tpOfflineDone = nonBlank(raw.tpOfflineDone, d.tpOfflineDone);
            out.tpaAllSent = nonBlank(raw.tpaAllSent, d.tpaAllSent);
            out.editSignNotFound = nonBlank(raw.editSignNotFound, d.editSignNotFound);
            out.editSignProtected = nonBlank(raw.editSignProtected, d.editSignProtected);
            out.editSignDone = nonBlank(raw.editSignDone, d.editSignDone);
            out.nightVisionToggle = nonBlank(raw.nightVisionToggle, d.nightVisionToggle);
            out.tradeStocked = nonBlank(raw.tradeStocked, d.tradeStocked);
            out.tradeCollected = nonBlank(raw.tradeCollected, d.tradeCollected);
            out.tradeOutOfStock = nonBlank(raw.tradeOutOfStock, d.tradeOutOfStock);
            out.tradeSuccess = nonBlank(raw.tradeSuccess, d.tradeSuccess);
            out.spawnTeleportSelfDefault = nonBlank(raw.spawnTeleportSelfDefault, d.spawnTeleportSelfDefault);
            out.spawnTeleportOtherSenderDefault = nonBlank(raw.spawnTeleportOtherSenderDefault, d.spawnTeleportOtherSenderDefault);
            out.spawnTeleportOtherTargetDefault = nonBlank(raw.spawnTeleportOtherTargetDefault, d.spawnTeleportOtherTargetDefault);
            out.home_unsafe_set = nonBlank(raw.home_unsafe_set, d.home_unsafe_set);
            out.home_unsafe_teleport = nonBlank(raw.home_unsafe_teleport, d.home_unsafe_teleport);
            out.player_never_joined = nonBlank(raw.player_never_joined, d.player_never_joined);
            out.player_lookup_ambiguous = nonBlank(raw.player_lookup_ambiguous, d.player_lookup_ambiguous);
            out.tpoff_success = nonBlank(raw.tpoff_success, d.tpoff_success);
            out.tpoff_no_location = nonBlank(raw.tpoff_no_location, d.tpoff_no_location);
            out.staff_chat_toggled_on = nonBlank(raw.staff_chat_toggled_on, d.staff_chat_toggled_on);
            out.staff_chat_toggled_off = nonBlank(raw.staff_chat_toggled_off, d.staff_chat_toggled_off);
            return new LocaleSnapshot(out);
        }

        private static String nonNull(String value, String fallback) {
            return value != null ? value : fallback;
        }

        private static String nonBlank(String value, String fallback) {
            return (value != null && !value.isBlank()) ? value : fallback;
        }
    }
}
