package com.rarecandy.essentials.listener;

import com.rarecandy.essentials.chat.RankPlaceholderResolver;
import com.rarecandy.essentials.chat.TablistService;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.discord.DiscordBridgeService;
import com.rarecandy.essentials.service.AfkService;
import com.rarecandy.essentials.service.CommandCooldownService;
import com.rarecandy.essentials.service.IgnoreService;
import com.rarecandy.essentials.service.NicknameService;
import com.rarecandy.essentials.service.StaffChatAndBroadcastService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.permission.PermissionHelper;
import com.rarecandy.rarecandyapi.text.MessageUtil;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.Locale;
import java.util.Map;

public final class ChatAndActivityListener {

    private int tickCounter = 0;

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onServerChat(ServerChatEvent event) {
        ServerPlayer player = event.getPlayer();
        if (player == null) {
            return;
        }
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (config.isModuleEnabled("afk") && config.afkCancelOnChat()) {
            AfkService.recordActivity(player, System.currentTimeMillis(), false);
        }

        if (config.isModuleEnabled("chat") && config.staffChatEnabled()) {
            boolean hasStaffPerm = EssentialsPermissions.has(player, EssentialsPermissions.CMD_STAFFCHAT);
            if (StaffChatAndBroadcastService.isInStaffChat(player.getUUID())) {
                if (!hasStaffPerm) {
                    StaffChatAndBroadcastService.clearToggle(player.getUUID());
                } else {
                    event.setCanceled(true);
                    StaffChatAndBroadcastService.sendStaffChat(player.getServer(), player, event.getRawText());
                    return;
                }
            }
            if (hasStaffPerm) {
                String triggered = StaffChatAndBroadcastService.extractStaffTriggerMessage(
                        event.getRawText(), config.staffChatTriggerPrefix());
                if (!triggered.isEmpty()) {
                    event.setCanceled(true);
                    StaffChatAndBroadcastService.sendStaffChat(player.getServer(), player, triggered);
                    return;
                }
            }
        }

        if (!config.isModuleEnabled("chat") || !config.enableChatFormatting()) {
            return;
        }

        String rawText = event.getRawText();
        boolean isGlobalShout = false;
        int chatRadius = config.chatRadius();
        if (chatRadius > 0 && rawText.startsWith("!") && rawText.length() > 1
                && EssentialsPermissions.has(player, EssentialsPermissions.CHAT_SHOUT)) {
            isGlobalShout = true;
            rawText = rawText.substring(1).trim();
        }
        String messageText = EssentialsPermissions.hasBypass(player, EssentialsPermissions.CHAT_COLOR)
                ? rawText
                : ColorUtils.stripColors(rawText);
        String prefix = PermissionHelper.getPrefix(player);
        String suffix = PermissionHelper.getSuffix(player);
        String displayName = NicknameService.getFormattedDisplayName(player.getUUID(), player.getGameProfile().getName());
        String primaryGroup = PermissionHelper.getPrimaryGroup(player).orElse("default").toLowerCase(Locale.ROOT);
        String formatTemplate = config.groupChatFormats().getOrDefault(primaryGroup, config.chatFormat());
        if (chatRadius > 0 && isGlobalShout) {
            formatTemplate = "&6[Global] &r" + formatTemplate;
        }

        String formatted = RankPlaceholderResolver.formatTemplate(
                formatTemplate,
                prefix,
                suffix,
                primaryGroup,
                player.getGameProfile().getName(),
                displayName,
                messageText
        );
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
            if (chatRadius > 0 && !isGlobalShout) {
                if (!viewer.serverLevel().dimension().equals(player.serverLevel().dimension())) {
                    continue;
                }
                if (!StaffChatAndBroadcastService.isWithinChatRadius(
                        player.getX(), player.getZ(), viewer.getX(), viewer.getZ(), chatRadius)) {
                    continue;
                }
            }
            MessageUtil.send(viewer, component);
        }
        server.sendSystemMessage(component);
        if (chatRadius <= 0 || isGlobalShout) {
            DiscordBridgeService.relayChatMessage(player, messageText);
        }
    }

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public void onCommand(CommandEvent event) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        CommandSourceStack source = event.getParseResults().getContext().getSource();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        String raw = event.getParseResults().getReader().getString();
        long now = System.currentTimeMillis();

        if (config.commandCooldownsEnabled()) {
            String label = CommandCooldownService.normalizeLabel(raw);
            long cdSeconds = CommandCooldownService.getConfiguredCooldownSeconds(label);
            if (cdSeconds > 0L
                    && !EssentialsPermissions.hasBypass(player, EssentialsPermissions.COMMANDCOOLDOWN_BYPASS)
                    && !EssentialsPermissions.hasBypass(player, EssentialsPermissions.COMMANDCOOLDOWN_BYPASS_PREFIX + label)) {
                long remaining = CommandCooldownService.checkRemainingMillis(player.getUUID(), label, now);
                if (remaining > 0L) {
                    event.setCanceled(true);
                    LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                    CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                            LocaleConfig.render(locale.commandCooldownActive(), Map.of(
                                    "command", label,
                                    "remaining", TimeUtil.formatDuration(remaining)
                            ))));
                    return;
                }
                CommandCooldownService.applyCooldown(player.getUUID(), label, cdSeconds, now);
            }
        }

        if (!config.isModuleEnabled("afk") || !config.afkCancelOnCommand()) {
            return;
        }
        String trimmed = raw != null ? raw.trim().toLowerCase(Locale.ROOT) : "";
        if (trimmed.equals("afk") || trimmed.startsWith("afk ") || trimmed.equals("/afk") || trimmed.startsWith("/afk ")) {
            return;
        }
        AfkService.recordActivity(player, now, false);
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
        if (!EssentialsConfig.get().isModuleEnabled("chat") || TablistService.isActive()) {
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
            long now = System.currentTimeMillis();
            AfkService.sweepOnlinePlayers(server, now);
            StaffChatAndBroadcastService.sweepAutoBroadcast(server, now);
        }
    }
}
