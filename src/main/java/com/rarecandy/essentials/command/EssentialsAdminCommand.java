package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.RareCandyEssentialsMod;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.config.TextFileStore;
import com.rarecandy.essentials.config.WorthConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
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
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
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
                        || EssentialsPermissions.has(source, EssentialsPermissions.CMD_DEBUG))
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
                                .executes(ctx -> setDebug(ctx.getSource(), false))));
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
        CommandHelper.sendSuccess(source, "&7Loaded Kits: &f" + KitService.snapshotKits().size());
        CommandHelper.sendSuccess(source, "&7Worth Entries: &f" + WorthConfig.get().prices().size()
                + " &7| Registered Signs: &f" + EssentialsSignService.size());
        CommandHelper.sendSuccess(source, "&7Moderation: &fmutes=" + PunishmentService.getActiveMuteCount()
                + ", jails=" + JailService.getActiveJailCount()
                + ", vanished=" + VanishService.getVanishedCount());
        CommandHelper.sendSuccess(source, "&7World Overrides: &f" + WorldTimeWeatherService.getActiveOverrideCount()
                + " &7(respawnPriority=" + config.respawnPriority() + ")");
        CommandHelper.sendSuccess(source, "&7Active Modules: &f" + String.join(", ", enabledModules));
        CommandHelper.sendSuccess(source, "&7Integrations: &f" + integrations);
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
            EssentialsConfig.load(configRoot);
        } catch (Exception ex) {
            issues.add("config.json");
            LOGGER.error("[RareCandyEssentials] Failed to reload config.json: {}", ex.getMessage(), ex);
        }

        try {
            LocaleConfig.load(configRoot);
        } catch (Exception ex) {
            issues.add("messages.json");
            LOGGER.error("[RareCandyEssentials] Failed to reload messages.json: {}", ex.getMessage(), ex);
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
            issues.add("worth.json");
            LOGGER.error("[RareCandyEssentials] Failed to reload worth.json: {}", ex.getMessage(), ex);
        }

        try {
            if (DatabaseManager.isAvailable()) {
                spawns = SpawnService.reloadFromDatabase();
                warps = WarpService.reloadFromDatabase();
                JailService.reloadFromDatabase();
                KitService.reloadFromDatabase();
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
        boolean saved = EssentialsConfig.save(FMLPaths.CONFIGDIR.get(), updated);
        if (!saved) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cFailed to write config.json."));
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
        boolean saved = EssentialsConfig.save(FMLPaths.CONFIGDIR.get(), updated);
        if (!saved) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cFailed to write config.json."));
            return 0;
        }
        String state = enabled ? "on" : "off";
        String msg = LocaleConfig.render(locale.debugUpdated(), Map.of("state", state));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, msg));
        LOGGER.info("[RareCandyEssentials] Debug logging set to {}.", state);
        return 1;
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
