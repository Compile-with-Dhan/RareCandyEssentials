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
            new HelpEntry("core", EssentialsPermissions.CMD_RELOAD, "/ess reload", "Reload config, locale, text files, and spawns."),
            new HelpEntry("core", EssentialsPermissions.CMD_MODULE, "/ess module <list|enable|disable>", "Inspect or toggle modules in config.json."),
            new HelpEntry("core", EssentialsPermissions.CMD_DEBUG, "/ess debug <on|off>", "Toggle verbose debug logging."),
            new HelpEntry("spawn", EssentialsPermissions.CMD_SPAWN, "/spawn [player] [group]", "Teleport to default or group spawn."),
            new HelpEntry("spawn", EssentialsPermissions.CMD_SETSPAWN, "/setspawn [group]", "Set default or group spawn at your location."),
            new HelpEntry("info", EssentialsPermissions.CMD_MOTD, "/motd", "Display the server message of the day."),
            new HelpEntry("info", EssentialsPermissions.CMD_RULES, "/rules", "Display the server rules."),
            new HelpEntry("info", EssentialsPermissions.CMD_INFO, "/info [page]", "Display server info or a custom text page."),
            new HelpEntry("info", EssentialsPermissions.CMD_HELP, "/ehelp [page]", "Display paginated commands available to you.")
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
