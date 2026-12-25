package com.rarecandy.essentials.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class SplitTomlConfigs {

    static final String CORE_FILE = "core.toml";
    static final String GAMEPLAY_FILE = "gameplay.toml";
    static final String SOCIAL_FILE = "social.toml";
    static final String ECONOMY_FILE = "economy.toml";

    private static final Logger LOGGER = LogUtils.getLogger();

    private SplitTomlConfigs() {
    }

    static List<String> allFileNames() {
        return List.of(CORE_FILE, GAMEPLAY_FILE, SOCIAL_FILE, ECONOMY_FILE);
    }

    static Path resolve(Path configRootDir, String fileName) {
        Path baseDir = EssentialsConfig.resolveModDir(configRootDir);
        return TomlConfigLoader.configDir(baseDir).resolve(fileName);
    }

    static EssentialsConfig.RawConfig loadAll(Path configRootDir, List<String> issuesOut) {
        Path baseDir = EssentialsConfig.resolveModDir(configRootDir);
        TomlConfigLoader.ensureDirectories(baseDir);
        Path backupsDir = TomlConfigLoader.backupsDir(baseDir);
        final EssentialsConfig.RawConfig target = EssentialsConfig.RawConfig.defaults();

        loadFile(baseDir, backupsDir, CORE_FILE, Set.of("modules"), cfg -> readCore(cfg, target), issuesOut);
        loadFile(baseDir, backupsDir, GAMEPLAY_FILE, Set.of("rtp.centers"), cfg -> readGameplay(cfg, target), issuesOut);
        loadFile(baseDir, backupsDir, SOCIAL_FILE, Set.of("chat_formatting.group_formats", "command_cooldowns.commands"), cfg -> readSocial(cfg, target), issuesOut);
        loadFile(baseDir, backupsDir, ECONOMY_FILE, Set.of("command_costs.commands", "worth_prices"), cfg -> readEconomy(cfg, target), issuesOut);

        return target;
    }

    static boolean saveCore(Path configRootDir, EssentialsConfig.ConfigSnapshot s) {
        Path baseDir = EssentialsConfig.resolveModDir(configRootDir);
        TomlConfigLoader.ensureDirectories(baseDir);
        Path file = TomlConfigLoader.configDir(baseDir).resolve(CORE_FILE);
        CommentedConfig cfg = TomlConfigLoader.load(file, "config/" + CORE_FILE, TomlConfigLoader.backupsDir(baseDir), Set.of("modules"));
        cfg.set(List.of("debug"), s.debug());
        for (Map.Entry<String, Boolean> entry : s.modules().entrySet()) {
            cfg.set(List.of("modules", entry.getKey()), Boolean.TRUE.equals(entry.getValue()));
        }
        cfg.set(List.of("permissions", "strict_luckperms_mode"), s.strictLuckPermsMode());
        cfg.set(List.of("permissions", "strict_luckperms_op_bypass"), s.strictLuckPermsOpBypass());
        cfg.set(List.of("coexistence", "respect_ecobridge"), s.respectEcoBridge());
        cfg.set(List.of("coexistence", "enable_root_eco_commands"), s.enableRootEcoCommands());
        cfg.set(List.of("coexistence", "override_vanilla_tp"), s.overrideVanillaTp());
        cfg.set(List.of("coexistence", "override_vanilla_messaging"), s.overrideVanillaMessaging());
        cfg.set(List.of("coexistence", "override_vanilla_tell"), s.overrideVanillaTell());
        cfg.set(List.of("coexistence", "override_vanilla_say"), s.overrideVanillaSay());
        cfg.set(List.of("coexistence", "override_vanilla_me"), s.overrideVanillaMe());
        cfg.set(List.of("coexistence", "override_vanilla_moderation"), s.overrideVanillaModeration());
        cfg.set(List.of("coexistence", "override_vanilla_utility"), s.overrideVanillaUtility());
        cfg.set(List.of("coexistence", "override_vanilla_world"), s.overrideVanillaWorld());
        cfg.set(List.of("gui", "homes_gui_default"), s.homesGuiDefault());
        cfg.set(List.of("gui", "warps_gui_default"), s.warpsGuiDefault());
        cfg.set(List.of("gui", "staff_gui_enabled"), s.staffGuiEnabled());
        return TomlConfigLoader.save(file, cfg);
    }

    static boolean saveRtpCenters(Path configRootDir, Map<String, EssentialsConfig.RtpCenter> centers) {
        Path baseDir = EssentialsConfig.resolveModDir(configRootDir);
        TomlConfigLoader.ensureDirectories(baseDir);
        Path file = TomlConfigLoader.configDir(baseDir).resolve(GAMEPLAY_FILE);
        CommentedConfig cfg = TomlConfigLoader.load(file, "config/" + GAMEPLAY_FILE, TomlConfigLoader.backupsDir(baseDir), Set.of("rtp.centers"));
        CommentedConfig centersCfg = TomlConfigLoader.newOrderedConfig();
        if (centers != null) {
            for (Map.Entry<String, EssentialsConfig.RtpCenter> entry : centers.entrySet()) {
                EssentialsConfig.RtpCenter c = entry.getValue();
                CommentedConfig cCfg = TomlConfigLoader.newOrderedConfig();
                cCfg.set(List.of("x"), c.x());
                cCfg.set(List.of("z"), c.z());
                cCfg.set(List.of("min_radius"), c.minRadius());
                cCfg.set(List.of("max_radius"), c.maxRadius());
                centersCfg.set(List.of(entry.getKey()), cCfg);
            }
        }
        cfg.set(List.of("rtp", "centers"), centersCfg);
        return TomlConfigLoader.save(file, cfg);
    }

    static boolean saveAll(Path configRootDir, EssentialsConfig.ConfigSnapshot s) {
        boolean ok = true;
        ok &= saveCore(configRootDir, s);
        ok &= saveRtpCenters(configRootDir, s.rtpCenterByWorld());
        return ok;
    }

    private interface ConfigReader {
        void read(CommentedConfig cfg);
    }

    private static void loadFile(
            Path baseDir,
            Path backupsDir,
            String fileName,
            Set<String> skipMergeSections,
            ConfigReader reader,
            List<String> issuesOut
    ) {
        Path file = TomlConfigLoader.configDir(baseDir).resolve(fileName);
        try {
            CommentedConfig cfg = TomlConfigLoader.load(file, "config/" + fileName, backupsDir, skipMergeSections);
            reader.read(cfg);
        } catch (Exception ex) {
            LOGGER.error("[RareCandyEssentials] Failed loading 'config/{}': {}", fileName, ex.getMessage(), ex);
            if (issuesOut != null) {
                issuesOut.add("config/" + fileName);
            }
        }
    }

    private static void readCore(CommentedConfig cfg, EssentialsConfig.RawConfig t) {
        t.debug = TomlConfigLoader.getBool(cfg, List.of("debug"), t.debug);
        Map<String, Boolean> mods = TomlConfigLoader.getBooleanMap(cfg, List.of("modules"), t.modules);
        Map<String, Boolean> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, Boolean> entry : mods.entrySet()) {
            normalized.put(entry.getKey().trim().toLowerCase(Locale.ROOT), entry.getValue());
        }
        t.modules = normalized;

        t.strictLuckPermsMode = TomlConfigLoader.getBool(cfg, List.of("permissions", "strict_luckperms_mode"), t.strictLuckPermsMode);
        t.strictLuckPermsOpBypass = TomlConfigLoader.getBool(cfg, List.of("permissions", "strict_luckperms_op_bypass"), t.strictLuckPermsOpBypass);
        t.respectEcoBridge = TomlConfigLoader.getBool(cfg, List.of("coexistence", "respect_ecobridge"), t.respectEcoBridge);
        t.enableRootEcoCommands = TomlConfigLoader.getBool(cfg, List.of("coexistence", "enable_root_eco_commands"), t.enableRootEcoCommands);
        t.overrideVanillaTp = TomlConfigLoader.getBool(cfg, List.of("coexistence", "override_vanilla_tp"), t.overrideVanillaTp);
        t.overrideVanillaMessaging = TomlConfigLoader.getBool(cfg, List.of("coexistence", "override_vanilla_messaging"), t.overrideVanillaMessaging);
        t.overrideVanillaTell = TomlConfigLoader.getBool(cfg, List.of("coexistence", "override_vanilla_tell"), t.overrideVanillaTell);
        t.overrideVanillaSay = TomlConfigLoader.getBool(cfg, List.of("coexistence", "override_vanilla_say"), t.overrideVanillaSay);
        t.overrideVanillaMe = TomlConfigLoader.getBool(cfg, List.of("coexistence", "override_vanilla_me"), t.overrideVanillaMe);
        t.overrideVanillaModeration = TomlConfigLoader.getBool(cfg, List.of("coexistence", "override_vanilla_moderation"), t.overrideVanillaModeration);
        t.overrideVanillaUtility = TomlConfigLoader.getBool(cfg, List.of("coexistence", "override_vanilla_utility"), t.overrideVanillaUtility);
        t.overrideVanillaWorld = TomlConfigLoader.getBool(cfg, List.of("coexistence", "override_vanilla_world"), t.overrideVanillaWorld);

        t.homesGuiDefault = TomlConfigLoader.getBool(cfg, List.of("gui", "homes_gui_default"), t.homesGuiDefault);
        t.warpsGuiDefault = TomlConfigLoader.getBool(cfg, List.of("gui", "warps_gui_default"), t.warpsGuiDefault);
        t.staffGuiEnabled = TomlConfigLoader.getBool(cfg, List.of("gui", "staff_gui_enabled"), t.staffGuiEnabled);
    }

    private static void readGameplay(CommentedConfig cfg, EssentialsConfig.RawConfig t) {
        t.teleportWarmupSeconds = TomlConfigLoader.getInt(cfg, List.of("teleport", "warmup_seconds"), t.teleportWarmupSeconds);
        t.spawnWarmupSeconds = TomlConfigLoader.getInt(cfg, List.of("teleport", "spawn_warmup_seconds"), t.spawnWarmupSeconds);
        t.teleportCooldownSeconds = TomlConfigLoader.getInt(cfg, List.of("teleport", "cooldown_seconds"), t.teleportCooldownSeconds);
        t.cancelWarmupOnMove = TomlConfigLoader.getBool(cfg, List.of("teleport", "cancel_warmup_on_move"), t.cancelWarmupOnMove);
        t.cancelWarmupOnDamage = TomlConfigLoader.getBool(cfg, List.of("teleport", "cancel_warmup_on_damage"), t.cancelWarmupOnDamage);
        t.warmupMoveThresholdBlocks = TomlConfigLoader.getDouble(cfg, List.of("teleport", "warmup_move_threshold_blocks"), t.warmupMoveThresholdBlocks);
        t.safeTeleportEnabled = TomlConfigLoader.getBool(cfg, List.of("teleport", "safe_teleport_enabled"), t.safeTeleportEnabled);
        t.safeTeleportSearchRadius = TomlConfigLoader.getInt(cfg, List.of("teleport", "safe_teleport_search_radius"), t.safeTeleportSearchRadius);
        t.blockTeleportInBattle = TomlConfigLoader.getBool(cfg, List.of("teleport", "block_teleport_in_battle"), t.blockTeleportInBattle);
        t.tpaExpireSeconds = TomlConfigLoader.getInt(cfg, List.of("teleport", "tpa_expire_seconds"), t.tpaExpireSeconds);
        t.maxJumpDistance = TomlConfigLoader.getInt(cfg, List.of("teleport", "max_jump_distance"), t.maxJumpDistance);
        t.maxThruDistance = TomlConfigLoader.getInt(cfg, List.of("teleport", "max_thru_distance"), t.maxThruDistance);

        t.defaultMaxHomes = TomlConfigLoader.getInt(cfg, List.of("homes_and_warps", "default_max_homes"), t.defaultMaxHomes);
        t.blockUnsafeSetHome = TomlConfigLoader.getBool(cfg, List.of("homes_and_warps", "block_unsafe_sethome"), t.blockUnsafeSetHome);
        t.blockUnsafeHomeTeleport = TomlConfigLoader.getBool(cfg, List.of("homes_and_warps", "block_unsafe_home_teleport"), t.blockUnsafeHomeTeleport);
        t.perWarpPermission = TomlConfigLoader.getBool(cfg, List.of("homes_and_warps", "per_warp_permission"), t.perWarpPermission);
        t.teleportToSpawnOnFirstJoin = TomlConfigLoader.getBool(cfg, List.of("homes_and_warps", "teleport_to_spawn_on_first_join"), t.teleportToSpawnOnFirstJoin);
        t.respawnAtSpawn = TomlConfigLoader.getBool(cfg, List.of("homes_and_warps", "respawn_at_spawn"), t.respawnAtSpawn);
        t.announceFirstJoin = TomlConfigLoader.getBool(cfg, List.of("homes_and_warps", "announce_first_join"), t.announceFirstJoin);
        t.firstJoinSpawnGroup = TomlConfigLoader.getString(cfg, List.of("homes_and_warps", "first_join_spawn_group"), t.firstJoinSpawnGroup);

        t.saveBackOnTeleport = TomlConfigLoader.getBool(cfg, List.of("back", "save_on_teleport"), t.saveBackOnTeleport);
        t.saveBackOnDeath = TomlConfigLoader.getBool(cfg, List.of("back", "save_on_death"), t.saveBackOnDeath);
        t.splitBackPermissions = TomlConfigLoader.getBool(cfg, List.of("back", "split_back_permissions"), t.splitBackPermissions);

        t.rtpEnabled = TomlConfigLoader.getBool(cfg, List.of("rtp", "enabled"), t.rtpEnabled);
        t.rtpAllowedWorlds = TomlConfigLoader.getStringList(cfg, List.of("rtp", "allowed_worlds"), t.rtpAllowedWorlds);
        t.rtpBlockedBiomes = TomlConfigLoader.getStringList(cfg, List.of("rtp", "blocked_biomes"), t.rtpBlockedBiomes);
        t.rtpMinRadius = TomlConfigLoader.getInt(cfg, List.of("rtp", "min_radius"), t.rtpMinRadius);
        t.rtpMaxRadius = TomlConfigLoader.getInt(cfg, List.of("rtp", "max_radius"), t.rtpMaxRadius);
        t.rtpMaxAttempts = TomlConfigLoader.getInt(cfg, List.of("rtp", "max_attempts"), t.rtpMaxAttempts);
        t.rtpCooldownSeconds = TomlConfigLoader.getInt(cfg, List.of("rtp", "cooldown_seconds"), t.rtpCooldownSeconds);
        t.rtpWarmupSeconds = TomlConfigLoader.getInt(cfg, List.of("rtp", "warmup_seconds"), t.rtpWarmupSeconds);
        t.rtpCost = TomlConfigLoader.getString(cfg, List.of("rtp", "cost"), t.rtpCost);

        Object centersObj = cfg.get(List.of("rtp", "centers"));
        if (centersObj instanceof UnmodifiableConfig sub) {
            Map<String, EssentialsConfig.RtpCenter> map = new LinkedHashMap<>();
            for (UnmodifiableConfig.Entry entry : sub.entrySet()) {
                if (entry.getValue() instanceof UnmodifiableConfig cCfg) {
                    double x = cCfg.get("x") instanceof Number n ? n.doubleValue() : 0.0;
                    double z = cCfg.get("z") instanceof Number n ? n.doubleValue() : 0.0;
                    int minR = cCfg.get("min_radius") instanceof Number n ? n.intValue() : t.rtpMinRadius;
                    int maxR = cCfg.get("max_radius") instanceof Number n ? n.intValue() : t.rtpMaxRadius;
                    map.put(entry.getKey(), new EssentialsConfig.RtpCenter(x, z, minR, maxR));
                }
            }
            t.rtpCenterByWorld = map;
        }

        t.firstJoinKit = TomlConfigLoader.getString(cfg, List.of("utility", "first_join_kit"), t.firstJoinKit);
        t.kitGuiPreviewEnabled = TomlConfigLoader.getBool(cfg, List.of("utility", "kit_gui_preview_enabled"), t.kitGuiPreviewEnabled);
        t.maxSpeedMultiplier = TomlConfigLoader.getDouble(cfg, List.of("utility", "max_speed_multiplier"), t.maxSpeedMultiplier);
        t.defaultWalkSpeed = TomlConfigLoader.getDouble(cfg, List.of("utility", "default_walk_speed"), t.defaultWalkSpeed);
        t.defaultFlySpeed = TomlConfigLoader.getDouble(cfg, List.of("utility", "default_fly_speed"), t.defaultFlySpeed);
        t.godModeDisableOnWorldChange = TomlConfigLoader.getBool(cfg, List.of("utility", "god_mode_disable_on_world_change"), t.godModeDisableOnWorldChange);
        t.godModePreventHungerLoss = TomlConfigLoader.getBool(cfg, List.of("utility", "god_mode_prevent_hunger_loss"), t.godModePreventHungerLoss);
        t.healClearsNegativeEffects = TomlConfigLoader.getBool(cfg, List.of("utility", "heal_clears_negative_effects"), t.healClearsNegativeEffects);
        t.healCooldownSeconds = TomlConfigLoader.getInt(cfg, List.of("utility", "heal_cooldown_seconds"), t.healCooldownSeconds);
        t.feedCooldownSeconds = TomlConfigLoader.getInt(cfg, List.of("utility", "feed_cooldown_seconds"), t.feedCooldownSeconds);
        t.repairCooldownSeconds = TomlConfigLoader.getInt(cfg, List.of("utility", "repair_cooldown_seconds"), t.repairCooldownSeconds);
        t.unsafeEnchantmentsAllowed = TomlConfigLoader.getBool(cfg, List.of("utility", "unsafe_enchantments_allowed"), t.unsafeEnchantmentsAllowed);
        t.maxUnsafeEnchantLevel = TomlConfigLoader.getInt(cfg, List.of("utility", "max_unsafe_enchant_level"), t.maxUnsafeEnchantLevel);
        t.renameMaxLength = TomlConfigLoader.getInt(cfg, List.of("utility", "rename_max_length"), t.renameMaxLength);
        t.loreMaxLines = TomlConfigLoader.getInt(cfg, List.of("utility", "lore_max_lines"), t.loreMaxLines);
        t.loreMaxLineLength = TomlConfigLoader.getInt(cfg, List.of("utility", "lore_max_line_length"), t.loreMaxLineLength);
        t.powerToolEnabled = TomlConfigLoader.getBool(cfg, List.of("utility", "powertool_enabled"), t.powerToolEnabled);
        t.powerToolCooldownMillis = TomlConfigLoader.getLong(cfg, List.of("utility", "powertool_cooldown_millis"), t.powerToolCooldownMillis);
        t.maxBreakDistance = TomlConfigLoader.getInt(cfg, List.of("utility", "max_break_distance"), t.maxBreakDistance);
        t.allowUnlimitedItems = TomlConfigLoader.getBool(cfg, List.of("utility", "allow_unlimited_items"), t.allowUnlimitedItems);
        t.defaultGiveAmount = TomlConfigLoader.getInt(cfg, List.of("utility", "default_give_amount"), t.defaultGiveAmount);

        t.protectPixelmonOnKillAll = TomlConfigLoader.getBool(cfg, List.of("entity_safety", "protect_pixelmon_on_killall"), t.protectPixelmonOnKillAll);
        t.protectNamedEntitiesOnKillAll = TomlConfigLoader.getBool(cfg, List.of("entity_safety", "protect_named"), t.protectNamedEntitiesOnKillAll);
        t.protectTamedAndLeashedOnKillAll = TomlConfigLoader.getBool(cfg, List.of("entity_safety", "protect_tamed_and_leashed"), t.protectTamedAndLeashedOnKillAll);
        t.protectDisplayAndHologramsOnKillAll = TomlConfigLoader.getBool(cfg, List.of("entity_safety", "protect_display_and_holograms"), t.protectDisplayAndHologramsOnKillAll);
        t.maxKillAllRadius = TomlConfigLoader.getInt(cfg, List.of("entity_safety", "max_killall_radius"), t.maxKillAllRadius);

        t.maxSpawnMobCount = TomlConfigLoader.getInt(cfg, List.of("world_tools", "max_spawn_mob_count"), t.maxSpawnMobCount);
        t.funCommandsBreakBlocks = TomlConfigLoader.getBool(cfg, List.of("world_tools", "fun_commands_break_blocks"), t.funCommandsBreakBlocks);
        t.iceSnowMaxRadius = TomlConfigLoader.getInt(cfg, List.of("world_tools", "ice_snow_max_radius"), t.iceSnowMaxRadius);

        t.keepInvPermissionEnabled = TomlConfigLoader.getBool(cfg, List.of("death_and_respawn", "keep_inv_permission_enabled"), t.keepInvPermissionEnabled);
        t.keepXpPermissionEnabled = TomlConfigLoader.getBool(cfg, List.of("death_and_respawn", "keep_xp_permission_enabled"), t.keepXpPermissionEnabled);
        t.respawnPriority = TomlConfigLoader.getString(cfg, List.of("death_and_respawn", "respawn_priority"), t.respawnPriority);
    }

    private static void readSocial(CommentedConfig cfg, EssentialsConfig.RawConfig t) {
        t.enableChatFormatting = TomlConfigLoader.getBool(cfg, List.of("chat_formatting", "enable_chat_formatting"), t.enableChatFormatting);
        t.chatFormat = TomlConfigLoader.getString(cfg, List.of("chat_formatting", "chat_format"), t.chatFormat);
        t.chatRadius = TomlConfigLoader.getInt(cfg, List.of("chat_formatting", "chat_radius"), t.chatRadius);
        t.sayFormat = TomlConfigLoader.getString(cfg, List.of("chat_formatting", "say_format"), t.sayFormat);
        t.relaySayToDiscord = TomlConfigLoader.getBool(cfg, List.of("chat_formatting", "relay_say_to_discord"), t.relaySayToDiscord);
        t.groupChatFormats = TomlConfigLoader.getStringMap(cfg, List.of("chat_formatting", "group_formats"), t.groupChatFormats);

        t.enableCustomJoinQuitMessages = TomlConfigLoader.getBool(cfg, List.of("join_and_quit", "enable_custom_messages"), t.enableCustomJoinQuitMessages);
        t.joinMessage = TomlConfigLoader.getString(cfg, List.of("join_and_quit", "join_message"), t.joinMessage);
        t.quitMessage = TomlConfigLoader.getString(cfg, List.of("join_and_quit", "quit_message"), t.quitMessage);
        t.firstJoinMessage = TomlConfigLoader.getString(cfg, List.of("join_and_quit", "first_join_message"), t.firstJoinMessage);

        t.staffChatEnabled = TomlConfigLoader.getBool(cfg, List.of("staff_chat", "enabled"), t.staffChatEnabled);
        t.staffChatPrefix = TomlConfigLoader.getString(cfg, List.of("staff_chat", "prefix"), t.staffChatPrefix);
        t.staffChatFormat = TomlConfigLoader.getString(cfg, List.of("staff_chat", "format"), t.staffChatFormat);
        t.staffChatTriggerPrefix = TomlConfigLoader.getString(cfg, List.of("staff_chat", "chat_trigger_prefix"), t.staffChatTriggerPrefix);

        t.enableTablistFormatting = TomlConfigLoader.getBool(cfg, List.of("tablist", "enable_tablist_formatting"), t.enableTablistFormatting);
        t.tablistAutoDisableModIds = TomlConfigLoader.getStringList(cfg, List.of("tablist", "auto_disable_mod_ids"), t.tablistAutoDisableModIds);
        t.tablistFormat = TomlConfigLoader.getString(cfg, List.of("tablist", "tablist_format"), t.tablistFormat);
        t.tablistAfkTag = TomlConfigLoader.getString(cfg, List.of("tablist", "afk_tag"), t.tablistAfkTag);

        t.autoBroadcastEnabled = TomlConfigLoader.getBool(cfg, List.of("auto_broadcast", "enabled"), t.autoBroadcastEnabled);
        t.autoBroadcastIntervalSeconds = TomlConfigLoader.getInt(cfg, List.of("auto_broadcast", "interval_seconds"), t.autoBroadcastIntervalSeconds);
        t.autoBroadcastRandom = TomlConfigLoader.getBool(cfg, List.of("auto_broadcast", "random"), t.autoBroadcastRandom);
        t.autoBroadcastPrefix = TomlConfigLoader.getString(cfg, List.of("auto_broadcast", "prefix"), t.autoBroadcastPrefix);
        t.autoBroadcastMessages = TomlConfigLoader.getStringList(cfg, List.of("auto_broadcast", "messages"), t.autoBroadcastMessages);

        t.showMotdOnJoin = TomlConfigLoader.getBool(cfg, List.of("social_and_afk", "show_motd_on_join"), t.showMotdOnJoin);
        t.helpLinesPerPage = TomlConfigLoader.getInt(cfg, List.of("social_and_afk", "help_lines_per_page"), t.helpLinesPerPage);
        t.nicknamePrefix = TomlConfigLoader.getString(cfg, List.of("social_and_afk", "nickname_prefix"), t.nicknamePrefix);
        t.nicknameMinLength = TomlConfigLoader.getInt(cfg, List.of("social_and_afk", "nickname_min_length"), t.nicknameMinLength);
        t.nicknameMaxLength = TomlConfigLoader.getInt(cfg, List.of("social_and_afk", "nickname_max_length"), t.nicknameMaxLength);
        t.nicknameAllowFormatting = TomlConfigLoader.getBool(cfg, List.of("social_and_afk", "nickname_allow_formatting"), t.nicknameAllowFormatting);
        t.nicknameBlacklist = TomlConfigLoader.getStringList(cfg, List.of("social_and_afk", "nickname_blacklist"), t.nicknameBlacklist);
        t.afkAutoSeconds = TomlConfigLoader.getInt(cfg, List.of("social_and_afk", "afk_auto_seconds"), t.afkAutoSeconds);
        t.afkAutoKickSeconds = TomlConfigLoader.getInt(cfg, List.of("social_and_afk", "afk_auto_kick_seconds"), t.afkAutoKickSeconds);
        t.afkFreezeOnAfk = TomlConfigLoader.getBool(cfg, List.of("social_and_afk", "afk_freeze_on_afk"), t.afkFreezeOnAfk);
        t.afkCancelOnMove = TomlConfigLoader.getBool(cfg, List.of("social_and_afk", "afk_cancel_on_move"), t.afkCancelOnMove);
        t.afkCancelOnChat = TomlConfigLoader.getBool(cfg, List.of("social_and_afk", "afk_cancel_on_chat"), t.afkCancelOnChat);
        t.afkCancelOnCommand = TomlConfigLoader.getBool(cfg, List.of("social_and_afk", "afk_cancel_on_command"), t.afkCancelOnCommand);
        t.afkBroadcast = TomlConfigLoader.getBool(cfg, List.of("social_and_afk", "afk_broadcast"), t.afkBroadcast);
        t.mailMaxLength = TomlConfigLoader.getInt(cfg, List.of("social_and_afk", "mail_max_length"), t.mailMaxLength);
        t.mailMaxInboxPerPlayer = TomlConfigLoader.getInt(cfg, List.of("social_and_afk", "mail_max_inbox_per_player"), t.mailMaxInboxPerPlayer);
        t.mailNotifyOnJoin = TomlConfigLoader.getBool(cfg, List.of("social_and_afk", "mail_notify_on_join"), t.mailNotifyOnJoin);
        t.nearDefaultRadius = TomlConfigLoader.getInt(cfg, List.of("social_and_afk", "near_default_radius"), t.nearDefaultRadius);
        t.nearMaxRadius = TomlConfigLoader.getInt(cfg, List.of("social_and_afk", "near_max_radius"), t.nearMaxRadius);
        t.broadcastPrefix = TomlConfigLoader.getString(cfg, List.of("social_and_afk", "broadcast_prefix"), t.broadcastPrefix);
        t.helpopPrefix = TomlConfigLoader.getString(cfg, List.of("social_and_afk", "helpop_prefix"), t.helpopPrefix);
        t.socialSpyPrefix = TomlConfigLoader.getString(cfg, List.of("social_and_afk", "social_spy_prefix"), t.socialSpyPrefix);

        t.defaultBanReason = TomlConfigLoader.getString(cfg, List.of("moderation", "default_ban_reason"), t.defaultBanReason);
        t.defaultKickReason = TomlConfigLoader.getString(cfg, List.of("moderation", "default_kick_reason"), t.defaultKickReason);
        t.defaultMuteReason = TomlConfigLoader.getString(cfg, List.of("moderation", "default_mute_reason"), t.defaultMuteReason);
        t.defaultJailReason = TomlConfigLoader.getString(cfg, List.of("moderation", "default_jail_reason"), t.defaultJailReason);
        t.muteBlockedCommands = TomlConfigLoader.getStringList(cfg, List.of("moderation", "mute_blocked_commands"), t.muteBlockedCommands);
        t.jailAllowedCommands = TomlConfigLoader.getStringList(cfg, List.of("moderation", "jail_allowed_commands"), t.jailAllowedCommands);
        t.jailMaxEscapeRadius = TomlConfigLoader.getDouble(cfg, List.of("moderation", "jail_max_escape_radius"), t.jailMaxEscapeRadius);
        t.jailInvulnerable = TomlConfigLoader.getBool(cfg, List.of("moderation", "jail_invulnerable"), t.jailInvulnerable);
        t.vanishHideFromTabList = TomlConfigLoader.getBool(cfg, List.of("moderation", "vanish_hide_from_tab_list"), t.vanishHideFromTabList);
        t.vanishSuppressJoinQuit = TomlConfigLoader.getBool(cfg, List.of("moderation", "vanish_suppress_join_quit"), t.vanishSuppressJoinQuit);
        t.vanishPreventPickup = TomlConfigLoader.getBool(cfg, List.of("moderation", "vanish_prevent_pickup"), t.vanishPreventPickup);
        t.vanishPreventMobAggro = TomlConfigLoader.getBool(cfg, List.of("moderation", "vanish_prevent_mob_aggro"), t.vanishPreventMobAggro);
        t.vanishSilentContainerPeek = TomlConfigLoader.getBool(cfg, List.of("moderation", "vanish_silent_container_peek"), t.vanishSilentContainerPeek);
        t.vanishPersistAcrossRelog = TomlConfigLoader.getBool(cfg, List.of("moderation", "vanish_persist_across_relog"), t.vanishPersistAcrossRelog);
        t.moderationWebhookEnabled = TomlConfigLoader.getBool(cfg, List.of("moderation", "moderation_webhook_enabled"), t.moderationWebhookEnabled);
        t.moderationWebhookUrl = TomlConfigLoader.getString(cfg, List.of("moderation", "moderation_webhook_url"), t.moderationWebhookUrl);
        t.broadcastPunishments = TomlConfigLoader.getBool(cfg, List.of("moderation", "broadcast_punishments"), t.broadcastPunishments);
        t.historyEntriesPerPage = TomlConfigLoader.getInt(cfg, List.of("moderation", "history_entries_per_page"), t.historyEntriesPerPage);

        t.commandCooldownsEnabled = TomlConfigLoader.getBool(cfg, List.of("command_cooldowns", "enabled"), t.commandCooldownsEnabled);
        t.commandCooldowns = TomlConfigLoader.getLongMap(cfg, List.of("command_cooldowns", "commands"), t.commandCooldowns);
    }

    private static void readEconomy(CommentedConfig cfg, EssentialsConfig.RawConfig t) {
        t.defaultCurrency = TomlConfigLoader.getString(cfg, List.of("economy", "default_currency"), t.defaultCurrency);
        t.minPayAmount = TomlConfigLoader.getString(cfg, List.of("economy", "min_pay"), t.minPayAmount);
        t.maxPayAmount = TomlConfigLoader.getString(cfg, List.of("economy", "max_pay"), t.maxPayAmount);
        t.payCooldownSeconds = TomlConfigLoader.getInt(cfg, List.of("economy", "pay_cooldown_seconds"), t.payCooldownSeconds);
        t.payConfirmThreshold = TomlConfigLoader.getString(cfg, List.of("economy", "pay_confirm_threshold"), t.payConfirmThreshold);
        t.allowOfflinePay = TomlConfigLoader.getBool(cfg, List.of("economy", "allow_offline_pay"), t.allowOfflinePay);
        t.baltopCacheSeconds = TomlConfigLoader.getInt(cfg, List.of("economy", "baltop_cache_seconds"), t.baltopCacheSeconds);
        t.baltopEntriesPerPage = TomlConfigLoader.getInt(cfg, List.of("economy", "baltop_entries_per_page"), t.baltopEntriesPerPage);
        t.baltopExcludeZeroBalances = TomlConfigLoader.getBool(cfg, List.of("economy", "baltop_exclude_zero"), t.baltopExcludeZeroBalances);
        t.baltopRespectVanish = TomlConfigLoader.getBool(cfg, List.of("economy", "baltop_respect_vanish"), t.baltopRespectVanish);

        t.commandCostsEnabled = TomlConfigLoader.getBool(cfg, List.of("command_costs", "enabled"), t.commandCostsEnabled);
        t.commandCosts = TomlConfigLoader.getStringMap(cfg, List.of("command_costs", "commands"), t.commandCosts);

        t.enabledSigns = TomlConfigLoader.getStringList(cfg, List.of("signs", "enabled_signs"), t.enabledSigns);
        t.signUseCooldownMillis = TomlConfigLoader.getLong(cfg, List.of("signs", "use_cooldown_millis"), t.signUseCooldownMillis);
        t.signProtectFromExplosions = TomlConfigLoader.getBool(cfg, List.of("signs", "protect_from_explosions"), t.signProtectFromExplosions);
        t.signRequireSneakToBreak = TomlConfigLoader.getBool(cfg, List.of("signs", "require_sneak_to_break"), t.signRequireSneakToBreak);

        t.sellProtectCustomItems = TomlConfigLoader.getBool(cfg, List.of("worth_and_sell", "sell_protect_custom_items"), t.sellProtectCustomItems);
        t.sellGuiEnabled = TomlConfigLoader.getBool(cfg, List.of("worth_and_sell", "sell_gui_enabled"), t.sellGuiEnabled);
    }
}
