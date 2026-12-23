package com.rarecandy.essentials;

import com.rarecandy.essentials.permission.EssentialsPermissions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EssentialsPermissionsTest {

    @Test
    void playerNodesUseOpLevelZero() {
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_SPAWN));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_MOTD));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_RULES));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_INFO));
        assertEquals(0, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_HELP));
    }

    @Test
    void adminNodesUseOpLevelTwo() {
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.ADMIN));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_SETSPAWN));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_SPAWN_OTHERS));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_RELOAD));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_MODULE));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel(EssentialsPermissions.CMD_DEBUG));
        assertEquals(2, EssentialsPermissions.fallbackOpLevel("rarecandyessentials.unknown"));
    }
}
