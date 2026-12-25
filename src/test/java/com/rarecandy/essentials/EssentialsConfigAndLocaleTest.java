package com.rarecandy.essentials;

import com.rarecandy.essentials.config.DiscordConfig;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.config.WorthConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EssentialsConfigAndLocaleTest {

    @Test
    void createsDefaultTomlConfigsAndLocale(@TempDir Path tempDir) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.load(tempDir);
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.load(tempDir);

        assertTrue(Files.exists(EssentialsConfig.resolveSectionFile(tempDir, "core.toml")));
        assertTrue(Files.exists(EssentialsConfig.resolveSectionFile(tempDir, "gameplay.toml")));
        assertTrue(Files.exists(EssentialsConfig.resolveSectionFile(tempDir, "social.toml")));
        assertTrue(Files.exists(EssentialsConfig.resolveSectionFile(tempDir, "economy.toml")));
        assertTrue(Files.exists(LocaleConfig.resolveLocaleFile(tempDir)));

        assertTrue(config.isModuleEnabled("core"));
        assertTrue(config.isModuleEnabled("spawn"));
        assertTrue(config.isModuleEnabled("info"));
        assertTrue(config.isModuleEnabled("teleport"));
        assertTrue(config.isModuleEnabled("homes"));
        assertTrue(config.isModuleEnabled("warps"));
        assertTrue(config.isModuleEnabled("chat"));
        assertTrue(config.isModuleEnabled("mail"));
        assertTrue(config.isModuleEnabled("afk"));
        assertTrue(config.isModuleEnabled("moderation"));
        assertTrue(config.isModuleEnabled("kits"));
        assertTrue(config.isModuleEnabled("utility"));
        assertTrue(config.isModuleEnabled("world"));
        assertTrue(config.isModuleEnabled("economy"));
        assertTrue(config.isModuleEnabled("signs"));
        assertFalse(config.isModuleEnabled("discord"));
        assertEquals("dollars", config.defaultCurrency());
        assertEquals(60, config.baltopCacheSeconds());
        assertEquals(16, config.enabledSigns().size());
        assertTrue(config.enabledSigns().contains("trade"));
        assertFalse(config.enableCustomJoinQuitMessages());
        assertTrue(config.staffChatEnabled());
        assertFalse(config.autoBroadcastEnabled());
        assertFalse(config.commandCooldownsEnabled());
        assertEquals(0, config.chatRadius());
        assertTrue(config.rtpEnabled());
        assertEquals(250, config.rtpMinRadius());
        assertEquals(5000, config.rtpMaxRadius());
        assertEquals(16, config.rtpMaxAttempts());
        assertEquals(120, config.rtpCooldownSeconds());
        assertEquals(3, config.rtpWarmupSeconds());
        assertFalse(config.homesGuiDefault());
        assertFalse(config.warpsGuiDefault());
        assertTrue(config.staffGuiEnabled());
        assertTrue(config.splitBackPermissions());
        assertTrue(config.sellProtectCustomItems());
        assertTrue(config.signRequireSneakToBreak());
        assertFalse(config.overrideVanillaWorld());
        assertTrue(config.protectPixelmonOnKillAll());
        assertFalse(config.funCommandsBreakBlocks());
        assertEquals(256, config.maxKillAllRadius());
        assertEquals(25, config.maxSpawnMobCount());
        assertEquals(16, config.iceSnowMaxRadius());
        assertEquals("BED_THEN_SPAWN", config.respawnPriority());
        assertFalse(config.overrideVanillaUtility());
        assertTrue(config.kitGuiPreviewEnabled());
        assertEquals(10.0, config.maxSpeedMultiplier());
        assertEquals(48, config.renameMaxLength());
        assertEquals(10, config.loreMaxLines());
        assertEquals(64, config.defaultGiveAmount());
        assertTrue(config.respectEcoBridge());
        assertFalse(config.enableRootEcoCommands());
        assertFalse(config.overrideVanillaMessaging());
        assertFalse(config.overrideVanillaMe());
        assertFalse(config.overrideVanillaModeration());
        assertFalse(config.enableChatFormatting());
        assertFalse(config.moderationWebhookEnabled());
        assertTrue(config.vanishHideFromTabList());
        assertTrue(config.vanishPersistAcrossRelog());
        assertEquals(8.0, config.jailMaxEscapeRadius());
        assertEquals(8, config.historyEntriesPerPage());
        assertEquals(3, config.teleportWarmupSeconds());
        assertEquals(5, config.teleportCooldownSeconds());
        assertEquals(3, config.defaultMaxHomes());
        assertEquals(300, config.afkAutoSeconds());
        assertEquals(0, config.afkAutoKickSeconds());
        assertEquals(256, config.mailMaxLength());
        assertEquals(50, config.mailMaxInboxPerPlayer());
        assertEquals("~", config.nicknamePrefix());
        assertFalse(config.overrideVanillaTp());
        assertFalse(config.perWarpPermission());
        assertTrue(config.blockTeleportInBattle());
        assertEquals("default", config.firstJoinSpawnGroup());
        assertEquals(8, config.helpLinesPerPage());
        assertFalse(locale.prefix().indexOf((char) 167) >= 0);
    }

    @Test
    void partialTomlStaysBackwardCompatible(@TempDir Path tempDir) throws Exception {
        Path coreFile = EssentialsConfig.resolveSectionFile(tempDir, "core.toml");
        Path socialFile = EssentialsConfig.resolveSectionFile(tempDir, "social.toml");
        Files.createDirectories(coreFile.getParent());
        Files.writeString(coreFile, "[modules]\ncore = false\ninfo = false\n", StandardCharsets.UTF_8);
        Files.writeString(socialFile, "[social_and_afk]\nhelp_lines_per_page = 10\n", StandardCharsets.UTF_8);

        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.load(tempDir);
        assertTrue(config.isModuleEnabled("core"));
        assertFalse(config.isModuleEnabled("info"));
        assertTrue(config.isModuleEnabled("spawn"));
        assertEquals(10, config.helpLinesPerPage());
        assertEquals(3, config.teleportWarmupSeconds());
        assertEquals(60, config.tpaExpireSeconds());
        assertEquals(300, config.afkAutoSeconds());
        assertFalse(config.enableChatFormatting());
    }

    @Test
    void corruptTomlCreatesBackupAndRecovers(@TempDir Path tempDir) throws Exception {
        Path coreFile = EssentialsConfig.resolveSectionFile(tempDir, "core.toml");
        Path localeFile = LocaleConfig.resolveLocaleFile(tempDir);
        Files.createDirectories(coreFile.getParent());
        Files.createDirectories(localeFile.getParent());
        Files.writeString(coreFile, "[modules\nbad = = toml", StandardCharsets.UTF_8);
        Files.writeString(localeFile, "   ", StandardCharsets.UTF_8);

        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.load(tempDir);
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.load(tempDir);

        assertTrue(config.isModuleEnabled("spawn"));
        assertFalse(locale.spawnSet().isBlank());

        try (Stream<Path> files = Files.list(EssentialsConfig.resolveBackupsDir(tempDir))) {
            List<String> names = files.map(p -> p.getFileName().toString()).toList();
            assertTrue(names.stream().anyMatch(n -> n.startsWith("core.toml.corrupt-") && n.endsWith(".bak")));
            assertTrue(names.stream().anyMatch(n -> n.startsWith("messages.toml.corrupt-") && n.endsWith(".bak")));
        }
    }

    @Test
    void moduleToggleAndDebugPersistAtomically(@TempDir Path tempDir) {
        EssentialsConfig.ConfigSnapshot initial = EssentialsConfig.load(tempDir);
        EssentialsConfig.ConfigSnapshot updated = initial.withModuleEnabled("info", false).withDebug(true);

        assertTrue(EssentialsConfig.saveModules(tempDir, updated));
        assertFalse(EssentialsConfig.get().isModuleEnabled("info"));
        assertTrue(EssentialsConfig.get().debug());

        EssentialsConfig.ConfigSnapshot reloaded = EssentialsConfig.load(tempDir);
        assertFalse(reloaded.isModuleEnabled("info"));
        assertTrue(reloaded.debug());
        assertTrue(initial.isModuleEnabled("info"));
        assertFalse(initial.debug());
    }

    @Test
    void localeRenderReplacesPlaceholders() {
        String rendered = LocaleConfig.render(
                "Hello {player} at {group}",
                Map.of("player", "Ash", "group", "vip")
        );
        assertEquals("Hello Ash at vip", rendered);
    }

    @Test
    void allConfigSingletonsLoadCleanly(@TempDir Path tempDir) {
        DiscordConfig.load(tempDir);
        WorthConfig.load(tempDir);
        assertTrue(Files.exists(DiscordConfig.resolveDiscordFile(tempDir)));
        assertTrue(Files.exists(WorthConfig.resolveWorthFile(tempDir)));
    }
}
