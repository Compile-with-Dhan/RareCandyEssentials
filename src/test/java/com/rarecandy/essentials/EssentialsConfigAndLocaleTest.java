package com.rarecandy.essentials;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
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
    void createsDefaultConfigAndLocale(@TempDir Path tempDir) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.load(tempDir);
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.load(tempDir);

        assertTrue(Files.exists(EssentialsConfig.resolveConfigFile(tempDir)));
        assertTrue(Files.exists(LocaleConfig.resolveLocaleFile(tempDir)));

        assertTrue(config.isModuleEnabled("core"));
        assertTrue(config.isModuleEnabled("spawn"));
        assertTrue(config.isModuleEnabled("info"));
        assertFalse(config.isModuleEnabled("teleport"));
        assertFalse(config.isModuleEnabled("economy"));
        assertTrue(config.respectEcoBridge());
        assertFalse(config.enableRootEcoCommands());
        assertEquals("default", config.firstJoinSpawnGroup());
        assertEquals(8, config.helpLinesPerPage());
        assertFalse(locale.prefix().indexOf('\u00A7') >= 0);
    }

    @Test
    void missingKeysFallBackToDefaultsAndCoreStaysEnabled(@TempDir Path tempDir) throws Exception {
        Path configFile = EssentialsConfig.resolveConfigFile(tempDir);
        Files.createDirectories(configFile.getParent());
        Files.writeString(configFile, "{\"modules\":{\"core\":false,\"info\":false}}", StandardCharsets.UTF_8);

        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.load(tempDir);
        assertTrue(config.isModuleEnabled("core"));
        assertFalse(config.isModuleEnabled("info"));
        assertTrue(config.isModuleEnabled("spawn"));
        assertTrue(config.respectEcoBridge());
        assertEquals(8, config.helpLinesPerPage());
    }

    @Test
    void corruptJsonCreatesBackupAndRecovers(@TempDir Path tempDir) throws Exception {
        Path configFile = EssentialsConfig.resolveConfigFile(tempDir);
        Path localeFile = LocaleConfig.resolveLocaleFile(tempDir);
        Files.createDirectories(configFile.getParent());
        Files.writeString(configFile, "{corrupt-json", StandardCharsets.UTF_8);
        Files.writeString(localeFile, "   ", StandardCharsets.UTF_8);

        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.load(tempDir);
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.load(tempDir);

        assertTrue(config.isModuleEnabled("spawn"));
        assertFalse(locale.spawnSet().isBlank());

        try (Stream<Path> files = Files.list(configFile.getParent())) {
            List<String> names = files.map(p -> p.getFileName().toString()).toList();
            assertTrue(names.stream().anyMatch(n -> n.startsWith("config-corrupt-") && n.endsWith(".json")));
            assertTrue(names.stream().anyMatch(n -> n.startsWith("messages-corrupt-") && n.endsWith(".json")));
        }
    }

    @Test
    void moduleToggleAndDebugPersistAtomically(@TempDir Path tempDir) {
        EssentialsConfig.ConfigSnapshot initial = EssentialsConfig.load(tempDir);
        EssentialsConfig.ConfigSnapshot updated = initial.withModuleEnabled("info", false).withDebug(true);

        assertTrue(EssentialsConfig.save(tempDir, updated));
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
}
