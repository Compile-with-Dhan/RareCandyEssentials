package com.rarecandy.essentials;

import com.rarecandy.essentials.util.PlayerLookupService;
import com.rarecandy.essentials.util.PlayerLookupService.LookupResult;
import com.rarecandy.essentials.util.PlayerLookupService.PlayerEntry;
import com.rarecandy.essentials.util.PlayerLookupService.Status;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerLookupServiceTest {

    private static final UUID U_ASH = UUID.randomUUID();
    private static final UUID U_DHAN = UUID.randomUUID();
    private static final UUID U_ALEX = UUID.randomUUID();
    private static final UUID U_ALEXIS = UUID.randomUUID();

    private static final List<PlayerEntry> ONLINE = List.of(
            new PlayerEntry(U_ASH, "AshKetchum")
    );

    private static final List<PlayerEntry> OFFLINE = List.of(
            new PlayerEntry(U_DHAN, "Dhanraj123"),
            new PlayerEntry(U_ALEX, "AlexOne"),
            new PlayerEntry(U_ALEXIS, "AlexisTwo")
    );

    @Test
    void exactAndFuzzyOnlineResolution() {
        LookupResult exact = PlayerLookupService.resolve("ashketchum", ONLINE, OFFLINE);
        assertEquals(Status.EXACT_ONLINE, exact.status());
        assertEquals(U_ASH, exact.uuid());
        assertTrue(exact.isOnline());

        LookupResult fuzzy = PlayerLookupService.resolve("Ash", ONLINE, OFFLINE);
        assertEquals(Status.FUZZY_ONLINE, fuzzy.status());
        assertEquals("AshKetchum", fuzzy.name());
    }

    @Test
    void exactAndFuzzyOfflineResolution() {
        LookupResult exact = PlayerLookupService.resolve("dhanraj123", ONLINE, OFFLINE);
        assertEquals(Status.EXACT_OFFLINE, exact.status());
        assertEquals(U_DHAN, exact.uuid());
        assertTrue(exact.isOffline());

        LookupResult fuzzy = PlayerLookupService.resolve("Dhanraj", ONLINE, OFFLINE);
        assertEquals(Status.FUZZY_OFFLINE, fuzzy.status());
        assertEquals("Dhanraj123", fuzzy.name());
        assertEquals(U_DHAN, fuzzy.uuid());
    }

    @Test
    void ambiguousPrefixListsCandidates() {
        LookupResult amb = PlayerLookupService.resolve("Alex", ONLINE, OFFLINE);
        assertEquals(Status.AMBIGUOUS, amb.status());
        assertTrue(amb.isAmbiguous());
        assertFalse(amb.isFound());
        assertEquals(List.of("AlexOne", "AlexisTwo"), amb.ambiguousMatches());
    }

    @Test
    void neverJoinedReturnsNeverJoinedStatus() {
        LookupResult missing = PlayerLookupService.resolve("TotallyFakePlayer999", ONLINE, OFFLINE);
        assertEquals(Status.NEVER_JOINED, missing.status());
        assertTrue(missing.isNeverJoined());
        assertFalse(missing.isFound());
    }
}
