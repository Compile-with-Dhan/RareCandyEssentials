package com.rarecandy.essentials;

import com.rarecandy.essentials.service.NicknameService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
