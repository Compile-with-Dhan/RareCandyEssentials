package com.rarecandy.essentials.listener;

import com.rarecandy.essentials.discord.DiscordBridgeService;
import com.rarecandy.essentials.service.PunishmentService;
import com.rarecandy.essentials.service.StaffChatAndBroadcastService;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;

import java.util.Optional;

public final class DiscordBridgeListener {

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onServerChat(ServerChatEvent event) {
        if (event.isCanceled()) {
            return;
        }
        ServerPlayer player = event.getPlayer();
        if (player == null) {
            return;
        }
        if (StaffChatAndBroadcastService.isInStaffChat(player.getUUID())) {
            return;
        }
        if (PunishmentService.getActiveMute(player.getUUID(), System.currentTimeMillis()).isPresent()) {
            return;
        }
        DiscordBridgeService.relayChatMessage(player, event.getRawText());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Component deathMsg = player.getCombatTracker().getDeathMessage();
        DiscordBridgeService.relayDeath(player, deathMsg != null ? deathMsg.getString() : "");
    }

    @SubscribeEvent
    public void onAdvancementEarned(AdvancementEvent.AdvancementEarnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Optional<DisplayInfo> displayOpt = event.getAdvancement().value().display();
        if (displayOpt.isEmpty()) {
            return;
        }
        DisplayInfo display = displayOpt.get();
        if (!display.shouldAnnounceChat()) {
            return;
        }
        String title = display.getTitle() != null ? display.getTitle().getString() : "";
        DiscordBridgeService.relayAdvancement(player, title);
    }
}
