package com.rarecandy.essentials;

import com.rarecandy.essentials.service.HomeService;
import com.rarecandy.essentials.service.WarpService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.essentials.storage.UserData;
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

class HomeAndWarpServiceTest {

    @Test
    void validatesHomeAndWarpNamesAndCrossPlayerRefs() {
        assertTrue(HomeService.isValidName("base_1"));
        assertTrue(HomeService.isValidName("gym-main"));
        assertFalse(HomeService.isValidName(""));
        assertFalse(HomeService.isValidName("bad name"));
        assertFalse(HomeService.isValidName("a".repeat(33)));
        assertTrue(WarpService.isValidName("spawn_hub"));
        assertFalse(WarpService.isValidName("../etc"));

        HomeService.HomeRef own = HomeService.parseHomeReference("Farm");
        assertFalse(own.isOtherPlayer());
        assertEquals("farm", own.homeName());

        HomeService.HomeRef other = HomeService.parseHomeReference("Ash:Base");
        assertTrue(other.isOtherPlayer());
        assertEquals("Ash", other.ownerName());
        assertEquals("base", other.homeName());
    }

    @Test
    void resolvesHomeLimitTiersCorrectly() {
        assertEquals(3, HomeService.computeMaxHomes(false, 3, 2.0));
        assertEquals(10, HomeService.computeMaxHomes(false, 3, 10.0));
        assertEquals(Integer.MAX_VALUE, HomeService.computeMaxHomes(true, 3, 10.0));
        assertEquals(0, HomeService.computeMaxHomes(false, 0, Double.NaN));
    }

    @Test
    void sqliteHomesWarpsAndNameLookupRoundTrip(@TempDir Path tempDir) {
        try {
            DatabaseManager.initStandalone(tempDir);
            assertTrue(EssentialsDatabase.init());

            UUID uuid = UUID.randomUUID();
            UserData user = new UserData(uuid, "Dawn", 1000L);
            assertTrue(EssentialsDatabase.saveUserSync(user));
            Optional<UUID> resolved = EssentialsDatabase.findUserUuidByNameSync("dawn");
            assertTrue(resolved.isPresent());
            assertEquals(uuid, resolved.get());

            StoredLocation home1 = new StoredLocation("minecraft:overworld", 10.5, 64.0, -20.5, 90.0f, 0.0f);
            StoredLocation home2 = new StoredLocation("minecraft:the_nether", 5.5, 70.0, 5.5, 0.0f, 15.0f);
            assertTrue(EssentialsDatabase.saveHomeSync(uuid, "base", home1, 2000L));
            assertTrue(EssentialsDatabase.saveHomeSync(uuid, "nether", home2, 3000L));

            Map<String, StoredLocation> homes = EssentialsDatabase.loadHomesForUserSync(uuid);
            assertEquals(2, homes.size());
            assertEquals(home1, homes.get("base"));
            assertEquals(home2, homes.get("nether"));

            assertTrue(EssentialsDatabase.deleteHomeSync(uuid, "base"));
            assertEquals(1, EssentialsDatabase.loadHomesForUserSync(uuid).size());

            StoredLocation warpLoc = new StoredLocation("minecraft:overworld", 0.5, 100.0, 0.5, 180.0f, 0.0f);
            assertTrue(EssentialsDatabase.saveWarpSync("market", warpLoc, "Admin", 4000L));
            Map<String, StoredLocation> warps = EssentialsDatabase.loadAllWarpsSync();
            assertEquals(warpLoc, warps.get("market"));

            assertTrue(EssentialsDatabase.deleteWarpSync("market"));
            assertTrue(EssentialsDatabase.loadAllWarpsSync().isEmpty());
        } finally {
            EssentialsDatabase.resetState();
            HomeService.clearAll();
            WarpService.clearAll();
            DatabaseManager.close();
        }
    }
}
