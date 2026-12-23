package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import net.minecraft.commands.CommandSourceStack;

import java.util.ArrayList;
import java.util.List;

public final class CommandRegistrar {

    public record HelpEntry(String module, String permission, String command, String description) {
    }

    private static final List<HelpEntry> HELP_ENTRIES = List.of(
            new HelpEntry("core", EssentialsPermissions.ADMIN, "/ess info", "Show version, database, module, and integration diagnostics."),
            new HelpEntry("core", EssentialsPermissions.CMD_RELOAD, "/ess reload", "Reload config, locale, text files, spawns, and warps."),
            new HelpEntry("core", EssentialsPermissions.CMD_MODULE, "/ess module <list|enable|disable>", "Inspect or toggle modules in config.json."),
            new HelpEntry("core", EssentialsPermissions.CMD_DEBUG, "/ess debug <on|off>", "Toggle verbose debug logging."),
            new HelpEntry("spawn", EssentialsPermissions.CMD_SPAWN, "/spawn [player] [group]", "Teleport to default or group spawn."),
            new HelpEntry("spawn", EssentialsPermissions.CMD_SETSPAWN, "/setspawn [group]", "Set default or group spawn at your location."),
            new HelpEntry("info", EssentialsPermissions.CMD_MOTD, "/motd", "Display the server message of the day."),
            new HelpEntry("info", EssentialsPermissions.CMD_RULES, "/rules", "Display the server rules."),
            new HelpEntry("info", EssentialsPermissions.CMD_INFO, "/info [page]", "Display server info or a custom text page."),
            new HelpEntry("info", EssentialsPermissions.CMD_HELP, "/ehelp [page]", "Display paginated commands available to you."),
            new HelpEntry("homes", EssentialsPermissions.CMD_SETHOME, "/sethome [name]", "Set a named home at your location."),
            new HelpEntry("homes", EssentialsPermissions.CMD_HOME, "/home [name]", "Teleport to one of your homes."),
            new HelpEntry("homes", EssentialsPermissions.CMD_DELHOME, "/delhome <name>", "Delete a saved home."),
            new HelpEntry("homes", EssentialsPermissions.CMD_HOMES, "/homes [player]", "List your saved homes."),
            new HelpEntry("warps", EssentialsPermissions.CMD_WARP, "/warp <name> [player]", "Teleport to a server warp."),
            new HelpEntry("warps", EssentialsPermissions.CMD_WARPS, "/warps", "List available server warps."),
            new HelpEntry("warps", EssentialsPermissions.CMD_SETWARP, "/setwarp <name>", "Create or update a server warp."),
            new HelpEntry("warps", EssentialsPermissions.CMD_DELWARP, "/delwarp <name>", "Delete a server warp."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_BACK, "/back", "Return to your previous or death location."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_TPA, "/tpa <player>", "Request to teleport to a player."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_TPAHERE, "/tpahere <player>", "Request a player to teleport to you."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_TPACCEPT, "/tpaccept [player]", "Accept a pending teleport request."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_TPDENY, "/tpdeny [player]", "Deny a pending teleport request."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_TPCANCEL, "/tpcancel [player]", "Cancel your outgoing teleport request."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_TPTOGGLE, "/tptoggle", "Toggle incoming teleport requests."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_TPAUTO, "/tpauto", "Toggle auto-accept for teleport requests."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_TP, "/etp <target> [dest]", "Admin instant teleport."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_TPHERE, "/tphere <player>", "Summon a player to you."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_TPPOS, "/tppos <x> <y> <z> [yaw] [pitch] [world]", "Teleport to exact coordinates."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_TPALL, "/tpall [player]", "Teleport all online players to a target."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_TOP, "/top", "Teleport to the highest safe block above you."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_JUMP, "/jump (/j)", "Teleport to the block you are looking at."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_THRU, "/thru", "Teleport through the wall you are facing."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_ASCEND, "/ascend (/asc) [levels]", "Move up to the next safe floor."),
            new HelpEntry("teleport", EssentialsPermissions.CMD_DESCEND, "/descend (/desc) [levels]", "Move down to the next safe floor.")
    );

    private CommandRegistrar() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        EssentialsAdminCommand.register(dispatcher);
        if (config.isModuleEnabled("spawn")) {
            SpawnCommand.register(dispatcher);
        }
        if (config.isModuleEnabled("info")) {
            InfoCommands.register(dispatcher);
        }
        if (config.isModuleEnabled("homes")) {
            HomeCommands.register(dispatcher);
        }
        if (config.isModuleEnabled("warps")) {
            WarpCommands.register(dispatcher);
        }
        if (config.isModuleEnabled("teleport")) {
            TeleportCommands.register(dispatcher);
            NavigationCommands.register(dispatcher);
        }
    }

    public static List<HelpEntry> buildVisibleHelpEntries(CommandSourceStack source) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        List<HelpEntry> visible = new ArrayList<>();
        for (HelpEntry entry : HELP_ENTRIES) {
            if (!config.isModuleEnabled(entry.module())) {
                continue;
            }
            if (EssentialsPermissions.has(source, entry.permission())) {
                visible.add(entry);
            }
        }
        return visible;
    }
}
