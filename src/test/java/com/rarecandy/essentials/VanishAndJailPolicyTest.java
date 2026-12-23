package com.rarecandy.essentials;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.service.InventoryInspectionService;
import com.rarecandy.essentials.service.JailService;
import com.rarecandy.essentials.service.VanishService;
import com.rarecandy.essentials.storage.StoredLocation;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VanishAndJailPolicyTest {

    @Test
    void evaluatesVanishVisibilityForNormalAndSeeingPlayers() {
        UUID staff = UUID.randomUUID();
        UUID viewer = UUID.randomUUID();

        assertTrue(VanishService.canSee(false, viewer, staff, false));
        assertFalse(VanishService.canSee(false, viewer, staff, true));
        assertTrue(VanishService.canSee(true, viewer, staff, true));
        assertTrue(VanishService.canSee(false, staff, staff, true));
    }

    @Test
    void evaluatesJailEscapeRadiusAndAllowedCommands() {
        StoredLocation jail = new StoredLocation("minecraft:overworld", 0.0, 64.0, 0.0, 0.0f, 0.0f);
        StoredLocation inside = new StoredLocation("minecraft:overworld", 5.0, 64.0, 4.0, 0.0f, 0.0f);
        StoredLocation outside = new StoredLocation("minecraft:overworld", 10.0, 64.0, 0.0, 0.0f, 0.0f);
        StoredLocation otherWorld = new StoredLocation("minecraft:the_nether", 0.0, 64.0, 0.0, 0.0f, 0.0f);

        assertFalse(JailService.hasEscapedJail(jail, inside, 8.0));
        assertTrue(JailService.hasEscapedJail(jail, outside, 8.0));
        assertTrue(JailService.hasEscapedJail(jail, otherWorld, 8.0));

        assertTrue(JailService.isCommandAllowedInJail("/helpop stuck", EssentialsConfig.DEFAULT_JAIL_ALLOWED_COMMANDS));
        assertTrue(JailService.isCommandAllowedInJail("/rarecandyessentials:rules", EssentialsConfig.DEFAULT_JAIL_ALLOWED_COMMANDS));
        assertFalse(JailService.isCommandAllowedInJail("/home", EssentialsConfig.DEFAULT_JAIL_ALLOWED_COMMANDS));
        assertFalse(JailService.isCommandAllowedInJail("/spawn", EssentialsConfig.DEFAULT_JAIL_ALLOWED_COMMANDS));

        String encoded = JailService.encodeExtraData("CellA", inside);
        JailService.DecodedExtra decoded = JailService.decodeExtraData(encoded);
        assertEquals("cella", decoded.jailName());
        assertEquals(inside, decoded.returnLocation());
    }

    @Test
    void parsesSudoChatPrefixCorrectly() {
        assertTrue(InventoryInspectionService.isSudoChat("c:hello world"));
        assertEquals("hello world", InventoryInspectionService.stripSudoChatPrefix("c:hello world"));
        assertFalse(InventoryInspectionService.isSudoChat("/spawn"));
        assertEquals("/spawn", InventoryInspectionService.stripSudoChatPrefix("/spawn"));
    }
}
