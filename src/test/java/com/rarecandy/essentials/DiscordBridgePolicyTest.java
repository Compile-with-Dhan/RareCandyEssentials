package com.rarecandy.essentials;

import com.rarecandy.essentials.config.DiscordConfig;
import com.rarecandy.essentials.discord.DiscordBridgeService;
import com.rarecandy.essentials.discord.DiscordSanitizer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiscordBridgePolicyTest {

    @Test
    void closeCodeClassificationDistinguishesFatalFromRecoverable() {
        assertTrue(DiscordSanitizer.isNonRecoverableCloseCode(4004));
        assertTrue(DiscordSanitizer.isNonRecoverableCloseCode(4010));
        assertTrue(DiscordSanitizer.isNonRecoverableCloseCode(4013));
        assertTrue(DiscordSanitizer.isNonRecoverableCloseCode(4014));
        assertFalse(DiscordSanitizer.isNonRecoverableCloseCode(1000));
        assertFalse(DiscordSanitizer.isNonRecoverableCloseCode(1006));
        assertFalse(DiscordSanitizer.isNonRecoverableCloseCode(4000));
        assertTrue(DiscordSanitizer.describeCloseCode(4014).contains("Message Content Intent"));
    }

    @Test
    void sanitizationStripsColorsAndNeutralizesMentions() {
        String raw = "&aHello @everyone and @HERE from &bSteve!";
        String clean = DiscordSanitizer.sanitizeMcToDiscord(raw, true);
        assertFalse(clean.contains("&a"));
        assertFalse(clean.contains("&b"));
        assertFalse(clean.toLowerCase().contains("@everyone"));
        assertFalse(clean.toLowerCase().contains("@here"));
        assertTrue(clean.contains("Hello"));
        assertTrue(clean.contains("Steve!"));
    }

    @Test
    void consoleRedactionStripsAnsiAndSecrets() {
        String line = "\u001B[32mToken=secret_tok_123\u001B[0m url=https://discord.com/api/webhooks/1/abc";
        String redacted = DiscordSanitizer.redactSecrets(
                line,
                "secret_tok_123",
                "https://discord.com/api/webhooks/1/abc"
        );
        assertFalse(redacted.contains("\u001B"));
        assertFalse(redacted.contains("secret_tok_123"));
        assertFalse(redacted.contains("webhooks/1/abc"));
        assertTrue(redacted.contains("[REDACTED_TOKEN]"));
        assertTrue(redacted.contains("[REDACTED_WEBHOOK]"));
    }

    @Test
    void consoleRoleAuthorizationAndFilterPatterns() {
        assertTrue(DiscordSanitizer.hasAnyAuthorizedRole(List.of("111", "222"), List.of("222", "333")));
        assertFalse(DiscordSanitizer.hasAnyAuthorizedRole(List.of("111"), List.of("222", "333")));
        assertFalse(DiscordSanitizer.hasAnyAuthorizedRole(List.of(), List.of("222")));
        assertTrue(DiscordSanitizer.matchesAnyFilterPattern("Server Can't keep up! Running 2000ms behind", DiscordConfig.DEFAULT_CONSOLE_FILTER_PATTERNS));
        assertFalse(DiscordSanitizer.matchesAnyFilterPattern("Player joined the game", DiscordConfig.DEFAULT_CONSOLE_FILTER_PATTERNS));
    }

    @Test
    void messageChunkingRespectsMaxLength() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 60; i++) {
            sb.append("Line ").append(i).append(" payload data content example\n");
        }
        List<String> chunks = DiscordSanitizer.chunkMessage(sb.toString(), 400);
        assertTrue(chunks.size() > 1);
        for (String chunk : chunks) {
            assertTrue(chunk.length() <= 400);
        }
    }

    @Test
    void linkCodesAreConsumeOnceAndExpire() {
        DiscordBridgeService.clearAll();
        UUID uuid = UUID.randomUUID();
        long now = 10_000L;
        String code = DiscordBridgeService.createLinkCode(uuid, "Alice", now);
        assertEquals(6, code.length());
        Optional<DiscordBridgeService.PendingLink> first = DiscordBridgeService.consumeLinkCode(code.toLowerCase(), now + 1000L);
        assertTrue(first.isPresent());
        assertEquals(uuid, first.get().uuid());
        assertTrue(DiscordBridgeService.consumeLinkCode(code, now + 1000L).isEmpty());

        String expiring = DiscordBridgeService.createLinkCode(uuid, "Alice", now);
        assertTrue(DiscordBridgeService.consumeLinkCode(expiring, now + 10_000_000L).isEmpty());
        DiscordBridgeService.clearAll();
    }

    @Test
    void corruptDiscordConfigCreatesBackupAndRecoversDefaults(@TempDir Path tempDir) throws Exception {
        Path file = DiscordConfig.resolveDiscordFile(tempDir);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "{ broken json !!!", StandardCharsets.UTF_8);

        DiscordConfig.DiscordSnapshot snap = DiscordConfig.load(tempDir);
        assertFalse(snap.enabled());
        assertFalse(snap.isTokenConfigured());
        assertFalse(snap.isConnectable());
        assertTrue(snap.sanitizeEveryoneHereMentions());

        long backups = Files.list(file.getParent())
                .filter(p -> p.getFileName().toString().startsWith("discord-corrupt-"))
                .count();
        assertEquals(1L, backups);
    }

    @Test
    void placeholderTokensAreRejected() {
        assertTrue(DiscordConfig.isPlaceholderToken(""));
        assertTrue(DiscordConfig.isPlaceholderToken("YOUR_BOT_TOKEN"));
        assertTrue(DiscordConfig.isPlaceholderToken("CHANGE_ME"));
        assertFalse(DiscordConfig.isPlaceholderToken("MTIzNDU2Nzg5MDEyMzQ1Njc4OQ.abc.xyz"));
    }
}
