package com.rarecandy.essentials.listener;

import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.command.InfoCommands;
import com.rarecandy.essentials.command.SpawnCommand;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.storage.SpawnService;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.essentials.storage.UserRepository;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import com.rarecandy.rarecandyapi.text.MessageUtil;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.slf4j.Logger;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class PlayerLifecycleListener {

    private static final Logger LOGGER = LogUtils.getLogger();

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        UUID uuid = player.getUUID();
        String name = player.getGameProfile().getName();
        StoredLocation joinLocation = captureLocation(player);
        long nowMs = System.currentTimeMillis();

        UserRepository.loadOnLoginAsync(uuid, name, joinLocation, nowMs).whenComplete((userData, error) -> {
            if (error != null) {
                LOGGER.error("[RareCandyEssentials] Async login load failed for {} ({}): {}", name, uuid, error.getMessage());
                return;
            }
            Scheduler.sync(() -> {
                if (player.hasDisconnected()) {
                    return;
                }
                EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
                LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();

                if (userData.isFirstJoinSession()) {
                    if (config.isModuleEnabled("spawn") && config.teleportToSpawnOnFirstJoin()) {
                        Optional<SpawnService.ResolvedSpawn> spawnOpt = SpawnService.resolveByGroup(config.firstJoinSpawnGroup());
                        spawnOpt.ifPresent(spawn -> SpawnCommand.teleportToResolvedSpawn(player, spawn));
                    }
                    if (config.announceFirstJoin()) {
                        String welcome = LocaleConfig.render(locale.firstJoinBroadcast(), Map.of("player", name));
                        MessageUtil.broadcast(welcome);
                    }
                    if (config.debug()) {
                        LOGGER.info("[RareCandyEssentials] Handled first join for {} ({}).", name, uuid);
                    }
                }

                if (config.isModuleEnabled("info") && config.showMotdOnJoin()) {
                    InfoCommands.sendMotdToPlayer(player);
                }
            });
        });
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        UserRepository.recordQuit(player.getUUID(), captureLocation(player), System.currentTimeMillis());
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (event.isEndConquered()) {
            return;
        }
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("spawn") || !config.respawnAtSpawn()) {
            return;
        }
        Optional<SpawnService.ResolvedSpawn> spawnOpt = SpawnService.resolveSpawn(player, null);
        if (spawnOpt.isEmpty()) {
            return;
        }
        SpawnService.ResolvedSpawn resolved = spawnOpt.get();
        Scheduler.sync(() -> {
            if (!player.hasDisconnected()) {
                SpawnCommand.teleportToResolvedSpawn(player, resolved);
            }
        });
    }

    private static StoredLocation captureLocation(ServerPlayer player) {
        return new StoredLocation(
                player.serverLevel().dimension().location().toString(),
                player.getX(),
                player.getY(),
                player.getZ(),
                player.getYRot(),
                player.getXRot()
        );
    }
}
