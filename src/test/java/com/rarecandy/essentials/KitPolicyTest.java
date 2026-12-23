package com.rarecandy.essentials;

import com.rarecandy.essentials.service.KitService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KitPolicyTest {

    @Test
    void validatesKitNames() {
        assertTrue(KitService.isValidName("starter_1"));
        assertTrue(KitService.isValidName("VIP-Pack"));
        assertFalse(KitService.isValidName(""));
        assertFalse(KitService.isValidName("bad name"));
        assertFalse(KitService.isValidName("a".repeat(33)));
        assertEquals("vip-pack", KitService.normalizeName(" VIP-Pack "));
    }

    @Test
    void evaluatesOneTimeCooldownAndBypass() {
        UUID uuid = UUID.randomUUID();
        EssentialsDatabase.KitRow oneTimeKit = new EssentialsDatabase.KitRow("once", 0L, true, false, "[]", "Admin", 0L);
        EssentialsDatabase.KitClaimRow priorClaim = new EssentialsDatabase.KitClaimRow(uuid, "once", 1000L, 1);

        assertEquals(KitService.ClaimStatus.OK, KitService.evaluateClaim(oneTimeKit, null, 2000L, false, false).status());
        assertEquals(KitService.ClaimStatus.ALREADY_CLAIMED, KitService.evaluateClaim(oneTimeKit, priorClaim, 2000L, false, false).status());
        assertEquals(KitService.ClaimStatus.OK, KitService.evaluateClaim(oneTimeKit, priorClaim, 2000L, true, false).status());

        EssentialsDatabase.KitRow cdKit = new EssentialsDatabase.KitRow("daily", 60L, false, false, "[]", "Admin", 0L);
        KitService.ClaimCheck onCd = KitService.evaluateClaim(cdKit, priorClaim, 21000L, false, false);
        assertEquals(KitService.ClaimStatus.ON_COOLDOWN, onCd.status());
        assertEquals(40000L, onCd.remainingMillis());

        assertEquals(KitService.ClaimStatus.OK, KitService.evaluateClaim(cdKit, priorClaim, 61000L, false, false).status());
        assertEquals(KitService.ClaimStatus.OK, KitService.evaluateClaim(cdKit, priorClaim, 21000L, false, true).status());
    }
}
