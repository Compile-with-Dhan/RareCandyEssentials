package com.rarecandy.essentials;

import com.rarecandy.essentials.service.DeathAndRespawnService;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeathAndRespawnPolicyTest {

    @Test
    void respawnPriorityMatrixRespectsEndPortal() {
        assertFalse(DeathAndRespawnService.shouldTeleportToSpawn("SPAWN_ALWAYS", false, true));
        assertFalse(DeathAndRespawnService.shouldTeleportToSpawn("BED_THEN_SPAWN", false, true));
        assertFalse(DeathAndRespawnService.shouldTeleportToSpawn("VANILLA", false, true));

        assertTrue(DeathAndRespawnService.shouldTeleportToSpawn("SPAWN_ALWAYS", true, false));
        assertTrue(DeathAndRespawnService.shouldTeleportToSpawn("SPAWN_ALWAYS", false, false));

        assertFalse(DeathAndRespawnService.shouldTeleportToSpawn("BED_THEN_SPAWN", true, false));
        assertTrue(DeathAndRespawnService.shouldTeleportToSpawn("BED_THEN_SPAWN", false, false));

        assertFalse(DeathAndRespawnService.shouldTeleportToSpawn("VANILLA", true, false));
        assertFalse(DeathAndRespawnService.shouldTeleportToSpawn("VANILLA", false, false));
    }

    @Test
    void consumeMethodsAreEmptyByDefaultAndClearSafely() {
        UUID id = UUID.randomUUID();
        assertFalse(DeathAndRespawnService.hasPendingInventory(id));
        assertFalse(DeathAndRespawnService.hasPendingXp(id));
        assertNull(DeathAndRespawnService.consumePendingInventory(id));
        assertNull(DeathAndRespawnService.consumePendingXp(id));
        DeathAndRespawnService.unloadPlayer(id);
        DeathAndRespawnService.clearAll();
    }
}
