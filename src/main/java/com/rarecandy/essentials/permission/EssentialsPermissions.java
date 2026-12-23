package com.rarecandy.essentials.permission;

import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.permission.PermissionHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.function.Predicate;

public final class EssentialsPermissions {

    public static final int OP_PLAYER = 0;
    public static final int OP_ADMIN = 2;

    public static final String ADMIN = "rarecandyessentials.admin";
    public static final String CMD_SPAWN = "rarecandyessentials.command.spawn";
    public static final String CMD_SPAWN_OTHERS = "rarecandyessentials.command.spawn.others";
    public static final String CMD_SETSPAWN = "rarecandyessentials.command.setspawn";
    public static final String CMD_MOTD = "rarecandyessentials.command.motd";
    public static final String CMD_RULES = "rarecandyessentials.command.rules";
    public static final String CMD_INFO = "rarecandyessentials.command.info";
    public static final String CMD_HELP = "rarecandyessentials.command.help";
    public static final String CMD_RELOAD = "rarecandyessentials.command.reload";
    public static final String CMD_MODULE = "rarecandyessentials.command.module";
    public static final String CMD_DEBUG = "rarecandyessentials.command.debug";

    private static final Map<String, Integer> FALLBACK_LEVELS = Map.ofEntries(
            Map.entry(CMD_SPAWN, OP_PLAYER),
            Map.entry(CMD_MOTD, OP_PLAYER),
            Map.entry(CMD_RULES, OP_PLAYER),
            Map.entry(CMD_INFO, OP_PLAYER),
            Map.entry(CMD_HELP, OP_PLAYER),
            Map.entry(ADMIN, OP_ADMIN),
            Map.entry(CMD_SPAWN_OTHERS, OP_ADMIN),
            Map.entry(CMD_SETSPAWN, OP_ADMIN),
            Map.entry(CMD_RELOAD, OP_ADMIN),
            Map.entry(CMD_MODULE, OP_ADMIN),
            Map.entry(CMD_DEBUG, OP_ADMIN)
    );

    private EssentialsPermissions() {
    }

    public static int fallbackOpLevel(String node) {
        if (node == null) {
            return OP_ADMIN;
        }
        return FALLBACK_LEVELS.getOrDefault(node, OP_ADMIN);
    }

    public static boolean has(ServerPlayer player, String node) {
        return PermissionHelper.hasPermission(player, node, fallbackOpLevel(node));
    }

    public static boolean has(CommandSourceStack source, String node) {
        return require(node).test(source);
    }

    public static Predicate<CommandSourceStack> require(String node) {
        int level = fallbackOpLevel(node);
        if (ADMIN.equals(node)) {
            return CommandHelper.requirePermission(ADMIN, level);
        }
        Predicate<CommandSourceStack> specific = CommandHelper.requirePermission(node, level);
        if (level >= OP_ADMIN) {
            Predicate<CommandSourceStack> admin = CommandHelper.requirePermission(ADMIN, OP_ADMIN);
            return source -> specific.test(source) || admin.test(source);
        }
        return specific;
    }

    public static Map<String, Integer> allFallbackLevels() {
        return FALLBACK_LEVELS;
    }
}
