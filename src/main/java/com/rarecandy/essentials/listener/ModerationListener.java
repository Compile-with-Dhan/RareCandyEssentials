package com.rarecandy.essentials.listener;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.service.JailService;
import com.rarecandy.essentials.service.PunishmentService;
import com.rarecandy.essentials.service.VanishService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.Map;
import java.util.Optional;

public final class ModerationListener {

    private int tickCounter = 0;

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onServerChat(ServerChatEvent event) {
        if (!EssentialsConfig.get().isModuleEnabled("moderation")) {
            return;
        }
        ServerPlayer player = event.getPlayer();
        if (player == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Optional<PunishmentService.ActiveMute> muteOpt = PunishmentService.getActiveMute(player.getUUID(), now);
        if (muteOpt.isEmpty()) {
            return;
        }
        event.setCanceled(true);
        PunishmentService.ActiveMute mute = muteOpt.get();
        String remaining = mute.expiresAtMs() > 0L
                ? TimeUtil.formatDuration(Math.max(0L, mute.expiresAtMs() - now))
                : "permanent";
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.muteBlockedChat(), Map.of("remaining", remaining))));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onCommand(CommandEvent event) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("moderation")) {
            return;
        }
        CommandSourceStack source = event.getParseResults().getContext().getSource();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        String raw = event.getParseResults().getReader().getString();
        long now = System.currentTimeMillis();
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();

        if (JailService.isJailed(player.getUUID()) && !JailService.isCommandAllowedInJail(raw, config.jailAllowedCommands())) {
            event.setCanceled(true);
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.jailBlockedAction()));
            return;
        }

        if (PunishmentService.getActiveMute(player.getUUID(), now).isPresent()
                && PunishmentService.isCommandBlockedWhileMuted(raw, config.muteBlockedCommands())) {
            event.setCanceled(true);
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.muteBlockedCmd()));
        }
    }

    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!EssentialsConfig.get().isModuleEnabled("moderation")) {
            return;
        }
        if (event.getPlayer() instanceof ServerPlayer player && JailService.isJailed(player.getUUID())) {
            event.setCanceled(true);
            LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, locale.jailBlockedAction()));
        }
    }

    @SubscribeEvent
    public void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (!EssentialsConfig.get().isModuleEnabled("moderation")) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player && JailService.isJailed(player.getUUID())) {
            event.setCanceled(true);
            LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, locale.jailBlockedAction()));
        }
    }

    @SubscribeEvent
    public void onLivingDamage(LivingIncomingDamageEvent event) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("moderation") || !config.jailInvulnerable()) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player && JailService.isJailed(player.getUUID())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onLivingChangeTarget(LivingChangeTargetEvent event) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("moderation") || !config.vanishPreventMobAggro()) {
            return;
        }
        if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer player
                && VanishService.isVanished(player.getUUID())) {
            event.setNewAboutToBeSetTarget(null);
        }
    }

    @SubscribeEvent
    public void onItemPickup(ItemEntityPickupEvent.Pre event) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("moderation") || !config.vanishPreventPickup()) {
            return;
        }
        if (event.getPlayer() instanceof ServerPlayer player
                && VanishService.isVanished(player.getUUID())) {
            event.setCanPickup(TriState.FALSE);
        }
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("moderation") || !config.vanishSilentContainerPeek()) {
            return;
        }
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || !VanishService.isVanished(player.getUUID())) {
            return;
        }
        if (VanishService.trySilentContainerPeek(player, player.serverLevel(), event.getPos())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent
    public void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!EssentialsConfig.get().isModuleEnabled("moderation")) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            if (VanishService.isVanished(player.getUUID())) {
                VanishService.hideFromAllNonSeers(player);
            }
            VanishService.applyAllVanishedToViewer(player);
        }
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        tickCounter++;
        if (tickCounter < 20) {
            return;
        }
        tickCounter = 0;
        if (!EssentialsConfig.get().isModuleEnabled("moderation")) {
            return;
        }
        long now = System.currentTimeMillis();
        PunishmentService.sweepExpiredMutes(now);
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            JailService.sweepJailedPlayers(server, now);
        }
    }
}
