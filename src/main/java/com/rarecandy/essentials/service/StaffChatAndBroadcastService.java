package com.rarecandy.essentials.service;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.discord.DiscordBridgeService;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.rarecandyapi.text.MessageUtil;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public final class StaffChatAndBroadcastService {

    private static final Set<UUID> STAFF_CHAT_MODE = ConcurrentHashMap.newKeySet();
    private static final AtomicInteger NEXT_INDEX = new AtomicInteger(0);
    private static final AtomicLong LAST_BROADCAST_MS = new AtomicLong(0L);

    private StaffChatAndBroadcastService() {
    }

    public static boolean isInStaffChat(UUID uuid) {
        return uuid != null && STAFF_CHAT_MODE.contains(uuid);
    }

    public static boolean toggleStaffChat(UUID uuid) {
        if (uuid == null) {
            return false;
        }
        if (STAFF_CHAT_MODE.remove(uuid)) {
            return false;
        }
        STAFF_CHAT_MODE.add(uuid);
        return true;
    }

    public static String formatStaffMessage(String formatTemplate, String prefix, String displayName, String realName, String message) {
        String tpl = (formatTemplate == null || formatTemplate.isBlank())
                ? "&b[Staff] &f{displayname}&7: &f{message}"
                : formatTemplate;
        return tpl.replace("{prefix}", prefix != null ? prefix : "")
                .replace("{displayname}", displayName != null ? displayName : "")
                .replace("{player}", realName != null ? realName : "")
                .replace("{message}", message != null ? message : "");
    }

    public static void sendStaffChat(MinecraftServer server, ServerPlayer sender, String rawMessage) {
        if (server == null || rawMessage == null || rawMessage.isBlank()) {
            return;
        }
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        String realName = sender != null ? sender.getGameProfile().getName() : "Console";
        String displayName = sender != null
                ? NicknameService.getFormattedDisplayName(sender.getUUID(), realName)
                : "Console";
        String formatted = formatStaffMessage(config.staffChatFormat(), config.staffChatPrefix(), displayName, realName, rawMessage.trim());
        Component component = sender != null ? ColorUtils.format(formatted, sender) : ColorUtils.format(formatted);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (EssentialsPermissions.hasBypass(player, EssentialsPermissions.CMD_STAFFCHAT)) {
                MessageUtil.send(player, component);
            }
        }
        server.sendSystemMessage(component);
        DiscordBridgeService.relayStaffChat(realName, rawMessage.trim());
    }

    public static int selectNextBroadcastIndex(int size, int currentIndex, boolean random, int randomChoice) {
        if (size <= 0) {
            return -1;
        }
        if (random) {
            return Math.floorMod(randomChoice, size);
        }
        return Math.floorMod(currentIndex, size);
    }

    public static void sweepAutoBroadcast(MinecraftServer server, long nowMs) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("chat") || !config.autoBroadcastEnabled() || server == null) {
            return;
        }
        List<String> messages = config.autoBroadcastMessages();
        if (messages.isEmpty() || server.getPlayerCount() <= 0) {
            return;
        }
        long intervalMs = config.autoBroadcastIntervalSeconds() * 1000L;
        long last = LAST_BROADCAST_MS.get();
        if (last > 0L && (nowMs - last) < intervalMs) {
            return;
        }
        if (!LAST_BROADCAST_MS.compareAndSet(last, nowMs)) {
            return;
        }
        int idx = config.autoBroadcastRandom()
                ? selectNextBroadcastIndex(messages.size(), 0, true, ThreadLocalRandom.current().nextInt(messages.size()))
                : selectNextBroadcastIndex(messages.size(), NEXT_INDEX.getAndIncrement(), false, 0);
        if (idx >= 0) {
            String line = config.autoBroadcastPrefix() + messages.get(idx);
            MessageUtil.broadcast(line);
        }
    }

    public static boolean isWithinChatRadius(double x1, double z1, double x2, double z2, int radiusBlocks) {
        if (radiusBlocks <= 0) {
            return true;
        }
        double dx = x2 - x1;
        double dz = z2 - z1;
        return ((dx * dx) + (dz * dz)) <= ((double) radiusBlocks * radiusBlocks);
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid != null) {
            STAFF_CHAT_MODE.remove(uuid);
        }
    }

    public static void clearAll() {
        STAFF_CHAT_MODE.clear();
        NEXT_INDEX.set(0);
        LAST_BROADCAST_MS.set(0L);
    }
}
