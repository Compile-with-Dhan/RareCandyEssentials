package com.rarecandy.essentials;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.service.IgnoreService;
import com.rarecandy.essentials.service.MailService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MailAndSocialDatabaseTest {

    @Test
    void sqliteSocialIgnoresAndMailRoundTrip(@TempDir Path tempDir) {
        try {
            EssentialsConfig.load(tempDir);
            DatabaseManager.initStandalone(tempDir);
            assertTrue(EssentialsDatabase.init());

            UUID alice = UUID.randomUUID();
            UUID bob = UUID.randomUUID();

            EssentialsDatabase.SocialProfile profile = new EssentialsDatabase.SocialProfile(
                    alice, "&bAlice", true, true, 12345L
            );
            assertTrue(EssentialsDatabase.saveSocialProfileSync(profile));
            Optional<EssentialsDatabase.SocialProfile> loaded = EssentialsDatabase.loadSocialProfileSync(alice);
            assertTrue(loaded.isPresent());
            assertEquals("&bAlice", loaded.get().nickname());
            assertTrue(loaded.get().msgToggle());
            assertTrue(loaded.get().socialSpy());

            assertTrue(EssentialsDatabase.addIgnoreSync(alice, bob, 2000L));
            Set<UUID> ignores = EssentialsDatabase.loadIgnoresSync(alice);
            assertTrue(ignores.contains(bob));
            assertTrue(EssentialsDatabase.removeIgnoreSync(alice, bob));
            assertTrue(EssentialsDatabase.loadIgnoresSync(alice).isEmpty());

            IgnoreService.putLocal(alice, bob, true);
            assertEquals(MailService.SendStatus.IGNORED,
                    MailService.sendMailSync(alice, bob, "Bob", "Hello", false));
            assertEquals(MailService.SendStatus.SENT,
                    MailService.sendMailSync(alice, bob, "Bob", "Staff notice", true));
            IgnoreService.putLocal(alice, bob, false);

            assertEquals(1, EssentialsDatabase.countUnreadMailSync(alice));
            assertEquals(MailService.SendStatus.TOO_LONG,
                    MailService.sendMailSync(alice, bob, "Bob", "x".repeat(300), false));

            List<EssentialsDatabase.MailRecord> inbox = EssentialsDatabase.loadMailSync(alice);
            assertEquals(1, inbox.size());
            assertEquals("Staff notice", inbox.get(0).message());
            assertFalse(inbox.get(0).readAtMs() > 0L);

            EssentialsDatabase.markMailReadSync(alice, 5000L);
            assertEquals(0, EssentialsDatabase.countUnreadMailSync(alice));

            assertEquals(1, EssentialsDatabase.clearMailSync(alice));
            assertEquals(0, EssentialsDatabase.countMailSync(alice));

            EssentialsConfig.ConfigSnapshot tight = EssentialsConfig.get();
            for (int i = 0; i < tight.mailMaxInboxPerPlayer(); i++) {
                assertEquals(MailService.SendStatus.SENT,
                        MailService.sendMailSync(alice, bob, "Bob", "msg " + i, false));
            }
            assertEquals(MailService.SendStatus.INBOX_FULL,
                    MailService.sendMailSync(alice, bob, "Bob", "overflow", false));
        } finally {
            IgnoreService.clearAll();
            EssentialsDatabase.resetState();
            DatabaseManager.close();
        }
    }
}
