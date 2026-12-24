package com.rarecandy.essentials;

import com.rarecandy.essentials.service.CommandCooldownService;
import com.rarecandy.essentials.service.SignLineParser;
import com.rarecandy.essentials.service.StaffChatAndBroadcastService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParityAndCutoverPolicyTest {

    @Test
    void commandCooldownNormalizationAndExpiry() {
        assertEquals("near", CommandCooldownService.normalizeLabel("/rarecandyessentials:near 50"));
        UUID id = UUID.randomUUID();
        CommandCooldownService.clearAll();
        assertEquals(0L, CommandCooldownService.checkRemainingMillis(id, "near", 1000L));
        CommandCooldownService.applyCooldown(id, "near", 30L, 1000L);
        assertEquals(20_000L, CommandCooldownService.checkRemainingMillis(id, "near", 11_000L));
        assertEquals(0L, CommandCooldownService.checkRemainingMillis(id, "near", 31_000L));
        CommandCooldownService.unloadPlayer(id);
        assertEquals(0L, CommandCooldownService.checkRemainingMillis(id, "near", 5000L));
    }

    @Test
    void staffChatToggleBroadcastRotationAndChatRadius() {
        UUID id = UUID.randomUUID();
        StaffChatAndBroadcastService.clearAll();
        assertFalse(StaffChatAndBroadcastService.isInStaffChat(id));
        assertTrue(StaffChatAndBroadcastService.toggleStaffChat(id));
        assertTrue(StaffChatAndBroadcastService.isInStaffChat(id));
        assertFalse(StaffChatAndBroadcastService.toggleStaffChat(id));

        String formatted = StaffChatAndBroadcastService.formatStaffMessage(
                "{prefix}{displayname}: {message}", "[S] ", "~Alice", "Alice", "hi"
        );
        assertEquals("[S] ~Alice: hi", formatted);

        assertEquals(0, StaffChatAndBroadcastService.selectNextBroadcastIndex(3, 0, false, 0));
        assertEquals(1, StaffChatAndBroadcastService.selectNextBroadcastIndex(3, 4, false, 0));
        assertEquals(2, StaffChatAndBroadcastService.selectNextBroadcastIndex(3, 0, true, 5));
        assertEquals(-1, StaffChatAndBroadcastService.selectNextBroadcastIndex(0, 0, false, 0));

        assertTrue(StaffChatAndBroadcastService.isWithinChatRadius(0, 0, 10, 0, 0));
        assertTrue(StaffChatAndBroadcastService.isWithinChatRadius(0, 0, 30, 40, 50));
        assertFalse(StaffChatAndBroadcastService.isWithinChatRadius(0, 0, 31, 40, 50));
        StaffChatAndBroadcastService.clearAll();
    }

    @Test
    void parsesTradeSignAndFormatsStockLine() {
        Optional<SignLineParser.ParsedSign> parsed = SignLineParser.parse("[Trade]", "10 minecraft:iron_ingot", "$500:3", "Alice");
        assertTrue(parsed.isPresent());
        assertEquals("trade", parsed.get().signType());

        SignLineParser.TradeSpec spec = SignLineParser.parseTradeSpec("10 minecraft:iron_ingot", "$500:3").orElseThrow();
        assertFalse(spec.offeredIsMoney());
        assertEquals(10, spec.offeredAmount());
        assertTrue(spec.requestedIsMoney());
        assertEquals(0, new BigDecimal("500").compareTo(spec.requestedMoney()));
        assertEquals(3, spec.stock());
        assertEquals("$500:2", SignLineParser.formatTradeLine3(spec, 2));

        assertTrue(SignLineParser.parseTradeSpec("bad", "$500:0").isEmpty());
        assertTrue(SignLineParser.parseTradeSpec("$100", "1 diamond:-1").isEmpty());
    }
}
