package com.rarecandy.essentials.permission;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.server.permission.events.PermissionGatherEvent;
import net.neoforged.neoforge.server.permission.nodes.PermissionNode;
import net.neoforged.neoforge.server.permission.nodes.PermissionTypes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class EssentialsPermissionNodes {

    public static final String MOD_ID = "rarecandyessentials";
    private static final String NODE_PREFIX = MOD_ID + ".";

    private static final Map<String, PermissionNode<Boolean>> NODES_BY_NAME = buildNodeMap();
    private static final List<PermissionNode<Boolean>> ALL_NODES =
            Collections.unmodifiableList(new ArrayList<>(NODES_BY_NAME.values()));

    private EssentialsPermissionNodes() {
    }

    private static Map<String, PermissionNode<Boolean>> buildNodeMap() {
        Map<String, PermissionNode<Boolean>> map = new LinkedHashMap<>();
        List<String> keys = new ArrayList<>(EssentialsPermissions.allFallbackLevels().keySet());
        Collections.sort(keys);
        for (String fullNode : keys) {
            if (!isRegistrableStaticNode(fullNode)) {
                continue;
            }
            int fallbackOpLevel = EssentialsPermissions.fallbackOpLevel(fullNode);
            String suffix = extractSuffix(fullNode);
            PermissionNode<Boolean> node = new PermissionNode<>(
                    MOD_ID,
                    suffix,
                    PermissionTypes.BOOLEAN,
                    (player, playerUuid, context) -> player != null && player.hasPermissions(fallbackOpLevel)
            );
            node.setInformation(
                    Component.literal(fullNode),
                    Component.literal("Default OP fallback level: " + fallbackOpLevel)
            );
            map.put(fullNode, node);
        }
        return Collections.unmodifiableMap(map);
    }

    public static boolean isRegistrableStaticNode(String fullNode) {
        if (fullNode == null || !fullNode.startsWith(NODE_PREFIX)) {
            return false;
        }
        if (fullNode.endsWith(".") || fullNode.endsWith("*")) {
            return false;
        }
        return fullNode.length() > NODE_PREFIX.length();
    }

    public static String extractSuffix(String fullNode) {
        if (fullNode == null || !fullNode.startsWith(NODE_PREFIX)) {
            throw new IllegalArgumentException("Permission node must start with " + NODE_PREFIX + ": " + fullNode);
        }
        return fullNode.substring(NODE_PREFIX.length());
    }

    public static void onGatherNodes(PermissionGatherEvent.Nodes event) {
        if (event != null) {
            event.addNodes(ALL_NODES.toArray(new PermissionNode<?>[0]));
        }
    }

    public static List<PermissionNode<Boolean>> getAllNodes() {
        return ALL_NODES;
    }

    public static Map<String, PermissionNode<Boolean>> getNodesByName() {
        return NODES_BY_NAME;
    }

    public static int size() {
        return ALL_NODES.size();
    }
}
