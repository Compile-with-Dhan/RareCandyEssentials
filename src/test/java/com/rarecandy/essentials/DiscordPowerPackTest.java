package com.rarecandy.essentials;

import com.rarecandy.essentials.config.DiscordConfig;
import com.rarecandy.essentials.discord.CapturingCommandSource;
import com.rarecandy.essentials.discord.DiscordBridgeService;
import com.rarecandy.essentials.discord.DiscordGatewayClient;
import com.rarecandy.essentials.discord.DiscordSanitizer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiscordPowerPackTest {

    @Test
    void clampsChannelTopicIntervalToSafeMinimum() {
        assertEquals(600, DiscordBridgeService.clampTopicIntervalSeconds(30));
        assertEquals(600, DiscordBridgeService.clampTopicIntervalSeconds(600));
        assertEquals(1800, DiscordBridgeService.clampTopicIntervalSeconds(1800));
        assertEquals(86400, DiscordBridgeService.clampTopicIntervalSeconds(100000));
    }

    @Test
    void skipsUnchangedTopicUpdates() {
        assertFalse(DiscordBridgeService.shouldUpdateTopic("", "old"));
        assertFalse(DiscordBridgeService.shouldUpdateTopic("Online: 5/20", "Online: 5/20"));
        assertTrue(DiscordBridgeService.shouldUpdateTopic("Online: 6/20", "Online: 5/20"));
    }

    @Test
    void formatsAndTruncatesDiscordNicknames() {
        String nick = DiscordBridgeService.formatDiscordNickname("[{group}] {displayname}", "Ash", "&aChampionAsh", "vip");
        assertEquals("[vip] ChampionAsh", nick);

        String longNick = DiscordBridgeService.formatDiscordNickname("{player}_abcdefghijklmnopqrstuvwxyz123456", "VeryLongTrainerName", "VeryLongTrainerName", "default");
        assertTrue(longNick.length() <= 32);
    }

    @Test
    void extractsDiscordCommandsWithPrefix() {
        assertEquals("list", DiscordBridgeService.extractDiscordCommand("!list", "!"));
        assertEquals("whois Ash", DiscordBridgeService.extractDiscordCommand("!whois Ash", "!"));
        assertEquals("", DiscordBridgeService.extractDiscordCommand("hello world", "!"));
        assertEquals("", DiscordBridgeService.extractDiscordCommand("!list", "?"));
    }

    @Test
    void evaluatesRequiredRolesAndRewardAmounts() {
        assertTrue(DiscordBridgeService.hasRequiredRole(List.of(), List.of()));
        assertFalse(DiscordBridgeService.hasRequiredRole(List.of("111"), List.of("222", "333")));
        assertTrue(DiscordBridgeService.hasRequiredRole(List.of("111", "333"), List.of("222", "333")));

        assertEquals(BigDecimal.ZERO, DiscordBridgeService.parseRewardAmount(""));
        assertEquals(BigDecimal.ZERO, DiscordBridgeService.parseRewardAmount("-10"));
        assertEquals(BigDecimal.ZERO, DiscordBridgeService.parseRewardAmount("bad"));
        assertEquals(new BigDecimal("500"), DiscordBridgeService.parseRewardAmount("500"));
    }

    @Test
    void discordConfigDefaultsAreSafeAndClampTopicInterval(@TempDir Path tempDir) throws Exception {
        Path file = DiscordConfig.resolveDiscordFile(tempDir);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "[presence_and_topic]\ntopic_interval_seconds = 120\n", StandardCharsets.UTF_8);

        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.load(tempDir);
        assertEquals(600, cfg.channelTopicIntervalSeconds());
        assertEquals("!", cfg.discordCommandPrefix());
        assertTrue(cfg.discordChatCommandsEnabled());
        assertFalse(cfg.linkRewardsEnabled());
        assertFalse(cfg.syncDiscordNicknames());
        assertFalse(cfg.channelTopicUpdaterEnabled());
        assertFalse(cfg.syncBansToDiscord());
        assertFalse(cfg.requireLinkToJoin());
        assertTrue(cfg.allowChatCommandsInStaffChannel());
        assertFalse(cfg.consoleCommandsEnabled());
        assertEquals("!c", cfg.consoleCommandsPrefix());
        assertTrue(cfg.consoleCommandsAllowedChannelIds().isEmpty());
        assertEquals(List.of("op", "deop", "stop"), cfg.consoleCommandsGlobalBlockedCommands());
        assertTrue(cfg.consoleCommandsRolePermissions().isEmpty());
        assertFalse(cfg.consoleCommandsDeleteMessage());
        assertEquals(1900, cfg.consoleCommandsReplyMaxLength());
    }

    @Test
    void builtInChatCommandsRouteToChatAndStaffChannels() {
        DiscordConfig.RawDiscordConfig raw = DiscordConfig.RawDiscordConfig.defaults();
        raw.chatChannelId = "100";
        raw.staffChatChannelId = "200";
        raw.consoleChannelId = "300";
        raw.discordChatCommandsEnabled = true;
        raw.allowChatCommandsInStaffChannel = true;
        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.DiscordSnapshot.fromRaw(raw);

        assertTrue(DiscordBridgeService.shouldHandleBuiltInChatCommand("100", cfg));
        assertTrue(DiscordBridgeService.shouldHandleBuiltInChatCommand("200", cfg));
        assertFalse(DiscordBridgeService.shouldHandleBuiltInChatCommand("300", cfg));
        assertFalse(DiscordBridgeService.shouldHandleBuiltInChatCommand("999", cfg));

        raw.allowChatCommandsInStaffChannel = false;
        DiscordConfig.DiscordSnapshot noStaff = DiscordConfig.DiscordSnapshot.fromRaw(raw);
        assertTrue(DiscordBridgeService.shouldHandleBuiltInChatCommand("100", noStaff));
        assertFalse(DiscordBridgeService.shouldHandleBuiltInChatCommand("200", noStaff));

        raw.allowChatCommandsInStaffChannel = true;
        raw.discordChatCommandsEnabled = false;
        DiscordConfig.DiscordSnapshot disabled = DiscordConfig.DiscordSnapshot.fromRaw(raw);
        assertFalse(DiscordBridgeService.shouldHandleBuiltInChatCommand("100", disabled));
        assertFalse(DiscordBridgeService.shouldHandleBuiltInChatCommand("200", disabled));
    }

    @Test
    void parseConsoleCommandRequiresWhitespaceBoundaryAndStripsLeadingSlash() {
        assertEquals("ess info", DiscordBridgeService.parseConsoleCommand("!c ess info", "!c"));
        assertEquals("ess info", DiscordBridgeService.parseConsoleCommand("!c /ess info", "!c"));
        assertEquals("eco give Player 500", DiscordBridgeService.parseConsoleCommand("!p eco give Player 500", "!p"));
        assertEquals("", DiscordBridgeService.parseConsoleCommand("!c", "!c"));
        assertEquals("", DiscordBridgeService.parseConsoleCommand("!c   ", "!c"));
        assertEquals("", DiscordBridgeService.parseConsoleCommand("!c/", "!c"));
        assertEquals("", DiscordBridgeService.parseConsoleCommand("!chat hello", "!c"));
        assertEquals("", DiscordBridgeService.parseConsoleCommand("hello !c ess info", "!c"));
    }

    @Test
    void consoleCommandChannelAllowListAndRoleFailClosed() {
        DiscordConfig.RawDiscordConfig raw = DiscordConfig.RawDiscordConfig.defaults();
        raw.chatChannelId = "100";
        raw.staffChatChannelId = "200";
        raw.consoleChannelId = "300";
        DiscordConfig.DiscordSnapshot defaultChannels = DiscordConfig.DiscordSnapshot.fromRaw(raw);

        assertFalse(DiscordBridgeService.isConsoleCommandChannelAllowed("100", defaultChannels));
        assertTrue(DiscordBridgeService.isConsoleCommandChannelAllowed("200", defaultChannels));
        assertTrue(DiscordBridgeService.isConsoleCommandChannelAllowed("300", defaultChannels));
        assertFalse(DiscordBridgeService.isConsoleCommandChannelAllowed("999", defaultChannels));

        assertFalse(DiscordSanitizer.hasAnyAuthorizedRole(List.of("admin"), List.of()));
        assertFalse(DiscordSanitizer.hasAnyAuthorizedRole(List.of("mod"), List.of("admin")));
        assertTrue(DiscordSanitizer.hasAnyAuthorizedRole(List.of("mod", "admin"), List.of("admin")));

        raw.consoleCommandsAllowedChannelIds = List.of("100", "400");
        DiscordConfig.DiscordSnapshot explicit = DiscordConfig.DiscordSnapshot.fromRaw(raw);
        assertTrue(DiscordBridgeService.isConsoleCommandChannelAllowed("100", explicit));
        assertTrue(DiscordBridgeService.isConsoleCommandChannelAllowed("400", explicit));
        assertFalse(DiscordBridgeService.isConsoleCommandChannelAllowed("200", explicit));
    }

    @Test
    void blockedCommandsMatchCaseInsensitiveRootLabel() {
        List<String> blocked = List.of("stop", "/OP", "DeOp");
        assertTrue(DiscordBridgeService.isConsoleCommandBlocked("stop", blocked));
        assertTrue(DiscordBridgeService.isConsoleCommandBlocked("/STOP now", blocked));
        assertTrue(DiscordBridgeService.isConsoleCommandBlocked("op Steve", blocked));
        assertTrue(DiscordBridgeService.isConsoleCommandBlocked("deop Steve", blocked));
        assertFalse(DiscordBridgeService.isConsoleCommandBlocked("ess info", blocked));
        assertFalse(DiscordBridgeService.isConsoleCommandBlocked("stopall", blocked));
    }

    @Test
    void capturingCommandSourceSanitizesRedactsAndTruncates() {
        assertEquals(CapturingCommandSource.NO_OUTPUT_MESSAGE,
                CapturingCommandSource.formatOutput(List.of(), 1900));
        assertEquals(CapturingCommandSource.NO_OUTPUT_MESSAGE,
                CapturingCommandSource.formatOutput(List.of("   ", "\u00A7a"), 1900));

        List<String> lines = List.of(
                "\u00A7aLine one with secret_tok_999",
                "password=hunter2 and jdbc:mysql://host/db?password=dbpass&ssl=true",
                "url https://discord.com/api/webhooks/123/abc",
                "ticks ```block```"
        );
        String out = CapturingCommandSource.formatOutput(
                lines, 1900, "secret_tok_999", "https://discord.com/api/webhooks/123/abc");
        assertTrue(out.startsWith("```text\n"));
        assertTrue(out.endsWith("\n```"));
        assertFalse(out.contains("\u00A7"));
        assertFalse(out.contains("secret_tok_999"));
        assertFalse(out.contains("hunter2"));
        assertFalse(out.contains("dbpass"));
        assertFalse(out.contains("webhooks/123/abc"));
        assertFalse(out.contains("```block```"));

        String longLine = "X".repeat(2500);
        String truncated = CapturingCommandSource.formatOutput(List.of(longLine), 300);
        assertTrue(truncated.length() <= 300);
        assertTrue(truncated.contains("... (truncated)"));
    }

    @Test
    void existingDiscordTomlAutoMergesNewConsoleCommandsWithoutWipingSecrets(@TempDir Path tempDir) throws Exception {
        Path file = DiscordConfig.resolveDiscordFile(tempDir);
        Files.createDirectories(file.getParent());
        String existing = "[connection]\n"
                + "enabled = true\n"
                + "bot_token = \"MTIzNDU2Nzg5.keep.me\"\n"
                + "guild_id = \"555\"\n\n"
                + "[channels]\n"
                + "chat_channel_id = \"100\"\n"
                + "staff_chat_channel_id = \"200\"\n";
        Files.writeString(file, existing, StandardCharsets.UTF_8);

        DiscordConfig.DiscordSnapshot snap = DiscordConfig.load(tempDir);
        assertTrue(snap.enabled());
        assertEquals("MTIzNDU2Nzg5.keep.me", snap.botToken());
        assertEquals("555", snap.guildId());
        assertEquals("100", snap.chatChannelId());
        assertEquals("200", snap.staffChatChannelId());
        assertTrue(snap.allowChatCommandsInStaffChannel());
        assertFalse(snap.consoleCommandsEnabled());
        assertEquals("!c", snap.consoleCommandsPrefix());
        assertEquals(List.of("op", "deop", "stop"), snap.consoleCommandsGlobalBlockedCommands());
        assertTrue(snap.consoleCommandsRolePermissions().isEmpty());
        assertEquals(1900, snap.consoleCommandsReplyMaxLength());

        String merged = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(merged.contains("[console_commands]"), "Missing [console_commands] in:\n" + merged);
        assertTrue(merged.contains("[console_commands.role_permissions]"), "Missing [console_commands.role_permissions] in:\n" + merged);
        assertTrue(merged.contains("global_blocked_commands"), "Missing global_blocked_commands in:\n" + merged);
        assertTrue(merged.contains("allow_chat_commands_in_staff_channel"), "Missing allow_chat_commands_in_staff_channel in:\n" + merged);
        assertTrue(merged.contains("MTIzNDU2Nzg5.keep.me"), "Missing preserved bot_token in:\n" + merged);
    }

    @Test
    void legacyAllowedRolesAndBlockedCommandsRemainBackwardCompatible(@TempDir Path tempDir) throws Exception {
        Path file = DiscordConfig.resolveDiscordFile(tempDir);
        Files.createDirectories(file.getParent());
        String legacy = "[connection]\n"
                + "enabled = true\n"
                + "bot_token = \"MTIzNDU2Nzg5.legacy.tok\"\n\n"
                + "[console_commands]\n"
                + "enabled = true\n"
                + "allowed_role_ids = [\"111111111111111111\"]\n"
                + "blocked_commands = [\"stop\", \"/BAN\"]\n";
        Files.writeString(file, legacy, StandardCharsets.UTF_8);

        DiscordConfig.DiscordSnapshot snap = DiscordConfig.load(tempDir);
        assertEquals(List.of("stop", "ban"), snap.consoleCommandsGlobalBlockedCommands());
        assertEquals(List.of("*"), snap.consoleCommandsRolePermissions().get("111111111111111111"));
        assertEquals("MTIzNDU2Nzg5.legacy.tok", snap.botToken());
    }

    @Test
    void inboundMessageSupportsLegacyAndMessageIdConstructors() {
        DiscordGatewayClient.InboundMessage legacy = new DiscordGatewayClient.InboundMessage(
                "100", "555", "u1", "Ash", "!list", List.of("r1"));
        assertEquals("", legacy.messageId());

        DiscordGatewayClient.InboundMessage full = new DiscordGatewayClient.InboundMessage(
                "100", "555", "u1", "Ash", "!list", List.of("r1"), "msg999");
        assertEquals("msg999", full.messageId());
    }

    @Test
    void rendersTotalJoinedPlaceholderAcrossTopicOfflineTopicAndPresence() {
        String topic = DiscordBridgeService.formatTopicTemplate(
                "Online: {online}/{max} | TPS: {tps} | Uptime: {uptime} | Joined: {total_joined_server}",
                4, 50, "20.0", "2h 5m", 142L
        );
        assertEquals("Online: 4/50 | TPS: 20.0 | Uptime: 2h 5m | Joined: 142", topic);

        String offlineTopic = DiscordBridgeService.formatTopicTemplate(
                "Server Offline | Total Joined: {total_joined_server}",
                0, 50, "0.0", "0s", 142L
        );
        assertEquals("Server Offline | Total Joined: 142", offlineTopic);

        String presence = DiscordBridgeService.formatPresenceTemplate(
                "{online}/{max} online | {total_joined_server} joined",
                4, 50, 142L
        );
        assertEquals("4/50 online | 142 joined", presence);
    }

    @Test
    void emptyOfflineTopicSkipsShutdownPatchAndPreservesEmptyConfigValue(@TempDir Path tempDir) throws Exception {
        DiscordConfig.RawDiscordConfig raw = DiscordConfig.RawDiscordConfig.defaults();
        raw.enabled = true;
        raw.channelTopicUpdaterEnabled = true;
        raw.chatChannelId = "123456";
        raw.offlineTopicTemplate = "Server Offline | Total Joined: {total_joined_server}";
        assertTrue(DiscordBridgeService.shouldSendOfflineTopic(DiscordConfig.DiscordSnapshot.fromRaw(raw)));

        raw.offlineTopicTemplate = "";
        assertFalse(DiscordBridgeService.shouldSendOfflineTopic(DiscordConfig.DiscordSnapshot.fromRaw(raw)));

        Path file = DiscordConfig.resolveDiscordFile(tempDir);
        Files.createDirectories(file.getParent());
        Files.writeString(file,
                "[connection]\nenabled = true\nbot_token = \"TOK\"\n\n[channels]\nchat_channel_id = \"123\"\n\n"
                        + "[presence_and_topic]\ntopic_updater_enabled = true\noffline_topic_template = \"\"\n",
                StandardCharsets.UTF_8);
        DiscordConfig.DiscordSnapshot loaded = DiscordConfig.load(tempDir);
        assertEquals("", loaded.offlineTopicTemplate());
        assertFalse(DiscordBridgeService.shouldSendOfflineTopic(loaded));
    }

    @Test
    void autoMergesOfflineTopicTemplateWithoutOverwritingSecrets(@TempDir Path tempDir) throws Exception {
        Path file = DiscordConfig.resolveDiscordFile(tempDir);
        Files.createDirectories(file.getParent());
        String existing = "[connection]\n"
                + "enabled = true\n"
                + "bot_token = \"KEEP_BOT_SECRET\"\n"
                + "guild_id = \"777\"\n\n"
                + "[channels]\n"
                + "chat_channel_id = \"888\"\n";
        Files.writeString(file, existing, StandardCharsets.UTF_8);

        DiscordConfig.DiscordSnapshot snap = DiscordConfig.load(tempDir);
        assertEquals("KEEP_BOT_SECRET", snap.botToken());
        assertEquals("777", snap.guildId());
        assertEquals("888", snap.chatChannelId());
        assertEquals("Server Offline | Total Joined: {total_joined_server}", snap.offlineTopicTemplate());

        String merged = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(merged.contains("offline_topic_template = \"Server Offline | Total Joined: {total_joined_server}\""));
        assertTrue(merged.contains("KEEP_BOT_SECRET"));
        assertTrue(merged.contains("777"));
        assertTrue(merged.contains("888"));
    }
}
