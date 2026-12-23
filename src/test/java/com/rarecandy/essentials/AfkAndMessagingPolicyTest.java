package com.rarecandy.essentials;

import com.rarecandy.essentials.service.AfkService;
import com.rarecandy.essentials.service.MessagingService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AfkAndMessagingPolicyTest {

    @AfterEach
    void cleanup() {
        AfkService.clearAll();
        AfkService.setVanishChecker(null);
        MessagingService.clearAll();
    }

    @Test
    void evaluatesAutoAfkMovementAndKickExemption() {
        assertFalse(AfkService.hasMovedSignificantly(10.0, 64.0, 10.0, 10.1, 64.0, 10.1));
        assertTrue(AfkService.hasMovedSignificantly(10.0, 64.0, 10.0, 10.5, 64.0, 10.0));

        assertFalse(AfkService.shouldAutoAfk(1000L, 100_000L, 0, false));
        assertFalse(AfkService.shouldAutoAfk(1000L, 100_000L, 300, false));
        assertTrue(AfkService.shouldAutoAfk(1000L, 301_000L, 300, false));
        assertFalse(AfkService.shouldAutoAfk(1000L, 500_000L, 300, true));

        assertFalse(AfkService.shouldAutoKick(1000L, 500_000L, 0, true, false));
        assertFalse(AfkService.shouldAutoKick(1000L, 500_000L, 120, true, true));
        assertTrue(AfkService.shouldAutoKick(1000L, 121_000L, 120, true, false));

        UUID vanished = UUID.randomUUID();
        AfkService.setVanishChecker(vanished::equals);
        assertTrue(AfkService.isVanished(vanished));
        assertFalse(AfkService.isVanished(UUID.randomUUID()));
    }

    @Test
    void evaluatesPrivateMessageBlockingAndSocialSpyRouting() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID staff = UUID.randomUUID();

        assertEquals(MessagingService.BlockReason.SELF,
                MessagingService.evaluateSend(a, a, false, false, false, false));
        assertEquals(MessagingService.BlockReason.TARGET_TOGGLED,
                MessagingService.evaluateSend(a, b, true, false, false, false));
        assertEquals(MessagingService.BlockReason.NONE,
                MessagingService.evaluateSend(a, b, true, true, false, false));
        assertEquals(MessagingService.BlockReason.IGNORED,
                MessagingService.evaluateSend(a, b, false, false, true, false));
        assertEquals(MessagingService.BlockReason.NONE,
                MessagingService.evaluateSend(a, b, false, false, true, true));

        assertTrue(MessagingService.shouldReceiveSocialSpy(staff, true, true, a, b));
        assertFalse(MessagingService.shouldReceiveSocialSpy(staff, false, true, a, b));
        assertFalse(MessagingService.shouldReceiveSocialSpy(staff, true, false, a, b));
        assertFalse(MessagingService.shouldReceiveSocialSpy(a, true, true, a, b));
        assertFalse(MessagingService.shouldReceiveSocialSpy(b, true, true, a, b));

        MessagingService.setReplyPartner(a, b);
        assertEquals(b, MessagingService.getReplyPartner(a).orElseThrow());
        assertEquals(a, MessagingService.getReplyPartner(b).orElseThrow());
        MessagingService.unloadPlayer(b);
        assertTrue(MessagingService.getReplyPartner(a).isEmpty());
    }
}
