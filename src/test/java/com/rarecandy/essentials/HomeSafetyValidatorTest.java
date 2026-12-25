package com.rarecandy.essentials;

import com.rarecandy.essentials.service.HomeSafetyValidator;
import com.rarecandy.essentials.service.HomeSafetyValidator.BlockKind;
import com.rarecandy.essentials.service.HomeSafetyValidator.SafetyResult;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HomeSafetyValidatorTest {

    @Test
    void allowsSolidSafeGround() {
        SafetyResult res = HomeSafetyValidator.validateColumn(
                64, -64, BlockKind.AIR, BlockKind.AIR, List.of(BlockKind.SOLID_SAFE), true);
        assertTrue(res.safe());
    }

    @Test
    void blocksLavaAndHazardsAtFeetOrHead() {
        assertFalse(HomeSafetyValidator.validateColumn(
                64, -64, BlockKind.LAVA, BlockKind.AIR, List.of(BlockKind.SOLID_SAFE), true).safe());
        assertFalse(HomeSafetyValidator.validateColumn(
                64, -64, BlockKind.HAZARD, BlockKind.AIR, List.of(BlockKind.SOLID_SAFE), true).safe());
        assertFalse(HomeSafetyValidator.validateColumn(
                64, -64, BlockKind.AIR, BlockKind.LAVA, List.of(BlockKind.SOLID_SAFE), true).safe());
        assertFalse(HomeSafetyValidator.validateColumn(
                64, -64, BlockKind.AIR, BlockKind.HAZARD, List.of(BlockKind.SOLID_SAFE), true).safe());
        assertFalse(HomeSafetyValidator.validateColumn(
                64, -64, BlockKind.AIR, BlockKind.SOLID_SAFE, List.of(BlockKind.SOLID_SAFE), true).safe());
    }

    @Test
    void blocksVoidAndLavaDirectlyBelow() {
        assertFalse(HomeSafetyValidator.validateColumn(
                -65, -64, BlockKind.AIR, BlockKind.AIR, List.of(BlockKind.SOLID_SAFE), true).safe());
        assertFalse(HomeSafetyValidator.validateColumn(
                10, -64, BlockKind.AIR, BlockKind.AIR, List.of(BlockKind.AIR, BlockKind.AIR, BlockKind.AIR), true).safe());
        assertFalse(HomeSafetyValidator.validateColumn(
                64, -64, BlockKind.AIR, BlockKind.AIR, List.of(BlockKind.AIR, BlockKind.LAVA), true).safe());
        assertFalse(HomeSafetyValidator.validateColumn(
                64, -64, BlockKind.AIR, BlockKind.AIR, List.of(BlockKind.HAZARD), true).safe());
        assertFalse(HomeSafetyValidator.validateColumn(
                64, -64, BlockKind.AIR, BlockKind.AIR, List.of(), false).safe());
    }

    @Test
    void enforcesMaxAirGapOnSetHomeOnly() {
        List<BlockKind> gapFour = List.of(BlockKind.AIR, BlockKind.AIR, BlockKind.AIR, BlockKind.AIR, BlockKind.SOLID_SAFE);
        assertFalse(HomeSafetyValidator.validateColumn(64, -64, BlockKind.AIR, BlockKind.AIR, gapFour, true).safe());
        assertTrue(HomeSafetyValidator.validateColumn(64, -64, BlockKind.AIR, BlockKind.AIR, gapFour, false).safe());

        List<BlockKind> gapThree = List.of(BlockKind.AIR, BlockKind.AIR, BlockKind.AIR, BlockKind.SOLID_SAFE);
        assertTrue(HomeSafetyValidator.validateColumn(64, -64, BlockKind.AIR, BlockKind.AIR, gapThree, true).safe());
    }
}
