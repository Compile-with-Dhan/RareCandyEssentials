package com.rarecandy.essentials;

import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KitAndUtilityDatabaseTest {

    @Test
    void sqliteMigrationsV1ThroughV13RoundTrip(@TempDir Path tempDir) {
        try {
            DatabaseManager.initStandalone(tempDir);
            assertTrue(EssentialsDatabase.init());

            EssentialsDatabase.KitRow starter = new EssentialsDatabase.KitRow(
                    "starter",
                    3600L,
                    false,
                    true,
                    "[\"{id:\\\"minecraft:stone\\\",count:16}\"]",
                    "Admin",
                    1000L
            );
            assertTrue(EssentialsDatabase.saveKitSync(starter));
            Map<String, EssentialsDatabase.KitRow> kits = EssentialsDatabase.loadAllKitsSync();
            assertEquals(1, kits.size());
            assertEquals("starter", kits.get("starter").name());
            assertEquals(3600L, kits.get("starter").cooldownSeconds());
            assertTrue(kits.get("starter").firstJoin());
            assertFalse(kits.get("starter").oneTime());

            UUID playerId = UUID.randomUUID();
            EssentialsDatabase.KitClaimRow claim = new EssentialsDatabase.KitClaimRow(playerId, "starter", 5000L, 2);
            assertTrue(EssentialsDatabase.saveKitClaimSync(claim));
            Map<String, EssentialsDatabase.KitClaimRow> claims = EssentialsDatabase.loadKitClaimsSync(playerId);
            assertEquals(1, claims.size());
            assertEquals(5000L, claims.get("starter").lastClaimMs());
            assertEquals(2, claims.get("starter").claimCount());

            assertTrue(EssentialsDatabase.deleteKitSync("starter"));
            assertTrue(EssentialsDatabase.loadAllKitsSync().isEmpty());

            EssentialsDatabase.UserUtilityRow utility = new EssentialsDatabase.UserUtilityRow(
                    playerId,
                    true,
                    true,
                    0.25,
                    0.15,
                    "{\"minecraft:stick\":\"spawn\"}",
                    false,
                    9000L
            );
            assertTrue(EssentialsDatabase.saveUserUtilitySync(utility));
            Optional<EssentialsDatabase.UserUtilityRow> loaded = EssentialsDatabase.loadUserUtilitySync(playerId);
            assertTrue(loaded.isPresent());
            assertTrue(loaded.get().godMode());
            assertTrue(loaded.get().flyEnabled());
            assertEquals(0.25, loaded.get().walkSpeed(), 0.0001);
            assertEquals(0.15, loaded.get().flySpeed(), 0.0001);
            assertEquals("{\"minecraft:stick\":\"spawn\"}", loaded.get().powerToolsJson());
            assertFalse(loaded.get().powerToolEnabled());
        } finally {
            EssentialsDatabase.resetState();
            DatabaseManager.close();
        }
    }
}
