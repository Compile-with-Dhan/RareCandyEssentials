package com.rarecandy.essentials;

import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.NavigationService;
import com.rarecandy.essentials.service.TeleportService;
import com.rarecandy.rarecandyapi.world.WorldUtil;
import org.junit.jupiter.api.Test;

import java.util.OptionalInt;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NavigationAndTeleportPolicyTest {

    @Test
    void findsTopAscendDescendRespectingNetherCeiling() {
        int maxNetherSafeY = WorldUtil.computeSafeCeilingY(0, 128, 256, true);
        assertEquals(126, maxNetherSafeY);

        Set<Integer> safeFloors = Set.of(32, 64, 96, 120);
        OptionalInt top = NavigationService.findTopY(1, maxNetherSafeY, safeFloors::contains);
        assertEquals(120, top.orElseThrow());

        assertEquals(64, NavigationService.findAscendY(32, maxNetherSafeY, 1, safeFloors::contains).orElseThrow());
        assertEquals(96, NavigationService.findAscendY(32, maxNetherSafeY, 2, safeFloors::contains).orElseThrow());
        assertEquals(64, NavigationService.findDescendY(120, 1, 2, safeFloors::contains).orElseThrow());
        assertEquals(32, NavigationService.findDescendY(64, 1, 5, safeFloors::contains).orElseThrow());
    }

    @Test
    void findsFirstSafeStepBehindWallForThru() {
        OptionalInt through = NavigationService.findThruStep(
                10,
                step -> step >= 2 && step <= 4,
                step -> step == 5 || step == 6
        );
        assertEquals(5, through.orElseThrow());

        OptionalInt noExit = NavigationService.findThruStep(5, step -> step >= 1, step -> false);
        assertTrue(noExit.isEmpty());
    }

    @Test
    void evaluatesTeleportBattleWarmupAndCooldownPolicies() {
        assertTrue(TeleportService.shouldBlockInBattle(true, true, true, false));
        assertFalse(TeleportService.shouldBlockInBattle(true, true, true, true));
        assertFalse(TeleportService.shouldBlockInBattle(false, true, true, false));
        assertFalse(TeleportService.shouldBlockInBattle(true, false, true, false));

        assertTrue(TeleportService.shouldSkipWarmup(3, true, false));
        assertTrue(TeleportService.shouldSkipWarmup(3, false, true));
        assertTrue(TeleportService.shouldSkipWarmup(0, false, false));
        assertFalse(TeleportService.shouldSkipWarmup(3, false, false));

        assertTrue(TeleportService.shouldSkipCooldown(5, true, false));
        assertTrue(TeleportService.shouldSkipCooldown(5, false, true));
        assertFalse(TeleportService.shouldSkipCooldown(5, false, false));

        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_HOME));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_TPA));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_WARP));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_SETWARP));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_TP));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.BYPASS_WARMUP));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.BYPASS_INBATTLE));
    }
}
