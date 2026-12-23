package com.rarecandy.essentials;

import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.SpawnService;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.essentials.storage.UserData;
import com.rarecandy.essentials.storage.UserRepository;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserRepositoryAndSpawnTest {

    @Test
    void locationValidationAndCompactRoundTrip() {
        StoredLocation valid = new StoredLocation("minecraft:overworld", 12.5, 64.0, -30.25, 90.0f, -15.0f);
        assertTrue(valid.isValid());
        StoredLocation parsed = StoredLocation.parseCompact(valid.serializeCompact());
        assertNotNull(parsed);
        assertEquals(valid, parsed);

        assertFalse(new StoredLocation("", 0, 0, 0, 0, 0).isValid());
        assertFalse(new StoredLocation("minecraft:overworld", Double.NaN, 0, 0, 0, 0).isValid());
        assertNull(StoredLocation.parseCompact("bad;data"));
    }

    @Test
    void playtimeAccumulatesWithoutDoubleCounting() {
        UUID uuid = UUID.randomUUID();
        UserData user = new UserData(uuid, "Brock", 1000L);
        user.startSession(1000L);
        assertEquals(5000L, user.computeTotalPlaytimeMs(6000L));

        user.commitSessionPlaytime(6000L);
        assertEquals(5000L, user.getPlaytimeMs());
        assertEquals(8000L, user.computeTotalPlaytimeMs(9000L));

        user.endSession(9000L);
        assertEquals(8000L, user.getPlaytimeMs());
        assertEquals(9000L, user.getLastQuitMs());
        assertEquals(8000L, user.computeTotalPlaytimeMs(20000L));
    }

    @Test
    void firstJoinOnlyTriggersOnConfirmedNotFound() {
        UUID uuid = UUID.randomUUID();
        StoredLocation loc = new StoredLocation("minecraft:overworld", 0, 64, 0, 0, 0);

        UserData notFound = UserRepository.createFromLoadResult(
                new EssentialsDatabase.UserLoadResult(EssentialsDatabase.LoadStatus.NOT_FOUND, null),
                uuid,
                "Red",
                loc,
                1000L
        );
        assertTrue(notFound.isFirstJoinSession());

        UserData dbError = UserRepository.createFromLoadResult(
                new EssentialsDatabase.UserLoadResult(EssentialsDatabase.LoadStatus.DB_ERROR, null),
                uuid,
                "Red",
                loc,
                1000L
        );
        assertFalse(dbError.isFirstJoinSession());

        UserData found = UserRepository.createFromLoadResult(
                new EssentialsDatabase.UserLoadResult(EssentialsDatabase.LoadStatus.FOUND, new UserData(uuid, "Red", 500L)),
                uuid,
                "Red",
                loc,
                1000L
        );
        assertFalse(found.isFirstJoinSession());
    }

    @Test
    void spawnResolutionFallsBackToDefault() {
        SpawnService.clear();
        StoredLocation defaultLoc = new StoredLocation("minecraft:overworld", 0, 70, 0, 0, 0);
        StoredLocation vipLoc = new StoredLocation("minecraft:the_nether", 10, 80, 10, 45, 0);
        SpawnService.putLocal("default", defaultLoc);
        SpawnService.putLocal("vip", vipLoc);

        Optional<SpawnService.ResolvedSpawn> vip = SpawnService.resolveByGroup("VIP");
        assertTrue(vip.isPresent());
        assertEquals("vip", vip.get().group());
        assertEquals(vipLoc, vip.get().location());

        Optional<SpawnService.ResolvedSpawn> fallback = SpawnService.resolveByGroup("trainer");
        assertTrue(fallback.isPresent());
        assertEquals("default", fallback.get().group());
        assertEquals(defaultLoc, fallback.get().location());
        SpawnService.clear();
    }

    @Test
    void sqliteSchemaAndCrudRoundTrip(@TempDir Path tempDir) {
        try {
            DatabaseManager.initStandalone(tempDir);
            assertTrue(DatabaseManager.isAvailable());
            assertTrue(EssentialsDatabase.init());

            UUID uuid = UUID.randomUUID();
            UserData user = new UserData(uuid, "Leaf", 1000L);
            user.setPlaytimeMs(42000L);
            user.setLastLocation(new StoredLocation("minecraft:overworld", 1.5, 65.0, -2.5, 90.0f, 10.0f));
            user.setLogoutLocation(new StoredLocation("minecraft:the_end", 10.0, 72.0, 5.0, 180.0f, -5.0f));
            user.setNickname("Champ");
            user.setAfk(true);
            user.setVanished(false);
            user.setMutedUntilMs(99999L);
            user.setMetadataJson("{\"tier\":1}");
            assertTrue(EssentialsDatabase.saveUserSync(user));

            EssentialsDatabase.UserLoadResult loaded = EssentialsDatabase.loadUserSync(uuid);
            assertEquals(EssentialsDatabase.LoadStatus.FOUND, loaded.status());
            assertNotNull(loaded.userData());
            assertEquals("Leaf", loaded.userData().getUsername());
            assertEquals(42000L, loaded.userData().getPlaytimeMs());
            assertEquals("Champ", loaded.userData().getNickname());
            assertTrue(loaded.userData().isAfk());
            assertEquals("minecraft:the_end", loaded.userData().getLogoutLocation().worldId());

            EssentialsDatabase.UserLoadResult missing = EssentialsDatabase.loadUserSync(UUID.randomUUID());
            assertEquals(EssentialsDatabase.LoadStatus.NOT_FOUND, missing.status());

            StoredLocation spawn = new StoredLocation("minecraft:overworld", 100.5, 64.0, -50.25, 45.0f, 0.0f);
            assertTrue(EssentialsDatabase.saveSpawnSync("vip", spawn, "Admin", 2000L));
            Map<String, StoredLocation> spawns = EssentialsDatabase.loadAllSpawnsSync();
            assertEquals(spawn, spawns.get("vip"));
        } finally {
            EssentialsDatabase.resetState();
            SpawnService.clear();
            UserRepository.clearCache();
            DatabaseManager.close();
        }
    }
}
