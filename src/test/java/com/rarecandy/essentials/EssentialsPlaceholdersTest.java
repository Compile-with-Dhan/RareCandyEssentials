package com.rarecandy.essentials;

import com.rarecandy.essentials.placeholder.EssentialsPlaceholders;
import com.rarecandy.essentials.service.AfkService;
import com.rarecandy.essentials.service.MailService;
import com.rarecandy.essentials.service.WarpService;
import com.rarecandy.essentials.storage.StoredLocation;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EssentialsPlaceholdersTest {

    @Test
    void handlesNullPlayerAndServerPlaceholdersSafely() {
        WarpService.clearAll();
        WarpService.putLocal("spawn", new StoredLocation("minecraft:overworld", 0.5, 64.0, 0.5, 0.0f, 0.0f));
        assertEquals("1", EssentialsPlaceholders.resolve(null, "warps_count"));
        assertEquals("0", EssentialsPlaceholders.resolve(null, "online_visible"));
        assertEquals("", EssentialsPlaceholders.resolve(null, "nick"));
        assertEquals("", EssentialsPlaceholders.resolve(null, "afk"));
        assertEquals("", EssentialsPlaceholders.resolve(null, "mail_unread"));
        assertNull(EssentialsPlaceholders.resolve(null, "nonexistent_key"));
        assertNull(EssentialsPlaceholders.resolve(null, ""));
        WarpService.clearAll();
    }

    @Test
    void verifiesKnownKeysAndCachedMailAfkState() {
        assertTrue(EssentialsPlaceholders.isKnownPlayerKey("nick"));
        assertTrue(EssentialsPlaceholders.isKnownPlayerKey("nick_stripped"));
        assertTrue(EssentialsPlaceholders.isKnownPlayerKey("homes_used"));
        assertTrue(EssentialsPlaceholders.isKnownPlayerKey("homes_max"));
        assertTrue(EssentialsPlaceholders.isKnownPlayerKey("afk_tag"));
        assertTrue(EssentialsPlaceholders.isKnownPlayerKey("playtime"));
        assertTrue(EssentialsPlaceholders.isKnownPlayerKey("playtime_hours"));
        assertTrue(EssentialsPlaceholders.isKnownPlayerKey("mail_unread"));
        assertTrue(EssentialsPlaceholders.isKnownPlayerKey("bal_formatted"));
        assertTrue(EssentialsPlaceholders.isKnownPlayerKey("jail"));
        assertTrue(EssentialsPlaceholders.isKnownPlayerKey("muted"));
        assertTrue(EssentialsPlaceholders.isKnownPlayerKey("god"));
        assertTrue(EssentialsPlaceholders.isKnownPlayerKey("fly"));
        assertFalse(EssentialsPlaceholders.isKnownPlayerKey("unknown_key"));

        UUID id = UUID.randomUUID();
        MailService.setCachedUnreadCount(id, 4);
        assertEquals(4, MailService.getCachedUnreadCount(id));
        MailService.unloadPlayer(id);
        assertEquals(0, MailService.getCachedUnreadCount(id));

        AfkService.setAfk(id, true, "brb", 1000L);
        assertTrue(AfkService.isAfk(id));
        AfkService.clearAll();
    }
}
