package com.rarecandy.essentials.listener;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.service.DeathAndRespawnService;
import com.rarecandy.essentials.service.EntityControlService;
import com.rarecandy.essentials.service.WorldTimeWeatherService;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public final class WorldAndDeathListener {

    private int tickCounter = 0;

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DeathAndRespawnService.captureOnDeath(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onLivingDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && DeathAndRespawnService.hasPendingInventory(player.getUUID())) {
            event.getDrops().clear();
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onLivingExperienceDrop(LivingExperienceDropEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && DeathAndRespawnService.hasPendingXp(player.getUUID())) {
            event.setDroppedExperience(0);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath()) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer newPlayer) {
            DeathAndRespawnService.restoreOnClone(newPlayer);
        }
    }

    @SubscribeEvent
    public void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!EssentialsConfig.get().isModuleEnabled("world")) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            WorldTimeWeatherService.reapplyForPlayer(player);
        }
    }

    @SubscribeEvent
    public void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (EssentialsConfig.get().funCommandsBreakBlocks()) {
            return;
        }
        Explosion explosion = event.getExplosion();
        Entity direct = explosion.getDirectSourceEntity();
        Entity indirect = explosion.getIndirectSourceEntity();
        if (hasFunTag(direct) || hasFunTag(indirect)) {
            event.getAffectedBlocks().clear();
        }
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        tickCounter++;
        if (tickCounter < 20) {
            return;
        }
        tickCounter = 0;
        if (!EssentialsConfig.get().isModuleEnabled("world")) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            WorldTimeWeatherService.sweepPersonalTime(server);
        }
    }

    private static boolean hasFunTag(Entity entity) {
        return entity != null && entity.getTags().contains(EntityControlService.FUN_EXPLOSIVE_TAG);
    }
}
