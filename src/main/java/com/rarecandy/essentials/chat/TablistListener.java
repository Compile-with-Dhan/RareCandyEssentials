package com.rarecandy.essentials.chat;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class TablistListener {

    @SubscribeEvent
    public void onTabListNameFormat(PlayerEvent.TabListNameFormat event) {
        if (!TablistService.isActive()) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            event.setDisplayName(TablistService.buildTablistComponent(player));
        }
    }
}
