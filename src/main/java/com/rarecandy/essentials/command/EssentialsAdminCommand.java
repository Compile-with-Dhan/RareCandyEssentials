package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.RareCandyEssentialsMod;
import com.rarecandy.essentials.chat.TablistService;
import com.rarecandy.essentials.config.DiscordConfig;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.config.TextFileStore;
import com.rarecandy.essentials.config.WorthConfig;
import com.rarecandy.essentials.customcmd.CustomCommandConfig;
import com.rarecandy.essentials.customcmd.CustomCommandService;
import com.rarecandy.essentials.discord.DiscordBridgeService;
import com.rarecandy.essentials.discord.DiscordRestClient;
import com.rarecandy.essentials.migration.FtbEssentialsImporter;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.DiagnosticsDumpService;
import com.rarecandy.essentials.service.EssentialsSignService;
import com.rarecandy.essentials.service.JailService;
import com.rarecandy.essentials.service.KitService;
import com.rarecandy.essentials.service.PunishmentService;
import com.rarecandy.essentials.service.VanishService;
import com.rarecandy.essentials.service.WarpService;
import com.rarecandy.essentials.service.WorldTimeWeatherService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.SpawnService;
import com.rarecandy.essentials.storage.UserRepository;
import com.rarecandy.rarecandyapi.bridge.OptionalMods;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class EssentialsAdminCommand {

    private static final Logger LOGGER = LogUtils.getLogger();

    private EssentialsAdminCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(buildTree("essentials"));
        dispatcher.register(buildTree("ess"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildTree(String rootLiteral) {
        return Commands.literal(rootLiteral)
                .requires(source -> EssentialsPermissions.has(source, EssentialsPermissions.ADMIN)
                        || EssentialsPermissions.has(source, EssentialsPermissions.CMD_RELOAD)
                        || EssentialsPermissions.has(source, EssentialsPermissions.CMD_MODULE)
                        || EssentialsPermissions.has(source, EssentialsPermissions.CMD_DEBUG)
                        || EssentialsPermissions.has(source, EssentialsPermissions.CMD_DISCORD_ADMIN))
                .executes(ctx -> showInfo(ctx.getSource()))
                .then(Commands.literal("info")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.ADMIN))
                        .executes(ctx -> showInfo(ctx.getSource())))
                .then(Commands.literal("reload")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_RELOAD))
                        .executes(ctx -> reloadAll(ctx.getSource())))
                .then(Commands.literal("module")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_MODULE))
                        .then(Commands.literal("list")
                                .executes(ctx -> listModules(ctx.getSource())))
                        .then(Commands.literal("enable")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .suggests(CommandHelper.suggest(EssentialsConfig.MODULE_NAMES))
                                        .executes(ctx -> setModule(ctx.getSource(), StringArgumentType.getString(ctx, "name"), true))))
                        .then(Commands.literal("disable")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .suggests(CommandHelper.suggest(EssentialsConfig.MODULE_NAMES))
                                        .executes(ctx -> setModule(ctx.getSource(), StringArgumentType.getString(ctx, "name"), false)))))
                .then(Commands.literal("debug")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_DEBUG))
                        .then(Commands.literal("on")
                                .executes(ctx -> setDebug(ctx.getSource(), true)))
                        .then(Commands.literal("off")
                                .executes(ctx -> setDebug(ctx.getSource(), false))))
                .then(Commands.literal("dump")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.ADMIN))
                        .executes(ctx -> createDiagnosticDump(ctx.getSource())))
                .then(Commands.literal("customcommands")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.ADMIN))
                        .executes(ctx -> listCustomCommands(ctx.getSource())))
                .then(Commands.literal("cc")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.ADMIN))
                        .executes(ctx -> listCustomCommands(ctx.getSource())))
                .then(Commands.literal("import")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.ADMIN))
                        .then(Commands.literal("ftb")
                                .then(Commands.literal("dryrun")
                                        .executes(ctx -> runFtbImport(ctx.getSource(), false, false, null))
                                        .then(Commands.argument("path", StringArgumentType.greedyString())
                                                .executes(ctx -> runFtbImport(ctx.getSource(), false, false, StringArgumentType.getString(ctx, "path")))))
                                .then(Commands.literal("apply")
                                        .executes(ctx -> runFtbImport(ctx.getSource(), true, false, null))
                                        .then(Commands.literal("overwrite")
                                                .executes(ctx -> runFtbImport(ctx.getSource(), true, true, null))
                                                .then(Commands.argument("path", StringArgumentType.greedyString())
                                                        .executes(ctx -> runFtbImport(ctx.getSource(), true, true, StringArgumentType.getString(ctx, "path")))))
                                        .then(Commands.argument("path", StringArgumentType.greedyString())
                                                .executes(ctx -> runFtbImport(ctx.getSource(), true, false, StringArgumentType.getString(ctx, "path")))))))
                .then(Commands.literal("discord")
                        .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_DISCORD_ADMIN))
                        .executes(ctx -> showDiscordStatus(ctx.getSource()))
                        .then(Commands.literal("status")
                                .executes(ctx -> showDiscordStatus(ctx.getSource())))
                        .then(Commands.literal("test")
                                .executes(ctx -> testDiscord(ctx.getSource())))
                        .then(Commands.literal("reload")
                                .executes(ctx -> reloadDiscord(ctx.getSource()))));
    }

    private static int showInfo(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        String apiVersion = resolveModVersion("rarecandyapi");
        String pixelmonVersion = resolveModVersion("pixelmon");
        String dbState = DatabaseManager.isAvailable()
                ? "Online (" + EssentialsDatabase.getBackendName() + ")"
                : "Offline (In-Memory)";
        List<String> enabledModules = new ArrayList<>();
        for (Map.Entry<String, Boolean> entry : config.modules().entrySet()) {
            if (Boolean.TRUE.equals(entry.getValue())) {
                enabledModules.add(entry.getKey());
            }
        }
        String integrations = "EcoBridge=" + flag(OptionalMods.isEcoBridgePresent())
                + ", LuckPerms=" + flag(OptionalMods.isLuckPermsPresent())
                + ", Pixelmon=" + flag(ModList.get() != null && ModList.get().isLoaded("pixelmon"))
                + " (" + pixelmonVersion + ")";

        CommandHelper.sendSuccess(source, locale.infoHeader());
        CommandHelper.sendSuccess(source, "&7Version: &f" + RareCandyEssentialsMod.VERSION);
        CommandHelper.sendSuccess(source, "&7RareCandyAPI: &f" + apiVersion);
        CommandHelper.sendSuccess(source, "&7Database: &f" + dbState);
        CommandHelper.sendSuccess(source, "&7Loaded Users: &f" + UserRepository.getLoadedCount());
        CommandHelper.sendSuccess(source, "&7Loaded Spawns: &f" + SpawnService.size());
        CommandHelper.sendSuccess(source, "&7Loaded Warps: &f" + WarpService.size());
        CommandHelper.sendSuccess(source, "&7Loaded Kits: &f" + KitService.size()
                + " &7(categories=" + KitService.categorySize() + ")");
        CommandHelper.sendSuccess(source, "&7Custom Commands: &f" + CustomCommandConfig.get().commands().size()
                + " &7(enabled=" + CustomCommandConfig.get().enabled() + ")");
        CommandHelper.sendSuccess(source, "&7Worth Entries: &f" + WorthConfig.get().prices().size()
                + " &7| Registered Signs: &f" + EssentialsSignService.size());
        CommandHelper.sendSuccess(source, "&7Moderation: &fmutes=" + PunishmentService.getActiveMuteCount()
                + ", jails=" + JailService.getActiveJailCount()
                + ", vanished=" + VanishService.getVanishedCount());
        CommandHelper.sendSuccess(source, "&7World Overrides: &f" + WorldTimeWeatherService.getActiveOverrideCount()
                + " &7(respawnPriority=" + config.respawnPriority() + ")");
        CommandHelper.sendSuccess(source, "&7Active Modules: &f" + String.join(", ", enabledModules));
        CommandHelper.sendSuccess(source, "&7Integrations: &f" + integrations);
        CommandHelper.sendSuccess(source, "&7Tablist: &f" + TablistService.getStatusSummary());
        CommandHelper.sendSuccess(source, "&7EcoBridge Coexistence: &frespectEcoBridge=" + config.respectEcoBridge()
                + ", enableRootEcoCommands=" + config.enableRootEcoCommands());
        CommandHelper.sendSuccess(source, "&7Debug: &f" + (config.debug() ? "on" : "off"));
        return 1;
    }

    private static int reloadAll(CommandSourceStack source) {
        Path configRoot = FMLPaths.CONFIGDIR.get();
        List<String> issues = new ArrayList<>();
        int spawns = 0;
        int warps = 0;

        try {
            EssentialsConfig.loadWithReport(configRoot, issues);
            TablistService.evaluateState(EssentialsConfig.get());
            TablistService.refreshAll(source.getServer());
        } catch (Exception ex) {
            issues.add("toml configs");
            LOGGER.error("[RareCandyEssentials] Failed to reload TOML config files: {}", ex.getMessage(), ex);
        }

        try {
            LocaleConfig.load(configRoot);
        } catch (Exception ex) {
            issues.add("lang/messages.toml");
            LOGGER.error("[RareCandyEssentials] Failed to reload lang/messages.toml: {}", ex.getMessage(), ex);
        }

        try {
            TextFileStore.load(configRoot);
        } catch (Exception ex) {
            issues.add("text files");
            LOGGER.error("[RareCandyEssentials] Failed to reload text files: {}", ex.getMessage(), ex);
        }

        try {
            WorthConfig.load(configRoot);
        } catch (Exception ex) {
            issues.add("config/economy.toml");
            LOGGER.error("[RareCandyEssentials] Failed to reload worth prices from config/economy.toml: {}", ex.getMessage(), ex);
        }

        try {
            DiscordConfig.load(configRoot);
            DiscordBridgeService.reload();
        } catch (Exception ex) {
            issues.add("config/discord.toml");
            LOGGER.error("[RareCandyEssentials] Failed to reload config/discord.toml: {}", ex.getMessage(), ex);
        }

        try {
            CustomCommandConfig.load(configRoot);
        } catch (Exception ex) {
            issues.add("config/custom_commands.toml");
            LOGGER.error("[RareCandyEssentials] Failed to reload config/custom_commands.toml: {}", ex.getMessage(), ex);
        }

        try {
            KitService.reload(configRoot);
        } catch (Exception ex) {
            issues.add("config/kits.toml");
            LOGGER.error("[RareCandyEssentials] Failed to reload config/kits.toml and kits/*.toml: {}", ex.getMessage(), ex);
        }

        try {
            if (DatabaseManager.isAvailable()) {
                spawns = SpawnService.reloadFromDatabase();
                warps = WarpService.reloadFromDatabase();
                JailService.reloadFromDatabase();
                EssentialsSignService.reloadFromDatabase();
            } else {
                spawns = SpawnService.size();
                warps = WarpService.size();
            }
        } catch (Exception ex) {
            issues.add("spawns/warps");
            LOGGER.error("[RareCandyEssentials] Failed to reload spawns/warps: {}", ex.getMessage(), ex);
        }

        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (EssentialsConfig.get().debug()) {
            LOGGER.info("[RareCandyEssentials] Debug reload completed (spawns={}, warps={}, issues={}).", spawns, warps, issues);
        }

        if (issues.isEmpty()) {
            String msg = LocaleConfig.render(locale.reloadSuccess(), Map.of(
                    "spawns", String.valueOf(spawns),
                    "warps", String.valueOf(warps)
            ));
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, msg));
        } else {
            String msg = LocaleConfig.render(locale.reloadPartialFailure(), Map.of("issues", String.join(", ", issues)));
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
        }
        return 1;
    }

    private static int listModules(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        CommandHelper.sendSuccess(source, locale.moduleListHeader());
        for (Map.Entry<String, Boolean> entry : config.modules().entrySet()) {
            String state = Boolean.TRUE.equals(entry.getValue()) ? "&aenabled" : "&cdisabled";
            String line = LocaleConfig.render(locale.moduleListEntry(), Map.of(
                    "module", entry.getKey(),
                    "state", state
            ));
            CommandHelper.sendSuccess(source, line);
        }
        return 1;
    }

    private static int setModule(CommandSourceStack source, String rawName, boolean enabled) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        String name = rawName != null ? rawName.trim().toLowerCase(Locale.ROOT) : "";
        if (!EssentialsConfig.isValidModule(name)) {
            String msg = LocaleConfig.render(locale.moduleUnknown(), Map.of("module", name));
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
            return 0;
        }
        if ("core".equals(name) && !enabled) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.moduleCoreLocked()));
            return 0;
        }
        EssentialsConfig.ConfigSnapshot updated = EssentialsConfig.get().withModuleEnabled(name, enabled);
        boolean saved = EssentialsConfig.saveModules(FMLPaths.CONFIGDIR.get(), updated);
        if (!saved) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cFailed to write config/core.toml."));
            return 0;
        }
        String state = enabled ? "enabled" : "disabled";
        String msg = LocaleConfig.render(locale.moduleUpdated(), Map.of("module", name, "state", state));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, msg));
        return 1;
    }

    private static int setDebug(CommandSourceStack source, boolean enabled) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        EssentialsConfig.ConfigSnapshot updated = EssentialsConfig.get().withDebug(enabled);
        boolean saved = EssentialsConfig.saveModules(FMLPaths.CONFIGDIR.get(), updated);
        if (!saved) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cFailed to write config/core.toml."));
            return 0;
        }
        String state = enabled ? "on" : "off";
        String msg = LocaleConfig.render(locale.debugUpdated(), Map.of("state", state));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, msg));
        LOGGER.info("[RareCandyEssentials] Debug logging set to {}.", state);
        return 1;
    }

    private static int listCustomCommands(CommandSourceStack source) {
        CustomCommandConfig.Snapshot snapshot = CustomCommandConfig.get();
        CommandHelper.sendSuccess(source, "<#33CCFF>--- Custom Commands (global=" + (snapshot.enabled() ? "enabled" : "disabled") + ") ---");
        if (snapshot.commands().isEmpty()) {
            CommandHelper.sendSuccess(source, "&7No entries defined in config/custom_commands.toml.");
            return 1;
        }
        boolean anyNeedsRestart = false;
        for (CustomCommandConfig.CustomCommandDef def : snapshot.commands().values()) {
            boolean registered = CustomCommandService.isRootRegistered(def.name());
            if (def.enabled() && !registered) {
                anyNeedsRestart = true;
            }
            String state = def.enabled()
                    ? (registered ? "&aenabled" : "&eenabled (restart to register)")
                    : "&cdisabled";
            CommandHelper.sendSuccess(source, "&e/" + def.name() + " &7[" + state + "&7]"
                    + " &7perm=&f" + def.permission()
                    + " &7cd=&f" + def.cooldownSeconds() + "s"
                    + " &7cost=&f" + def.cost().stripTrailingZeros().toPlainString() + " " + def.currency());
        }
        if (anyNeedsRestart) {
            CommandHelper.sendSuccess(source, "&eRestart the server to register newly added or enabled command names.");
        }
        return 1;
    }

    private static int createDiagnosticDump(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        String content = DiagnosticsDumpService.buildDumpContent(source.getServer(), RareCandyEssentialsMod.VERSION);
        try {
            Path file = DiagnosticsDumpService.writeDumpFile(FMLPaths.CONFIGDIR.get(), content);
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.dumpCreated(), Map.of("path", file.toString()))));
            return 1;
        } catch (Exception ex) {
            LOGGER.error("[RareCandyEssentials] Failed to write diagnostic dump: {}", ex.getMessage(), ex);
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cFailed to write diagnostic dump: " + ex.getMessage()));
            return 0;
        }
    }

    private static int runFtbImport(CommandSourceStack source, boolean apply, boolean overwrite, String customPath) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Path targetDir = (customPath != null && !customPath.isBlank())
                ? Path.of(customPath.trim())
                : source.getServer().getWorldPath(LevelResource.ROOT);
        String mode = apply ? (overwrite ? "apply (overwrite)" : "apply (skip conflicts)") : "dryrun";
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                "&7Starting FTB Essentials import [" + mode + "] from &f" + targetDir + "&7..."));
        Scheduler.async(() -> {
            FtbEssentialsImporter.ImportReport report = FtbEssentialsImporter.runImport(targetDir, apply, overwrite);
            Scheduler.sync(() -> {
                if (apply && report.warpsImported() > 0 && DatabaseManager.isAvailable()) {
                    WarpService.reloadFromDatabase();
                }
                CommandHelper.sendSuccess(source, "<#33CCFF>--- FTB Import Summary (" + mode + ") ---");
                CommandHelper.sendSuccess(source, "&7Files scanned: &f" + report.filesScanned()
                        + " &7| Malformed: &f" + report.malformedFiles());
                CommandHelper.sendSuccess(source, "&7Players: &f" + report.playersFound()
                        + " &7| Homes: &f" + report.homesFound() + " (imported=" + report.homesImported() + ")");
                CommandHelper.sendSuccess(source, "&7Warps: &f" + report.warpsFound()
                        + " (imported=" + report.warpsImported() + ") &7| Nicks: &f"
                        + report.nicknamesFound() + " (imported=" + report.nicknamesImported() + ")");
                CommandHelper.sendSuccess(source, "&7Conflicts: &f" + report.conflicts()
                        + " &7| Skipped invalid: &f" + report.skippedInvalid());
            });
        });
        return 1;
    }

    private static int showDiscordStatus(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        DiscordBridgeService.StatusSnapshot status = DiscordBridgeService.getStatusSnapshot();
        CommandHelper.sendSuccess(source, locale.discordStatusHeader());
        CommandHelper.sendSuccess(source, "&7Module Enabled: &f" + status.moduleEnabled()
                + " &7| Config Enabled: &f" + status.configEnabled()
                + " &7| Token Set: &f" + status.tokenConfigured());
        CommandHelper.sendSuccess(source, "&7Gateway State: &f" + status.gatewayState()
                + " &7| Last Close Code: &f" + status.lastCloseCode());
        CommandHelper.sendSuccess(source, "&7Diagnostic: &f" + status.lastDiagnostic());
        CommandHelper.sendSuccess(source, "&7Linked Accounts: &f" + status.linkedCount()
                + " &7| Console Appender: &f" + status.consoleAttached());
        return 1;
    }

    private static int testDiscord(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, "&7Testing Discord REST token, channels, and webhooks..."));
        DiscordBridgeService.runDiagnosticsAsync().whenComplete((report, error) -> Scheduler.sync(() -> {
            if (error != null) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cDiscord diagnostic failed: " + error.getMessage()));
                return;
            }
            CommandHelper.sendSuccess(source, locale.discordStatusHeader());
            for (DiscordRestClient.RestCheckResult check : report.checks()) {
                String tag = check.ok() ? "&a[OK]" : "&c[FAIL]";
                CommandHelper.sendSuccess(source, tag + " &7" + check.label() + ": &f" + check.detail());
            }
        }));
        return 1;
    }

    private static int reloadDiscord(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        try {
            DiscordConfig.load(FMLPaths.CONFIGDIR.get());
            DiscordBridgeService.reload();
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, "&aReloaded discord.toml and restarted Discord bridge."));
            return 1;
        } catch (Exception ex) {
            LOGGER.error("[RareCandyEssentials] Failed to reload discord.toml: {}", ex.getMessage(), ex);
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cFailed to reload discord.toml: " + ex.getMessage()));
            return 0;
        }
    }

    private static String resolveModVersion(String modId) {
        try {
            ModList modList = ModList.get();
            if (modList == null) {
                return "unknown";
            }
            return modList.getModContainerById(modId)
                    .map(container -> container.getModInfo().getVersion().toString())
                    .orElse("missing");
        } catch (Exception ex) {
            LOGGER.warn("[RareCandyEssentials] Could not resolve version for mod '{}': {}", modId, ex.getMessage());
            return "unknown";
        }
    }

    private static String flag(boolean present) {
        return present ? "yes" : "no";
    }
}
