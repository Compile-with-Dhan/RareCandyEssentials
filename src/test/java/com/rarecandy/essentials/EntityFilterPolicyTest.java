package com.rarecandy.essentials;

import com.rarecandy.essentials.service.DiagnosticsAndWorldService;
import com.rarecandy.essentials.service.EntityControlService;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityFilterPolicyTest {

    @Test
    void parsesCategoriesAndClampsBounds() {
        assertEquals(EntityControlService.EntityCategory.ALL, EntityControlService.parseCategory("all"));
        assertEquals(EntityControlService.EntityCategory.HOSTILE, EntityControlService.parseCategory("monsters"));
        assertEquals(EntityControlService.EntityCategory.PASSIVE, EntityControlService.parseCategory("animals"));
        assertEquals(EntityControlService.EntityCategory.ITEMS, EntityControlService.parseCategory("drops"));
        assertEquals(EntityControlService.EntityCategory.ARROWS, EntityControlService.parseCategory("arrows"));
        assertEquals(EntityControlService.EntityCategory.XP, EntityControlService.parseCategory("xp"));
        assertEquals(EntityControlService.EntityCategory.SPECIFIC_TYPE, EntityControlService.parseCategory("minecraft:zombie"));

        assertEquals(1, EntityControlService.clampSpawnCount(0, 25));
        assertEquals(25, EntityControlService.clampSpawnCount(999, 25));
        assertEquals(16, EntityControlService.clampRadius(64, 16));
    }

    @Test
    void enforcesPixelmonNamedTamedDisplayAndRaidProtection() {
        EntityControlService.ProtectionPolicy defaultPolicy =
                new EntityControlService.ProtectionPolicy(true, true, true, true, false);
        EntityControlService.ProtectionPolicy overridePolicy =
                new EntityControlService.ProtectionPolicy(true, true, true, true, true);

        assertTrue(EntityControlService.isProtectedEntityMetadata(
                "minecraft:zombie", true, false, false, false, false, Set.of(), EntityControlService.EntityCategory.ALL, defaultPolicy
        ));
        assertTrue(EntityControlService.isProtectedEntityMetadata(
                "pixelmon:pixelmon", false, false, false, false, false, Set.of(), EntityControlService.EntityCategory.ALL, defaultPolicy
        ));
        assertFalse(EntityControlService.isProtectedEntityMetadata(
                "pixelmon:pixelmon", false, false, false, false, false, Set.of(), EntityControlService.EntityCategory.SPECIFIC_TYPE, overridePolicy
        ));
        assertTrue(EntityControlService.isProtectedEntityMetadata(
                "minecraft:zombie", false, true, false, false, false, Set.of(), EntityControlService.EntityCategory.HOSTILE, defaultPolicy
        ));
        assertTrue(EntityControlService.isProtectedEntityMetadata(
                "minecraft:wolf", false, false, true, false, false, Set.of(), EntityControlService.EntityCategory.PASSIVE, defaultPolicy
        ));
        assertTrue(EntityControlService.isProtectedEntityMetadata(
                "minecraft:armor_stand", false, false, false, false, true, Set.of(), EntityControlService.EntityCategory.ALL, defaultPolicy
        ));
        assertTrue(EntityControlService.isProtectedEntityMetadata(
                "minecraft:zombie", false, false, false, false, false, Set.of("pixelmonraid_boss"), EntityControlService.EntityCategory.HOSTILE, defaultPolicy
        ));
        assertFalse(EntityControlService.isProtectedEntityMetadata(
                "minecraft:zombie", false, false, false, false, false, Set.of(), EntityControlService.EntityCategory.HOSTILE, defaultPolicy
        ));
    }

    @Test
    void resolvesDimensionAliases() {
        assertEquals("minecraft:overworld", DiagnosticsAndWorldService.resolveDimensionId("overworld").toString());
        assertEquals("minecraft:the_nether", DiagnosticsAndWorldService.resolveDimensionId("nether").toString());
        assertEquals("minecraft:the_end", DiagnosticsAndWorldService.resolveDimensionId("end").toString());
        assertEquals("pixelmon:ultra_space", DiagnosticsAndWorldService.resolveDimensionId("ultra_space").toString());
        assertEquals("custom:arena", DiagnosticsAndWorldService.resolveDimensionId("custom:arena").toString());
    }
}
