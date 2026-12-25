package com.rarecandy.essentials.chat;

import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.discord.DiscordBridgeService;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public final class LuckPermsTablistBridge {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final AtomicReference<Object> SUBSCRIPTION = new AtomicReference<>(null);

    private LuckPermsTablistBridge() {
    }

    public static synchronized void register() {
        unregister();
        try {
            Class<?> providerClass = Class.forName("net.luckperms.api.LuckPermsProvider");
            Class<?> eventClass = Class.forName("net.luckperms.api.event.user.UserDataRecalculateEvent");
            Object lp = providerClass.getMethod("get").invoke(null);
            if (lp == null) {
                return;
            }
            Object eventBus = lp.getClass().getMethod("getEventBus").invoke(lp);
            if (eventBus == null) {
                return;
            }
            Method subscribeMethod = eventBus.getClass().getMethod("subscribe", Class.class, Consumer.class);
            Consumer<Object> listener = LuckPermsTablistBridge::handleUserDataRecalculate;
            Object subscription = subscribeMethod.invoke(eventBus, eventClass, listener);
            SUBSCRIPTION.set(subscription);
            LOGGER.info("[RareCandyEssentials] Subscribed to LuckPerms UserDataRecalculateEvent for live tablist and Discord sync.");
        } catch (ClassNotFoundException ex) {
            LOGGER.debug("[RareCandyEssentials] LuckPerms API not present; skipping live rank-change listener.");
        } catch (Throwable ex) {
            LOGGER.warn("[RareCandyEssentials] Could not subscribe to LuckPerms UserDataRecalculateEvent: {}", ex.getMessage());
        }
    }

    public static synchronized void unregister() {
        Object sub = SUBSCRIPTION.getAndSet(null);
        if (sub == null) {
            return;
        }
        try {
            sub.getClass().getMethod("close").invoke(sub);
        } catch (Throwable ex) {
            LOGGER.debug("[RareCandyEssentials] Failed closing LuckPerms event subscription: {}", ex.getMessage());
        }
    }

    private static void handleUserDataRecalculate(Object event) {
        if (event == null) {
            return;
        }
        try {
            Object user = event.getClass().getMethod("getUser").invoke(event);
            if (user == null) {
                return;
            }
            Object uuidObj = user.getClass().getMethod("getUniqueId").invoke(user);
            if (!(uuidObj instanceof UUID uuid)) {
                return;
            }
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null) {
                return;
            }
            server.execute(() -> {
                ServerPlayer online = server.getPlayerList().getPlayer(uuid);
                if (online != null && !online.hasDisconnected()) {
                    if (TablistService.isActive()) {
                        TablistService.refreshPlayer(online);
                    }
                    DiscordBridgeService.syncNicknameForPlayer(online);
                }
            });
        } catch (Throwable ex) {
            LOGGER.debug("[RareCandyEssentials] Error handling LuckPerms UserDataRecalculateEvent: {}", ex.getMessage());
        }
    }
}
