package com.rarecandy.essentials;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.WorthConfig;
import com.rarecandy.essentials.service.EconomyService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EconomyAndWorthPolicyTest {

    @Test
    void parsesAmountsWithShorthandAndRejectsInvalid() {
        assertEquals(0, new BigDecimal("500").compareTo(EconomyService.parseAmount("500").orElseThrow()));
        assertEquals(0, new BigDecimal("1500").compareTo(EconomyService.parseAmount("1.5k").orElseThrow()));
        assertEquals(0, new BigDecimal("2000000").compareTo(EconomyService.parseAmount("2M").orElseThrow()));
        assertEquals(0, new BigDecimal("1000000000").compareTo(EconomyService.parseAmount("1b").orElseThrow()));
        assertEquals(0, new BigDecimal("12.34").compareTo(EconomyService.parseAmount("12.34").orElseThrow()));

        assertTrue(EconomyService.parseAmount("0").isEmpty());
        assertTrue(EconomyService.parseAmount("-10").isEmpty());
        assertTrue(EconomyService.parseAmount("abc").isEmpty());
        assertTrue(EconomyService.parseAmount("1.234").isEmpty());
        assertTrue(EconomyService.parseAmount("k").isEmpty());

        assertTrue(EconomyService.isWithinPayBounds(new BigDecimal("100"), new BigDecimal("1"), new BigDecimal("1000")));
        assertFalse(EconomyService.isWithinPayBounds(new BigDecimal("0.5"), new BigDecimal("1"), new BigDecimal("1000")));
        assertTrue(EconomyService.needsPayConfirmation(true, new BigDecimal("10000"), new BigDecimal("10000")));
        assertFalse(EconomyService.needsPayConfirmation(false, new BigDecimal("50000"), new BigDecimal("10000")));
    }

    @Test
    void buildsSortedBaltopSnapshotAndExcludesZeros() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        EconomyService.BaltopSnapshot snap = EconomyService.buildBaltopSnapshot(
                "dollars",
                Map.of(a, "Alice", b, "Bob", c, "Charlie"),
                Map.of(a, new BigDecimal("100"), b, new BigDecimal("500"), c, BigDecimal.ZERO),
                true,
                1000L
        );
        assertEquals(2, snap.entries().size());
        assertEquals("Bob", snap.entries().get(0).name());
        assertEquals(1, snap.entries().get(0).rank());
        assertEquals("Alice", snap.entries().get(1).name());
        assertEquals(2, snap.entries().get(1).rank());
        assertEquals(0, new BigDecimal("600").compareTo(snap.totalWealth()));
    }

    @Test
    void worthConfigSupportsSetRemoveAndCorruptBackup(@TempDir Path tempDir) throws Exception {
        WorthConfig.WorthSnapshot initial = WorthConfig.load(tempDir);
        assertTrue(initial.lookup("diamond").isPresent());

        WorthConfig.WorthSnapshot updated = initial.withPrice("emerald", new BigDecimal("250"));
        assertTrue(WorthConfig.save(tempDir, updated));
        assertEquals(0, new BigDecimal("250").compareTo(WorthConfig.load(tempDir).lookup("minecraft:emerald").orElseThrow()));

        WorthConfig.WorthSnapshot removed = updated.withPrice("emerald", BigDecimal.ZERO);
        assertTrue(WorthConfig.save(tempDir, removed));
        assertTrue(WorthConfig.load(tempDir).lookup("emerald").isEmpty());

        Path file = WorthConfig.resolveWorthFile(tempDir);
        Files.writeString(file, "[worth_prices\nbad = = toml", StandardCharsets.UTF_8);
        WorthConfig.WorthSnapshot recovered = WorthConfig.load(tempDir);
        assertTrue(recovered.lookup("diamond").isPresent());
        try (Stream<Path> files = Files.list(EssentialsConfig.resolveBackupsDir(tempDir))) {
            List<String> names = files.map(p -> p.getFileName().toString()).toList();
            assertTrue(names.stream().anyMatch(n -> n.startsWith("economy.toml.corrupt-") && n.endsWith(".bak")));
        }

        assertEquals("home", EconomyService.normalizeCostCommand("/rarecandyessentials:home base"));
    }
}
