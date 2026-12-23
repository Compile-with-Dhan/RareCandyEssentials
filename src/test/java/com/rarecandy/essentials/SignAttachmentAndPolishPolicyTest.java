package com.rarecandy.essentials;

import com.rarecandy.essentials.service.EssentialsSignService;
import com.rarecandy.essentials.service.VanishService;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SignAttachmentAndPolishPolicyTest {

    @Test
    void vanishVisibilityPolicyRespectsSeePermissionAndSelf() {
        UUID staff = UUID.randomUUID();
        UUID normal = UUID.randomUUID();
        assertTrue(VanishService.canSee(false, staff, staff, true));
        assertTrue(VanishService.canSee(true, normal, staff, true));
        assertFalse(VanishService.canSee(false, normal, staff, true));
        assertTrue(VanishService.canSee(false, normal, staff, false));
    }

    @Test
    void signAttachmentNullSafetyAndEmptyLookup() {
        assertFalse(EssentialsSignService.isSignAttachedToSupport(null, null, null));
        assertTrue(EssentialsSignService.findAttachedRegisteredSigns(null, null, null).isEmpty());
        assertFalse(EssentialsSignService.isProtectedAt("minecraft:overworld", null));
    }
}
