package com.rarecandy.essentials.config;

import java.nio.file.Path;
import java.util.ArrayList;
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
            "signs",
            "discord"
    );

    public static final List<String> DEFAULT_NICKNAME_BLACKLIST = List.of(
            "admin",
            "owner",
            "staff",
            "console",
            "server",
            "mod"
    );

    public static final List<String> DEFAULT_MUTE_BLOCKED_COMMANDS = List.of(
            "msg", "m", "w", "tell", "emsg", "etell", "ewhisper", "r", "reply", "me", "eme", "mail", "say", "teammsg", "tm"
    );

    public static final List<String> DEFAULT_JAIL_ALLOWED_COMMANDS = List.of(
            "helpop", "ac", "rules", "motd", "ehelp"
    );

    public static final List<String> DEFAULT_ENABLED_SIGNS = List.of(
            "buy", "sell", "balance", "free", "disposal", "kit", "warp",
            "heal", "repair", "time", "weather", "gamemode", "enchant", "mail", "spawnmob", "trade"
    );

    public static final List<String> DEFAULT_AUTO_BROADCAST_MESSAGES = List.of(
            "&7Welcome to the server! Use &e/ehelp &7to browse available commands.",
            "&7Need help? Message online staff with &e/helpop <message>&7."
    );

    public static final List<String> DEFAULT_RTP_ALLOWED_WORLDS = List.of("minecraft:overworld");

    public static final List<String> DEFAULT_RTP_BLOCKED_BIOMES = List.of(
            "minecraft:ocean",
            "minecraft:deep_ocean",
            "minecraft:warm_ocean",
            "minecraft:lukewarm_ocean",
            "minecraft:cold_ocean",
            "minecraft:frozen_ocean",
            "minecraft:deep_cold_ocean",
            "minecraft:deep_frozen_ocean",
            "minecraft:deep_lukewarm_ocean",
            "minecraft:river",
            "minecraft:frozen_river"
    );

    public record RtpCenter(double x, double z, int minRadius, int maxRadius) {
    }

    private static final AtomicReference<ConfigSnapshot> SNAPSHOT = new AtomicReference<>(ConfigSnapshot.defaults());

    private EssentialsConfig() {
    }

    public static ConfigSnapshot get() {
        return SNAPSHOT.get();
    }

    public static ConfigSnapshot load(Path configRootDir) {
        return loadWithReport(configRootDir, new ArrayList<>());
    }

    public static ConfigSnapshot loadWithReport(Path configRootDir, List<String> issuesOut) {
        RawConfig raw = SplitTomlConfigs.loadAll(configRootDir, issuesOut);
        ConfigSnapshot snapshot = ConfigSnapshot.fromRaw(raw);
        SNAPSHOT.set(snapshot);
        return snapshot;
    }

    public static boolean save(Path configRootDir, ConfigSnapshot snapshot) {
        if (configRootDir == null || snapshot == null) {
            return false;
        }
        boolean ok = SplitTomlConfigs.saveAll(configRootDir, snapshot);
        if (ok) {
            SNAPSHOT.set(snapshot);
        }
        return ok;
    }

    public static boolean saveModules(Path configRootDir, ConfigSnapshot snapshot) {
        if (configRootDir == null || snapshot == null) {
            return false;
        }
        boolean ok = SplitTomlConfigs.saveCore(configRootDir, snapshot);
        if (ok) {
            SNAPSHOT.set(snapshot);
        }
        return ok;
    }

    public static boolean saveRtpCenters(Path configRootDir, ConfigSnapshot snapshot) {
        if (configRootDir == null || snapshot == null) {
            return false;
        }
        boolean ok = SplitTomlConfigs.saveRtpCenters(configRootDir, snapshot.rtpCenterByWorld());
        if (ok) {
            SNAPSHOT.set(snapshot);
        }
        return ok;
    }

    public static Path resolveSectionFile(Path configRootDir, String fileName) {
        return TomlConfigLoader.configDir(resolveModDir(configRootDir)).resolve(fileName);
    }

    public static Path resolveConfigDir(Path configRootDir) {
        return TomlConfigLoader.configDir(resolveModDir(configRootDir));
    }

    public static Path resolveLangDir(Path configRootDir) {
        return TomlConfigLoader.langDir(resolveModDir(configRootDir));
    }

    public static Path resolveDataDir(Path configRootDir) {
        return TomlConfigLoader.dataDir(resolveModDir(configRootDir));
    }

    public static Path resolveDumpsDir(Path configRootDir) {
        return TomlConfigLoader.dumpsDir(resolveModDir(configRootDir));
    }

    public static Path resolveBackupsDir(Path configRootDir) {
        return TomlConfigLoader.backupsDir(resolveModDir(configRootDir));
    }

    public static List<String> splitConfigFileNames() {
        return SplitTomlConfigs.allFileNames();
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
        map.put("chat", true);
        map.put("mail", true);
        map.put("afk", true);
        map.put("moderation", true);
        map.put("kits", true);
        map.put("utility", true);
        map.put("world", true);
        map.put("economy", true);
        map.put("signs", true);
        map.put("discord", false);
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
        public Boolean overrideVanillaMessaging;
        public Boolean overrideVanillaMe;
        public Boolean enableChatFormatting;
        public String chatFormat;
        public String nicknamePrefix;
        public Integer nicknameMinLength;
        public Integer nicknameMaxLength;
        public Boolean nicknameAllowFormatting;
        public List<String> nicknameBlacklist;
        public Integer afkAutoSeconds;
        public Integer afkAutoKickSeconds;
        public Boolean afkFreezeOnAfk;
        public Boolean afkCancelOnMove;
        public Boolean afkCancelOnChat;
        public Boolean afkCancelOnCommand;
        public Boolean afkBroadcast;
        public Integer mailMaxLength;
        public Integer mailMaxInboxPerPlayer;
        public Boolean mailNotifyOnJoin;
        public Integer nearDefaultRadius;
        public Integer nearMaxRadius;
        public String broadcastPrefix;
        public String helpopPrefix;
        public String socialSpyPrefix;
        public Boolean overrideVanillaModeration;
        public String defaultBanReason;
        public String defaultKickReason;
        public String defaultMuteReason;
        public String defaultJailReason;
        public List<String> muteBlockedCommands;
        public List<String> jailAllowedCommands;
        public Double jailMaxEscapeRadius;
        public Boolean jailInvulnerable;
        public Boolean vanishHideFromTabList;
        public Boolean vanishSuppressJoinQuit;
        public Boolean vanishPreventPickup;
        public Boolean vanishPreventMobAggro;
        public Boolean vanishSilentContainerPeek;
        public Boolean vanishPersistAcrossRelog;
        public Boolean moderationWebhookEnabled;
        public String moderationWebhookUrl;
        public Boolean broadcastPunishments;
        public Integer historyEntriesPerPage;
        public Boolean overrideVanillaUtility;
        public String firstJoinKit;
        public Boolean kitGuiPreviewEnabled;
        public Double maxSpeedMultiplier;
        public Double defaultWalkSpeed;
        public Double defaultFlySpeed;
        public Boolean godModeDisableOnWorldChange;
        public Boolean godModePreventHungerLoss;
        public Boolean healClearsNegativeEffects;
        public Integer healCooldownSeconds;
        public Integer feedCooldownSeconds;
        public Integer repairCooldownSeconds;
        public Boolean unsafeEnchantmentsAllowed;
        public Integer maxUnsafeEnchantLevel;
        public Integer renameMaxLength;
        public Integer loreMaxLines;
        public Integer loreMaxLineLength;
        public Boolean powerToolEnabled;
        public Long powerToolCooldownMillis;
        public Integer maxBreakDistance;
        public Boolean allowUnlimitedItems;
        public Integer defaultGiveAmount;
        public Boolean overrideVanillaWorld;
        public Boolean protectPixelmonOnKillAll;
        public Boolean protectNamedEntitiesOnKillAll;
        public Boolean protectTamedAndLeashedOnKillAll;
        public Boolean protectDisplayAndHologramsOnKillAll;
        public Integer maxKillAllRadius;
        public Integer maxSpawnMobCount;
        public Boolean funCommandsBreakBlocks;
        public Integer iceSnowMaxRadius;
        public Boolean keepInvPermissionEnabled;
        public Boolean keepXpPermissionEnabled;
        public String respawnPriority;
        public String defaultCurrency;
        public String minPayAmount;
        public String maxPayAmount;
        public Integer payCooldownSeconds;
        public String payConfirmThreshold;
        public Boolean allowOfflinePay;
        public Integer baltopCacheSeconds;
        public Integer baltopEntriesPerPage;
        public Boolean baltopExcludeZeroBalances;
        public Boolean baltopRespectVanish;
        public Boolean sellProtectCustomItems;
        public Boolean sellGuiEnabled;
        public Boolean commandCostsEnabled;
        public Map<String, String> commandCosts;
        public List<String> enabledSigns;
        public Long signUseCooldownMillis;
        public Boolean signProtectFromExplosions;
        public Boolean signRequireSneakToBreak;
        public Boolean enableCustomJoinQuitMessages;
        public String joinMessage;
        public String quitMessage;
        public String firstJoinMessage;
        public Boolean staffChatEnabled;
        public String staffChatPrefix;
        public String staffChatFormat;
        public Boolean autoBroadcastEnabled;
        public Integer autoBroadcastIntervalSeconds;
        public Boolean autoBroadcastRandom;
        public String autoBroadcastPrefix;
        public List<String> autoBroadcastMessages;
        public Boolean commandCooldownsEnabled;
        public Map<String, Long> commandCooldowns;
        public Integer chatRadius;
        public Map<String, String> groupChatFormats;
        public Boolean rtpEnabled;
        public List<String> rtpAllowedWorlds;
        public List<String> rtpBlockedBiomes;
        public Integer rtpMinRadius;
        public Integer rtpMaxRadius;
        public Integer rtpMaxAttempts;
        public Integer rtpCooldownSeconds;
        public Integer rtpWarmupSeconds;
        public String rtpCost;
        public Map<String, RtpCenter> rtpCenterByWorld;
        public Boolean homesGuiDefault;
        public Boolean warpsGuiDefault;
        public Boolean staffGuiEnabled;
        public Boolean splitBackPermissions;
        public Boolean strictLuckPermsMode;
        public Boolean strictLuckPermsOpBypass;
        public Boolean overrideVanillaTell;
        public Boolean overrideVanillaSay;
        public Integer spawnWarmupSeconds;
        public Boolean blockUnsafeSetHome;
        public Boolean blockUnsafeHomeTeleport;
        public String staffChatTriggerPrefix;
        public String sayFormat;
        public Boolean relaySayToDiscord;
        public Boolean enableTablistFormatting;
        public List<String> tablistAutoDisableModIds;
        public String tablistFormat;
        public String tablistAfkTag;

        public static RawConfig defaults() {
            return fromSnapshot(ConfigSnapshot.defaults());
        }

        public static RawConfig fromSnapshot(ConfigSnapshot s) {
            RawConfig raw = new RawConfig();
            raw.modules = new LinkedHashMap<>(s.modules());
            raw.respectEcoBridge = s.respectEcoBridge();
            raw.enableRootEcoCommands = s.enableRootEcoCommands();
            raw.teleportToSpawnOnFirstJoin = s.teleportToSpawnOnFirstJoin();
            raw.respawnAtSpawn = s.respawnAtSpawn();
            raw.announceFirstJoin = s.announceFirstJoin();
            raw.firstJoinSpawnGroup = s.firstJoinSpawnGroup();
            raw.showMotdOnJoin = s.showMotdOnJoin();
            raw.helpLinesPerPage = s.helpLinesPerPage();
            raw.debug = s.debug();
            raw.teleportWarmupSeconds = s.teleportWarmupSeconds();
            raw.teleportCooldownSeconds = s.teleportCooldownSeconds();
            raw.cancelWarmupOnMove = s.cancelWarmupOnMove();
            raw.cancelWarmupOnDamage = s.cancelWarmupOnDamage();
            raw.warmupMoveThresholdBlocks = s.warmupMoveThresholdBlocks();
            raw.safeTeleportEnabled = s.safeTeleportEnabled();
            raw.safeTeleportSearchRadius = s.safeTeleportSearchRadius();
            raw.blockTeleportInBattle = s.blockTeleportInBattle();
            raw.tpaExpireSeconds = s.tpaExpireSeconds();
            raw.defaultMaxHomes = s.defaultMaxHomes();
            raw.perWarpPermission = s.perWarpPermission();
            raw.saveBackOnTeleport = s.saveBackOnTeleport();
            raw.saveBackOnDeath = s.saveBackOnDeath();
            raw.overrideVanillaTp = s.overrideVanillaTp();
            raw.maxJumpDistance = s.maxJumpDistance();
            raw.maxThruDistance = s.maxThruDistance();
            raw.overrideVanillaMessaging = s.overrideVanillaMessaging();
            raw.overrideVanillaMe = s.overrideVanillaMe();
            raw.enableChatFormatting = s.enableChatFormatting();
            raw.chatFormat = s.chatFormat();
            raw.nicknamePrefix = s.nicknamePrefix();
            raw.nicknameMinLength = s.nicknameMinLength();
            raw.nicknameMaxLength = s.nicknameMaxLength();
            raw.nicknameAllowFormatting = s.nicknameAllowFormatting();
            raw.nicknameBlacklist = new ArrayList<>(s.nicknameBlacklist());
            raw.afkAutoSeconds = s.afkAutoSeconds();
            raw.afkAutoKickSeconds = s.afkAutoKickSeconds();
            raw.afkFreezeOnAfk = s.afkFreezeOnAfk();
            raw.afkCancelOnMove = s.afkCancelOnMove();
            raw.afkCancelOnChat = s.afkCancelOnChat();
            raw.afkCancelOnCommand = s.afkCancelOnCommand();
            raw.afkBroadcast = s.afkBroadcast();
            raw.mailMaxLength = s.mailMaxLength();
            raw.mailMaxInboxPerPlayer = s.mailMaxInboxPerPlayer();
            raw.mailNotifyOnJoin = s.mailNotifyOnJoin();
            raw.nearDefaultRadius = s.nearDefaultRadius();
            raw.nearMaxRadius = s.nearMaxRadius();
            raw.broadcastPrefix = s.broadcastPrefix();
            raw.helpopPrefix = s.helpopPrefix();
            raw.socialSpyPrefix = s.socialSpyPrefix();
            raw.overrideVanillaModeration = s.overrideVanillaModeration();
            raw.defaultBanReason = s.defaultBanReason();
            raw.defaultKickReason = s.defaultKickReason();
            raw.defaultMuteReason = s.defaultMuteReason();
            raw.defaultJailReason = s.defaultJailReason();
            raw.muteBlockedCommands = new ArrayList<>(s.muteBlockedCommands());
            raw.jailAllowedCommands = new ArrayList<>(s.jailAllowedCommands());
            raw.jailMaxEscapeRadius = s.jailMaxEscapeRadius();
            raw.jailInvulnerable = s.jailInvulnerable();
            raw.vanishHideFromTabList = s.vanishHideFromTabList();
            raw.vanishSuppressJoinQuit = s.vanishSuppressJoinQuit();
            raw.vanishPreventPickup = s.vanishPreventPickup();
            raw.vanishPreventMobAggro = s.vanishPreventMobAggro();
            raw.vanishSilentContainerPeek = s.vanishSilentContainerPeek();
            raw.vanishPersistAcrossRelog = s.vanishPersistAcrossRelog();
            raw.moderationWebhookEnabled = s.moderationWebhookEnabled();
            raw.moderationWebhookUrl = s.moderationWebhookUrl();
            raw.broadcastPunishments = s.broadcastPunishments();
            raw.historyEntriesPerPage = s.historyEntriesPerPage();
            raw.overrideVanillaUtility = s.overrideVanillaUtility();
            raw.firstJoinKit = s.firstJoinKit();
            raw.kitGuiPreviewEnabled = s.kitGuiPreviewEnabled();
            raw.maxSpeedMultiplier = s.maxSpeedMultiplier();
            raw.defaultWalkSpeed = s.defaultWalkSpeed();
            raw.defaultFlySpeed = s.defaultFlySpeed();
            raw.godModeDisableOnWorldChange = s.godModeDisableOnWorldChange();
            raw.godModePreventHungerLoss = s.godModePreventHungerLoss();
            raw.healClearsNegativeEffects = s.healClearsNegativeEffects();
            raw.healCooldownSeconds = s.healCooldownSeconds();
            raw.feedCooldownSeconds = s.feedCooldownSeconds();
            raw.repairCooldownSeconds = s.repairCooldownSeconds();
            raw.unsafeEnchantmentsAllowed = s.unsafeEnchantmentsAllowed();
            raw.maxUnsafeEnchantLevel = s.maxUnsafeEnchantLevel();
            raw.renameMaxLength = s.renameMaxLength();
            raw.loreMaxLines = s.loreMaxLines();
            raw.loreMaxLineLength = s.loreMaxLineLength();
            raw.powerToolEnabled = s.powerToolEnabled();
            raw.powerToolCooldownMillis = s.powerToolCooldownMillis();
            raw.maxBreakDistance = s.maxBreakDistance();
            raw.allowUnlimitedItems = s.allowUnlimitedItems();
            raw.defaultGiveAmount = s.defaultGiveAmount();
            raw.overrideVanillaWorld = s.overrideVanillaWorld();
            raw.protectPixelmonOnKillAll = s.protectPixelmonOnKillAll();
            raw.protectNamedEntitiesOnKillAll = s.protectNamedEntitiesOnKillAll();
            raw.protectTamedAndLeashedOnKillAll = s.protectTamedAndLeashedOnKillAll();
            raw.protectDisplayAndHologramsOnKillAll = s.protectDisplayAndHologramsOnKillAll();
            raw.maxKillAllRadius = s.maxKillAllRadius();
            raw.maxSpawnMobCount = s.maxSpawnMobCount();
            raw.funCommandsBreakBlocks = s.funCommandsBreakBlocks();
            raw.iceSnowMaxRadius = s.iceSnowMaxRadius();
            raw.keepInvPermissionEnabled = s.keepInvPermissionEnabled();
            raw.keepXpPermissionEnabled = s.keepXpPermissionEnabled();
            raw.respawnPriority = s.respawnPriority();
            raw.defaultCurrency = s.defaultCurrency();
            raw.minPayAmount = s.minPayAmount();
            raw.maxPayAmount = s.maxPayAmount();
            raw.payCooldownSeconds = s.payCooldownSeconds();
            raw.payConfirmThreshold = s.payConfirmThreshold();
            raw.allowOfflinePay = s.allowOfflinePay();
            raw.baltopCacheSeconds = s.baltopCacheSeconds();
            raw.baltopEntriesPerPage = s.baltopEntriesPerPage();
            raw.baltopExcludeZeroBalances = s.baltopExcludeZeroBalances();
            raw.baltopRespectVanish = s.baltopRespectVanish();
            raw.sellProtectCustomItems = s.sellProtectCustomItems();
            raw.sellGuiEnabled = s.sellGuiEnabled();
            raw.commandCostsEnabled = s.commandCostsEnabled();
            raw.commandCosts = new LinkedHashMap<>(s.commandCosts());
            raw.enabledSigns = new ArrayList<>(s.enabledSigns());
            raw.signUseCooldownMillis = s.signUseCooldownMillis();
            raw.signProtectFromExplosions = s.signProtectFromExplosions();
            raw.signRequireSneakToBreak = s.signRequireSneakToBreak();
            raw.enableCustomJoinQuitMessages = s.enableCustomJoinQuitMessages();
            raw.joinMessage = s.joinMessage();
            raw.quitMessage = s.quitMessage();
            raw.firstJoinMessage = s.firstJoinMessage();
            raw.staffChatEnabled = s.staffChatEnabled();
            raw.staffChatPrefix = s.staffChatPrefix();
            raw.staffChatFormat = s.staffChatFormat();
            raw.autoBroadcastEnabled = s.autoBroadcastEnabled();
            raw.autoBroadcastIntervalSeconds = s.autoBroadcastIntervalSeconds();
            raw.autoBroadcastRandom = s.autoBroadcastRandom();
            raw.autoBroadcastPrefix = s.autoBroadcastPrefix();
            raw.autoBroadcastMessages = new ArrayList<>(s.autoBroadcastMessages());
            raw.commandCooldownsEnabled = s.commandCooldownsEnabled();
            raw.commandCooldowns = new LinkedHashMap<>(s.commandCooldowns());
            raw.chatRadius = s.chatRadius();
            raw.groupChatFormats = new LinkedHashMap<>(s.groupChatFormats());
            raw.rtpEnabled = s.rtpEnabled();
            raw.rtpAllowedWorlds = new ArrayList<>(s.rtpAllowedWorlds());
            raw.rtpBlockedBiomes = new ArrayList<>(s.rtpBlockedBiomes());
            raw.rtpMinRadius = s.rtpMinRadius();
            raw.rtpMaxRadius = s.rtpMaxRadius();
            raw.rtpMaxAttempts = s.rtpMaxAttempts();
            raw.rtpCooldownSeconds = s.rtpCooldownSeconds();
            raw.rtpWarmupSeconds = s.rtpWarmupSeconds();
            raw.rtpCost = s.rtpCost();
            raw.rtpCenterByWorld = new LinkedHashMap<>(s.rtpCenterByWorld());
            raw.homesGuiDefault = s.homesGuiDefault();
            raw.warpsGuiDefault = s.warpsGuiDefault();
            raw.staffGuiEnabled = s.staffGuiEnabled();
            raw.splitBackPermissions = s.splitBackPermissions();
            raw.strictLuckPermsMode = s.strictLuckPermsMode();
            raw.strictLuckPermsOpBypass = s.strictLuckPermsOpBypass();
            raw.overrideVanillaTell = s.overrideVanillaTell();
            raw.overrideVanillaSay = s.overrideVanillaSay();
            raw.spawnWarmupSeconds = s.spawnWarmupSeconds();
            raw.blockUnsafeSetHome = s.blockUnsafeSetHome();
            raw.blockUnsafeHomeTeleport = s.blockUnsafeHomeTeleport();
            raw.staffChatTriggerPrefix = s.staffChatTriggerPrefix();
            raw.sayFormat = s.sayFormat();
            raw.relaySayToDiscord = s.relaySayToDiscord();
            raw.enableTablistFormatting = s.enableTablistFormatting();
            raw.tablistAutoDisableModIds = new ArrayList<>(s.tablistAutoDisableModIds());
            raw.tablistFormat = s.tablistFormat();
            raw.tablistAfkTag = s.tablistAfkTag();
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
            int maxThruDistance,
            boolean overrideVanillaMessaging,
            boolean overrideVanillaMe,
            boolean enableChatFormatting,
            String chatFormat,
            String nicknamePrefix,
            int nicknameMinLength,
            int nicknameMaxLength,
            boolean nicknameAllowFormatting,
            List<String> nicknameBlacklist,
            int afkAutoSeconds,
            int afkAutoKickSeconds,
            boolean afkFreezeOnAfk,
            boolean afkCancelOnMove,
            boolean afkCancelOnChat,
            boolean afkCancelOnCommand,
            boolean afkBroadcast,
            int mailMaxLength,
            int mailMaxInboxPerPlayer,
            boolean mailNotifyOnJoin,
            int nearDefaultRadius,
            int nearMaxRadius,
            String broadcastPrefix,
            String helpopPrefix,
            String socialSpyPrefix,
            boolean overrideVanillaModeration,
            String defaultBanReason,
            String defaultKickReason,
            String defaultMuteReason,
            String defaultJailReason,
            List<String> muteBlockedCommands,
            List<String> jailAllowedCommands,
            double jailMaxEscapeRadius,
            boolean jailInvulnerable,
            boolean vanishHideFromTabList,
            boolean vanishSuppressJoinQuit,
            boolean vanishPreventPickup,
            boolean vanishPreventMobAggro,
            boolean vanishSilentContainerPeek,
            boolean vanishPersistAcrossRelog,
            boolean moderationWebhookEnabled,
            String moderationWebhookUrl,
            boolean broadcastPunishments,
            int historyEntriesPerPage,
            boolean overrideVanillaUtility,
            String firstJoinKit,
            boolean kitGuiPreviewEnabled,
            double maxSpeedMultiplier,
            double defaultWalkSpeed,
            double defaultFlySpeed,
            boolean godModeDisableOnWorldChange,
            boolean godModePreventHungerLoss,
            boolean healClearsNegativeEffects,
            int healCooldownSeconds,
            int feedCooldownSeconds,
            int repairCooldownSeconds,
            boolean unsafeEnchantmentsAllowed,
            int maxUnsafeEnchantLevel,
            int renameMaxLength,
            int loreMaxLines,
            int loreMaxLineLength,
            boolean powerToolEnabled,
            long powerToolCooldownMillis,
            int maxBreakDistance,
            boolean allowUnlimitedItems,
            int defaultGiveAmount,
            boolean overrideVanillaWorld,
            boolean protectPixelmonOnKillAll,
            boolean protectNamedEntitiesOnKillAll,
            boolean protectTamedAndLeashedOnKillAll,
            boolean protectDisplayAndHologramsOnKillAll,
            int maxKillAllRadius,
            int maxSpawnMobCount,
            boolean funCommandsBreakBlocks,
            int iceSnowMaxRadius,
            boolean keepInvPermissionEnabled,
            boolean keepXpPermissionEnabled,
            String respawnPriority,
            String defaultCurrency,
            String minPayAmount,
            String maxPayAmount,
            int payCooldownSeconds,
            String payConfirmThreshold,
            boolean allowOfflinePay,
            int baltopCacheSeconds,
            int baltopEntriesPerPage,
            boolean baltopExcludeZeroBalances,
            boolean baltopRespectVanish,
            boolean sellProtectCustomItems,
            boolean sellGuiEnabled,
            boolean commandCostsEnabled,
            Map<String, String> commandCosts,
            List<String> enabledSigns,
            long signUseCooldownMillis,
            boolean signProtectFromExplosions,
            boolean signRequireSneakToBreak,
            boolean enableCustomJoinQuitMessages,
            String joinMessage,
            String quitMessage,
            String firstJoinMessage,
            boolean staffChatEnabled,
            String staffChatPrefix,
            String staffChatFormat,
            boolean autoBroadcastEnabled,
            int autoBroadcastIntervalSeconds,
            boolean autoBroadcastRandom,
            String autoBroadcastPrefix,
            List<String> autoBroadcastMessages,
            boolean commandCooldownsEnabled,
            Map<String, Long> commandCooldowns,
            int chatRadius,
            Map<String, String> groupChatFormats,
            boolean rtpEnabled,
            List<String> rtpAllowedWorlds,
            List<String> rtpBlockedBiomes,
            int rtpMinRadius,
            int rtpMaxRadius,
            int rtpMaxAttempts,
            int rtpCooldownSeconds,
            int rtpWarmupSeconds,
            String rtpCost,
            Map<String, RtpCenter> rtpCenterByWorld,
            boolean homesGuiDefault,
            boolean warpsGuiDefault,
            boolean staffGuiEnabled,
            boolean splitBackPermissions,
            boolean strictLuckPermsMode,
            boolean strictLuckPermsOpBypass,
            boolean overrideVanillaTell,
            boolean overrideVanillaSay,
            int spawnWarmupSeconds,
            boolean blockUnsafeSetHome,
            boolean blockUnsafeHomeTeleport,
            String staffChatTriggerPrefix,
            String sayFormat,
            boolean relaySayToDiscord,
            boolean enableTablistFormatting,
            List<String> tablistAutoDisableModIds,
            String tablistFormat,
            String tablistAfkTag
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
            chatFormat = (chatFormat == null || chatFormat.isBlank()) ? "{rank}&r&f{displayname}&7: &f{message}" : chatFormat;
            nicknamePrefix = nicknamePrefix == null ? "" : nicknamePrefix;
            nicknameMinLength = Math.max(1, Math.min(16, nicknameMinLength));
            nicknameMaxLength = Math.max(nicknameMinLength, Math.min(32, nicknameMaxLength));
            nicknameBlacklist = normalizeList(nicknameBlacklist, DEFAULT_NICKNAME_BLACKLIST);
            afkAutoSeconds = Math.max(0, Math.min(86400, afkAutoSeconds));
            afkAutoKickSeconds = Math.max(0, Math.min(86400, afkAutoKickSeconds));
            mailMaxLength = Math.max(16, Math.min(1024, mailMaxLength));
            mailMaxInboxPerPlayer = Math.max(1, Math.min(500, mailMaxInboxPerPlayer));
            nearDefaultRadius = Math.max(10, Math.min(2000, nearDefaultRadius));
            nearMaxRadius = Math.max(nearDefaultRadius, Math.min(5000, nearMaxRadius));
            broadcastPrefix = broadcastPrefix == null ? "&6[Broadcast] &r" : broadcastPrefix;
            helpopPrefix = helpopPrefix == null ? "&4[HelpOp] &r" : helpopPrefix;
            socialSpyPrefix = socialSpyPrefix == null ? "&8[Spy] &7" : socialSpyPrefix;
            defaultBanReason = nonBlank(defaultBanReason, "Banned by an operator.");
            defaultKickReason = nonBlank(defaultKickReason, "Kicked by an operator.");
            defaultMuteReason = nonBlank(defaultMuteReason, "Muted by an operator.");
            defaultJailReason = nonBlank(defaultJailReason, "Jailed by an operator.");
            muteBlockedCommands = normalizeList(muteBlockedCommands, DEFAULT_MUTE_BLOCKED_COMMANDS);
            jailAllowedCommands = normalizeList(jailAllowedCommands, DEFAULT_JAIL_ALLOWED_COMMANDS);
            jailMaxEscapeRadius = Double.isFinite(jailMaxEscapeRadius)
                    ? Math.max(2.0, Math.min(128.0, jailMaxEscapeRadius))
                    : 8.0;
            moderationWebhookUrl = moderationWebhookUrl == null ? "" : moderationWebhookUrl.trim();
            historyEntriesPerPage = Math.max(1, Math.min(25, historyEntriesPerPage));
            firstJoinKit = firstJoinKit == null ? "" : firstJoinKit.trim().toLowerCase(Locale.ROOT);
            maxSpeedMultiplier = Double.isFinite(maxSpeedMultiplier) ? Math.max(1.0, Math.min(10.0, maxSpeedMultiplier)) : 10.0;
            defaultWalkSpeed = Double.isFinite(defaultWalkSpeed) ? Math.max(0.01, Math.min(1.0, defaultWalkSpeed)) : 0.1;
            defaultFlySpeed = Double.isFinite(defaultFlySpeed) ? Math.max(0.01, Math.min(1.0, defaultFlySpeed)) : 0.05;
            healCooldownSeconds = Math.max(0, Math.min(86400, healCooldownSeconds));
            feedCooldownSeconds = Math.max(0, Math.min(86400, feedCooldownSeconds));
            repairCooldownSeconds = Math.max(0, Math.min(86400, repairCooldownSeconds));
            maxUnsafeEnchantLevel = Math.max(1, Math.min(255, maxUnsafeEnchantLevel));
            renameMaxLength = Math.max(8, Math.min(128, renameMaxLength));
            loreMaxLines = Math.max(1, Math.min(32, loreMaxLines));
            loreMaxLineLength = Math.max(8, Math.min(128, loreMaxLineLength));
            powerToolCooldownMillis = Math.max(0L, Math.min(10_000L, powerToolCooldownMillis));
            maxBreakDistance = Math.max(4, Math.min(256, maxBreakDistance));
            defaultGiveAmount = Math.max(1, Math.min(2304, defaultGiveAmount));
            maxKillAllRadius = Math.max(1, Math.min(1024, maxKillAllRadius));
            maxSpawnMobCount = Math.max(1, Math.min(100, maxSpawnMobCount));
            iceSnowMaxRadius = Math.max(1, Math.min(64, iceSnowMaxRadius));
            respawnPriority = normalizeRespawnPriority(respawnPriority);
            defaultCurrency = nonBlank(defaultCurrency, "dollars");
            minPayAmount = nonBlank(minPayAmount, "0.01");
            maxPayAmount = nonBlank(maxPayAmount, "1000000000");
            payCooldownSeconds = Math.max(0, Math.min(3600, payCooldownSeconds));
            payConfirmThreshold = nonBlank(payConfirmThreshold, "10000");
            baltopCacheSeconds = Math.max(5, Math.min(3600, baltopCacheSeconds));
            baltopEntriesPerPage = Math.max(1, Math.min(25, baltopEntriesPerPage));
            commandCosts = normalizeStringMap(commandCosts);
            enabledSigns = normalizeList(enabledSigns, DEFAULT_ENABLED_SIGNS);
            signUseCooldownMillis = Math.max(0L, Math.min(10_000L, signUseCooldownMillis));
            joinMessage = nonBlank(joinMessage, "&8[&a+&8] &7{displayname}");
            quitMessage = nonBlank(quitMessage, "&8[&c-&8] &7{displayname}");
            firstJoinMessage = nonBlank(firstJoinMessage, "&eWelcome &f{player} &eto the server!");
            staffChatPrefix = staffChatPrefix == null ? "&b[Staff] &r" : staffChatPrefix;
            staffChatFormat = nonBlank(staffChatFormat, "{rank}&r&f{displayname}&7: &b{message}");
            autoBroadcastIntervalSeconds = Math.max(10, Math.min(86400, autoBroadcastIntervalSeconds));
            autoBroadcastPrefix = autoBroadcastPrefix == null ? "&6[Announcement] &r" : autoBroadcastPrefix;
            autoBroadcastMessages = autoBroadcastMessages == null
                    ? DEFAULT_AUTO_BROADCAST_MESSAGES
                    : Collections.unmodifiableList(new ArrayList<>(autoBroadcastMessages));
            commandCooldowns = normalizeLongMap(commandCooldowns);
            chatRadius = Math.max(0, Math.min(10000, chatRadius));
            groupChatFormats = normalizeStringMap(groupChatFormats);
            rtpAllowedWorlds = normalizeList(rtpAllowedWorlds, DEFAULT_RTP_ALLOWED_WORLDS);
            rtpBlockedBiomes = normalizeList(rtpBlockedBiomes, DEFAULT_RTP_BLOCKED_BIOMES);
            rtpMinRadius = Math.max(0, Math.min(100_000, rtpMinRadius));
            rtpMaxRadius = Math.max(rtpMinRadius + 16, Math.min(500_000, rtpMaxRadius));
            rtpMaxAttempts = Math.max(1, Math.min(64, rtpMaxAttempts));
            rtpCooldownSeconds = Math.max(0, Math.min(86400, rtpCooldownSeconds));
            rtpWarmupSeconds = Math.max(0, Math.min(60, rtpWarmupSeconds));
            rtpCost = nonBlank(rtpCost, "0");
            rtpCenterByWorld = normalizeRtpCenters(rtpCenterByWorld);
            spawnWarmupSeconds = Math.max(0, Math.min(60, spawnWarmupSeconds));
            staffChatTriggerPrefix = staffChatTriggerPrefix == null ? "" : staffChatTriggerPrefix.trim();
            sayFormat = nonBlank(sayFormat, "&d[Server] &f{message}");
            tablistAutoDisableModIds = normalizeList(tablistAutoDisableModIds, List.of("tab"));
            tablistFormat = nonBlank(tablistFormat, "{rank}&r&f{displayname}{afk_tag}");
            tablistAfkTag = tablistAfkTag == null ? "" : tablistAfkTag;
        }

        public static ConfigSnapshot defaults() {
            return new ConfigSnapshot(
                    defaultModules(),
                    true, false, true, true, true, "default", true, 8, false,
                    3, 5, true, true, 0.35, true, 5, true, 60, 3, false, true, true, false, 128, 32,
                    false, false, false, "{rank}&r&f{displayname}&7: &f{message}", "~", 2, 20, true, DEFAULT_NICKNAME_BLACKLIST,
                    300, 0, false, true, true, true, true, 256, 50, true, 200, 500,
                    "&6[Broadcast] &r", "&4[HelpOp] &r", "&8[Spy] &7",
                    false,
                    "Banned by an operator.",
                    "Kicked by an operator.",
                    "Muted by an operator.",
                    "Jailed by an operator.",
                    DEFAULT_MUTE_BLOCKED_COMMANDS,
                    DEFAULT_JAIL_ALLOWED_COMMANDS,
                    8.0,
                    true,
                    true,
                    true,
                    true,
                    true,
                    true,
                    true,
                    false,
                    "",
                    true,
                    8,
                    false,
                    "",
                    true,
                    10.0,
                    0.1,
                    0.05,
                    false,
                    true,
                    true,
                    0,
                    0,
                    0,
                    false,
                    10,
                    48,
                    10,
                    64,
                    true,
                    250L,
                    64,
                    true,
                    64,
                    false,
                    true,
                    true,
                    true,
                    true,
                    256,
                    25,
                    false,
                    16,
                    true,
                    true,
                    "BED_THEN_SPAWN",
                    "dollars",
                    "0.01",
                    "1000000000",
                    3,
                    "10000",
                    true,
                    60,
                    10,
                    true,
                    false,
                    true,
                    true,
                    false,
                    Map.of(),
                    DEFAULT_ENABLED_SIGNS,
                    500L,
                    true,
                    true,
                    false,
                    "&8[&a+&8] &7{displayname}",
                    "&8[&c-&8] &7{displayname}",
                    "&eWelcome &f{player} &eto the server!",
                    true,
                    "&b[Staff] &r",
                    "{rank}&r&f{displayname}&7: &b{message}",
                    false,
                    300,
                    false,
                    "&6[Announcement] &r",
                    DEFAULT_AUTO_BROADCAST_MESSAGES,
                    false,
                    Map.of(),
                    0,
                    Map.of(),
                    true,
                    DEFAULT_RTP_ALLOWED_WORLDS,
                    DEFAULT_RTP_BLOCKED_BIOMES,
                    250,
                    5000,
                    16,
                    120,
                    3,
                    "0",
                    Map.of(),
                    false,
                    false,
                    true,
                    true,
                    true,
                    true,
                    false,
                    false,
                    0,
                    true,
                    true,
                    "#",
                    "&d[Server] &f{message}",
                    true,
                    false,
                    List.of("tab"),
                    "{rank}&r&f{displayname}{afk_tag}",
                    " &7[AFK]"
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
                    raw.maxThruDistance != null ? raw.maxThruDistance : d.maxThruDistance,
                    raw.overrideVanillaMessaging != null ? raw.overrideVanillaMessaging : d.overrideVanillaMessaging,
                    raw.overrideVanillaMe != null ? raw.overrideVanillaMe : d.overrideVanillaMe,
                    raw.enableChatFormatting != null ? raw.enableChatFormatting : d.enableChatFormatting,
                    raw.chatFormat != null ? raw.chatFormat : d.chatFormat,
                    raw.nicknamePrefix != null ? raw.nicknamePrefix : d.nicknamePrefix,
                    raw.nicknameMinLength != null ? raw.nicknameMinLength : d.nicknameMinLength,
                    raw.nicknameMaxLength != null ? raw.nicknameMaxLength : d.nicknameMaxLength,
                    raw.nicknameAllowFormatting != null ? raw.nicknameAllowFormatting : d.nicknameAllowFormatting,
                    raw.nicknameBlacklist != null ? raw.nicknameBlacklist : d.nicknameBlacklist,
                    raw.afkAutoSeconds != null ? raw.afkAutoSeconds : d.afkAutoSeconds,
                    raw.afkAutoKickSeconds != null ? raw.afkAutoKickSeconds : d.afkAutoKickSeconds,
                    raw.afkFreezeOnAfk != null ? raw.afkFreezeOnAfk : d.afkFreezeOnAfk,
                    raw.afkCancelOnMove != null ? raw.afkCancelOnMove : d.afkCancelOnMove,
                    raw.afkCancelOnChat != null ? raw.afkCancelOnChat : d.afkCancelOnChat,
                    raw.afkCancelOnCommand != null ? raw.afkCancelOnCommand : d.afkCancelOnCommand,
                    raw.afkBroadcast != null ? raw.afkBroadcast : d.afkBroadcast,
                    raw.mailMaxLength != null ? raw.mailMaxLength : d.mailMaxLength,
                    raw.mailMaxInboxPerPlayer != null ? raw.mailMaxInboxPerPlayer : d.mailMaxInboxPerPlayer,
                    raw.mailNotifyOnJoin != null ? raw.mailNotifyOnJoin : d.mailNotifyOnJoin,
                    raw.nearDefaultRadius != null ? raw.nearDefaultRadius : d.nearDefaultRadius,
                    raw.nearMaxRadius != null ? raw.nearMaxRadius : d.nearMaxRadius,
                    raw.broadcastPrefix != null ? raw.broadcastPrefix : d.broadcastPrefix,
                    raw.helpopPrefix != null ? raw.helpopPrefix : d.helpopPrefix,
                    raw.socialSpyPrefix != null ? raw.socialSpyPrefix : d.socialSpyPrefix,
                    raw.overrideVanillaModeration != null ? raw.overrideVanillaModeration : d.overrideVanillaModeration,
                    raw.defaultBanReason != null ? raw.defaultBanReason : d.defaultBanReason,
                    raw.defaultKickReason != null ? raw.defaultKickReason : d.defaultKickReason,
                    raw.defaultMuteReason != null ? raw.defaultMuteReason : d.defaultMuteReason,
                    raw.defaultJailReason != null ? raw.defaultJailReason : d.defaultJailReason,
                    raw.muteBlockedCommands != null ? raw.muteBlockedCommands : d.muteBlockedCommands,
                    raw.jailAllowedCommands != null ? raw.jailAllowedCommands : d.jailAllowedCommands,
                    raw.jailMaxEscapeRadius != null ? raw.jailMaxEscapeRadius : d.jailMaxEscapeRadius,
                    raw.jailInvulnerable != null ? raw.jailInvulnerable : d.jailInvulnerable,
                    raw.vanishHideFromTabList != null ? raw.vanishHideFromTabList : d.vanishHideFromTabList,
                    raw.vanishSuppressJoinQuit != null ? raw.vanishSuppressJoinQuit : d.vanishSuppressJoinQuit,
                    raw.vanishPreventPickup != null ? raw.vanishPreventPickup : d.vanishPreventPickup,
                    raw.vanishPreventMobAggro != null ? raw.vanishPreventMobAggro : d.vanishPreventMobAggro,
                    raw.vanishSilentContainerPeek != null ? raw.vanishSilentContainerPeek : d.vanishSilentContainerPeek,
                    raw.vanishPersistAcrossRelog != null ? raw.vanishPersistAcrossRelog : d.vanishPersistAcrossRelog,
                    raw.moderationWebhookEnabled != null ? raw.moderationWebhookEnabled : d.moderationWebhookEnabled,
                    raw.moderationWebhookUrl != null ? raw.moderationWebhookUrl : d.moderationWebhookUrl,
                    raw.broadcastPunishments != null ? raw.broadcastPunishments : d.broadcastPunishments,
                    raw.historyEntriesPerPage != null ? raw.historyEntriesPerPage : d.historyEntriesPerPage,
                    raw.overrideVanillaUtility != null ? raw.overrideVanillaUtility : d.overrideVanillaUtility,
                    raw.firstJoinKit != null ? raw.firstJoinKit : d.firstJoinKit,
                    raw.kitGuiPreviewEnabled != null ? raw.kitGuiPreviewEnabled : d.kitGuiPreviewEnabled,
                    raw.maxSpeedMultiplier != null ? raw.maxSpeedMultiplier : d.maxSpeedMultiplier,
                    raw.defaultWalkSpeed != null ? raw.defaultWalkSpeed : d.defaultWalkSpeed,
                    raw.defaultFlySpeed != null ? raw.defaultFlySpeed : d.defaultFlySpeed,
                    raw.godModeDisableOnWorldChange != null ? raw.godModeDisableOnWorldChange : d.godModeDisableOnWorldChange,
                    raw.godModePreventHungerLoss != null ? raw.godModePreventHungerLoss : d.godModePreventHungerLoss,
                    raw.healClearsNegativeEffects != null ? raw.healClearsNegativeEffects : d.healClearsNegativeEffects,
                    raw.healCooldownSeconds != null ? raw.healCooldownSeconds : d.healCooldownSeconds,
                    raw.feedCooldownSeconds != null ? raw.feedCooldownSeconds : d.feedCooldownSeconds,
                    raw.repairCooldownSeconds != null ? raw.repairCooldownSeconds : d.repairCooldownSeconds,
                    raw.unsafeEnchantmentsAllowed != null ? raw.unsafeEnchantmentsAllowed : d.unsafeEnchantmentsAllowed,
                    raw.maxUnsafeEnchantLevel != null ? raw.maxUnsafeEnchantLevel : d.maxUnsafeEnchantLevel,
                    raw.renameMaxLength != null ? raw.renameMaxLength : d.renameMaxLength,
                    raw.loreMaxLines != null ? raw.loreMaxLines : d.loreMaxLines,
                    raw.loreMaxLineLength != null ? raw.loreMaxLineLength : d.loreMaxLineLength,
                    raw.powerToolEnabled != null ? raw.powerToolEnabled : d.powerToolEnabled,
                    raw.powerToolCooldownMillis != null ? raw.powerToolCooldownMillis : d.powerToolCooldownMillis,
                    raw.maxBreakDistance != null ? raw.maxBreakDistance : d.maxBreakDistance,
                    raw.allowUnlimitedItems != null ? raw.allowUnlimitedItems : d.allowUnlimitedItems,
                    raw.defaultGiveAmount != null ? raw.defaultGiveAmount : d.defaultGiveAmount,
                    raw.overrideVanillaWorld != null ? raw.overrideVanillaWorld : d.overrideVanillaWorld,
                    raw.protectPixelmonOnKillAll != null ? raw.protectPixelmonOnKillAll : d.protectPixelmonOnKillAll,
                    raw.protectNamedEntitiesOnKillAll != null ? raw.protectNamedEntitiesOnKillAll : d.protectNamedEntitiesOnKillAll,
                    raw.protectTamedAndLeashedOnKillAll != null ? raw.protectTamedAndLeashedOnKillAll : d.protectTamedAndLeashedOnKillAll,
                    raw.protectDisplayAndHologramsOnKillAll != null ? raw.protectDisplayAndHologramsOnKillAll : d.protectDisplayAndHologramsOnKillAll,
                    raw.maxKillAllRadius != null ? raw.maxKillAllRadius : d.maxKillAllRadius,
                    raw.maxSpawnMobCount != null ? raw.maxSpawnMobCount : d.maxSpawnMobCount,
                    raw.funCommandsBreakBlocks != null ? raw.funCommandsBreakBlocks : d.funCommandsBreakBlocks,
                    raw.iceSnowMaxRadius != null ? raw.iceSnowMaxRadius : d.iceSnowMaxRadius,
                    raw.keepInvPermissionEnabled != null ? raw.keepInvPermissionEnabled : d.keepInvPermissionEnabled,
                    raw.keepXpPermissionEnabled != null ? raw.keepXpPermissionEnabled : d.keepXpPermissionEnabled,
                    raw.respawnPriority != null ? raw.respawnPriority : d.respawnPriority,
                    raw.defaultCurrency != null ? raw.defaultCurrency : d.defaultCurrency,
                    raw.minPayAmount != null ? raw.minPayAmount : d.minPayAmount,
                    raw.maxPayAmount != null ? raw.maxPayAmount : d.maxPayAmount,
                    raw.payCooldownSeconds != null ? raw.payCooldownSeconds : d.payCooldownSeconds,
                    raw.payConfirmThreshold != null ? raw.payConfirmThreshold : d.payConfirmThreshold,
                    raw.allowOfflinePay != null ? raw.allowOfflinePay : d.allowOfflinePay,
                    raw.baltopCacheSeconds != null ? raw.baltopCacheSeconds : d.baltopCacheSeconds,
                    raw.baltopEntriesPerPage != null ? raw.baltopEntriesPerPage : d.baltopEntriesPerPage,
                    raw.baltopExcludeZeroBalances != null ? raw.baltopExcludeZeroBalances : d.baltopExcludeZeroBalances,
                    raw.baltopRespectVanish != null ? raw.baltopRespectVanish : d.baltopRespectVanish,
                    raw.sellProtectCustomItems != null ? raw.sellProtectCustomItems : d.sellProtectCustomItems,
                    raw.sellGuiEnabled != null ? raw.sellGuiEnabled : d.sellGuiEnabled,
                    raw.commandCostsEnabled != null ? raw.commandCostsEnabled : d.commandCostsEnabled,
                    raw.commandCosts != null ? raw.commandCosts : d.commandCosts,
                    raw.enabledSigns != null ? raw.enabledSigns : d.enabledSigns,
                    raw.signUseCooldownMillis != null ? raw.signUseCooldownMillis : d.signUseCooldownMillis,
                    raw.signProtectFromExplosions != null ? raw.signProtectFromExplosions : d.signProtectFromExplosions,
                    raw.signRequireSneakToBreak != null ? raw.signRequireSneakToBreak : d.signRequireSneakToBreak,
                    raw.enableCustomJoinQuitMessages != null ? raw.enableCustomJoinQuitMessages : d.enableCustomJoinQuitMessages,
                    raw.joinMessage != null ? raw.joinMessage : d.joinMessage,
                    raw.quitMessage != null ? raw.quitMessage : d.quitMessage,
                    raw.firstJoinMessage != null ? raw.firstJoinMessage : d.firstJoinMessage,
                    raw.staffChatEnabled != null ? raw.staffChatEnabled : d.staffChatEnabled,
                    raw.staffChatPrefix != null ? raw.staffChatPrefix : d.staffChatPrefix,
                    raw.staffChatFormat != null ? raw.staffChatFormat : d.staffChatFormat,
                    raw.autoBroadcastEnabled != null ? raw.autoBroadcastEnabled : d.autoBroadcastEnabled,
                    raw.autoBroadcastIntervalSeconds != null ? raw.autoBroadcastIntervalSeconds : d.autoBroadcastIntervalSeconds,
                    raw.autoBroadcastRandom != null ? raw.autoBroadcastRandom : d.autoBroadcastRandom,
                    raw.autoBroadcastPrefix != null ? raw.autoBroadcastPrefix : d.autoBroadcastPrefix,
                    raw.autoBroadcastMessages != null ? raw.autoBroadcastMessages : d.autoBroadcastMessages,
                    raw.commandCooldownsEnabled != null ? raw.commandCooldownsEnabled : d.commandCooldownsEnabled,
                    raw.commandCooldowns != null ? raw.commandCooldowns : d.commandCooldowns,
                    raw.chatRadius != null ? raw.chatRadius : d.chatRadius,
                    raw.groupChatFormats != null ? raw.groupChatFormats : d.groupChatFormats,
                    raw.rtpEnabled != null ? raw.rtpEnabled : d.rtpEnabled,
                    raw.rtpAllowedWorlds != null ? raw.rtpAllowedWorlds : d.rtpAllowedWorlds,
                    raw.rtpBlockedBiomes != null ? raw.rtpBlockedBiomes : d.rtpBlockedBiomes,
                    raw.rtpMinRadius != null ? raw.rtpMinRadius : d.rtpMinRadius,
                    raw.rtpMaxRadius != null ? raw.rtpMaxRadius : d.rtpMaxRadius,
                    raw.rtpMaxAttempts != null ? raw.rtpMaxAttempts : d.rtpMaxAttempts,
                    raw.rtpCooldownSeconds != null ? raw.rtpCooldownSeconds : d.rtpCooldownSeconds,
                    raw.rtpWarmupSeconds != null ? raw.rtpWarmupSeconds : d.rtpWarmupSeconds,
                    raw.rtpCost != null ? raw.rtpCost : d.rtpCost,
                    raw.rtpCenterByWorld != null ? raw.rtpCenterByWorld : d.rtpCenterByWorld,
                    raw.homesGuiDefault != null ? raw.homesGuiDefault : d.homesGuiDefault,
                    raw.warpsGuiDefault != null ? raw.warpsGuiDefault : d.warpsGuiDefault,
                    raw.staffGuiEnabled != null ? raw.staffGuiEnabled : d.staffGuiEnabled,
                    raw.splitBackPermissions != null ? raw.splitBackPermissions : d.splitBackPermissions,
                    raw.strictLuckPermsMode != null ? raw.strictLuckPermsMode : d.strictLuckPermsMode,
                    raw.strictLuckPermsOpBypass != null ? raw.strictLuckPermsOpBypass : d.strictLuckPermsOpBypass,
                    raw.overrideVanillaTell != null ? raw.overrideVanillaTell : d.overrideVanillaTell,
                    raw.overrideVanillaSay != null ? raw.overrideVanillaSay : d.overrideVanillaSay,
                    raw.spawnWarmupSeconds != null ? raw.spawnWarmupSeconds : d.spawnWarmupSeconds,
                    raw.blockUnsafeSetHome != null ? raw.blockUnsafeSetHome : d.blockUnsafeSetHome,
                    raw.blockUnsafeHomeTeleport != null ? raw.blockUnsafeHomeTeleport : d.blockUnsafeHomeTeleport,
                    raw.staffChatTriggerPrefix != null ? raw.staffChatTriggerPrefix : d.staffChatTriggerPrefix,
                    raw.sayFormat != null ? raw.sayFormat : d.sayFormat,
                    raw.relaySayToDiscord != null ? raw.relaySayToDiscord : d.relaySayToDiscord,
                    raw.enableTablistFormatting != null ? raw.enableTablistFormatting : d.enableTablistFormatting,
                    raw.tablistAutoDisableModIds != null ? raw.tablistAutoDisableModIds : d.tablistAutoDisableModIds,
                    raw.tablistFormat != null ? raw.tablistFormat : d.tablistFormat,
                    raw.tablistAfkTag != null ? raw.tablistAfkTag : d.tablistAfkTag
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
                    respectEcoBridge, enableRootEcoCommands, teleportToSpawnOnFirstJoin, respawnAtSpawn,
                    announceFirstJoin, firstJoinSpawnGroup, showMotdOnJoin, helpLinesPerPage, debug,
                    teleportWarmupSeconds, teleportCooldownSeconds, cancelWarmupOnMove, cancelWarmupOnDamage,
                    warmupMoveThresholdBlocks, safeTeleportEnabled, safeTeleportSearchRadius, blockTeleportInBattle,
                    tpaExpireSeconds, defaultMaxHomes, perWarpPermission, saveBackOnTeleport, saveBackOnDeath,
                    overrideVanillaTp, maxJumpDistance, maxThruDistance, overrideVanillaMessaging,
                    overrideVanillaMe, enableChatFormatting, chatFormat, nicknamePrefix, nicknameMinLength,
                    nicknameMaxLength, nicknameAllowFormatting, nicknameBlacklist, afkAutoSeconds,
                    afkAutoKickSeconds, afkFreezeOnAfk, afkCancelOnMove, afkCancelOnChat, afkCancelOnCommand,
                    afkBroadcast, mailMaxLength, mailMaxInboxPerPlayer, mailNotifyOnJoin, nearDefaultRadius,
                    nearMaxRadius, broadcastPrefix, helpopPrefix, socialSpyPrefix,
                    overrideVanillaModeration, defaultBanReason, defaultKickReason, defaultMuteReason,
                    defaultJailReason, muteBlockedCommands, jailAllowedCommands, jailMaxEscapeRadius,
                    jailInvulnerable, vanishHideFromTabList, vanishSuppressJoinQuit, vanishPreventPickup,
                    vanishPreventMobAggro, vanishSilentContainerPeek, vanishPersistAcrossRelog,
                    moderationWebhookEnabled, moderationWebhookUrl, broadcastPunishments, historyEntriesPerPage,
                    overrideVanillaUtility, firstJoinKit, kitGuiPreviewEnabled, maxSpeedMultiplier,
                    defaultWalkSpeed, defaultFlySpeed, godModeDisableOnWorldChange, godModePreventHungerLoss,
                    healClearsNegativeEffects, healCooldownSeconds, feedCooldownSeconds, repairCooldownSeconds,
                    unsafeEnchantmentsAllowed, maxUnsafeEnchantLevel, renameMaxLength, loreMaxLines,
                    loreMaxLineLength, powerToolEnabled, powerToolCooldownMillis, maxBreakDistance,
                    allowUnlimitedItems, defaultGiveAmount,
                    overrideVanillaWorld, protectPixelmonOnKillAll, protectNamedEntitiesOnKillAll,
                    protectTamedAndLeashedOnKillAll, protectDisplayAndHologramsOnKillAll,
                    maxKillAllRadius, maxSpawnMobCount, funCommandsBreakBlocks, iceSnowMaxRadius,
                    keepInvPermissionEnabled, keepXpPermissionEnabled, respawnPriority,
                    defaultCurrency, minPayAmount, maxPayAmount, payCooldownSeconds, payConfirmThreshold,
                    allowOfflinePay, baltopCacheSeconds, baltopEntriesPerPage, baltopExcludeZeroBalances,
                    baltopRespectVanish, sellProtectCustomItems, sellGuiEnabled, commandCostsEnabled,
                    commandCosts, enabledSigns, signUseCooldownMillis, signProtectFromExplosions,
                    signRequireSneakToBreak, enableCustomJoinQuitMessages, joinMessage, quitMessage,
                    firstJoinMessage, staffChatEnabled, staffChatPrefix, staffChatFormat,
                    autoBroadcastEnabled, autoBroadcastIntervalSeconds, autoBroadcastRandom,
                    autoBroadcastPrefix, autoBroadcastMessages, commandCooldownsEnabled,
                    commandCooldowns, chatRadius, groupChatFormats,
                    rtpEnabled, rtpAllowedWorlds, rtpBlockedBiomes, rtpMinRadius, rtpMaxRadius,
                    rtpMaxAttempts, rtpCooldownSeconds, rtpWarmupSeconds, rtpCost, rtpCenterByWorld,
                    homesGuiDefault, warpsGuiDefault, staffGuiEnabled, splitBackPermissions,
                    strictLuckPermsMode, strictLuckPermsOpBypass, overrideVanillaTell, overrideVanillaSay,
                    spawnWarmupSeconds, blockUnsafeSetHome, blockUnsafeHomeTeleport,
                    staffChatTriggerPrefix, sayFormat, relaySayToDiscord,
                    enableTablistFormatting, tablistAutoDisableModIds, tablistFormat, tablistAfkTag
            );
        }

        public ConfigSnapshot withDebug(boolean newDebug) {
            return new ConfigSnapshot(
                    modules,
                    respectEcoBridge, enableRootEcoCommands, teleportToSpawnOnFirstJoin, respawnAtSpawn,
                    announceFirstJoin, firstJoinSpawnGroup, showMotdOnJoin, helpLinesPerPage, newDebug,
                    teleportWarmupSeconds, teleportCooldownSeconds, cancelWarmupOnMove, cancelWarmupOnDamage,
                    warmupMoveThresholdBlocks, safeTeleportEnabled, safeTeleportSearchRadius, blockTeleportInBattle,
                    tpaExpireSeconds, defaultMaxHomes, perWarpPermission, saveBackOnTeleport, saveBackOnDeath,
                    overrideVanillaTp, maxJumpDistance, maxThruDistance, overrideVanillaMessaging,
                    overrideVanillaMe, enableChatFormatting, chatFormat, nicknamePrefix, nicknameMinLength,
                    nicknameMaxLength, nicknameAllowFormatting, nicknameBlacklist, afkAutoSeconds,
                    afkAutoKickSeconds, afkFreezeOnAfk, afkCancelOnMove, afkCancelOnChat, afkCancelOnCommand,
                    afkBroadcast, mailMaxLength, mailMaxInboxPerPlayer, mailNotifyOnJoin, nearDefaultRadius,
                    nearMaxRadius, broadcastPrefix, helpopPrefix, socialSpyPrefix,
                    overrideVanillaModeration, defaultBanReason, defaultKickReason, defaultMuteReason,
                    defaultJailReason, muteBlockedCommands, jailAllowedCommands, jailMaxEscapeRadius,
                    jailInvulnerable, vanishHideFromTabList, vanishSuppressJoinQuit, vanishPreventPickup,
                    vanishPreventMobAggro, vanishSilentContainerPeek, vanishPersistAcrossRelog,
                    moderationWebhookEnabled, moderationWebhookUrl, broadcastPunishments, historyEntriesPerPage,
                    overrideVanillaUtility, firstJoinKit, kitGuiPreviewEnabled, maxSpeedMultiplier,
                    defaultWalkSpeed, defaultFlySpeed, godModeDisableOnWorldChange, godModePreventHungerLoss,
                    healClearsNegativeEffects, healCooldownSeconds, feedCooldownSeconds, repairCooldownSeconds,
                    unsafeEnchantmentsAllowed, maxUnsafeEnchantLevel, renameMaxLength, loreMaxLines,
                    loreMaxLineLength, powerToolEnabled, powerToolCooldownMillis, maxBreakDistance,
                    allowUnlimitedItems, defaultGiveAmount,
                    overrideVanillaWorld, protectPixelmonOnKillAll, protectNamedEntitiesOnKillAll,
                    protectTamedAndLeashedOnKillAll, protectDisplayAndHologramsOnKillAll,
                    maxKillAllRadius, maxSpawnMobCount, funCommandsBreakBlocks, iceSnowMaxRadius,
                    keepInvPermissionEnabled, keepXpPermissionEnabled, respawnPriority,
                    defaultCurrency, minPayAmount, maxPayAmount, payCooldownSeconds, payConfirmThreshold,
                    allowOfflinePay, baltopCacheSeconds, baltopEntriesPerPage, baltopExcludeZeroBalances,
                    baltopRespectVanish, sellProtectCustomItems, sellGuiEnabled, commandCostsEnabled,
                    commandCosts, enabledSigns, signUseCooldownMillis, signProtectFromExplosions,
                    signRequireSneakToBreak, enableCustomJoinQuitMessages, joinMessage, quitMessage,
                    firstJoinMessage, staffChatEnabled, staffChatPrefix, staffChatFormat,
                    autoBroadcastEnabled, autoBroadcastIntervalSeconds, autoBroadcastRandom,
                    autoBroadcastPrefix, autoBroadcastMessages, commandCooldownsEnabled,
                    commandCooldowns, chatRadius, groupChatFormats,
                    rtpEnabled, rtpAllowedWorlds, rtpBlockedBiomes, rtpMinRadius, rtpMaxRadius,
                    rtpMaxAttempts, rtpCooldownSeconds, rtpWarmupSeconds, rtpCost, rtpCenterByWorld,
                    homesGuiDefault, warpsGuiDefault, staffGuiEnabled, splitBackPermissions,
                    strictLuckPermsMode, strictLuckPermsOpBypass, overrideVanillaTell, overrideVanillaSay,
                    spawnWarmupSeconds, blockUnsafeSetHome, blockUnsafeHomeTeleport,
                    staffChatTriggerPrefix, sayFormat, relaySayToDiscord,
                    enableTablistFormatting, tablistAutoDisableModIds, tablistFormat, tablistAfkTag
            );
        }

        public ConfigSnapshot withRtpCenter(String worldId, RtpCenter center) {
            Map<String, RtpCenter> copy = new LinkedHashMap<>(rtpCenterByWorld);
            if (worldId != null && !worldId.isBlank() && center != null) {
                copy.put(worldId.trim().toLowerCase(Locale.ROOT), center);
            }
            return new ConfigSnapshot(
                    modules,
                    respectEcoBridge, enableRootEcoCommands, teleportToSpawnOnFirstJoin, respawnAtSpawn,
                    announceFirstJoin, firstJoinSpawnGroup, showMotdOnJoin, helpLinesPerPage, debug,
                    teleportWarmupSeconds, teleportCooldownSeconds, cancelWarmupOnMove, cancelWarmupOnDamage,
                    warmupMoveThresholdBlocks, safeTeleportEnabled, safeTeleportSearchRadius, blockTeleportInBattle,
                    tpaExpireSeconds, defaultMaxHomes, perWarpPermission, saveBackOnTeleport, saveBackOnDeath,
                    overrideVanillaTp, maxJumpDistance, maxThruDistance, overrideVanillaMessaging,
                    overrideVanillaMe, enableChatFormatting, chatFormat, nicknamePrefix, nicknameMinLength,
                    nicknameMaxLength, nicknameAllowFormatting, nicknameBlacklist, afkAutoSeconds,
                    afkAutoKickSeconds, afkFreezeOnAfk, afkCancelOnMove, afkCancelOnChat, afkCancelOnCommand,
                    afkBroadcast, mailMaxLength, mailMaxInboxPerPlayer, mailNotifyOnJoin, nearDefaultRadius,
                    nearMaxRadius, broadcastPrefix, helpopPrefix, socialSpyPrefix,
                    overrideVanillaModeration, defaultBanReason, defaultKickReason, defaultMuteReason,
                    defaultJailReason, muteBlockedCommands, jailAllowedCommands, jailMaxEscapeRadius,
                    jailInvulnerable, vanishHideFromTabList, vanishSuppressJoinQuit, vanishPreventPickup,
                    vanishPreventMobAggro, vanishSilentContainerPeek, vanishPersistAcrossRelog,
                    moderationWebhookEnabled, moderationWebhookUrl, broadcastPunishments, historyEntriesPerPage,
                    overrideVanillaUtility, firstJoinKit, kitGuiPreviewEnabled, maxSpeedMultiplier,
                    defaultWalkSpeed, defaultFlySpeed, godModeDisableOnWorldChange, godModePreventHungerLoss,
                    healClearsNegativeEffects, healCooldownSeconds, feedCooldownSeconds, repairCooldownSeconds,
                    unsafeEnchantmentsAllowed, maxUnsafeEnchantLevel, renameMaxLength, loreMaxLines,
                    loreMaxLineLength, powerToolEnabled, powerToolCooldownMillis, maxBreakDistance,
                    allowUnlimitedItems, defaultGiveAmount,
                    overrideVanillaWorld, protectPixelmonOnKillAll, protectNamedEntitiesOnKillAll,
                    protectTamedAndLeashedOnKillAll, protectDisplayAndHologramsOnKillAll,
                    maxKillAllRadius, maxSpawnMobCount, funCommandsBreakBlocks, iceSnowMaxRadius,
                    keepInvPermissionEnabled, keepXpPermissionEnabled, respawnPriority,
                    defaultCurrency, minPayAmount, maxPayAmount, payCooldownSeconds, payConfirmThreshold,
                    allowOfflinePay, baltopCacheSeconds, baltopEntriesPerPage, baltopExcludeZeroBalances,
                    baltopRespectVanish, sellProtectCustomItems, sellGuiEnabled, commandCostsEnabled,
                    commandCosts, enabledSigns, signUseCooldownMillis, signProtectFromExplosions,
                    signRequireSneakToBreak, enableCustomJoinQuitMessages, joinMessage, quitMessage,
                    firstJoinMessage, staffChatEnabled, staffChatPrefix, staffChatFormat,
                    autoBroadcastEnabled, autoBroadcastIntervalSeconds, autoBroadcastRandom,
                    autoBroadcastPrefix, autoBroadcastMessages, commandCooldownsEnabled,
                    commandCooldowns, chatRadius, groupChatFormats,
                    rtpEnabled, rtpAllowedWorlds, rtpBlockedBiomes, rtpMinRadius, rtpMaxRadius,
                    rtpMaxAttempts, rtpCooldownSeconds, rtpWarmupSeconds, rtpCost, copy,
                    homesGuiDefault, warpsGuiDefault, staffGuiEnabled, splitBackPermissions,
                    strictLuckPermsMode, strictLuckPermsOpBypass, overrideVanillaTell, overrideVanillaSay,
                    spawnWarmupSeconds, blockUnsafeSetHome, blockUnsafeHomeTeleport,
                    staffChatTriggerPrefix, sayFormat, relaySayToDiscord,
                    enableTablistFormatting, tablistAutoDisableModIds, tablistFormat, tablistAfkTag
            );
        }

        private static Map<String, RtpCenter> normalizeRtpCenters(Map<String, RtpCenter> input) {
            Map<String, RtpCenter> clean = new LinkedHashMap<>();
            if (input != null) {
                for (Map.Entry<String, RtpCenter> entry : input.entrySet()) {
                    RtpCenter c = entry.getValue();
                    if (entry.getKey() != null && !entry.getKey().isBlank() && c != null
                            && Double.isFinite(c.x()) && Double.isFinite(c.z())) {
                        int minR = Math.max(0, c.minRadius());
                        int maxR = Math.max(minR + 16, c.maxRadius());
                        clean.put(entry.getKey().trim().toLowerCase(Locale.ROOT), new RtpCenter(c.x(), c.z(), minR, maxR));
                    }
                }
            }
            return Collections.unmodifiableMap(clean);
        }

        private static List<String> normalizeList(List<String> input, List<String> fallback) {
            List<String> out = new ArrayList<>();
            if (input != null) {
                for (String entry : input) {
                    if (entry != null && !entry.isBlank()) {
                        out.add(entry.trim().toLowerCase(Locale.ROOT));
                    }
                }
            } else {
                out.addAll(fallback);
            }
            return Collections.unmodifiableList(out);
        }

        private static String nonBlank(String value, String fallback) {
            return (value != null && !value.isBlank()) ? value : fallback;
        }

        private static String normalizeGroup(String group) {
            if (group == null || group.isBlank()) {
                return "default";
            }
            return group.trim().toLowerCase(Locale.ROOT);
        }

        private static String normalizeRespawnPriority(String value) {
            if (value == null || value.isBlank()) {
                return "BED_THEN_SPAWN";
            }
            String upper = value.trim().toUpperCase(Locale.ROOT);
            return switch (upper) {
                case "BED_THEN_SPAWN", "SPAWN_ALWAYS", "VANILLA" -> upper;
                default -> "BED_THEN_SPAWN";
            };
        }

        private static Map<String, String> normalizeStringMap(Map<String, String> input) {
            Map<String, String> clean = new LinkedHashMap<>();
            if (input != null) {
                for (Map.Entry<String, String> entry : input.entrySet()) {
                    if (entry.getKey() != null && !entry.getKey().isBlank() && entry.getValue() != null && !entry.getValue().isBlank()) {
                        clean.put(entry.getKey().trim().toLowerCase(Locale.ROOT), entry.getValue().trim());
                    }
                }
            }
            return Collections.unmodifiableMap(clean);
        }

        private static Map<String, Long> normalizeLongMap(Map<String, Long> input) {
            Map<String, Long> clean = new LinkedHashMap<>();
            if (input != null) {
                for (Map.Entry<String, Long> entry : input.entrySet()) {
                    if (entry.getKey() != null && !entry.getKey().isBlank() && entry.getValue() != null && entry.getValue() > 0L) {
                        clean.put(entry.getKey().trim().toLowerCase(Locale.ROOT), entry.getValue());
                    }
                }
            }
            return Collections.unmodifiableMap(clean);
        }
    }
}
