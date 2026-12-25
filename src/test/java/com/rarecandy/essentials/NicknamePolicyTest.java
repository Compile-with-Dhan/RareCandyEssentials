package com.rarecandy.essentials;

import com.rarecandy.essentials.permission.EssentialsPermissionNodes;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.NicknameService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NicknamePolicyTest {

    @Test
    void sanitizesColorHexAndFormatTagsByPermission() {
        String raw = "&a&l<#FF55AA>Champ</#FF55AA>";

        assertEquals("Champ", NicknameService.sanitizeFormatting(raw, false, true, true, true));
        assertEquals("Champ", NicknameService.sanitizeFormatting(raw, true, false, false, false));
        assertEquals("&aChamp", NicknameService.sanitizeFormatting(raw, true, true, false, false));
        assertEquals("&a<#FF55AA>Champ</#FF55AA>", NicknameService.sanitizeFormatting(raw, true, true, true, false));
        assertEquals(raw, NicknameService.sanitizeFormatting(raw, true, true, true, true));
    }

    @Test
    void validatesColorAndHexVisibleTextQuotesAndRejectsEmptyOrInvalidChars() {
        List<String> blacklist = List.of("admin", "owner", "staff");
        Set<String> others = Set.of("Misty", "Brock");

        String colored = NicknameService.sanitizeFormatting("&cDhan", true, true, true, true);
        assertEquals("&cDhan", colored);
        assertEquals(NicknameService.ValidationStatus.OK,
                NicknameService.validateNickname(colored, 4, 4, blacklist, "Dhanraj", others, false));

        String quotedHex = NicknameService.sanitizeFormatting("\"&#FF5500Dhan\"", true, true, true, true);
        assertEquals("&#FF5500Dhan", quotedHex);
        assertEquals(NicknameService.ValidationStatus.OK,
                NicknameService.validateNickname(quotedHex, 4, 4, blacklist, "Dhanraj", others, false));

        assertEquals(NicknameService.ValidationStatus.INVALID_LENGTH,
                NicknameService.validateNickname("&c&l", 1, 20, blacklist, "Dhanraj", others, false));
        assertEquals(NicknameService.ValidationStatus.INVALID_CHARS,
                NicknameService.validateNickname("&cDhan!", 2, 20, blacklist, "Dhanraj", others, false));
    }

    @Test
    void stripsUnauthorizedHexAndFormatWhileKeepingAllowedBasicColor() {
        String raw = "&c&l&#FF5500Dhan";
        assertEquals("&cDhan", NicknameService.sanitizeFormatting(raw, true, true, false, false));
    }

    @Test
    void respectsEmptyAndTildeNicknamePrefixes() {
        assertEquals("Dhan", NicknameService.getFormattedDisplayName("", "Dhan", "Dhanraj"));
        assertEquals("~Dhan", NicknameService.getFormattedDisplayName("~", "Dhan", "Dhanraj"));
        assertEquals("&cDhan", NicknameService.getFormattedDisplayName("", "&cDhan", "Dhanraj"));
        assertEquals("Dhanraj", NicknameService.getFormattedDisplayName("~", null, "Dhanraj"));
    }

    @Test
    void evaluatesStrictLuckPermsTristateForWildcardAndRegistersHexNode() {
        Boolean wildcardTrue = EssentialsPermissions.parseLuckPermsTristate("TRUE");
        Boolean explicitFalse = EssentialsPermissions.parseLuckPermsTristate("FALSE");
        Boolean undefined = EssentialsPermissions.parseLuckPermsTristate("UNDEFINED");

        assertEquals(Boolean.TRUE, wildcardTrue);
        assertEquals(Boolean.FALSE, explicitFalse);
        assertNull(undefined);

        assertTrue(EssentialsPermissions.evaluateStrictPermission(true, true, true, wildcardTrue, false, 0, 2));
        assertFalse(EssentialsPermissions.evaluateStrictPermission(true, true, true, explicitFalse, true, 4, 2));
        assertFalse(EssentialsPermissions.evaluateStrictPermission(true, true, true, undefined, true, 0, 0));
        assertTrue(EssentialsPermissionNodes.getNodesByName().containsKey(EssentialsPermissions.NICK_HEX));
    }

    @Test
    void validatesStrippedLengthBlacklistAndImpersonation() {
        List<String> blacklist = List.of("admin", "owner", "staff");
        Set<String> others = Set.of("Misty", "Brock");

        assertEquals(NicknameService.ValidationStatus.OK,
                NicknameService.validateNickname("&aAce", 2, 16, blacklist, "Ash", others, false));
        assertEquals(NicknameService.ValidationStatus.INVALID_LENGTH,
                NicknameService.validateNickname("&aA", 2, 16, blacklist, "Ash", others, false));
        assertEquals(NicknameService.ValidationStatus.INVALID_LENGTH,
                NicknameService.validateNickname("&a" + "x".repeat(17), 2, 16, blacklist, "Ash", others, false));
        assertEquals(NicknameService.ValidationStatus.BLACKLISTED,
                NicknameService.validateNickname("&cSuperAdmin", 2, 16, blacklist, "Ash", others, false));
        assertEquals(NicknameService.ValidationStatus.IMPERSONATION,
                NicknameService.validateNickname("&bMisty", 2, 16, blacklist, "Ash", others, false));
        assertEquals(NicknameService.ValidationStatus.OK,
                NicknameService.validateNickname("&bMisty", 2, 16, blacklist, "Ash", others, true));
        assertEquals(NicknameService.ValidationStatus.OK,
                NicknameService.validateNickname("&eAsh", 2, 16, blacklist, "Ash", others, false));
    }

    @Test
    void matchesRealnameAgainstPlainNickAndUsername() {
        assertTrue(NicknameService.matchesRealname("spark", "Ash", "&eSparky"));
        assertTrue(NicknameService.matchesRealname("ash", "Ash", "&eSparky"));
        assertFalse(NicknameService.matchesRealname("misty", "Ash", "&eSparky"));
        assertFalse(NicknameService.matchesRealname("", "Ash", "&eSparky"));
    }
}
