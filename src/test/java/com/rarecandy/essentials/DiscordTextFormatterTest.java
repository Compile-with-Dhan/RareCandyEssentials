package com.rarecandy.essentials;

import com.rarecandy.essentials.config.DiscordConfig;
import com.rarecandy.essentials.discord.DiscordTextFormatter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiscordTextFormatterTest {

    @Test
    void stripsFormattingCodesWhilePreservingBrackets() {
        String raw = "&c&l[Owner] &#FF5500\u00A7x\u00A7a\u00A7b\u00A7c\u00A7d\u00A7e\u00A7f\u00A7b[VIP]  ";
        assertEquals("[Owner] [VIP]", DiscordTextFormatter.stripMinecraftFormatting(raw));
    }

    @Test
    void formatsOutboundBotAndStaffMessagesWithoutExtraSpaces() {
        String withPrefix = DiscordTextFormatter.formatOutboundText(
                "**{prefix}{displayname}{suffix}**: {message}",
                "&c&l[Owner] ",
                " &7[OG]",
                "owner",
                "Dhanraj123",
                "&aDhanraj",
                "hello world"
        );
        assertEquals("**[Owner] Dhanraj [OG]**: hello world", withPrefix);

        String noPrefixSuffix = DiscordTextFormatter.formatOutboundText(
                "**{prefix}{displayname}{suffix}**: {message}",
                "",
                "",
                "default",
                "Dhanraj123",
                "Dhanraj123",
                "hi"
        );
        assertEquals("**Dhanraj123**: hi", noPrefixSuffix);

        String staff = DiscordTextFormatter.formatOutboundText(
                "**[Staff] {prefix}{displayname}{suffix}**: {message}",
                "&9[Mod] ",
                "",
                "mod",
                "Alice",
                "Alice",
                "checking ticket"
        );
        assertEquals("**[Staff] [Mod] Alice**: checking ticket", staff);
    }

    @Test
    void webhookUsernameClampsTo80AndSanitizesForbiddenWords() {
        String forbidden = DiscordTextFormatter.formatWebhookUsername(
                "{prefix}{displayname}{suffix}",
                "[Discord] ",
                " Clyde",
                "admin",
                "Steve",
                "Steve```"
        );
        assertFalse(forbidden.toLowerCase().contains("discord"));
        assertFalse(forbidden.toLowerCase().contains("clyde"));
        assertFalse(forbidden.contains("```"));
        assertTrue(forbidden.length() <= 80 && !forbidden.isBlank());

        String longName = DiscordTextFormatter.formatWebhookUsername(
                "{prefix}{displayname}",
                "[SuperLongServerOwnerPrefixTitleForTestingPurpose] ",
                "",
                "owner",
                "VeryLongMinecraftUsername1234567890",
                "VeryLongMinecraftUsername1234567890"
        );
        assertTrue(longName.length() <= 80);

        String fallback = DiscordTextFormatter.formatWebhookUsername("{prefix}", "&c&l", "", "default", "Steve", "Steve");
        assertEquals("Steve", fallback);
    }

    @Test
    void guildNicknameClampsStrictlyTo32Chars() {
        String nick = DiscordTextFormatter.formatDiscordNickname(
                "{prefix}{displayname}{suffix}",
                "&c&l[Champion] ",
                " &e[Star]",
                "vip",
                "VeryLongTrainerUsername",
                "&bVeryLongTrainerUsername"
        );
        assertTrue(nick.length() <= 32);
        assertFalse(nick.contains("&"));
        assertTrue(nick.startsWith("[Champion]"));
    }

    @Test
    void discordTomlAutoMergesNewFormatKeysWithoutWipingSecrets(@TempDir Path tempDir) throws Exception {
        Path file = DiscordConfig.resolveDiscordFile(tempDir);
        Files.createDirectories(file.getParent());
        String existing = "[connection]\n"
                + "enabled = true\n"
                + "bot_token = \"MTIzNDU2Nzg5.keep.token\"\n"
                + "guild_id = \"999\"\n\n"
                + "[channels]\n"
                + "chat_channel_id = \"100\"\n";
        Files.writeString(file, existing, StandardCharsets.UTF_8);

        DiscordConfig.DiscordSnapshot snap = DiscordConfig.load(tempDir);
        assertEquals("MTIzNDU2Nzg5.keep.token", snap.botToken());
        assertEquals("999", snap.guildId());
        assertEquals("100", snap.chatChannelId());
        assertEquals("{rank}{displayname}: {message}", snap.mcToDiscordBotFormat());
        assertEquals("{rank}{displayname}", snap.mcToDiscordWebhookNameFormat());
        assertEquals("{rank}{displayname}: {message}", snap.mcToDiscordStaffFormat());
    }

    @Test
    void logDiscordChatToConsoleDefaultsTrueAndAutoMerges(@TempDir Path tempDir) throws Exception {
        assertTrue(DiscordConfig.DiscordSnapshot.defaults().logDiscordChatToConsole());

        Path file = DiscordConfig.resolveDiscordFile(tempDir);
        Files.createDirectories(file.getParent());
        String existing = "[connection]\n"
                + "enabled = true\n"
                + "bot_token = \"SECRET_TOKEN_KEEP\"\n"
                + "guild_id = \"111222\"\n\n"
                + "[channels]\n"
                + "chat_channel_id = \"333444\"\n"
                + "staff_chat_channel_id = \"555666\"\n\n"
                + "[chat_and_commands]\n"
                + "relay_chat_discord_to_mc = true\n";
        Files.writeString(file, existing, StandardCharsets.UTF_8);

        DiscordConfig.DiscordSnapshot snap = DiscordConfig.load(tempDir);
        assertTrue(snap.logDiscordChatToConsole());
        assertEquals("SECRET_TOKEN_KEEP", snap.botToken());
        assertEquals("111222", snap.guildId());
        assertEquals("333444", snap.chatChannelId());
        assertEquals("555666", snap.staffChatChannelId());

        String persisted = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(persisted.contains("log_discord_chat_to_console = true"));
        assertTrue(persisted.contains("SECRET_TOKEN_KEEP"));
        assertTrue(persisted.contains("333444"));
        assertTrue(persisted.contains("555666"));
    }
}
