package com.rarecandy.essentials;

import com.rarecandy.essentials.kits.KitCategory;
import com.rarecandy.essentials.kits.KitClaimState;
import com.rarecandy.essentials.kits.KitConfigStore;
import com.rarecandy.essentials.kits.KitDefinition;
import com.rarecandy.essentials.kits.KitItemSerializer;
import com.rarecandy.essentials.service.KitService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CategorizedKitsTest {

    @Test
    void loadsCategoriesAndBundledStarterKits(@TempDir Path tempDir) {
        KitConfigStore.LoadedData loaded = KitConfigStore.loadAll(tempDir, Map.of());
        assertTrue(loaded.settings().enabled());
        assertTrue(loaded.categories().containsKey("starter"));
        assertTrue(loaded.categories().containsKey("rank"));
        assertTrue(loaded.categories().containsKey("gym"));
        assertTrue(loaded.categories().containsKey("event"));
        assertTrue(loaded.kits().containsKey("starter"));
        assertTrue(loaded.kits().containsKey("rank_vip"));
        assertTrue(loaded.kits().containsKey("gym_badge_1"));
        assertTrue(Files.exists(KitConfigStore.resolveConfigFile(tempDir)));
        assertTrue(Files.exists(KitConfigStore.resolveKitFile(tempDir, "starter")));
    }

    @Test
    void shorthandParserAcceptsValidEntriesAndRejectsInvalidOnes() {
        Optional<KitItemSerializer.ShorthandItem> ultra = KitItemSerializer.parseShorthand("pixelmon:ultra_ball x16");
        assertTrue(ultra.isPresent());
        assertEquals("pixelmon:ultra_ball", ultra.get().itemId());
        assertEquals(16, ultra.get().count());

        Optional<KitItemSerializer.ShorthandItem> implicit = KitItemSerializer.parseShorthand("minecraft:diamond");
        assertTrue(implicit.isPresent());
        assertEquals("minecraft:diamond", implicit.get().itemId());
        assertEquals(1, implicit.get().count());

        Optional<KitItemSerializer.ShorthandItem> bare = KitItemSerializer.parseShorthand("cooked_beef x8");
        assertTrue(bare.isPresent());
        assertEquals("minecraft:cooked_beef", bare.get().itemId());
        assertEquals(8, bare.get().count());

        assertTrue(KitItemSerializer.parseShorthand("minecraft:diamond x0").isEmpty());
        assertTrue(KitItemSerializer.parseShorthand("minecraft:diamond x-3").isEmpty());
        assertTrue(KitItemSerializer.parseShorthand("minecraft:diamond x99999").isEmpty());
        assertTrue(KitItemSerializer.parseShorthand("minecraft:diamond 16").isEmpty());
        assertTrue(KitItemSerializer.parseShorthand("{id:\"minecraft:stone\",count:1}").isEmpty());
        assertTrue(KitItemSerializer.parseShorthand("").isEmpty());
        assertTrue(KitItemSerializer.isSnbtEntry("{id:\"minecraft:stone\",count:1}"));
    }

    @Test
    void evaluatesClaimStatesCorrectly() {
        UUID uuid = UUID.randomUUID();
        long now = 1_000_000L;

        KitDefinition cdKit = new KitDefinition(
                "daily", "&aDaily", "starter", "minecraft:chest", 1, List.of(),
                "rarecandyessentials.kit.daily", 3600L, false, false,
                BigDecimal.ZERO, "dollars", true, false, List.of(), List.of(), List.of(), "Console", now
        );
        KitClaimState.Evaluation avail = KitService.evaluateClaimState(cdKit, null, now, true, false, false, false, BigDecimal.ZERO);
        assertEquals(KitClaimState.AVAILABLE, avail.state());

        EssentialsDatabase.KitClaimRow recent = new EssentialsDatabase.KitClaimRow(uuid, "daily", now - 1000L, 1);
        KitClaimState.Evaluation onCd = KitService.evaluateClaimState(cdKit, recent, now, true, false, false, false, BigDecimal.ZERO);
        assertEquals(KitClaimState.ON_COOLDOWN, onCd.state());
        assertEquals(3599L, onCd.remainingSeconds());

        KitClaimState.Evaluation afterCd = KitService.evaluateClaimState(cdKit, recent, now + 3_600_000L, true, false, false, false, BigDecimal.ZERO);
        assertEquals(KitClaimState.AVAILABLE, afterCd.state());

        KitDefinition oneTime = cdKit.withOneTime(true);
        assertEquals(KitClaimState.ONE_TIME_CLAIMED,
                KitService.evaluateClaimState(oneTime, recent, now + 9_999_999L, true, false, false, false, BigDecimal.ZERO).state());
        assertEquals(KitClaimState.AVAILABLE,
                KitService.evaluateClaimState(oneTime, null, now, true, false, false, false, BigDecimal.ZERO).state());

        assertEquals(KitClaimState.LOCKED_PERMISSION,
                KitService.evaluateClaimState(cdKit, null, now, false, false, false, false, BigDecimal.ZERO).state());

        KitDefinition paidKit = cdKit.withCost(new BigDecimal("500"), "dollars");
        assertEquals(KitClaimState.INSUFFICIENT_FUNDS,
                KitService.evaluateClaimState(paidKit, null, now, true, false, false, false, new BigDecimal("499.99")).state());
        assertEquals(KitClaimState.AVAILABLE,
                KitService.evaluateClaimState(paidKit, null, now, true, false, false, false, new BigDecimal("500")).state());
        assertEquals(KitClaimState.AVAILABLE,
                KitService.evaluateClaimState(paidKit, null, now, true, false, false, true, BigDecimal.ZERO).state());
    }

    @Test
    void sortsByDisplayOrderAndSubstitutesCommandPlaceholders() {
        KitDefinition second = new KitDefinition(
                "z_kit", "Z", "starter", "minecraft:chest", 20, List.of(), "", 0, false, false,
                BigDecimal.ZERO, "dollars", true, false, List.of(), List.of(), List.of(), "Console", 0
        );
        KitDefinition first = new KitDefinition(
                "a_kit", "A", "starter", "minecraft:chest", 5, List.of(), "", 0, false, false,
                BigDecimal.ZERO, "dollars", true, false, List.of(), List.of(), List.of(), "Console", 0
        );
        KitService.applyLoadedData(new KitConfigStore.LoadedData(
                KitConfigStore.Settings.defaults(),
                Map.of("starter", new KitCategory("starter", "Starter", "minecraft:chest", 1, List.of(), "", false)),
                Map.of("z_kit", second, "a_kit", first)
        ));
        List<KitDefinition> ordered = KitService.listDefinitionsInCategory("starter", null);
        assertEquals(List.of("a_kit", "z_kit"), ordered.stream().map(KitDefinition::id).toList());

        UUID uuid = UUID.fromString("12345678-1234-1234-1234-1234567890ab");
        String rendered = KitItemSerializer.formatCommand("/eco give {player} 500 {kit} {uuid}", "Alice", uuid, "rank_vip");
        assertEquals("eco give Alice 500 rank_vip 12345678-1234-1234-1234-1234567890ab", rendered);
        KitService.clearAll();
    }

    @Test
    void migratesLegacyDbKitsWhenNoTomlFileExists(@TempDir Path tempDir) {
        EssentialsDatabase.KitRow legacy = new EssentialsDatabase.KitRow(
                "legacy_pack",
                7200L,
                true,
                false,
                "[{id:\"minecraft:stone\",count:1},{id:\"minecraft:torch\",count:8}]",
                "Admin",
                12345L
        );
        KitConfigStore.LoadedData loaded = KitConfigStore.loadAll(tempDir, Map.of("legacy_pack", legacy));
        assertTrue(loaded.kits().containsKey("legacy_pack"));
        KitDefinition def = loaded.kits().get("legacy_pack");
        assertEquals("starter", def.category());
        assertEquals(7200L, def.cooldownSeconds());
        assertTrue(def.oneTime());
        assertEquals(2, def.itemsRaw().size());
        assertTrue(Files.exists(KitConfigStore.resolveKitFile(tempDir, "legacy_pack")));
    }

    @Test
    void preservesCommentsWhenAddingAndDeletingCategory(@TempDir Path tempDir) throws Exception {
        KitConfigStore.loadAll(tempDir, Map.of());
        Path file = KitConfigStore.resolveConfigFile(tempDir);
        assertTrue(KitConfigStore.addOrUpdateCategory(tempDir, new KitCategory(
                "donator", "&dDonator Kits", "minecraft:diamond", 5, List.of("&7Supporter packs."), "", false
        )));
        String afterAdd = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(afterAdd.contains("# Categorized kit system settings."));
        assertTrue(afterAdd.contains("donator"));

        assertTrue(KitConfigStore.deleteCategory(tempDir, "donator"));
        String afterDelete = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(afterDelete.contains("# Categorized kit system settings."));
        assertFalse(afterDelete.contains("[categories.donator]"));
    }
}
