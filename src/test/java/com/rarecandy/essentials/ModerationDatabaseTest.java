package com.rarecandy.essentials;

import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModerationDatabaseTest {

    @Test
    void sqliteMigrationsV1ThroughV10RoundTrip(@TempDir Path tempDir) {
        try {
            DatabaseManager.initStandalone(tempDir);
            assertTrue(EssentialsDatabase.init());

            UUID target = UUID.randomUUID();
            UUID actor = UUID.randomUUID();

            long banId = EssentialsDatabase.insertPunishmentSync(
                    "TEMPBAN", target, "Griefer", "10.0.0.5", actor, "Admin", "Spamming", 1000L, 9000L, true, null
            );
            assertTrue(banId > 0L);
            Optional<EssentialsDatabase.PunishmentRecord> activeBan = EssentialsDatabase.findActiveBanForUuidSync(target);
            assertTrue(activeBan.isPresent());
            assertEquals("TEMPBAN", activeBan.get().punishmentType());
            assertEquals(9000L, activeBan.get().expiresAtMs());

            assertEquals(1, EssentialsDatabase.revokeActivePunishmentsByUuidSync(target, "Admin", 5000L, "BAN", "TEMPBAN"));
            assertTrue(EssentialsDatabase.findActiveBanForUuidSync(target).isEmpty());

            EssentialsDatabase.insertPunishmentSync(
                    "BANIP", target, "Griefer", "10.0.0.5", actor, "Admin", "Alt abuse", 6000L, 0L, true, null
            );
            assertTrue(EssentialsDatabase.findActiveIpBanSync("10.0.0.5").isPresent());
            assertEquals(1, EssentialsDatabase.revokeActiveIpBanSync("10.0.0.5", "Admin", 7000L));
            assertTrue(EssentialsDatabase.findActiveIpBanSync("10.0.0.5").isEmpty());

            EssentialsDatabase.insertPunishmentSync(
                    "MUTE", target, "Griefer", null, actor, "Admin", "Caps", 8000L, 12000L, true, null
            );
            assertTrue(EssentialsDatabase.findActiveByTypeForUuidSync(target, "MUTE").isPresent());

            List<EssentialsDatabase.PunishmentRecord> history = EssentialsDatabase.loadPunishmentHistorySync(target, "Griefer");
            assertEquals(3, history.size());

            StoredLocation jailLoc = new StoredLocation("minecraft:overworld", 20.5, 64.0, 20.5, 0.0f, 0.0f);
            assertTrue(EssentialsDatabase.saveJailSync("cell1", jailLoc, "Admin", 1000L));
            Map<String, StoredLocation> jails = EssentialsDatabase.loadAllJailsSync();
            assertEquals(jailLoc, jails.get("cell1"));
            assertTrue(EssentialsDatabase.deleteJailSync("cell1"));
            assertTrue(EssentialsDatabase.loadAllJailsSync().isEmpty());

            assertTrue(EssentialsDatabase.saveVanishStateSync(actor, true, 1000L));
            assertTrue(EssentialsDatabase.loadVanishStateSync(actor));
            assertTrue(EssentialsDatabase.saveVanishStateSync(actor, false, 2000L));
            assertFalse(EssentialsDatabase.loadVanishStateSync(actor));
        } finally {
            EssentialsDatabase.resetState();
            DatabaseManager.close();
        }
    }
}
