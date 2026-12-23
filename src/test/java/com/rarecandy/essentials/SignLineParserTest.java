package com.rarecandy.essentials;

import com.rarecandy.essentials.service.SignLineParser;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SignLineParserTest {

    @Test
    void recognizesAllFifteenSignTypes() {
        for (String type : SignLineParser.SUPPORTED_TYPES) {
            assertEquals(type, SignLineParser.parseHeaderType("[" + type + "]").orElse(""));
        }
        assertTrue(SignLineParser.parseHeaderType("[unknown]").isEmpty());
        assertTrue(SignLineParser.parseHeaderType("Buy").isEmpty());
    }

    @Test
    void parsesValidAndRejectsInvalidSignLines() {
        Optional<SignLineParser.ParsedSign> buy = SignLineParser.parse("[Buy]", "16", "minecraft:diamond", "500 tokens");
        assertTrue(buy.isPresent());
        assertEquals("buy", buy.get().signType());
        assertEquals(0, new BigDecimal("500").compareTo(buy.get().cost().amount()));
        assertEquals("tokens", buy.get().cost().currency());

        assertTrue(SignLineParser.parse("[Buy]", "16", "diamond", "").isEmpty());
        assertTrue(SignLineParser.parse("[Buy]", "0", "diamond", "50").isEmpty());

        Optional<SignLineParser.ParsedSign> sell = SignLineParser.parse("[Sell]", "all", "iron_ingot", "");
        assertTrue(sell.isPresent());
        assertFalse(sell.get().cost().hasCost());

        assertTrue(SignLineParser.parse("[Kit]", "starter", "", "$100").isPresent());
        assertTrue(SignLineParser.parse("[Warp]", "spawn", "", "").isPresent());
        assertTrue(SignLineParser.parse("[Heal]", "", "", "25").isPresent());
        assertTrue(SignLineParser.parse("[Repair]", "all", "", "50").isPresent());
        assertTrue(SignLineParser.parse("[Repair]", "bogus", "", "").isEmpty());
        assertTrue(SignLineParser.parse("[Time]", "day", "", "").isPresent());
        assertTrue(SignLineParser.parse("[Weather]", "sun", "", "").isPresent());
        assertTrue(SignLineParser.parse("[Gamemode]", "survival", "", "").isPresent());
        assertTrue(SignLineParser.parse("[Enchant]", "any", "efficiency:3", "200").isPresent());
        assertTrue(SignLineParser.parse("[Enchant]", "any", "no_level", "200").isEmpty());
        assertTrue(SignLineParser.parse("[Mail]", "", "", "").isPresent());
        assertTrue(SignLineParser.parse("[Spawnmob]", "2", "zombie", "100").isPresent());
        assertTrue(SignLineParser.parse("[Disposal]", "", "", "").isPresent());
        assertTrue(SignLineParser.parse("[Balance]", "", "", "").isPresent());
        assertTrue(SignLineParser.parse("[Free]", "stone", "", "").isPresent());
    }
}
