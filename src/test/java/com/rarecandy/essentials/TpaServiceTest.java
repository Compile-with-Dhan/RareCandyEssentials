package com.rarecandy.essentials;

import com.rarecandy.essentials.service.TpaService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TpaServiceTest {

    @AfterEach
    void cleanup() {
        TpaService.clearAll();
    }

    @Test
    void handlesSendAcceptDenyCancelAndExpiry() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();

        assertEquals(TpaService.SendStatus.SELF_REQUEST,
                TpaService.sendRequest(a, "A", a, "A", TpaService.RequestType.TPA, 60, 1000L).status());

        TpaService.SendResult sent = TpaService.sendRequest(a, "A", b, "B", TpaService.RequestType.TPA, 10, 1000L);
        assertEquals(TpaService.SendStatus.SENT, sent.status());

        assertTrue(TpaService.consumeRequest(b, a, 12_000L).isEmpty());

        TpaService.sendRequest(a, "A", b, "B", TpaService.RequestType.TPA_HERE, 60, 20_000L);
        Optional<TpaService.TpaRequest> accepted = TpaService.consumeRequest(b, null, 21_000L);
        assertTrue(accepted.isPresent());
        assertEquals(TpaService.RequestType.TPA_HERE, accepted.get().type());

        TpaService.sendRequest(a, "A", b, "B", TpaService.RequestType.TPA, 60, 22_000L);
        Optional<TpaService.TpaRequest> cancelled = TpaService.cancelOutgoing(a, b, 23_000L);
        assertTrue(cancelled.isPresent());
        assertTrue(TpaService.getPendingForTarget(b, 24_000L).isEmpty());
    }

    @Test
    void respectsTpToggleTpAutoAndLogoutCleanup() {
        UUID sender = UUID.randomUUID();
        UUID target = UUID.randomUUID();

        assertTrue(TpaService.toggleRequests(target));
        assertEquals(TpaService.SendStatus.TARGET_TOGGLED,
                TpaService.sendRequest(sender, "S", target, "T", TpaService.RequestType.TPA, 60, 1000L).status());

        assertFalse(TpaService.toggleRequests(target));
        assertTrue(TpaService.toggleAutoAccept(target));
        assertEquals(TpaService.SendStatus.AUTO_ACCEPTED,
                TpaService.sendRequest(sender, "S", target, "T", TpaService.RequestType.TPA, 60, 2000L).status());

        TpaService.cleanupPlayer(target);
        assertFalse(TpaService.isToggled(target));
        assertFalse(TpaService.isAutoAccept(target));
    }
}
