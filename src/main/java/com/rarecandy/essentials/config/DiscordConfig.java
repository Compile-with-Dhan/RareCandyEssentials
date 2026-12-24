package com.rarecandy.essentials.config;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public final class DiscordConfig {

    public static final String DISCORD_FILE_NAME = "discord.json";

    public static final List<String> DEFAULT_CONSOLE_FILTER_PATTERNS = List.of(
            "Can't keep up!",
            "moved too quickly!",
            "moved wrongly!",
            "Fetching packet for removed entity"
    );

    private static final AtomicReference<DiscordSnapshot> SNAPSHOT = new AtomicReference<>(DiscordSnapshot.defaults());

    private DiscordConfig() {
    }

    public static DiscordSnapshot get() {
        return SNAPSHOT.get();
    }

    public static DiscordSnapshot load(Path configRootDir) {
        Path file = resolveDiscordFile(configRootDir);
        RawDiscordConfig raw = SafeJsonConfigLoader.loadOrCreate(file, RawDiscordConfig.class, RawDiscordConfig::defaults);
        DiscordSnapshot snapshot = DiscordSnapshot.fromRaw(raw);
        SNAPSHOT.set(snapshot);
        return snapshot;
    }

    public static boolean save(Path configRootDir, DiscordSnapshot snapshot) {
        if (configRootDir == null || snapshot == null) {
            return false;
        }
        Path file = resolveDiscordFile(configRootDir);
        boolean ok = SafeJsonConfigLoader.save(file, RawDiscordConfig.fromSnapshot(snapshot));
        if (ok) {
            SNAPSHOT.set(snapshot);
        }
        return ok;
    }

    public static Path resolveDiscordFile(Path configRootDir) {
        return EssentialsConfig.resolveModDir(configRootDir).resolve(DISCORD_FILE_NAME);
    }

    public static boolean isPlaceholderToken(String token) {
        if (token == null || token.isBlank()) {
            return true;
        }
        String upper = token.trim().toUpperCase(Locale.ROOT);
        return upper.contains("YOUR_BOT_TOKEN")
                || upper.contains("CHANGE_ME")
                || upper.contains("BOT_TOKEN_HERE")
                || upper.equals("TOKEN")
                || upper.equals("NONE");
    }

    public static class RawDiscordConfig {
        public Boolean enabled;
        public String botToken;
        public String guildId;
        public String chatChannelId;
        public String chatWebhookUrl;
        public String staffChatChannelId;
        public String consoleChannelId;
        public String moderationChannelId;
        public String moderationWebhookUrl;
        public String linkChannelId;
        public List<String> consoleAdminRoleIds;
        public Boolean relayChatMcToDiscord;
        public Boolean relayChatDiscordToMc;
        public Boolean relayJoinQuit;
        public Boolean relayDeaths;
        public Boolean relayAdvancements;
        public Boolean relayServerStartStop;
        public Boolean relayStaffChat;
        public Boolean relayHelpOp;
        public Boolean consoleRelayEnabled;
        public Long consoleBatchIntervalMillis;
        public List<String> consoleFilterPatterns;
        public String avatarUrlTemplate;
        public String discordToMcFormat;
        public String discordStaffToMcFormat;
        public Boolean botPresenceEnabled;
        public String botPresenceTemplate;
        public Integer botPresenceUpdateSeconds;
        public Integer linkCodeExpireSeconds;
        public Map<String, String> luckPermsGroupToDiscordRoleMap;
        public Boolean sanitizeEveryoneHereMentions;
        public String discordCommandPrefix;
        public Boolean discordChatCommandsEnabled;
        public Boolean linkRewardsEnabled;
        public String linkRewardCurrency;
        public String linkRewardAmount;
        public String linkRewardKit;
        public Boolean syncDiscordNicknames;
        public String discordNicknameFormat;
        public Boolean channelTopicUpdaterEnabled;
        public Integer channelTopicIntervalSeconds;
        public String channelTopicTemplate;
        public Boolean syncBansToDiscord;
        public Boolean requireLinkToJoin;
        public List<String> requiredDiscordRoleIds;
        public String linkToJoinKickMessage;

        public static RawDiscordConfig defaults() {
            return fromSnapshot(DiscordSnapshot.defaults());
        }

        public static RawDiscordConfig fromSnapshot(DiscordSnapshot s) {
            RawDiscordConfig raw = new RawDiscordConfig();
            raw.enabled = s.enabled();
            raw.botToken = s.botToken();
            raw.guildId = s.guildId();
            raw.chatChannelId = s.chatChannelId();
            raw.chatWebhookUrl = s.chatWebhookUrl();
            raw.staffChatChannelId = s.staffChatChannelId();
            raw.consoleChannelId = s.consoleChannelId();
            raw.moderationChannelId = s.moderationChannelId();
            raw.moderationWebhookUrl = s.moderationWebhookUrl();
            raw.linkChannelId = s.linkChannelId();
            raw.consoleAdminRoleIds = new ArrayList<>(s.consoleAdminRoleIds());
            raw.relayChatMcToDiscord = s.relayChatMcToDiscord();
            raw.relayChatDiscordToMc = s.relayChatDiscordToMc();
            raw.relayJoinQuit = s.relayJoinQuit();
            raw.relayDeaths = s.relayDeaths();
            raw.relayAdvancements = s.relayAdvancements();
            raw.relayServerStartStop = s.relayServerStartStop();
            raw.relayStaffChat = s.relayStaffChat();
            raw.relayHelpOp = s.relayHelpOp();
            raw.consoleRelayEnabled = s.consoleRelayEnabled();
            raw.consoleBatchIntervalMillis = s.consoleBatchIntervalMillis();
            raw.consoleFilterPatterns = new ArrayList<>(s.consoleFilterPatterns());
            raw.avatarUrlTemplate = s.avatarUrlTemplate();
            raw.discordToMcFormat = s.discordToMcFormat();
            raw.discordStaffToMcFormat = s.discordStaffToMcFormat();
            raw.botPresenceEnabled = s.botPresenceEnabled();
            raw.botPresenceTemplate = s.botPresenceTemplate();
            raw.botPresenceUpdateSeconds = s.botPresenceUpdateSeconds();
            raw.linkCodeExpireSeconds = s.linkCodeExpireSeconds();
            raw.luckPermsGroupToDiscordRoleMap = new LinkedHashMap<>(s.luckPermsGroupToDiscordRoleMap());
            raw.sanitizeEveryoneHereMentions = s.sanitizeEveryoneHereMentions();
            raw.discordCommandPrefix = s.discordCommandPrefix();
            raw.discordChatCommandsEnabled = s.discordChatCommandsEnabled();
            raw.linkRewardsEnabled = s.linkRewardsEnabled();
            raw.linkRewardCurrency = s.linkRewardCurrency();
            raw.linkRewardAmount = s.linkRewardAmount();
            raw.linkRewardKit = s.linkRewardKit();
            raw.syncDiscordNicknames = s.syncDiscordNicknames();
            raw.discordNicknameFormat = s.discordNicknameFormat();
            raw.channelTopicUpdaterEnabled = s.channelTopicUpdaterEnabled();
            raw.channelTopicIntervalSeconds = s.channelTopicIntervalSeconds();
            raw.channelTopicTemplate = s.channelTopicTemplate();
            raw.syncBansToDiscord = s.syncBansToDiscord();
            raw.requireLinkToJoin = s.requireLinkToJoin();
            raw.requiredDiscordRoleIds = new ArrayList<>(s.requiredDiscordRoleIds());
            raw.linkToJoinKickMessage = s.linkToJoinKickMessage();
            return raw;
        }
    }

    public record DiscordSnapshot(
            boolean enabled,
            String botToken,
            String guildId,
            String chatChannelId,
            String chatWebhookUrl,
            String staffChatChannelId,
            String consoleChannelId,
            String moderationChannelId,
            String moderationWebhookUrl,
            String linkChannelId,
            List<String> consoleAdminRoleIds,
            boolean relayChatMcToDiscord,
            boolean relayChatDiscordToMc,
            boolean relayJoinQuit,
            boolean relayDeaths,
            boolean relayAdvancements,
            boolean relayServerStartStop,
            boolean relayStaffChat,
            boolean relayHelpOp,
            boolean consoleRelayEnabled,
            long consoleBatchIntervalMillis,
            List<String> consoleFilterPatterns,
            String avatarUrlTemplate,
            String discordToMcFormat,
            String discordStaffToMcFormat,
            boolean botPresenceEnabled,
            String botPresenceTemplate,
            int botPresenceUpdateSeconds,
            int linkCodeExpireSeconds,
            Map<String, String> luckPermsGroupToDiscordRoleMap,
            boolean sanitizeEveryoneHereMentions,
            String discordCommandPrefix,
            boolean discordChatCommandsEnabled,
            boolean linkRewardsEnabled,
            String linkRewardCurrency,
            String linkRewardAmount,
            String linkRewardKit,
            boolean syncDiscordNicknames,
            String discordNicknameFormat,
            boolean channelTopicUpdaterEnabled,
            int channelTopicIntervalSeconds,
            String channelTopicTemplate,
            boolean syncBansToDiscord,
            boolean requireLinkToJoin,
            List<String> requiredDiscordRoleIds,
            String linkToJoinKickMessage
    ) {
        public DiscordSnapshot {
            botToken = safeTrim(botToken);
            guildId = safeTrim(guildId);
            chatChannelId = safeTrim(chatChannelId);
            chatWebhookUrl = safeTrim(chatWebhookUrl);
            staffChatChannelId = safeTrim(staffChatChannelId);
            consoleChannelId = safeTrim(consoleChannelId);
            moderationChannelId = safeTrim(moderationChannelId);
            moderationWebhookUrl = safeTrim(moderationWebhookUrl);
            linkChannelId = safeTrim(linkChannelId);
            consoleAdminRoleIds = normalizeList(consoleAdminRoleIds, List.of());
            consoleBatchIntervalMillis = Math.max(500L, Math.min(30_000L, consoleBatchIntervalMillis));
            consoleFilterPatterns = normalizeList(consoleFilterPatterns, DEFAULT_CONSOLE_FILTER_PATTERNS);
            avatarUrlTemplate = nonBlank(avatarUrlTemplate, "https://mc-heads.net/avatar/{uuid}/128");
            discordToMcFormat = nonBlank(discordToMcFormat, "&9[Discord] &f{user}&7: &f{message}");
            discordStaffToMcFormat = nonBlank(discordStaffToMcFormat, "&9[Discord] &b[Staff] &f{user}&7: &f{message}");
            botPresenceTemplate = nonBlank(botPresenceTemplate, "Pixelmon | {online}/{max} online");
            botPresenceUpdateSeconds = Math.max(15, Math.min(600, botPresenceUpdateSeconds));
            linkCodeExpireSeconds = Math.max(60, Math.min(1800, linkCodeExpireSeconds));
            luckPermsGroupToDiscordRoleMap = normalizeLowerKeyMap(luckPermsGroupToDiscordRoleMap);
            discordCommandPrefix = nonBlank(discordCommandPrefix, "!");
            linkRewardCurrency = nonBlank(linkRewardCurrency, "tokens");
            linkRewardAmount = nonBlank(linkRewardAmount, "0");
            linkRewardKit = safeTrim(linkRewardKit).toLowerCase(Locale.ROOT);
            discordNicknameFormat = nonBlank(discordNicknameFormat, "{player}");
            channelTopicIntervalSeconds = Math.max(600, Math.min(86400, channelTopicIntervalSeconds));
            channelTopicTemplate = nonBlank(channelTopicTemplate, "Online: {online}/{max} | TPS: {tps} | Uptime: {uptime}");
            requiredDiscordRoleIds = normalizeList(requiredDiscordRoleIds, List.of());
            linkToJoinKickMessage = nonBlank(linkToJoinKickMessage, "Link your Discord account to join! Post this code in #link: {code}");
        }

        public boolean isTokenConfigured() {
            return !isPlaceholderToken(botToken);
        }

        public boolean isConnectable() {
            return enabled && isTokenConfigured();
        }

        public static DiscordSnapshot defaults() {
            return new DiscordSnapshot(
                    false,
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    List.of(),
                    true,
                    true,
                    true,
                    true,
                    true,
                    true,
                    true,
                    true,
                    false,
                    1500L,
                    DEFAULT_CONSOLE_FILTER_PATTERNS,
                    "https://mc-heads.net/avatar/{uuid}/128",
                    "&9[Discord] &f{user}&7: &f{message}",
                    "&9[Discord] &b[Staff] &f{user}&7: &f{message}",
                    true,
                    "Pixelmon | {online}/{max} online",
                    60,
                    300,
                    Map.of(),
                    true,
                    "!",
                    true,
                    false,
                    "tokens",
                    "0",
                    "",
                    false,
                    "{player}",
                    false,
                    600,
                    "Online: {online}/{max} | TPS: {tps} | Uptime: {uptime}",
                    false,
                    false,
                    List.of(),
                    "Link your Discord account to join! Post this code in #link: {code}"
            );
        }

        public static DiscordSnapshot fromRaw(RawDiscordConfig raw) {
            DiscordSnapshot d = defaults();
            if (raw == null) {
                return d;
            }
            return new DiscordSnapshot(
                    raw.enabled != null ? raw.enabled : d.enabled,
                    raw.botToken != null ? raw.botToken : d.botToken,
                    raw.guildId != null ? raw.guildId : d.guildId,
                    raw.chatChannelId != null ? raw.chatChannelId : d.chatChannelId,
                    raw.chatWebhookUrl != null ? raw.chatWebhookUrl : d.chatWebhookUrl,
                    raw.staffChatChannelId != null ? raw.staffChatChannelId : d.staffChatChannelId,
                    raw.consoleChannelId != null ? raw.consoleChannelId : d.consoleChannelId,
                    raw.moderationChannelId != null ? raw.moderationChannelId : d.moderationChannelId,
                    raw.moderationWebhookUrl != null ? raw.moderationWebhookUrl : d.moderationWebhookUrl,
                    raw.linkChannelId != null ? raw.linkChannelId : d.linkChannelId,
                    raw.consoleAdminRoleIds != null ? raw.consoleAdminRoleIds : d.consoleAdminRoleIds,
                    raw.relayChatMcToDiscord != null ? raw.relayChatMcToDiscord : d.relayChatMcToDiscord,
                    raw.relayChatDiscordToMc != null ? raw.relayChatDiscordToMc : d.relayChatDiscordToMc,
                    raw.relayJoinQuit != null ? raw.relayJoinQuit : d.relayJoinQuit,
                    raw.relayDeaths != null ? raw.relayDeaths : d.relayDeaths,
                    raw.relayAdvancements != null ? raw.relayAdvancements : d.relayAdvancements,
                    raw.relayServerStartStop != null ? raw.relayServerStartStop : d.relayServerStartStop,
                    raw.relayStaffChat != null ? raw.relayStaffChat : d.relayStaffChat,
                    raw.relayHelpOp != null ? raw.relayHelpOp : d.relayHelpOp,
                    raw.consoleRelayEnabled != null ? raw.consoleRelayEnabled : d.consoleRelayEnabled,
                    raw.consoleBatchIntervalMillis != null ? raw.consoleBatchIntervalMillis : d.consoleBatchIntervalMillis,
                    raw.consoleFilterPatterns != null ? raw.consoleFilterPatterns : d.consoleFilterPatterns,
                    raw.avatarUrlTemplate != null ? raw.avatarUrlTemplate : d.avatarUrlTemplate,
                    raw.discordToMcFormat != null ? raw.discordToMcFormat : d.discordToMcFormat,
                    raw.discordStaffToMcFormat != null ? raw.discordStaffToMcFormat : d.discordStaffToMcFormat,
                    raw.botPresenceEnabled != null ? raw.botPresenceEnabled : d.botPresenceEnabled,
                    raw.botPresenceTemplate != null ? raw.botPresenceTemplate : d.botPresenceTemplate,
                    raw.botPresenceUpdateSeconds != null ? raw.botPresenceUpdateSeconds : d.botPresenceUpdateSeconds,
                    raw.linkCodeExpireSeconds != null ? raw.linkCodeExpireSeconds : d.linkCodeExpireSeconds,
                    raw.luckPermsGroupToDiscordRoleMap != null ? raw.luckPermsGroupToDiscordRoleMap : d.luckPermsGroupToDiscordRoleMap,
                    raw.sanitizeEveryoneHereMentions != null ? raw.sanitizeEveryoneHereMentions : d.sanitizeEveryoneHereMentions,
                    raw.discordCommandPrefix != null ? raw.discordCommandPrefix : d.discordCommandPrefix,
                    raw.discordChatCommandsEnabled != null ? raw.discordChatCommandsEnabled : d.discordChatCommandsEnabled,
                    raw.linkRewardsEnabled != null ? raw.linkRewardsEnabled : d.linkRewardsEnabled,
                    raw.linkRewardCurrency != null ? raw.linkRewardCurrency : d.linkRewardCurrency,
                    raw.linkRewardAmount != null ? raw.linkRewardAmount : d.linkRewardAmount,
                    raw.linkRewardKit != null ? raw.linkRewardKit : d.linkRewardKit,
                    raw.syncDiscordNicknames != null ? raw.syncDiscordNicknames : d.syncDiscordNicknames,
                    raw.discordNicknameFormat != null ? raw.discordNicknameFormat : d.discordNicknameFormat,
                    raw.channelTopicUpdaterEnabled != null ? raw.channelTopicUpdaterEnabled : d.channelTopicUpdaterEnabled,
                    raw.channelTopicIntervalSeconds != null ? raw.channelTopicIntervalSeconds : d.channelTopicIntervalSeconds,
                    raw.channelTopicTemplate != null ? raw.channelTopicTemplate : d.channelTopicTemplate,
                    raw.syncBansToDiscord != null ? raw.syncBansToDiscord : d.syncBansToDiscord,
                    raw.requireLinkToJoin != null ? raw.requireLinkToJoin : d.requireLinkToJoin,
                    raw.requiredDiscordRoleIds != null ? raw.requiredDiscordRoleIds : d.requiredDiscordRoleIds,
                    raw.linkToJoinKickMessage != null ? raw.linkToJoinKickMessage : d.linkToJoinKickMessage
            );
        }

        private static String safeTrim(String value) {
            return value == null ? "" : value.trim();
        }

        private static String nonBlank(String value, String fallback) {
            return (value != null && !value.isBlank()) ? value : fallback;
        }

        private static List<String> normalizeList(List<String> input, List<String> fallback) {
            if (input == null) {
                return Collections.unmodifiableList(new ArrayList<>(fallback));
            }
            List<String> clean = new ArrayList<>();
            for (String entry : input) {
                if (entry != null && !entry.isBlank()) {
                    clean.add(entry.trim());
                }
            }
            return Collections.unmodifiableList(clean);
        }

        private static Map<String, String> normalizeLowerKeyMap(Map<String, String> input) {
            Map<String, String> clean = new LinkedHashMap<>();
            if (input != null) {
                for (Map.Entry<String, String> entry : input.entrySet()) {
                    if (entry.getKey() != null && !entry.getKey().isBlank()
                            && entry.getValue() != null && !entry.getValue().isBlank()) {
                        clean.put(entry.getKey().trim().toLowerCase(Locale.ROOT), entry.getValue().trim());
                    }
                }
            }
            return Collections.unmodifiableMap(clean);
        }
    }
}
