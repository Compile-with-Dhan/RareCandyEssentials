package com.rarecandy.essentials;

import com.rarecandy.essentials.service.DiagnosticsAndWorldService;
import com.rarecandy.essentials.service.WorldTimeWeatherService;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldTimeWeatherPolicyTest {

    @Test
    void parsesNamedAndNumericTimes() {
        assertEquals(1000L, WorldTimeWeatherService.parseTimeTicks("day").orElse(-1L));
        assertEquals(6000L, WorldTimeWeatherService.parseTimeTicks("noon").orElse(-1L));
        assertEquals(12000L, WorldTimeWeatherService.parseTimeTicks("sunset").orElse(-1L));
        assertEquals(13000L, WorldTimeWeatherService.parseTimeTicks("night").orElse(-1L));
        assertEquals(18000L, WorldTimeWeatherService.parseTimeTicks("midnight").orElse(-1L));
        assertEquals(23000L, WorldTimeWeatherService.parseTimeTicks("sunrise").orElse(-1L));
        assertEquals(4200L, WorldTimeWeatherService.parseTimeTicks("4200").orElse(-1L));
        assertTrue(WorldTimeWeatherService.parseTimeTicks("-5").isEmpty());
        assertTrue(WorldTimeWeatherService.parseTimeTicks("invalid").isEmpty());
    }

    @Test
    void parsesFixedAndRelativePersonalTime() {
        Optional<WorldTimeWeatherService.PersonalTimeState> fixed = WorldTimeWeatherService.parsePersonalTime("@noon");
        assertTrue(fixed.isPresent());
        assertTrue(fixed.get().fixed());
        assertEquals(6000L, fixed.get().ticks());
        assertEquals(6000L, WorldTimeWeatherService.computeEffectivePersonalTime(15000L, fixed.get()));

        Optional<WorldTimeWeatherService.PersonalTimeState> rel = WorldTimeWeatherService.parsePersonalTime("1000");
        assertTrue(rel.isPresent());
        assertFalse(rel.get().fixed());
        assertEquals(2000L, WorldTimeWeatherService.computeEffectivePersonalTime(1000L, rel.get()));
        assertEquals(1000L, WorldTimeWeatherService.computeEffectivePersonalTime(24000L, rel.get()));
    }

    @Test
    void normalizesWeatherAndComputesTpsMspt() {
        assertEquals(WorldTimeWeatherService.WeatherType.CLEAR, WorldTimeWeatherService.parseWeather("sun").orElse(null));
        assertEquals(WorldTimeWeatherService.WeatherType.RAIN, WorldTimeWeatherService.parseWeather("rain").orElse(null));
        assertEquals(WorldTimeWeatherService.WeatherType.THUNDER, WorldTimeWeatherService.parseWeather("storm").orElse(null));
        assertTrue(WorldTimeWeatherService.parseWeather("fog").isEmpty());

        assertEquals(20.0, DiagnosticsAndWorldService.computeTps(25_000_000L), 0.001);
        assertEquals(25.0, DiagnosticsAndWorldService.computeMspt(25_000_000L), 0.001);
        assertEquals(10.0, DiagnosticsAndWorldService.computeTps(100_000_000L), 0.001);
        assertEquals(20.0, DiagnosticsAndWorldService.computeTps(0L), 0.001);
    }
}
