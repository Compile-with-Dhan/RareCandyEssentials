package com.rarecandy.essentials;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.service.PunishmentService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PunishmentPolicyTest {

    @Test
    void normalizesCommandsStrippingSlashAndNamespace() {
        assertEquals("msg", PunishmentService.normalizeCommandName("/msg Ash hello"));
        assertEquals("tell", PunishmentService.normalizeCommandName("minecraft:tell Ash hi"));
        assertEquals("emsg", PunishmentService.normalizeCommandName("/rarecandyessentials:EMSG Ash hi"));
        assertEquals("afk", PunishmentService.normalizeCommandName("afk"));
        assertEquals("", PunishmentService.normalizeCommandName("   "));
    }

    @Test
    void blocksMutedCommandsAcrossAliasesAndNamespaces() {
        List<String> blocked = EssentialsConfig.DEFAULT_MUTE_BLOCKED_COMMANDS;
        assertTrue(PunishmentService.isCommandBlockedWhileMuted("/minecraft:msg Ash hi", blocked));
        assertTrue(PunishmentService.isCommandBlockedWhileMuted("/rarecandyessentials:emsg Ash hi", blocked));
        assertTrue(PunishmentService.isCommandBlockedWhileMuted("/R hi", blocked));
        assertTrue(PunishmentService.isCommandBlockedWhileMuted("/mail send Ash hi", blocked));
        assertFalse(PunishmentService.isCommandBlockedWhileMuted("/spawn", blocked));
        assertFalse(PunishmentService.isCommandBlockedWhileMuted("/rules", blocked));
    }

    @Test
    void validatesIpAddressesAndExpiryRules() {
        assertTrue(PunishmentService.isValidIp("127.0.0.1"));
        assertTrue(PunishmentService.isValidIp("192.168.10.255"));
        assertTrue(PunishmentService.isValidIp("2001:db8::1"));
        assertFalse(PunishmentService.isValidIp("999.0.0.1"));
        assertFalse(PunishmentService.isValidIp("not-an-ip"));
        assertFalse(PunishmentService.isValidIp(""));

        assertFalse(PunishmentService.isExpired(0L, 10_000L));
        assertFalse(PunishmentService.isExpired(5000L, 4999L));
        assertTrue(PunishmentService.isExpired(5000L, 5000L));
        assertTrue(PunishmentService.isExpired(5000L, 6000L));
    }
}
