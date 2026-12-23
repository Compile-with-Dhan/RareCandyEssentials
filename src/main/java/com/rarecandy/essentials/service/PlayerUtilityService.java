package com.rarecandy.essentials.service;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.cooldown.CooldownManager;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.slf4j.Logger;

import java.lang.reflect.Type;
import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerUtilityService {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new Gson();
    private static final Type STRING_MAP_TYPE = new TypeToken<Map<String, String>>() {
    }.getType();

    private static final ResourceLocation FLY_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath("rarecandyessentials", "fly_command");
    private static final CooldownManager<UUID> HEAL_COOLDOWNS = CooldownManager.create();
    private static final CooldownManager<UUID> FEED_COOLDOWNS = CooldownManager.create();
    private static final CooldownManager<UUID> REPAIR_COOLDOWNS = CooldownManager.create();
    private static final ConcurrentHashMap<UUID, UtilityState> STATES = new ConcurrentHashMap<>();

    public static final class UtilityState {
        volatile boolean godMode;
        volatile boolean flyEnabled;
        volatile double walkSpeed;
        volatile double flySpeed;
        volatile boolean powerToolEnabled;
        final ConcurrentHashMap<String, String> powerTools = new ConcurrentHashMap<>();

        UtilityState(double defaultWalk, double defaultFly) {
            this.walkSpeed = defaultWalk;
            this.flySpeed = defaultFly;
            this.powerToolEnabled = true;
        }

        public boolean isGodMode() {
            return godMode;
        }

        public boolean isFlyEnabled() {
            return flyEnabled;
        }

        public double getWalkSpeed() {
            return walkSpeed;
        }

        public double getFlySpeed() {
            return flySpeed;
        }

        public boolean isPowerToolEnabled() {
            return powerToolEnabled;
        }

        public Map<String, String> snapshotPowerTools() {
            return Collections.unmodifiableMap(new LinkedHashMap<>(powerTools));
        }
    }

    private PlayerUtilityService() {
    }

    public static float convertSpeedToVanilla(
            double userSpeed,
            boolean isFly,
            double defaultWalkSpeed,
            double defaultFlySpeed,
            double maxMultiplier
    ) {
        double safeMax = Math.max(1.0, maxMultiplier);
        double clamped = Double.isFinite(userSpeed) ? Math.max(0.0, Math.min(safeMax, userSpeed)) : 1.0;
        double base = isFly ? defaultFlySpeed : defaultWalkSpeed;
        if (clamped <= 0.0) {
            return 0.0f;
        }
        if (clamped <= 1.0) {
            return (float) (base * clamped);
        }
        double scaled = base + ((clamped - 1.0) / 9.0) * (1.0 - base);
        return (float) Math.max(0.0, Math.min(1.0, scaled));
    }

    public static UtilityState getOrCreate(UUID uuid) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        return STATES.computeIfAbsent(uuid, k -> new UtilityState(config.defaultWalkSpeed(), config.defaultFlySpeed()));
    }

    public static boolean isGodMode(UUID uuid) {
        UtilityState state = uuid != null ? STATES.get(uuid) : null;
        return state != null && state.godMode;
    }

    public static boolean setGodMode(UUID uuid, boolean enabled) {
        UtilityState state = getOrCreate(uuid);
        state.godMode = enabled;
        persistAsync(uuid, state);
        return enabled;
    }

    public static boolean setFly(ServerPlayer player, boolean enabled) {
        if (player == null) {
            return false;
        }
        UtilityState state = getOrCreate(player.getUUID());
        state.flyEnabled = enabled;
        applyFlyAndSpeeds(player, state);
        persistAsync(player.getUUID(), state);
        return enabled;
    }

    public static float setSpeed(ServerPlayer player, double speedMultiplier, boolean isFly) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        float vanilla = convertSpeedToVanilla(
                speedMultiplier,
                isFly,
                config.defaultWalkSpeed(),
                config.defaultFlySpeed(),
                config.maxSpeedMultiplier()
        );
        UtilityState state = getOrCreate(player.getUUID());
        if (isFly) {
            state.flySpeed = vanilla;
        } else {
            state.walkSpeed = vanilla;
        }
        applyFlyAndSpeeds(player, state);
        persistAsync(player.getUUID(), state);
        return vanilla;
    }

    public static void applyFlyAndSpeeds(ServerPlayer player, UtilityState state) {
        if (player == null || state == null) {
            return;
        }
        GameType mode = player.gameMode.getGameModeForPlayer();
        boolean creativeOrSpec = mode == GameType.CREATIVE || mode == GameType.SPECTATOR;
        AttributeInstance flightAttr = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (flightAttr != null) {
            if (state.flyEnabled) {
                flightAttr.addOrUpdateTransientModifier(new AttributeModifier(
                        FLY_MODIFIER_ID,
                        1.0,
                        AttributeModifier.Operation.ADD_VALUE
                ));
            } else {
                flightAttr.removeModifier(FLY_MODIFIER_ID);
            }
        }
        if (!creativeOrSpec && !state.flyEnabled) {
            player.getAbilities().flying = false;
        }
        player.getAbilities().setWalkingSpeed((float) Math.max(0.0, Math.min(1.0, state.walkSpeed)));
        player.getAbilities().setFlyingSpeed((float) Math.max(0.0, Math.min(1.0, state.flySpeed)));
        player.onUpdateAbilities();
    }

    public static void bindPowerTool(UUID uuid, String itemId, String command) {
        UtilityState state = getOrCreate(uuid);
        state.powerTools.put(itemId, command);
        persistAsync(uuid, state);
    }

    public static boolean clearPowerTool(UUID uuid, String itemId) {
        UtilityState state = getOrCreate(uuid);
        boolean removed = state.powerTools.remove(itemId) != null;
        if (removed) {
            persistAsync(uuid, state);
        }
        return removed;
    }

    public static String getPowerTool(UUID uuid, String itemId) {
        UtilityState state = uuid != null ? STATES.get(uuid) : null;
        if (state == null || !state.powerToolEnabled) {
            return null;
        }
        return state.powerTools.get(itemId);
    }

    public static boolean togglePowerTools(UUID uuid) {
        UtilityState state = getOrCreate(uuid);
        state.powerToolEnabled = !state.powerToolEnabled;
        persistAsync(uuid, state);
        return state.powerToolEnabled;
    }

    public static long checkAndApplyHealCooldown(UUID uuid, boolean bypass) {
        int secs = EssentialsConfig.get().healCooldownSeconds();
        return checkAndApply(HEAL_COOLDOWNS, uuid, secs, bypass);
    }

    public static long checkAndApplyFeedCooldown(UUID uuid, boolean bypass) {
        int secs = EssentialsConfig.get().feedCooldownSeconds();
        return checkAndApply(FEED_COOLDOWNS, uuid, secs, bypass);
    }

    public static long checkAndApplyRepairCooldown(UUID uuid, boolean bypass) {
        int secs = EssentialsConfig.get().repairCooldownSeconds();
        return checkAndApply(REPAIR_COOLDOWNS, uuid, secs, bypass);
    }

    private static long checkAndApply(CooldownManager<UUID> mgr, UUID uuid, int seconds, boolean bypass) {
        if (bypass || seconds <= 0) {
            return 0L;
        }
        long remaining = mgr.getRemainingMillis(uuid);
        if (remaining > 0L) {
            return remaining;
        }
        mgr.setCooldown(uuid, Duration.ofSeconds(seconds));
        return 0L;
    }

    public static void loadPlayerOnJoin(ServerPlayer player) {
        if (player == null) {
            return;
        }
        UUID uuid = player.getUUID();
        EssentialsDatabase.loadUserUtilityAsync(uuid).thenAccept(opt -> {
            if (opt.isEmpty()) {
                return;
            }
            EssentialsDatabase.UserUtilityRow row = opt.get();
            UtilityState state = getOrCreate(uuid);
            state.godMode = row.godMode();
            state.flyEnabled = row.flyEnabled();
            state.walkSpeed = row.walkSpeed();
            state.flySpeed = row.flySpeed();
            state.powerToolEnabled = row.powerToolEnabled();
            state.powerTools.clear();
            if (row.powerToolsJson() != null && !row.powerToolsJson().isBlank()) {
                try {
                    Map<String, String> parsed = GSON.fromJson(row.powerToolsJson(), STRING_MAP_TYPE);
                    if (parsed != null) {
                        state.powerTools.putAll(parsed);
                    }
                } catch (Exception ex) {
                    LOGGER.warn("[RareCandyEssentials] Failed to parse powertools JSON for {}: {}", uuid, ex.getMessage());
                }
            }
            Scheduler.sync(() -> {
                if (!player.hasDisconnected()) {
                    applyFlyAndSpeeds(player, state);
                }
            });
        });
    }

    public static void persistAsync(UUID uuid, UtilityState state) {
        if (uuid == null || state == null) {
            return;
        }
        String json = GSON.toJson(state.snapshotPowerTools());
        EssentialsDatabase.saveUserUtilityAsync(new EssentialsDatabase.UserUtilityRow(
                uuid,
                state.godMode,
                state.flyEnabled,
                state.walkSpeed,
                state.flySpeed,
                json,
                state.powerToolEnabled,
                System.currentTimeMillis()
        ));
    }

    public static void flushAllSync() {
        for (Map.Entry<UUID, UtilityState> entry : STATES.entrySet()) {
            UtilityState s = entry.getValue();
            EssentialsDatabase.saveUserUtilitySync(new EssentialsDatabase.UserUtilityRow(
                    entry.getKey(),
                    s.godMode,
                    s.flyEnabled,
                    s.walkSpeed,
                    s.flySpeed,
                    GSON.toJson(s.snapshotPowerTools()),
                    s.powerToolEnabled,
                    System.currentTimeMillis()
            ));
        }
    }

    public static void sweepGodModeHunger(MinecraftServer server) {
        if (server == null || !EssentialsConfig.get().godModePreventHungerLoss()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (isGodMode(player.getUUID())) {
                if (player.getFoodData().getFoodLevel() < 20) {
                    player.getFoodData().setFoodLevel(20);
                    player.getFoodData().setSaturation(20.0f);
                }
                player.getFoodData().setExhaustion(0.0f);
            }
        }
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid != null) {
            UtilityState state = STATES.remove(uuid);
            if (state != null) {
                persistAsync(uuid, state);
            }
            HEAL_COOLDOWNS.resetCooldown(uuid);
            FEED_COOLDOWNS.resetCooldown(uuid);
            REPAIR_COOLDOWNS.resetCooldown(uuid);
        }
    }

    public static void clearAll() {
        STATES.clear();
    }
}
