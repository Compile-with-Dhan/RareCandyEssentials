package com.rarecandy.essentials;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.rarecandy.essentials.config.DiscordConfig;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.config.TomlConfigLoader;
import com.rarecandy.essentials.config.WorthConfig;
import com.rarecandy.essentials.service.DiagnosticsDumpService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TomlConfigSystemTest {

    private static final List<String> EXPECTED_CONFIG_FILES = List.of(
            "core.toml",
            "discord.toml",
            "economy.toml",
            "gameplay.toml",
            "social.toml"
    );

    @Test
    void emptyDirGeneratesExactFolderSeparatedClubbedTomlLayout(@TempDir Path tempDir) throws Exception {
        EssentialsConfig.load(tempDir);
        DiscordConfig.load(tempDir);
        WorthConfig.load(tempDir);
        LocaleConfig.load(tempDir);

        Path modDir = EssentialsConfig.resolveModDir(tempDir);
        try (Stream<Path> rootFiles = Files.list(modDir)) {
            List<String> loose = rootFiles.filter(Files::isRegularFile).map(p -> p.getFileName().toString()).toList();
            assertTrue(loose.isEmpty(), "Expected zero loose files at baseDir root, found: " + loose);
        }

        assertTrue(Files.isDirectory(EssentialsConfig.resolveConfigDir(tempDir)));
        assertTrue(Files.isDirectory(EssentialsConfig.resolveLangDir(tempDir)));
        assertTrue(Files.isDirectory(EssentialsConfig.resolveDataDir(tempDir)));
        assertTrue(Files.isDirectory(EssentialsConfig.resolveDumpsDir(tempDir)));

        List<String> configFiles;
        try (Stream<Path> s = Files.list(EssentialsConfig.resolveConfigDir(tempDir))) {
            configFiles = s.filter(Files::isRegularFile).map(p -> p.getFileName().toString()).sorted().toList();
        }
        assertEquals(EXPECTED_CONFIG_FILES, configFiles);

        List<String> langFiles;
        try (Stream<Path> s = Files.list(EssentialsConfig.resolveLangDir(tempDir))) {
            langFiles = s.filter(Files::isRegularFile).map(p -> p.getFileName().toString()).sorted().toList();
        }
        assertEquals(List.of("messages.toml"), langFiles);

        for (String name : EXPECTED_CONFIG_FILES) {
            verifyTomlFile(EssentialsConfig.resolveConfigDir(tempDir).resolve(name), name);
        }
        verifyTomlFile(EssentialsConfig.resolveLangDir(tempDir).resolve("messages.toml"), "messages.toml");
    }

    @Test
    void savingRtpCenterAndWorthPricePreservesCommentsAndSortsPrices(@TempDir Path tempDir) throws Exception {
        EssentialsConfig.ConfigSnapshot initial = EssentialsConfig.load(tempDir);
        EssentialsConfig.ConfigSnapshot updated = initial.withRtpCenter(
                "minecraft:overworld", new EssentialsConfig.RtpCenter(100.0, -250.0, 300, 2500));
        assertTrue(EssentialsConfig.saveRtpCenters(tempDir, updated));

        Path gameplayFile = EssentialsConfig.resolveSectionFile(tempDir, "gameplay.toml");
        String gameplayText = Files.readString(gameplayFile, StandardCharsets.UTF_8);
        assertTrue(gameplayText.contains("# Seconds to stand still before teleporting"));
        assertTrue(gameplayText.contains("# Per-world RTP centers written by /settpr"));
        assertTrue(gameplayText.contains("minecraft:overworld"));
        assertEquals(300, EssentialsConfig.load(tempDir).rtpCenterByWorld().get("minecraft:overworld").minRadius());

        WorthConfig.WorthSnapshot worth = WorthConfig.load(tempDir);
        assertTrue(WorthConfig.save(tempDir, worth.withPrice("minecraft:amethyst_shard", new BigDecimal("12.50"))));
        String economyText = Files.readString(WorthConfig.resolveWorthFile(tempDir), StandardCharsets.UTF_8);
        assertTrue(economyText.contains("# Cache duration in seconds for async /baltop"));
        assertTrue(economyText.contains("# Item sell prices"));
        assertTrue(economyText.indexOf("minecraft:amethyst_shard") < economyText.indexOf("minecraft:birch_log"));
        assertEquals(new BigDecimal("12.5"), WorthConfig.load(tempDir).lookup("minecraft:amethyst_shard").orElseThrow());
    }

    @Test
    void partialTomlAutoMergesMissingDefaultsWithoutOverwritingUserValues(@TempDir Path tempDir) throws Exception {
        Path gameplayFile = EssentialsConfig.resolveSectionFile(tempDir, "gameplay.toml");
        Files.createDirectories(gameplayFile.getParent());
        Files.writeString(gameplayFile,
                "# Custom admin note\n[entity_safety]\nmax_killall_radius = 128\n",
                StandardCharsets.UTF_8);

        EssentialsConfig.ConfigSnapshot cfg = EssentialsConfig.load(tempDir);
        assertEquals(128, cfg.maxKillAllRadius());
        assertTrue(cfg.protectPixelmonOnKillAll());
        assertEquals("BED_THEN_SPAWN", cfg.respawnPriority());

        String merged = Files.readString(gameplayFile, StandardCharsets.UTF_8);
        assertTrue(merged.contains("# Custom admin note"));
        assertTrue(merged.contains("protect_pixelmon_on_killall = true"));
        assertTrue(merged.contains("respawn_priority = \"BED_THEN_SPAWN\""));
    }

    @Test
    void corruptingEconomyTomlMovesOnlyThatFileToBackups(@TempDir Path tempDir) throws Exception {
        EssentialsConfig.ConfigSnapshot initial = EssentialsConfig.load(tempDir);
        assertTrue(EssentialsConfig.saveModules(tempDir, initial.withDebug(true)));

        Path economyFile = EssentialsConfig.resolveSectionFile(tempDir, "economy.toml");
        Files.writeString(economyFile, "[economy\nbad = = toml", StandardCharsets.UTF_8);

        EssentialsConfig.ConfigSnapshot reloaded = EssentialsConfig.load(tempDir);
        assertTrue(reloaded.debug());
        assertTrue(reloaded.sellProtectCustomItems());

        try (Stream<Path> cfgFiles = Files.list(EssentialsConfig.resolveConfigDir(tempDir))) {
            assertTrue(cfgFiles.noneMatch(p -> p.getFileName().toString().contains(".bak")));
        }
        try (Stream<Path> backupFiles = Files.list(EssentialsConfig.resolveBackupsDir(tempDir))) {
            List<String> names = backupFiles.map(p -> p.getFileName().toString()).toList();
            assertEquals(1, names.size());
            assertTrue(names.get(0).startsWith("economy.toml.corrupt-") && names.get(0).endsWith(".bak"));
        }
    }

    @Test
    void dumpWritesIntoDumpsDirAndRedactsSecrets(@TempDir Path tempDir) throws Exception {
        DiscordConfig.RawDiscordConfig rawCfg = DiscordConfig.RawDiscordConfig.defaults();
        rawCfg.botToken = "secret-toml-token-999";
        rawCfg.guildId = "123456";
        rawCfg.chatWebhookUrl = "https://discord.com/api/webhooks/111/secretA";
        rawCfg.moderationWebhookUrl = "https://discord.com/api/webhooks/222/secretB";
        DiscordConfig.save(tempDir, DiscordConfig.DiscordSnapshot.fromRaw(rawCfg));
        DiscordConfig.load(tempDir);
        String raw = "bot_token=secret-toml-token-999 password=myDbPass! chat=https://discord.com/api/webhooks/111/secretA mod=https://discord.com/api/webhooks/222/secretB";
        Path dumpFile = DiagnosticsDumpService.writeDumpFile(tempDir, raw);
        assertEquals(EssentialsConfig.resolveDumpsDir(tempDir), dumpFile.getParent());
        String content = Files.readString(dumpFile, StandardCharsets.UTF_8);
        assertFalse(content.contains("secret-toml-token-999"));
        assertFalse(content.contains("myDbPass!"));
        assertFalse(content.contains("secretA"));
        assertFalse(content.contains("secretB"));
        assertTrue(content.contains("[REDACTED]"));
    }

    private static void verifyTomlFile(Path file, String name) throws Exception {
        String raw = Files.readString(file, StandardCharsets.UTF_8);
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            assertTrue(ch <= 127, "Non-ASCII char 0x" + Integer.toHexString(ch) + " at index " + i + " in " + name);
        }
        assertTrue(raw.contains("#"), "Expected concise '#' comments in " + name);
        CommentedConfig parsed = TomlConfigLoader.parseString(raw, name);
        assertEquals(1, TomlConfigLoader.getInt(parsed, List.of("config_version"), 0), "Expected config_version = 1 in " + name);
    }
}
