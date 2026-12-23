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

class EconomyAndSignDatabaseTest {

    @Test
    void sqliteMigrationsV1ThroughV15RoundTrip(@TempDir Path tempDir) {
        try {
            DatabaseManager.initStandalone(tempDir);
            assertTrue(EssentialsDatabase.init());

            UUID player = UUID.randomUUID();
            EssentialsDatabase.UserEconomyRow prefs = new EssentialsDatabase.UserEconomyRow(player, false, true, 1234L);
            assertTrue(EssentialsDatabase.saveUserEconomySync(prefs));
            Optional<EssentialsDatabase.UserEconomyRow> loaded = EssentialsDatabase.loadUserEconomySync(player);
            assertTrue(loaded.isPresent());
            assertFalse(loaded.get().payToggle());
            assertTrue(loaded.get().payConfirm());

            EssentialsDatabase.SignRow sign = new EssentialsDatabase.SignRow(
                    "minecraft:overworld", 10, 64, -5, "buy", player, "Admin",
                    "[Buy]", "16", "minecraft:diamond", "500", 5000L
            );
            assertTrue(EssentialsDatabase.saveSignSync(sign));
            List<EssentialsDatabase.SignRow> signs = EssentialsDatabase.loadAllSignsSync();
            assertEquals(1, signs.size());
            assertEquals("buy", signs.get(0).signType());
            assertEquals("minecraft:diamond", signs.get(0).line3());

            assertTrue(EssentialsDatabase.deleteSignSync("minecraft:overworld", 10, 64, -5));
            assertTrue(EssentialsDatabase.loadAllSignsSync().isEmpty());
        } finally {
            EssentialsDatabase.resetState();
            DatabaseManager.close();
        }
    }
}
