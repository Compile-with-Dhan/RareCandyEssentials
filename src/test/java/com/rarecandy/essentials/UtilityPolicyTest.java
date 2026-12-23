package com.rarecandy.essentials;

import com.rarecandy.essentials.service.ItemUtilityService;
import com.rarecandy.essentials.service.PlayerUtilityService;
import com.rarecandy.essentials.service.WorkstationAndMiscService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UtilityPolicyTest {

    @Test
    void convertsEssentialsSpeedScaleAndClamps() {
        assertEquals(0.0f, PlayerUtilityService.convertSpeedToVanilla(0.0, false, 0.1, 0.05, 10.0), 0.0001f);
        assertEquals(0.1f, PlayerUtilityService.convertSpeedToVanilla(1.0, false, 0.1, 0.05, 10.0), 0.0001f);
        assertEquals(0.05f, PlayerUtilityService.convertSpeedToVanilla(1.0, true, 0.1, 0.05, 10.0), 0.0001f);
        assertEquals(1.0f, PlayerUtilityService.convertSpeedToVanilla(10.0, false, 0.1, 0.05, 10.0), 0.0001f);
        assertEquals(1.0f, PlayerUtilityService.convertSpeedToVanilla(999.0, true, 0.1, 0.05, 10.0), 0.0001f);
        assertEquals(0.0f, PlayerUtilityService.convertSpeedToVanilla(-5.0, false, 0.1, 0.05, 10.0), 0.0001f);
    }

    @Test
    void computesCompassCardinalsAndDepth() {
        assertEquals("S", WorkstationAndMiscService.bearingToCardinal(0.0f));
        assertEquals("SW", WorkstationAndMiscService.bearingToCardinal(45.0f));
        assertEquals("W", WorkstationAndMiscService.bearingToCardinal(90.0f));
        assertEquals("NW", WorkstationAndMiscService.bearingToCardinal(135.0f));
        assertEquals("N", WorkstationAndMiscService.bearingToCardinal(180.0f));
        assertEquals("NE", WorkstationAndMiscService.bearingToCardinal(-135.0f));
        assertEquals("E", WorkstationAndMiscService.bearingToCardinal(-90.0f));
        assertEquals("SE", WorkstationAndMiscService.bearingToCardinal(-45.0f));
        assertEquals(0, WorkstationAndMiscService.computeDepthFromSeaLevel(63));
        assertEquals(-10, WorkstationAndMiscService.computeDepthFromSeaLevel(53));
        assertEquals(17, WorkstationAndMiscService.computeDepthFromSeaLevel(80));
    }

    @Test
    void computesCondenseRatiosAndValidatesText() {
        ItemUtilityService.CondenseResult ingots = ItemUtilityService.computeCondense(20, 9);
        assertEquals(2, ingots.convertedBlocks());
        assertEquals(2, ingots.remainingSource());

        ItemUtilityService.CondenseResult quartz = ItemUtilityService.computeCondense(9, 4);
        assertEquals(2, quartz.convertedBlocks());
        assertEquals(1, quartz.remainingSource());

        assertTrue(ItemUtilityService.isCondensableItemId("minecraft:diamond"));
        assertFalse(ItemUtilityService.isCondensableItemId("minecraft:stick"));

        assertTrue(ItemUtilityService.isWithinStrippedLength("&aHello", 5));
        assertFalse(ItemUtilityService.isWithinStrippedLength("&aHello!", 5));

        ItemUtilityService.TextValidationResult stripped = ItemUtilityService.validateItemText(
                "&c<#FF0000>Blade", 10, false, false, false
        );
        assertTrue(stripped.valid());
        assertEquals("Blade", stripped.sanitized());
    }

    @Test
    void normalizesPowerToolCommandsAndDebounce() {
        assertEquals("spawn", WorkstationAndMiscService.normalizePowerToolCommand("  ///spawn  "));
        assertEquals("", WorkstationAndMiscService.normalizePowerToolCommand("///"));
        assertFalse(WorkstationAndMiscService.canTriggerPowerTool(1000L, 1100L, 250L));
        assertTrue(WorkstationAndMiscService.canTriggerPowerTool(1000L, 1250L, 250L));
    }
}
