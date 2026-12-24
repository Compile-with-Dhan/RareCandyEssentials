package com.rarecandy.essentials;

import com.rarecandy.essentials.permission.EssentialsPermissionNodes;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PermissionNodesAuditTest {

    @Test
    void registersAllStaticNonWildcardNodesWithValidNames() {
        Map<String, Integer> fallbackLevels = EssentialsPermissions.allFallbackLevels();
        Map<String, PermissionNode<Boolean>> registered = EssentialsPermissionNodes.getNodesByName();

        assertFalse(registered.isEmpty());
        for (String nodeName : fallbackLevels.keySet()) {
            if (nodeName.endsWith("*") || nodeName.endsWith(".")) {
                assertFalse(registered.containsKey(nodeName), "Wildcard/prefix should not be registered: " + nodeName);
                continue;
            }
            PermissionNode<Boolean> node = registered.get(nodeName);
            assertNotNull(node, "Missing registered PermissionNode: " + nodeName);
            assertEquals(nodeName, node.getNodeName());
        }
        assertTrue(registered.containsKey(EssentialsPermissions.CMD_DISCORD));
        assertTrue(registered.containsKey(EssentialsPermissions.CMD_DISCORD_LINK));
        assertTrue(registered.containsKey(EssentialsPermissions.CMD_DISCORD_ADMIN));
        assertTrue(registered.containsKey(EssentialsPermissions.CMD_RTP));
        assertTrue(registered.containsKey(EssentialsPermissions.RTP_ANYWORLD));
        assertTrue(registered.containsKey(EssentialsPermissions.RTP_COOLDOWN_BYPASS));
        assertTrue(registered.containsKey(EssentialsPermissions.CMD_SET_TPR));
        assertTrue(registered.containsKey(EssentialsPermissions.CMD_RENAMEHOME));
        assertTrue(registered.containsKey(EssentialsPermissions.CMD_HOME_BED));
        assertTrue(registered.containsKey(EssentialsPermissions.BACK_ON_TELEPORT));
        assertTrue(registered.containsKey(EssentialsPermissions.BACK_ON_DEATH));
        assertTrue(registered.containsKey(EssentialsPermissions.CMD_CI_CONFIRM_TOGGLE));
        assertTrue(registered.containsKey(EssentialsPermissions.CMD_STAFFGUI));
        assertTrue(registered.containsKey(EssentialsPermissions.DISCORD_BROADCAST));
        assertTrue(registered.containsKey(EssentialsPermissions.DISCORD_RESYNC));
        assertTrue(registered.containsKey(EssentialsPermissions.DISCORD_LINK_BYPASS));
        assertEquals(registered.size(), EssentialsPermissionNodes.size());
    }

    @Test
    void staticNodeFilterRejectsWildcardsAndPrefixes() {
        assertFalse(EssentialsPermissionNodes.isRegistrableStaticNode("rarecandyessentials.warps.*"));
        assertFalse(EssentialsPermissionNodes.isRegistrableStaticNode("rarecandyessentials.kits."));
        assertFalse(EssentialsPermissionNodes.isRegistrableStaticNode("other.mod.node"));
        assertTrue(EssentialsPermissionNodes.isRegistrableStaticNode("rarecandyessentials.command.discord"));
        assertEquals("command.discord", EssentialsPermissionNodes.extractSuffix("rarecandyessentials.command.discord"));
    }
}
