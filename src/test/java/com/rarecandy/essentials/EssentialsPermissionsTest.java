package com.rarecandy.essentials;

import com.rarecandy.essentials.permission.EssentialsPermissions;
import net.minecraft.server.level.ServerPlayer;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EssentialsPermissionsTest {

    @Test
    void playerNodesUseOpLevelZero() {
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_SPAWN));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_MOTD));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_RULES));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_INFO));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_HELP));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_PLAYTIME));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CHAT_SHOUT));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_BALANCE));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_PAY));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_KIT));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_HOME));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_WARP));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_ITEMDB));
    }

    @Test
    void adminNodesUseOpLevelTwo() {
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.ADMIN));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_SETSPAWN));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_SPAWN_OTHERS));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_RELOAD));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_MODULE));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_DEBUG));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_STAFFCHAT));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_PLAYTIME_OTHERS));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_TPOFFLINE));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_TPAALL));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_EDITSIGN));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_NIGHTVISION));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.COMMANDCOOLDOWN_BYPASS));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_BAN));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_VANISH));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.KEEPINV));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel("rarecandyessentials.unknown"));
    }

    @Test
    void allRegisteredNodesUseRareCandyEssentialsPrefixAndValidLevels() {
        Map<String, Integer> levels = EssentialsPermissions.allFallbackLevels();
        assertFalse(levels.isEmpty());
        for (Map.Entry<String, Integer> entry : levels.entrySet()) {
            assertTrue(entry.getKey().startsWith("rarecandyessentials."),
                    "Invalid prefix: " + entry.getKey());
            assertTrue(entry.getValue() == EssentialsPermissions.OP_PLAYER
                            || entry.getValue() == EssentialsPermissions.OP_ADMIN,
                    "Unexpected fallback level for " + entry.getKey() + ": " + entry.getValue());
        }
    }

    @Test
    void adminSignTypesRequireAdminFallback() {
        assertTrue(EssentialsPermissions.isAdminSignType("time"));
        assertTrue(EssentialsPermissions.isAdminSignType("weather"));
        assertTrue(EssentialsPermissions.isAdminSignType("gamemode"));
        assertTrue(EssentialsPermissions.isAdminSignType("enchant"));
        assertTrue(EssentialsPermissions.isAdminSignType("spawnmob"));
        assertTrue(EssentialsPermissions.isAdminSignType(null));
        assertFalse(EssentialsPermissions.isAdminSignType("buy"));
        assertFalse(EssentialsPermissions.isAdminSignType("sell"));
        assertFalse(EssentialsPermissions.isAdminSignType("trade"));
        assertFalse(EssentialsPermissions.isAdminSignType("balance"));
        assertFalse(EssentialsPermissions.isAdminSignType("warp"));
        assertFalse(EssentialsPermissions.isAdminSignType("kit"));
    }

    @Test
    void nullPlayerChecksReturnFalseSafely() {
        assertFalse(EssentialsPermissions.has((ServerPlayer) null, EssentialsPermissions.CMD_SPAWN));
        assertFalse(EssentialsPermissions.hasBypass(null, EssentialsPermissions.BYPASS_WARMUP));
        assertFalse(EssentialsPermissions.hasKitAccess(null, "starter"));
        assertFalse(EssentialsPermissions.hasWarpAccess(null, "spawn", true));
        assertTrue(EssentialsPermissions.hasWarpAccess(null, "spawn", false));
        assertFalse(EssentialsPermissions.canCreateSign(null, "buy"));
        assertFalse(EssentialsPermissions.canUseSign(null, "buy"));
        assertFalse(EssentialsPermissions.canBreakSign(null, "buy"));
    }
}
