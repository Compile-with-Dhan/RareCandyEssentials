package com.rarecandy.essentials;

import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.command.CommandRegistrar;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.config.TextFileStore;
import com.rarecandy.essentials.listener.PlayerLifecycleListener;
import com.rarecandy.essentials.service.HomeService;
import com.rarecandy.essentials.service.TeleportService;
import com.rarecandy.essentials.service.TpaService;
import com.rarecandy.essentials.service.WarpService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.SpawnService;
import com.rarecandy.essentials.storage.UserRepository;
import com.rarecandy.rarecandyapi.database.DatabaseManager;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.slf4j.Logger;

import java.nio.file.Path;

@Mod(RareCandyEssentialsMod.MOD_ID)
public class RareCandyEssentialsMod {

    public static final String MOD_ID = "rarecandyessentials";
    public static final String VERSION = "0.2.0-alpha.1";
    private static final Logger LOGGER = LogUtils.getLogger();

    public RareCandyEssentialsMod(IEventBus modEventBus) {
        modEventBus.addListener(this::onCommonSetup);
        NeoForge.EVENT_BUS.addListener(this::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(this::onServerStarting);
        NeoForge.EVENT_BUS.addListener(this::onServerStarted);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, this::onServerStopping);
        NeoForge.EVENT_BUS.addListener(this::onServerStopped);
        NeoForge.EVENT_BUS.register(new PlayerLifecycleListener());
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        Path configRoot = FMLPaths.CONFIGDIR.get();
        EssentialsConfig.load(configRoot);
        LocaleConfig.load(configRoot);
        TextFileStore.load(configRoot);
        LOGGER.info("[RareCandyEssentials] Common setup complete (v{}).", VERSION);
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        CommandRegistrar.register(event.getDispatcher());
    }

    private void onServerStarting(ServerStartingEvent event) {
        Path configRoot = FMLPaths.CONFIGDIR.get();
        EssentialsConfig.load(configRoot);
        LocaleConfig.load(configRoot);
        TextFileStore.load(configRoot);

        if (!DatabaseManager.isInitialized()) {
            DatabaseManager.initStandalone(configRoot.resolve("rarecandyapi"));
        }
        boolean dbReady = EssentialsDatabase.init();
        if (dbReady) {
            int spawnCount = SpawnService.reloadFromDatabase();
            int warpCount = WarpService.reloadFromDatabase();
            LOGGER.info("[RareCandyEssentials] Database ready ({}), loaded {} spawn(s) and {} warp(s).",
                    EssentialsDatabase.getBackendName(), spawnCount, warpCount);
        } else {
            LOGGER.warn("[RareCandyEssentials] Running without active database persistence.");
        }
        UserRepository.startPeriodicFlush();
    }

    private void onServerStarted(ServerStartedEvent event) {
        LOGGER.info("[RareCandyEssentials] Started v{} (respectEcoBridge={}, enableRootEcoCommands={}).",
                VERSION,
                EssentialsConfig.get().respectEcoBridge(),
                EssentialsConfig.get().enableRootEcoCommands());
    }

    private void onServerStopping(ServerStoppingEvent event) {
        UserRepository.stopPeriodicFlush();
        int flushed = UserRepository.flushAllSync(System.currentTimeMillis());
        LOGGER.info("[RareCandyEssentials] Flushed {} user record(s) before shutdown.", flushed);
        UserRepository.clearCache();
        SpawnService.clear();
        WarpService.clearAll();
        HomeService.clearAll();
        TpaService.clearAll();
        TeleportService.clearAll();
    }

    private void onServerStopped(ServerStoppedEvent event) {
        EssentialsDatabase.resetState();
        UserRepository.clearCache();
        SpawnService.clear();
        WarpService.clearAll();
        HomeService.clearAll();
        TpaService.clearAll();
        TeleportService.clearAll();
    }
}
