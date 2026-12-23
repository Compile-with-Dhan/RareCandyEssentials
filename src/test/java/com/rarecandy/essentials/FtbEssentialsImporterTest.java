package com.rarecandy.essentials;

import com.rarecandy.essentials.migration.FtbEssentialsImporter;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FtbEssentialsImporterTest {

    @Test
    void dryRunAndApplyRespectOverwriteAndIsolateMalformedFiles(@TempDir Path tempDir) throws Exception {
        Path ftbDir = tempDir.resolve("ftbessentials");
        Path playerDir = ftbDir.resolve("playerdata");
        Files.createDirectories(playerDir);

        UUID alice = UUID.randomUUID();
        Files.writeString(
                ftbDir.resolve("warps.snbt"),
                "{warps:{spawn:{dim:\"minecraft:overworld\",x:10.5d,y:64.0d,z:-5.5d,yaw:90.0f,pitch:0.0f},\"bad name\":{dim:\"minecraft:overworld\",x:0.0d,y:64.0d,z:0.0d}}}",
                StandardCharsets.UTF_8
        );
        Files.writeString(
                playerDir.resolve(alice + ".snbt"),
                "{nick:\"&bAlice\",homes:{base:{dim:\"minecraft:overworld\",pos:[I;20,70,30]},farm:{dim:\"minecraft:the_nether\",x:1.0d,y:64.0d,z:2.0d}}}",
                StandardCharsets.UTF_8
        );
        Files.writeString(
                playerDir.resolve(UUID.randomUUID() + ".snbt"),
                "{broken-snbt",
                StandardCharsets.UTF_8
        );

        Path dbDir = tempDir.resolve("db");
        Files.createDirectories(dbDir);
        try {
            DatabaseManager.initStandalone(dbDir);
            assertTrue(EssentialsDatabase.init());

            FtbEssentialsImporter.ImportReport dryRun = FtbEssentialsImporter.runImport(tempDir, false, false);
            assertEquals(3, dryRun.filesScanned());
            assertEquals(1, dryRun.malformedFiles());
            assertEquals(1, dryRun.skippedInvalid());
            assertEquals(1, dryRun.warpsFound());
            assertEquals(0, dryRun.warpsImported());
            assertEquals(2, dryRun.homesFound());
            assertEquals(0, dryRun.homesImported());
            assertEquals(1, dryRun.nicknamesFound());
            assertEquals(0, dryRun.nicknamesImported());
            assertTrue(EssentialsDatabase.loadAllWarpsSync().isEmpty());

            StoredLocation existingWarp = new StoredLocation("minecraft:overworld", 99.0, 64.0, 99.0, 0.0f, 0.0f);
            EssentialsDatabase.saveWarpSync("spawn", existingWarp, "Admin", 1000L);

            FtbEssentialsImporter.ImportReport skipReport = FtbEssentialsImporter.runImport(tempDir, true, false);
            assertEquals(1, skipReport.conflicts());
            assertEquals(0, skipReport.warpsImported());
            assertEquals(2, skipReport.homesImported());
            assertEquals(1, skipReport.nicknamesImported());
            assertEquals(99.0, EssentialsDatabase.loadAllWarpsSync().get("spawn").x(), 0.01);

            Map<String, StoredLocation> aliceHomes = EssentialsDatabase.loadHomesForUserSync(alice);
            assertEquals(2, aliceHomes.size());
            assertEquals(20.5, aliceHomes.get("base").x(), 0.01);
            assertEquals("&bAlice", EssentialsDatabase.loadSocialProfileSync(alice).orElseThrow().nickname());

            FtbEssentialsImporter.ImportReport overwriteReport = FtbEssentialsImporter.runImport(tempDir, true, true);
            assertEquals(1, overwriteReport.warpsImported());
            assertEquals(10.5, EssentialsDatabase.loadAllWarpsSync().get("spawn").x(), 0.01);
        } finally {
            EssentialsDatabase.resetState();
            DatabaseManager.close();
        }
    }
}
