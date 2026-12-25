package com.rarecandy.essentials;

import com.rarecandy.essentials.service.EconomyService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BaltopServiceTest {

    @Test
    void sortsDescendingWithDeterministicTieBreakAndFiltersZero() {
        UUID u1 = UUID.randomUUID();
        UUID u2 = UUID.randomUUID();
        UUID u3 = UUID.randomUUID();
        UUID u4 = UUID.randomUUID();

        Map<UUID, String> names = new LinkedHashMap<>();
        names.put(u1, "Zed");
        names.put(u2, "Alice");
        names.put(u3, "Bob");
        names.put(u4, "ZeroPlayer");

        Map<UUID, BigDecimal> balances = new LinkedHashMap<>();
        balances.put(u1, new BigDecimal("500.00"));
        balances.put(u2, new BigDecimal("500.00"));
        balances.put(u3, new BigDecimal("1250.50"));
        balances.put(u4, BigDecimal.ZERO);

        EconomyService.BaltopSnapshot snap = EconomyService.buildBaltopSnapshot("dollars", names, balances, true, 1000L);
        assertEquals(3, snap.entries().size());
        assertEquals("Bob", snap.entries().get(0).name());
        assertEquals(1, snap.entries().get(0).rank());
        assertEquals("Alice", snap.entries().get(1).name());
        assertEquals(2, snap.entries().get(1).rank());
        assertEquals("Zed", snap.entries().get(2).name());
        assertEquals(3, snap.entries().get(2).rank());
        assertEquals(new BigDecimal("2250.50"), snap.totalWealth());

        EconomyService.BaltopSnapshot withZero = EconomyService.buildBaltopSnapshot("dollars", names, balances, false, 1000L);
        assertEquals(4, withZero.entries().size());
    }

    @Test
    void normalizesShortAndNamespacedCurrencyKeys() {
        Set<String> registered = Set.of("impactor:dollars", "impactor:tokens");
        assertEquals("impactor:dollars", EconomyService.normalizeCurrencyMatch("dollars", registered, "impactor:dollars"));
        assertEquals("impactor:dollars", EconomyService.normalizeCurrencyMatch("impactor:dollars", registered, "impactor:dollars"));
        assertEquals("impactor:tokens", EconomyService.normalizeCurrencyMatch("TOKENS", registered, "impactor:dollars"));
        assertEquals("impactor:dollars", EconomyService.normalizeCurrencyMatch("", registered, "impactor:dollars"));
        assertEquals("gems", EconomyService.normalizeCurrencyMatch("gems", Set.of(), "dollars"));
    }
}
