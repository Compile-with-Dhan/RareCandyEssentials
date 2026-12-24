package com.rarecandy.essentials;

import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiscordLinkDatabaseTest {

    @Test
    void sqliteMigrationsV1ThroughV16DiscordLinksRoundTrip(@TempDir Path tempDir) {
        try {
            DatabaseManager.initStandalone(tempDir);
            assertTrue(EssentialsDatabase.init());

            UUID alice = UUID.randomUUID();
            UUID bob = UUID.randomUUID();
            EssentialsDatabase.DiscordLinkRow row = new EssentialsDatabase.DiscordLinkRow(
                    alice, "123456789012345678", "Alice#0", 1000L);
            assertTrue(EssentialsDatabase.upsertDiscordLinkSync(row));

            Optional<EssentialsDatabase.DiscordLinkRow> byUuid = EssentialsDatabase.loadDiscordLinkByUuidSync(alice);
            assertTrue(byUuid.isPresent());
            assertEquals("123456789012345678", byUuid.get().discordId());
            assertEquals("Alice#0", byUuid.get().discordTag());

            Optional<EssentialsDatabase.DiscordLinkRow> byDiscordId =
                    EssentialsDatabase.loadDiscordLinkByDiscordIdSync("123456789012345678");
            assertTrue(byDiscordId.isPresent());
            assertEquals(alice, byDiscordId.get().uuid());

            EssentialsDatabase.DiscordLinkRow duplicate = new EssentialsDatabase.DiscordLinkRow(
                    bob, "123456789012345678", "Bob#0", 2000L);
            assertFalse(EssentialsDatabase.upsertDiscordLinkSync(duplicate));

            List<EssentialsDatabase.DiscordLinkRow> all = EssentialsDatabase.loadAllDiscordLinksSync();
            assertEquals(1, all.size());

            assertTrue(EssentialsDatabase.deleteDiscordLinkSync(alice));
            assertTrue(EssentialsDatabase.loadDiscordLinkByUuidSync(alice).isEmpty());
        } finally {
            EssentialsDatabase.resetState();
            DatabaseManager.close();
        }
    }
}
