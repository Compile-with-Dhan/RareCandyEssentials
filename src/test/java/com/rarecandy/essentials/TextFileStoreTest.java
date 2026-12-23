package com.rarecandy.essentials;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.TextFileStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextFileStoreTest {

    @Test
    void extractsDefaultTextFilesAndLoadsCustomPages(@TempDir Path tempDir) throws Exception {
        TextFileStore.TextSnapshot snapshot = TextFileStore.load(tempDir);
        Path modDir = EssentialsConfig.resolveModDir(tempDir);

        assertTrue(Files.exists(modDir.resolve(TextFileStore.MOTD_FILE)));
        assertTrue(Files.exists(modDir.resolve(TextFileStore.RULES_FILE)));
        assertTrue(Files.exists(modDir.resolve(TextFileStore.INFO_FILE)));
        assertTrue(Files.exists(modDir.resolve(TextFileStore.CUSTOM_TEXT_DIR).resolve("guide.txt")));

        assertFalse(snapshot.motd().isEmpty());
        assertFalse(snapshot.rules().isEmpty());
        assertFalse(snapshot.info().isEmpty());
        assertNotNull(snapshot.getCustomPage("guide"));

        Files.writeString(
                modDir.resolve(TextFileStore.CUSTOM_TEXT_DIR).resolve("faq.txt"),
                "Line 1\nLine 2\n",
                StandardCharsets.UTF_8
        );
        TextFileStore.TextSnapshot reloaded = TextFileStore.load(tempDir);
        assertEquals(List.of("Line 1", "Line 2"), reloaded.getCustomPage("faq"));
        assertNull(reloaded.getCustomPage("../secret"));
    }

    @Test
    void placeholderSubstitutionReplacesAllTokens() {
        String out = TextFileStore.applyPlaceholders(
                "Hi {player}, {online}/{max_players} in {world}",
                "Misty",
                12,
                50,
                "minecraft:overworld"
        );
        assertEquals("Hi Misty, 12/50 in minecraft:overworld", out);
    }

    @Test
    void paginationClampsOutOfRangePages() {
        List<String> items = List.of("a", "b", "c", "d", "e");

        TextFileStore.PageResult<String> pageZero = TextFileStore.paginate(items, 0, 2);
        assertEquals(1, pageZero.page());
        assertEquals(3, pageZero.totalPages());
        assertEquals(List.of("a", "b"), pageZero.items());

        TextFileStore.PageResult<String> pageHigh = TextFileStore.paginate(items, 99, 2);
        assertEquals(3, pageHigh.page());
        assertEquals(List.of("e"), pageHigh.items());

        TextFileStore.PageResult<String> empty = TextFileStore.paginate(List.of(), 5, 4);
        assertEquals(1, empty.page());
        assertEquals(1, empty.totalPages());
        assertTrue(empty.items().isEmpty());
    }
}
