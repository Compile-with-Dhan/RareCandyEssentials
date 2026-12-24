package com.rarecandy.essentials;

import com.rarecandy.essentials.command.TeleportCommands;
import com.rarecandy.essentials.config.DiscordConfig;
import com.rarecandy.essentials.service.DiagnosticsDumpService;
import com.rarecandy.essentials.service.InventoryInspectionService;
import com.rarecandy.essentials.service.TeleportService;
import com.rarecandy.essentials.storage.StoredLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Phase10CoreParityTest {

    @Test
    void enforcesSplitBackPermissionsOnlyWhenEnabled() {
        assertTrue(TeleportCommands.canUseBack(false, TeleportService.BackReason.DEATH, false, false));
        assertTrue(TeleportCommands.canUseBack(false, TeleportService.BackReason.TELEPORT, false, false));

        assertTrue(TeleportCommands.canUseBack(true, TeleportService.BackReason.TELEPORT, true, false));
        assertFalse(TeleportCommands.canUseBack(true, TeleportService.BackReason.TELEPORT, false, true));
        assertTrue(TeleportCommands.canUseBack(true, TeleportService.BackReason.DEATH, false, true));
        assertFalse(TeleportCommands.canUseBack(true, TeleportService.BackReason.DEATH, true, false));
    }

    @Test
    void tracksBackReasonPerPlayerAndCleansUp() {
        UUID uuid = UUID.randomUUID();
        StoredLocation loc = new StoredLocation("minecraft:overworld", 10.0, 64.0, 20.0, 0.0f, 0.0f);
        TeleportService.recordBackLocation(uuid, loc, TeleportService.BackReason.DEATH);
        assertEquals(TeleportService.BackReason.DEATH, TeleportService.getBackReason(uuid));

        TeleportService.recordBackLocation(uuid, loc);
        assertEquals(TeleportService.BackReason.TELEPORT, TeleportService.getBackReason(uuid));

        TeleportService.cleanupPlayer(uuid);
        assertEquals(TeleportService.BackReason.TELEPORT, TeleportService.getBackReason(uuid));
    }

    @Test
    void redactsSecretsInDiagnosticDump(@TempDir Path tempDir) {
        DiscordConfig.save(tempDir, new DiscordConfig.DiscordSnapshot(
                false,
                "secret-bot-token-12345",
                "",
                "",
                "https://discord.com/api/webhooks/111/aaa",
                "",
                "",
                "",
                "https://discord.com/api/webhooks/222/bbb",
                "",
                java.util.List.of(),
                true, true, true, true, true, true, true, true,
                false, 1500L, DiscordConfig.DEFAULT_CONSOLE_FILTER_PATTERNS,
                "https://mc-heads.net/avatar/{uuid}/128",
                "&9[Discord] &f{user}&7: &f{message}",
                "&9[Discord] &b[Staff] &f{user}&7: &f{message}",
                true, "Pixelmon | {online}/{max} online", 60, 300,
                java.util.Map.of(), true,
                "!", true, false, "tokens", "0", "",
                false, "{player}", false, 600,
                "Online: {online}/{max}", false, false,
                java.util.List.of(), "Link: {code}"
        ));
        String redacted = DiagnosticsDumpService.redactDumpText(
                "bot=secret-bot-token-12345 url=https://discord.com/api/webhooks/111/aaa password=myPassword99"
        );
        assertFalse(redacted.contains("secret-bot-token-12345"));
        assertFalse(redacted.contains("https://discord.com/api/webhooks/111/aaa"));
        assertFalse(redacted.contains("myPassword99"));
        assertTrue(redacted.contains("[REDACTED]"));
    }

    @Test
    void clearInventoryConfirmWindowExpiresCleanly() {
        UUID uuid = UUID.randomUUID();
        InventoryInspectionService.clearAll();
        assertTrue(InventoryInspectionService.consumeOrArmCiConfirm(uuid, 1000L));
        InventoryInspectionService.toggleCiConfirm(uuid);
        assertTrue(InventoryInspectionService.isCiConfirmEnabled(uuid));
        assertFalse(InventoryInspectionService.consumeOrArmCiConfirm(uuid, 1000L));
        assertTrue(InventoryInspectionService.isCiConfirmArmed(uuid, 15_000L));
        assertFalse(InventoryInspectionService.isCiConfirmArmed(uuid, 35_000L));
        assertFalse(InventoryInspectionService.consumeOrArmCiConfirm(uuid, 35_000L));
        assertTrue(InventoryInspectionService.consumeOrArmCiConfirm(uuid, 40_000L));
        InventoryInspectionService.unloadPlayer(uuid);
        assertFalse(InventoryInspectionService.isCiConfirmEnabled(uuid));
    }
}
