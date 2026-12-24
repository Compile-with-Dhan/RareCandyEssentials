package com.rarecandy.essentials;

import com.rarecandy.essentials.config.DiscordConfig;
import com.rarecandy.essentials.discord.DiscordBridgeService;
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
        Files.writeString(file, "{\"channelTopicIntervalSeconds\":120}", StandardCharsets.UTF_8);

        DiscordConfig.DiscordSnapshot cfg = DiscordConfig.load(tempDir);
        assertEquals(600, cfg.channelTopicIntervalSeconds());
        assertEquals("!", cfg.discordCommandPrefix());
        assertTrue(cfg.discordChatCommandsEnabled());
        assertFalse(cfg.linkRewardsEnabled());
        assertFalse(cfg.syncDiscordNicknames());
        assertFalse(cfg.channelTopicUpdaterEnabled());
        assertFalse(cfg.syncBansToDiscord());
        assertFalse(cfg.requireLinkToJoin());
    }
}
