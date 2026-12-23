package com.rarecandy.essentials.listener;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.AfkService;
import com.rarecandy.essentials.service.IgnoreService;
import com.rarecandy.essentials.service.NicknameService;
import com.rarecandy.rarecandyapi.permission.PermissionHelper;
import com.rarecandy.rarecandyapi.text.MessageUtil;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.Locale;

public final class ChatAndActivityListener {

    private int tickCounter = 0;

    @SubscribeEvent
    public void onServerChat(ServerChatEvent event) {
        ServerPlayer player = event.getPlayer();
        if (player == null) {
            return;
        }
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (config.isModuleEnabled("afk") && config.afkCancelOnChat()) {
            AfkService.recordActivity(player, System.currentTimeMillis(), false);
        }

        if (!config.isModuleEnabled("chat") || !config.enableChatFormatting()) {
            return;
        }

        String rawText = event.getRawText();
        String messageText = EssentialsPermissions.hasBypass(player, EssentialsPermissions.CHAT_COLOR)
                ? rawText
                : ColorUtils.stripColors(rawText);
        String prefix = PermissionHelper.getPrefix(player);
        String suffix = PermissionHelper.getSuffix(player);
        String displayName = NicknameService.getFormattedDisplayName(player.getUUID(), player.getGameProfile().getName());

        String formatted = config.chatFormat()
                .replace("{prefix}", prefix != null ? prefix : "")
                .replace("{suffix}", suffix != null ? suffix : "")
                .replace("{displayname}", displayName)
                .replace("{player}", player.getGameProfile().getName())
                .replace("{message}", messageText);
        Component component = ColorUtils.format(formatted, player);

        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        event.setCanceled(true);
        boolean senderIgnoreExempt = EssentialsPermissions.hasBypass(player, EssentialsPermissions.IGNORE_EXEMPT);
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
            if (!senderIgnoreExempt && IgnoreService.isIgnoring(viewer.getUUID(), player.getUUID())) {
                continue;
            }
            MessageUtil.send(viewer, component);
        }
        server.sendSystemMessage(component);
    }

    @SubscribeEvent
    public void onCommand(CommandEvent event) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("afk") || !config.afkCancelOnCommand()) {
            return;
        }
        CommandSourceStack source = event.getParseResults().getContext().getSource();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        String raw = event.getParseResults().getReader().getString();
        String trimmed = raw != null ? raw.trim().toLowerCase(Locale.ROOT) : "";
        if (trimmed.equals("afk") || trimmed.startsWith("afk ") || trimmed.equals("/afk") || trimmed.startsWith("/afk ")) {
            return;
        }
        AfkService.recordActivity(player, System.currentTimeMillis(), false);
    }

    @SubscribeEvent
    public void onNameFormat(PlayerEvent.NameFormat event) {
        if (!EssentialsConfig.get().isModuleEnabled("chat")) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            if (NicknameService.getNickname(player.getUUID()).isPresent()) {
                event.setDisplayname(NicknameService.buildDisplayComponent(player.getUUID(), player.getGameProfile().getName()));
            }
        }
    }

    @SubscribeEvent
    public void onTabListNameFormat(PlayerEvent.TabListNameFormat event) {
        if (!EssentialsConfig.get().isModuleEnabled("chat")) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            if (NicknameService.getNickname(player.getUUID()).isPresent()) {
                event.setDisplayName(NicknameService.buildDisplayComponent(player.getUUID(), player.getGameProfile().getName()));
            }
        }
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        tickCounter++;
        if (tickCounter < 20) {
            return;
        }
        tickCounter = 0;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            AfkService.sweepOnlinePlayers(server, System.currentTimeMillis());
        }
    }
}
