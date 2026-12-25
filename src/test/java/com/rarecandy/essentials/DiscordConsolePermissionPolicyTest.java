package com.rarecandy.essentials;

import com.rarecandy.essentials.discord.DiscordConsolePermissionPolicy;
import com.rarecandy.essentials.discord.DiscordConsolePermissionPolicy.Decision;
import com.rarecandy.essentials.discord.DiscordConsolePermissionPolicy.EvaluationResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiscordConsolePermissionPolicyTest {

    private static final String OWNER = "111";
    private static final String MOD = "222";
    private static final String HELPER = "333";

    private static final Map<String, List<String>> ROLE_PERMS = Map.of(
            OWNER, List.of("*"),
            MOD, List.of("kick", "mute", "ban", "eco give"),
            HELPER, List.of("whois", "ess info")
    );

    private static final List<String> GLOBAL_BLOCKED = List.of("op", "deop", "stop");

    @Test
    void ownerWildcardAllowsNonBlockedAndStillHonorsGlobalBlock() {
        EvaluationResult eco = DiscordConsolePermissionPolicy.evaluate(
                List.of(OWNER), "eco give Steve 500", ROLE_PERMS, GLOBAL_BLOCKED);
        assertTrue(eco.allowed());
        assertEquals(OWNER, eco.matchedRoleId());
        assertEquals("*", eco.matchedRule());

        EvaluationResult reload = DiscordConsolePermissionPolicy.evaluate(
                List.of(OWNER), "ess reload", ROLE_PERMS, GLOBAL_BLOCKED);
        assertTrue(reload.allowed());

        EvaluationResult op = DiscordConsolePermissionPolicy.evaluate(
                List.of(OWNER), "op Steve", ROLE_PERMS, GLOBAL_BLOCKED);
        assertFalse(op.allowed());
        assertEquals(Decision.DENIED_BLOCKED, op.decision());
        assertEquals("op", op.rootCommand());

        EvaluationResult stop = DiscordConsolePermissionPolicy.evaluate(
                List.of(OWNER), "stop", ROLE_PERMS, GLOBAL_BLOCKED);
        assertFalse(stop.allowed());
        assertEquals(Decision.DENIED_BLOCKED, stop.decision());
    }

    @Test
    void globalBlockOpDoesNotBlockOpeninv() {
        EvaluationResult openinv = DiscordConsolePermissionPolicy.evaluate(
                List.of(OWNER), "openinv Steve", ROLE_PERMS, GLOBAL_BLOCKED);
        assertTrue(openinv.allowed());
        assertFalse(DiscordConsolePermissionPolicy.matchesRule("openinv steve", "op"));
        assertTrue(DiscordConsolePermissionPolicy.matchesRule("op steve", "op"));
        assertTrue(DiscordConsolePermissionPolicy.matchesRule("op", "op"));
    }

    @Test
    void lowRankStaffRoleAllowsOnlyExplicitCommandsAndSubcommands() {
        EvaluationResult whois = DiscordConsolePermissionPolicy.evaluate(
                List.of(HELPER), "whois Steve", ROLE_PERMS, GLOBAL_BLOCKED);
        assertTrue(whois.allowed());
        assertEquals(HELPER, whois.matchedRoleId());

        EvaluationResult essInfo = DiscordConsolePermissionPolicy.evaluate(
                List.of(HELPER), "ess info", ROLE_PERMS, GLOBAL_BLOCKED);
        assertTrue(essInfo.allowed());

        EvaluationResult essInfoVerbose = DiscordConsolePermissionPolicy.evaluate(
                List.of(HELPER), "ess info verbose", ROLE_PERMS, GLOBAL_BLOCKED);
        assertTrue(essInfoVerbose.allowed());

        EvaluationResult essInfoDump = DiscordConsolePermissionPolicy.evaluate(
                List.of(HELPER), "ess infodump", ROLE_PERMS, GLOBAL_BLOCKED);
        assertFalse(essInfoDump.allowed());
        assertEquals(Decision.DENIED_COMMAND_NOT_ALLOWED, essInfoDump.decision());

        EvaluationResult essReload = DiscordConsolePermissionPolicy.evaluate(
                List.of(HELPER), "ess reload", ROLE_PERMS, GLOBAL_BLOCKED);
        assertFalse(essReload.allowed());
        assertEquals(Decision.DENIED_COMMAND_NOT_ALLOWED, essReload.decision());

        EvaluationResult essDump = DiscordConsolePermissionPolicy.evaluate(
                List.of(HELPER), "ess dump", ROLE_PERMS, GLOBAL_BLOCKED);
        assertFalse(essDump.allowed());
        assertEquals(Decision.DENIED_COMMAND_NOT_ALLOWED, essDump.decision());

        EvaluationResult kick = DiscordConsolePermissionPolicy.evaluate(
                List.of(HELPER), "kick Steve", ROLE_PERMS, GLOBAL_BLOCKED);
        assertFalse(kick.allowed());
        assertEquals(Decision.DENIED_COMMAND_NOT_ALLOWED, kick.decision());
    }

    @Test
    void wordBoundaryGuardPreventsPrefixBleed() {
        assertTrue(DiscordConsolePermissionPolicy.matchesRule("ban steve griefing", "ban"));
        assertFalse(DiscordConsolePermissionPolicy.matchesRule("banip steve", "ban"));

        EvaluationResult ban = DiscordConsolePermissionPolicy.evaluate(
                List.of(MOD), "ban Steve", ROLE_PERMS, GLOBAL_BLOCKED);
        assertTrue(ban.allowed());

        EvaluationResult banip = DiscordConsolePermissionPolicy.evaluate(
                List.of(MOD), "banip Steve", ROLE_PERMS, GLOBAL_BLOCKED);
        assertFalse(banip.allowed());
        assertEquals(Decision.DENIED_COMMAND_NOT_ALLOWED, banip.decision());

        EvaluationResult ecoGive = DiscordConsolePermissionPolicy.evaluate(
                List.of(MOD), "eco give Steve 100", ROLE_PERMS, GLOBAL_BLOCKED);
        assertTrue(ecoGive.allowed());

        EvaluationResult ecoReset = DiscordConsolePermissionPolicy.evaluate(
                List.of(MOD), "eco reset Steve", ROLE_PERMS, GLOBAL_BLOCKED);
        assertFalse(ecoReset.allowed());
        assertEquals(Decision.DENIED_COMMAND_NOT_ALLOWED, ecoReset.decision());
    }

    @Test
    void multiRoleUnionGrantsCombinedAccessOnly() {
        List<String> helperAndMod = List.of(HELPER, MOD);

        EvaluationResult whois = DiscordConsolePermissionPolicy.evaluate(
                helperAndMod, "whois Steve", ROLE_PERMS, GLOBAL_BLOCKED);
        assertTrue(whois.allowed());
        assertEquals(HELPER, whois.matchedRoleId());

        EvaluationResult mute = DiscordConsolePermissionPolicy.evaluate(
                helperAndMod, "mute Steve 10m", ROLE_PERMS, GLOBAL_BLOCKED);
        assertTrue(mute.allowed());
        assertEquals(MOD, mute.matchedRoleId());

        EvaluationResult reload = DiscordConsolePermissionPolicy.evaluate(
                helperAndMod, "ess reload", ROLE_PERMS, GLOBAL_BLOCKED);
        assertFalse(reload.allowed());
        assertEquals(Decision.DENIED_COMMAND_NOT_ALLOWED, reload.decision());
    }

    @Test
    void emptyRolesOrEmptyPolicyFailClosed() {
        EvaluationResult noAuthorRoles = DiscordConsolePermissionPolicy.evaluate(
                List.of(), "whois Steve", ROLE_PERMS, GLOBAL_BLOCKED);
        assertEquals(Decision.DENIED_NO_ROLE, noAuthorRoles.decision());

        EvaluationResult unmappedRole = DiscordConsolePermissionPolicy.evaluate(
                List.of("999"), "whois Steve", ROLE_PERMS, GLOBAL_BLOCKED);
        assertEquals(Decision.DENIED_NO_ROLE, unmappedRole.decision());

        EvaluationResult emptyPolicy = DiscordConsolePermissionPolicy.evaluate(
                List.of(OWNER), "whois Steve", Map.of(), GLOBAL_BLOCKED);
        assertEquals(Decision.DENIED_NO_ROLE, emptyPolicy.decision());
    }

    @Test
    void normalizationHandlesLeadingSlashesExtraSpacesAndMixedCase() {
        assertEquals("ess info", DiscordConsolePermissionPolicy.normalizeCommand("  //ESS   INFO  "));
        assertEquals("ess", DiscordConsolePermissionPolicy.extractRootCommand("/ESS   INFO verbose"));

        EvaluationResult slashUpper = DiscordConsolePermissionPolicy.evaluate(
                List.of(HELPER), "/ESS   INFO", ROLE_PERMS, GLOBAL_BLOCKED);
        assertTrue(slashUpper.allowed());
        assertEquals(HELPER, slashUpper.matchedRoleId());

        EvaluationResult blockedUpper = DiscordConsolePermissionPolicy.evaluate(
                List.of(OWNER), "///OP   Steve", ROLE_PERMS, GLOBAL_BLOCKED);
        assertEquals(Decision.DENIED_BLOCKED, blockedUpper.decision());
        assertEquals("op", blockedUpper.rootCommand());
    }
}
