package com.rarecandy.essentials;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.discord.DiscordRestClient;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.StaffChatAndBroadcastService;
import com.rarecandy.essentials.service.TeleportService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Batch1FeaturesTest {

    @Test
    void strictLuckPermsModeDeniesUndefinedNonOpAndHonorsOpBypass() {
        assertFalse(EssentialsPermissions.evaluateStrictPermission(true, true, true, null, true, 0, 0));
        assertTrue(EssentialsPermissions.evaluateStrictPermission(true, true, true, Boolean.TRUE, false, 0, 0));
        assertFalse(EssentialsPermissions.evaluateStrictPermission(true, true, true, Boolean.FALSE, true, 4, 0));
        assertTrue(EssentialsPermissions.evaluateStrictPermission(true, true, true, null, true, 2, 0));
        assertTrue(EssentialsPermissions.evaluateStrictPermission(true, true, true, null, true, 4, 2));
        assertFalse(EssentialsPermissions.evaluateStrictPermission(true, true, false, null, true, 4, 0));
        assertTrue(EssentialsPermissions.evaluateStrictPermission(true, false, true, null, true, 0, 0));
        assertTrue(EssentialsPermissions.evaluateStrictPermission(false, true, true, null, true, 0, 0));
    }

    @Test
    void spawnWarmupAndDefaultMessageAreClean() {
        assertTrue(TeleportService.shouldSkipWarmup(0, false, false));
        assertFalse(TeleportService.shouldSkipWarmup(3, false, false));
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.LocaleSnapshot.defaults();
        assertFalse(locale.spawnTeleportSelfDefault().contains("default"));
        assertFalse(locale.spawnTeleportOtherSenderDefault().contains("default"));
        assertFalse(locale.spawnTeleportOtherTargetDefault().contains("default"));
    }

    @Test
    void discordErrorParserFormats50001And50013AndRedactsWebhooks() {
        String e50001 = DiscordRestClient.parseDiscordError(403, "{\"code\":50001,\"message\":\"Missing Access\"}");
        assertTrue(e50001.contains("HTTP 403"));
        assertTrue(e50001.contains("50001"));
        assertTrue(e50001.contains("Missing Access"));

        String e50013 = DiscordRestClient.parseDiscordError(403, "{\"code\":50013,\"message\":\"Missing Permissions\"}");
        assertTrue(e50013.contains("50013"));
        assertTrue(e50013.contains("View Channel"));

        String nonJson = DiscordRestClient.parseDiscordError(502, "<html>Bad Gateway</html>");
        assertTrue(nonJson.contains("HTTP 502"));

        String redacted = DiscordRestClient.redactWebhookPath("https://discord.com/api/webhooks/123456/secretTokenHere");
        assertFalse(redacted.contains("secretTokenHere"));
        assertTrue(redacted.contains("[REDACTED]"));
    }

    @Test
    void staffChatToggleAndPrefixTriggerWorkCleanly() {
        UUID uuid = UUID.randomUUID();
        StaffChatAndBroadcastService.clearAll();
        assertFalse(StaffChatAndBroadcastService.isStaffChatToggled(uuid));
        assertTrue(StaffChatAndBroadcastService.toggleStaffChat(uuid));
        assertTrue(StaffChatAndBroadcastService.isStaffChatToggled(uuid));
        StaffChatAndBroadcastService.clearToggle(uuid);
        assertFalse(StaffChatAndBroadcastService.isStaffChatToggled(uuid));

        assertEquals("hello staff", StaffChatAndBroadcastService.extractStaffTriggerMessage("#hello staff", "#"));
        assertEquals("hello staff", StaffChatAndBroadcastService.extractStaffTriggerMessage("#  hello staff  ", "#"));
        assertEquals("", StaffChatAndBroadcastService.extractStaffTriggerMessage("#", "#"));
        assertEquals("", StaffChatAndBroadcastService.extractStaffTriggerMessage("#   ", "#"));
        assertEquals("", StaffChatAndBroadcastService.extractStaffTriggerMessage("public chat", "#"));
        assertEquals("", StaffChatAndBroadcastService.extractStaffTriggerMessage("#hello", ""));
    }

    @Test
    void tomlAutoMergesAllBatch1KeysWithoutWipingExistingValues(@TempDir Path tempDir) throws Exception {
        Path cfgDir = EssentialsConfig.resolveConfigDir(tempDir);
        Path langDir = EssentialsConfig.resolveLangDir(tempDir);
        Files.createDirectories(cfgDir);
        Files.createDirectories(langDir);

        Files.writeString(cfgDir.resolve("core.toml"),
                "debug = true\n[coexistence]\noverride_vanilla_tp = true\n", StandardCharsets.UTF_8);
        Files.writeString(cfgDir.resolve("gameplay.toml"),
                "[teleport]\nwarmup_seconds = 7\n", StandardCharsets.UTF_8);
        Files.writeString(cfgDir.resolve("social.toml"),
                "[staff_chat]\nprefix = \"&c[Mod] \"\n", StandardCharsets.UTF_8);
        Files.writeString(langDir.resolve("messages.toml"),
                "[general]\nprefix = \"[Custom] \"\n", StandardCharsets.UTF_8);

        EssentialsConfig.ConfigSnapshot cfg = EssentialsConfig.load(tempDir);
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.load(tempDir);

        assertTrue(cfg.debug());
        assertTrue(cfg.overrideVanillaTp());
        assertTrue(cfg.strictLuckPermsMode());
        assertTrue(cfg.strictLuckPermsOpBypass());
        assertFalse(cfg.overrideVanillaTell());
        assertFalse(cfg.overrideVanillaSay());

        assertEquals(7, cfg.teleportWarmupSeconds());
        assertEquals(0, cfg.spawnWarmupSeconds());
        assertTrue(cfg.blockUnsafeSetHome());
        assertTrue(cfg.blockUnsafeHomeTeleport());

        assertEquals("&c[Mod] ", cfg.staffChatPrefix());
        assertEquals("#", cfg.staffChatTriggerPrefix());
        assertEquals("&d[Server] &f{message}", cfg.sayFormat());
        assertTrue(cfg.relaySayToDiscord());

        assertEquals("[Custom] ", locale.prefix());
        assertFalse(locale.spawnTeleportSelfDefault().contains("default"));
        assertTrue(locale.player_never_joined().contains("{player}"));
        assertTrue(locale.home_unsafe_set().contains("{reason}"));
        assertTrue(locale.tpoff_success().contains("{world}"));
    }
}
