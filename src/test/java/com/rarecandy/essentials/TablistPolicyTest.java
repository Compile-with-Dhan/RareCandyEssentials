package com.rarecandy.essentials;

import com.rarecandy.essentials.chat.TablistService;
import com.rarecandy.essentials.config.EssentialsConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TablistPolicyTest {

    @Test
    void detectsConflictingTablistModEvenWhenEnabled() {
        Optional<String> conflict = TablistService.findConflictingMod(
                List.of("tab", "other_tab"),
                id -> "tab".equals(id)
        );
        assertTrue(conflict.isPresent());
        assertEquals("tab", conflict.get());

        Optional<String> none = TablistService.findConflictingMod(
                List.of("tab", "other_tab"),
                id -> false
        );
        assertTrue(none.isEmpty());
    }

    @Test
    void staysDisabledWhenConfigDisabled() {
        TablistService.resetForTest();
        TablistService.evaluateState(EssentialsConfig.ConfigSnapshot.defaults());
        assertFalse(TablistService.isActive());
        assertEquals("disabled (config)", TablistService.getStatusSummary());
    }

    @Test
    void formatsTablistWithAndWithoutAfkTag() {
        String afkLine = TablistService.formatTablistText(
                "{prefix}{displayname}{suffix}{afk_tag}",
                "&c[Owner] ",
                " &7[OG]",
                "owner",
                "Dhanraj",
                "Dhanraj",
                true,
                " &7[AFK]"
        );
        assertEquals("&c[Owner] Dhanraj &7[OG] &7[AFK]", afkLine);

        String activeLine = TablistService.formatTablistText(
                "{prefix}{displayname}{suffix}{afk_tag}",
                "",
                "",
                "default",
                "Steve",
                "Steve",
                false,
                " &7[AFK]"
        );
        assertEquals("Steve", activeLine);
    }

    @Test
    void socialTomlAutoMergesTablistSectionWithoutWipingExistingValues(@TempDir Path tempDir) throws Exception {
        Path cfgDir = EssentialsConfig.resolveConfigDir(tempDir);
        Files.createDirectories(cfgDir);
        Files.writeString(cfgDir.resolve("social.toml"),
                "[chat_formatting]\nenable_chat_formatting = true\n", StandardCharsets.UTF_8);

        EssentialsConfig.ConfigSnapshot cfg = EssentialsConfig.load(tempDir);
        assertTrue(cfg.enableChatFormatting());
        assertFalse(cfg.enableTablistFormatting());
        assertEquals(List.of("tab"), cfg.tablistAutoDisableModIds());
        assertEquals("{rank}&r&f{displayname}{afk_tag}", cfg.tablistFormat());
        assertEquals(" &7[AFK]", cfg.tablistAfkTag());

        String merged = Files.readString(cfgDir.resolve("social.toml"), StandardCharsets.UTF_8);
        assertTrue(merged.contains("[tablist]"));
        assertTrue(merged.contains("enable_tablist_formatting"));
        assertTrue(merged.contains("auto_disable_mod_ids"));
    }
}
