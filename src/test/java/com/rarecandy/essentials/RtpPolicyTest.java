package com.rarecandy.essentials;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.service.RtpService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RtpPolicyTest {

    @Test
    void picksCoordinatesInsideConfiguredRadiusBand() {
        RtpService.CandidateCoord edgeMin = RtpService.pickRandomCoord(100.0, -50.0, 200, 1000, 0.0, 0.0);
        assertEquals(300, edgeMin.x());
        assertEquals(-50, edgeMin.z());

        RtpService.CandidateCoord edgeMax = RtpService.pickRandomCoord(100.0, -50.0, 200, 1000, Math.PI / 2.0, 1.0);
        assertEquals(100, edgeMax.x());
        assertEquals(950, edgeMax.z());
    }

    @Test
    void clampsCoordinatesInsideWorldBorderWithMargin() {
        RtpService.CandidateCoord clamped = RtpService.clampToBorder(5000, -5000, 0.0, 0.0, 2000.0, 16);
        assertEquals(984, clamped.x());
        assertEquals(-984, clamped.z());

        RtpService.CandidateCoord inside = RtpService.clampToBorder(120, -40, 0.0, 0.0, 2000.0, 16);
        assertEquals(120, inside.x());
        assertEquals(-40, inside.z());
    }

    @Test
    void enforcesWorldAllowlistAndBiomeDenylist() {
        assertTrue(RtpService.isWorldAllowed("Minecraft:Overworld", EssentialsConfig.DEFAULT_RTP_ALLOWED_WORLDS, false));
        assertFalse(RtpService.isWorldAllowed("minecraft:the_nether", EssentialsConfig.DEFAULT_RTP_ALLOWED_WORLDS, false));
        assertTrue(RtpService.isWorldAllowed("minecraft:the_nether", EssentialsConfig.DEFAULT_RTP_ALLOWED_WORLDS, true));

        assertTrue(RtpService.isBiomeBlocked("minecraft:deep_ocean", EssentialsConfig.DEFAULT_RTP_BLOCKED_BIOMES));
        assertFalse(RtpService.isBiomeBlocked("minecraft:plains", EssentialsConfig.DEFAULT_RTP_BLOCKED_BIOMES));
        assertFalse(RtpService.isBiomeBlocked("minecraft:ocean", List.of()));
    }

    @Test
    void parsesRtpCostSafely() {
        assertEquals(BigDecimal.ZERO, RtpService.parseRtpCost("0"));
        assertEquals(BigDecimal.ZERO, RtpService.parseRtpCost("-50"));
        assertEquals(BigDecimal.ZERO, RtpService.parseRtpCost("invalid"));
        assertEquals(new BigDecimal("250.50"), RtpService.parseRtpCost("250.50"));
    }
}
