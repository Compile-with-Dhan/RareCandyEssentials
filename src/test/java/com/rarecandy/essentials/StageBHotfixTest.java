package com.rarecandy.essentials;

import com.rarecandy.essentials.chat.RankPlaceholderResolver;
import com.rarecandy.essentials.chat.TablistService;
import com.rarecandy.essentials.discord.DiscordTextFormatter;
import com.rarecandy.essentials.service.PunishmentService;
import com.rarecandy.essentials.service.StaffChatAndBroadcastService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StageBHotfixTest {

    @Test
    void rankResolverPrefersStaffSuffixAndAddsCleanSpacing() {
        assertEquals("&b[TRAINEE]", RankPlaceholderResolver.resolveRank("&6[Immortal]", "&b[TRAINEE]"));
        assertEquals("&6[Immortal]", RankPlaceholderResolver.resolveRank("&6[Immortal]", ""));
        assertEquals("&6[Immortal]", RankPlaceholderResolver.resolveRank("&6[Immortal]", "&r   "));
        assertEquals("", RankPlaceholderResolver.resolveRank("", ""));

        String chatLine = RankPlaceholderResolver.formatTemplate(
                "{rank}&r&f{displayname}&7: &f{message}",
                "&6[Immortal]",
                "&b[TRAINEE]",
                "trainee",
                "Dhanraj123",
                "&cDhan",
                "hello"
        );
        assertEquals("&b[TRAINEE] &r&f&cDhan&7: &fhello", chatLine);

        String noRankLine = RankPlaceholderResolver.formatTemplate(
                "{rank}&r&f{displayname}&7: &f{message}",
                "",
                "",
                "default",
                "Steve",
                "Steve",
                "hi"
        );
        assertEquals("&r&fSteve&7: &fhi", noRankLine);
    }

    @Test
    void staffChatResolvesSuffixPrefixRankAndDisplayName() {
        String formatted = StaffChatAndBroadcastService.formatStaffMessage(
                "{suffix} {displayname}: {message}",
                "&6[Immortal]",
                "&b[TRAINEE]",
                "trainee",
                "&cDhan",
                "Dhanraj123",
                "hello"
        );
        assertFalse(formatted.contains("{suffix}"));
        assertEquals("&b[TRAINEE] &cDhan: hello", formatted);

        String smartRank = StaffChatAndBroadcastService.formatStaffMessage(
                "{rank}&r&f{displayname}&7: &b{message}",
                "&6[Immortal]",
                "&b[TRAINEE]",
                "trainee",
                "&cDhan",
                "Dhanraj123",
                "check ticket"
        );
        assertEquals("&b[TRAINEE] &r&f&cDhan&7: &bcheck ticket", smartRank);
        assertFalse(smartRank.contains("[Immortal]"));
    }

    @Test
    void tablistAndDiscordStripDoubleRanksAndAddSingleSpace() {
        String tab = TablistService.formatTablistText(
                "{rank}&r&f{displayname}{afk_tag}",
                "&6[Immortal]",
                "&b[TRAINEE]",
                "trainee",
                "Dhanraj123",
                "&cDhan",
                true,
                " &7[AFK]"
        );
        assertEquals("&b[TRAINEE] &r&f&cDhan &7[AFK]", tab);

        String discordChat = DiscordTextFormatter.formatOutboundText(
                "{rank}{displayname}: {message}",
                "&6[Immortal]",
                "&b[TRAINEE]",
                "trainee",
                "Dhanraj123",
                "&cDhan",
                "hello"
        );
        assertEquals("[TRAINEE] Dhan: hello", discordChat);

        String discordPaidOnly = DiscordTextFormatter.formatOutboundText(
                "{rank}{displayname}: {message}",
                "&6[Immortal]",
                "",
                "immortal",
                "Dhanraj123",
                "&cDhan",
                "hello"
        );
        assertEquals("[Immortal] Dhan: hello", discordPaidOnly);

        String webhookName = DiscordTextFormatter.formatWebhookUsername(
                "{rank}{displayname}",
                "&6[Immortal]",
                "&b[TRAINEE]",
                "trainee",
                "Dhanraj123",
                "&cDhan"
        );
        assertEquals("[TRAINEE] Dhan", webhookName);
    }

    @Test
    void resolvesOfflineUnbanTargetsFromDbVanillaAndKnownUsers() {
        UUID dbUuid = UUID.randomUUID();
        UUID vanillaUuid = UUID.randomUUID();
        UUID userUuid = UUID.randomUUID();

        List<PunishmentService.UnbanTarget> dbBans = List.of(new PunishmentService.UnbanTarget(dbUuid, "Dhanraj123"));
        List<PunishmentService.UnbanTarget> vanillaBans = List.of(new PunishmentService.UnbanTarget(vanillaUuid, "VanillaGuy"));
        List<PunishmentService.UnbanTarget> users = List.of(new PunishmentService.UnbanTarget(userUuid, "KnownUser"));

        Optional<PunishmentService.UnbanTarget> byDbName = PunishmentService.resolveUnbanTarget("dhanraj123", dbBans, vanillaBans, users);
        assertTrue(byDbName.isPresent());
        assertEquals(dbUuid, byDbName.get().uuid());

        Optional<PunishmentService.UnbanTarget> byVanillaName = PunishmentService.resolveUnbanTarget("vanillaguy", List.of(), vanillaBans, users);
        assertTrue(byVanillaName.isPresent());
        assertEquals(vanillaUuid, byVanillaName.get().uuid());

        Optional<PunishmentService.UnbanTarget> byUuid = PunishmentService.resolveUnbanTarget(vanillaUuid.toString(), List.of(), vanillaBans, users);
        assertTrue(byUuid.isPresent());
        assertEquals("VanillaGuy", byUuid.get().name());

        Optional<PunishmentService.UnbanTarget> byUser = PunishmentService.resolveUnbanTarget("knownuser", List.of(), List.of(), users);
        assertTrue(byUser.isPresent());
        assertEquals(userUuid, byUser.get().uuid());

        assertTrue(PunishmentService.resolveUnbanTarget("GhostPlayer", List.of(), List.of(), users).isEmpty());
    }
}
