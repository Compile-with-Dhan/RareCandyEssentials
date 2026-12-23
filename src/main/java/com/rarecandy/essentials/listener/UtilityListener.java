package com.rarecandy.essentials.listener;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.service.PlayerUtilityService;
import com.rarecandy.essentials.service.WorkstationAndMiscService;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public final class UtilityListener {

    private int tickCounter = 0;

    @SubscribeEvent
    public void onLivingDamage(LivingIncomingDamageEvent event) {
        if (!EssentialsConfig.get().isModuleEnabled("utility")) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player && PlayerUtilityService.isGodMode(player.getUUID())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!EssentialsConfig.get().isModuleEnabled("utility")) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            Scheduler.sync(() -> {
                if (!player.hasDisconnected()) {
                    PlayerUtilityService.applyFlyAndSpeeds(player, PlayerUtilityService.getOrCreate(player.getUUID()));
                }
            });
        }
    }

    @SubscribeEvent
    public void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("utility")) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            if (config.godModeDisableOnWorldChange() && PlayerUtilityService.isGodMode(player.getUUID())) {
                PlayerUtilityService.setGodMode(player.getUUID(), false);
            }
            PlayerUtilityService.applyFlyAndSpeeds(player, PlayerUtilityService.getOrCreate(player.getUUID()));
        }
    }

    @SubscribeEvent
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            tryRunPowerTool(player, event.getItemStack());
        }
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            tryRunPowerTool(player, event.getItemStack());
        }
    }

    @SubscribeEvent
    public void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("utility") || !config.allowUnlimitedItems()) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.gameMode.getGameModeForPlayer() == GameType.CREATIVE) {
            return;
        }
        ItemStack main = player.getMainHandItem();
        if (main.isEmpty()) {
            return;
        }
        String itemId = BuiltInRegistries.ITEM.getKey(main.getItem()).toString();
        if (!WorkstationAndMiscService.hasUnlimitedItem(player.getUUID(), itemId)) {
            return;
        }
        int targetCount = main.getMaxStackSize();
        Scheduler.sync(() -> {
            if (!player.hasDisconnected()) {
                ItemStack current = player.getMainHandItem();
                if (!current.isEmpty() && BuiltInRegistries.ITEM.getKey(current.getItem()).toString().equals(itemId)) {
                    current.setCount(targetCount);
                    player.inventoryMenu.broadcastChanges();
                }
            }
        });
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        tickCounter++;
        if (tickCounter < 20) {
            return;
        }
        tickCounter = 0;
        if (!EssentialsConfig.get().isModuleEnabled("utility")) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            PlayerUtilityService.sweepGodModeHunger(server);
        }
    }

    private static void tryRunPowerTool(ServerPlayer player, ItemStack stack) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("utility") || !config.powerToolEnabled()) {
            return;
        }
        if (stack == null || stack.isEmpty()) {
            return;
        }
        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        String bound = PlayerUtilityService.getPowerTool(player.getUUID(), itemId);
        if (bound == null || bound.isBlank()) {
            return;
        }
        if (!WorkstationAndMiscService.tryConsumePowerToolCooldown(player.getUUID(), System.currentTimeMillis())) {
            return;
        }
        player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), bound);
    }
}
