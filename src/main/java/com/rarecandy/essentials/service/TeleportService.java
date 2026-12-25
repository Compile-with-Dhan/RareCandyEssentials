package com.rarecandy.essentials.service;

import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.essentials.storage.UserData;
import com.rarecandy.essentials.storage.UserRepository;
import com.rarecandy.rarecandyapi.bridge.OptionalMods;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.cooldown.CooldownManager;
import com.rarecandy.rarecandyapi.pokemon.PokemonHelper;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import com.rarecandy.rarecandyapi.util.WarmupManager;
import com.rarecandy.rarecandyapi.world.WorldUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class TeleportService {

    public enum BackReason {
        TELEPORT,
        DEATH
    }

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final CooldownManager<UUID> COOLDOWNS = CooldownManager.create();
    private static final ConcurrentHashMap<UUID, StoredLocation> BACK_LOCATIONS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, BackReason> BACK_REASONS = new ConcurrentHashMap<>();

    private TeleportService() {
    }

    public static boolean shouldBlockInBattle(
            boolean blockInBattleConfig,
            boolean pixelmonPresent,
            boolean playerInBattle,
            boolean hasBypass
    ) {
        return blockInBattleConfig && pixelmonPresent && playerInBattle && !hasBypass;
    }

    public static boolean shouldSkipWarmup(int configWarmupSeconds, boolean instant, boolean hasBypass) {
        return instant || hasBypass || configWarmupSeconds <= 0;
    }

    public static boolean shouldSkipCooldown(int configCooldownSeconds, boolean instant, boolean hasBypass) {
        return instant || hasBypass || configCooldownSeconds <= 0;
    }

    public static StoredLocation captureLocation(ServerPlayer player) {
        return new StoredLocation(
                player.serverLevel().dimension().location().toString(),
                player.getX(),
                player.getY(),
                player.getZ(),
                player.getYRot(),
                player.getXRot()
        );
    }

    public static void recordBackLocation(UUID uuid, StoredLocation location) {
        recordBackLocation(uuid, location, BackReason.TELEPORT);
    }

    public static void recordBackLocation(UUID uuid, StoredLocation location, BackReason reason) {
        if (uuid != null && location != null && location.isValid()) {
            BACK_LOCATIONS.put(uuid, location);
            BACK_REASONS.put(uuid, reason != null ? reason : BackReason.TELEPORT);
            UserRepository.getCached(uuid).ifPresent(user -> user.setLastLocation(location));
        }
    }

    public static BackReason getBackReason(UUID uuid) {
        if (uuid == null) {
            return BackReason.TELEPORT;
        }
        return BACK_REASONS.getOrDefault(uuid, BackReason.TELEPORT);
    }

    public static Optional<StoredLocation> getBackLocation(UUID uuid) {
        if (uuid == null) {
            return Optional.empty();
        }
        StoredLocation cached = BACK_LOCATIONS.get(uuid);
        if (cached != null && cached.isValid()) {
            return Optional.of(cached);
        }
        Optional<UserData> user = UserRepository.getCached(uuid);
        if (user.isPresent()) {
            StoredLocation last = user.get().getLastLocation();
            if (last != null && last.isValid()) {
                return Optional.of(last);
            }
        }
        return Optional.empty();
    }

    public static boolean requestTeleport(
            ServerPlayer player,
            StoredLocation destination,
            boolean instant,
            boolean requireSafe,
            Runnable onTeleported
    ) {
        return requestTeleportWithWarmup(
                player,
                destination,
                EssentialsConfig.get().teleportWarmupSeconds(),
                instant,
                requireSafe,
                onTeleported
        );
    }

    public static boolean requestTeleportWithWarmup(
            ServerPlayer player,
            StoredLocation destination,
            int warmupSecondsOverride,
            boolean instant,
            boolean requireSafe,
            Runnable onTeleported
    ) {
        if (player == null || destination == null || !destination.isValid()) {
            return false;
        }
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();

        if (!instant) {
            if (JailService.isJailed(player.getUUID())) {
                CommandHelper.sendError(player.createCommandSourceStack(),
                        LocaleConfig.withPrefix(locale, locale.jailBlockedAction()));
                return false;
            }
            boolean inBattle = false;
            boolean pixelmonPresent = OptionalMods.isPixelmonPresent();
            if (config.blockTeleportInBattle() && pixelmonPresent) {
                try {
                    inBattle = PokemonHelper.isInBattle(player);
                } catch (Throwable ex) {
                    LOGGER.warn("[RareCandyEssentials] Battle status check failed for {}: {}", player.getGameProfile().getName(), ex.getMessage());
                }
            }
            boolean battleBypass = EssentialsPermissions.hasBypass(player, EssentialsPermissions.BYPASS_INBATTLE);
            if (shouldBlockInBattle(config.blockTeleportInBattle(), pixelmonPresent, inBattle, battleBypass)) {
                CommandHelper.sendError(player.createCommandSourceStack(),
                        LocaleConfig.withPrefix(locale, locale.teleportBlockedBattle()));
                return false;
            }
        }

        boolean cooldownBypass = EssentialsPermissions.hasBypass(player, EssentialsPermissions.BYPASS_COOLDOWN);
        if (!shouldSkipCooldown(config.teleportCooldownSeconds(), instant, cooldownBypass)) {
            long remainingMs = COOLDOWNS.getRemainingMillis(player.getUUID());
            if (remainingMs > 0L) {
                String msg = LocaleConfig.render(locale.teleportCooldown(), Map.of(
                        "remaining", TimeUtil.formatDuration(remainingMs)
                ));
                CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, msg));
                return false;
            }
        }

        boolean warmupBypass = EssentialsPermissions.hasBypass(player, EssentialsPermissions.BYPASS_WARMUP);
        int effectiveWarmup = Math.max(0, warmupSecondsOverride);
        if (shouldSkipWarmup(effectiveWarmup, instant, warmupBypass)) {
            return executeTeleportNow(player, destination, instant, requireSafe, onTeleported);
        }

        double threshold = config.warmupMoveThresholdBlocks();
        double thresholdSq = threshold * threshold;
        WarmupManager.WarmupRequest request = new WarmupManager.WarmupRequest(
                effectiveWarmup,
                config.cancelWarmupOnMove(),
                thresholdSq,
                config.cancelWarmupOnDamage(),
                true,
                secondsLeft -> {
                    LocaleConfig.LocaleSnapshot l = LocaleConfig.get();
                    String template = secondsLeft == effectiveWarmup
                            ? l.teleportWarmupStart()
                            : l.teleportWarmupTick();
                    String msg = LocaleConfig.render(template, Map.of("seconds", String.valueOf(secondsLeft)));
                    CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(l, msg));
                },
                () -> {
                    if (player.hasDisconnected()) {
                        return;
                    }
                    executeTeleportNow(player, destination, false, requireSafe, onTeleported);
                },
                reason -> {
                    if (player.hasDisconnected() || reason == WarmupManager.CancelReason.REPLACED) {
                        return;
                    }
                    LocaleConfig.LocaleSnapshot l = LocaleConfig.get();
                    String message = switch (reason) {
                        case MOVED -> l.teleportCancelledMove();
                        case DAMAGED -> l.teleportCancelledDamage();
                        default -> l.teleportCancelledOther();
                    };
                    CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(l, message));
                }
        );

        WarmupManager.start(player, request);
        return true;
    }

    public static boolean executeTeleportNow(
            ServerPlayer player,
            StoredLocation destination,
            boolean instant,
            boolean requireSafe,
            Runnable onTeleported
    ) {
        if (player == null || destination == null || !destination.isValid()) {
            return false;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return false;
        }
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();

        Optional<ServerLevel> levelOpt = WorldUtil.getLevelById(server, destination.worldId());
        if (levelOpt.isEmpty()) {
            String msg = LocaleConfig.render(locale.spawnWorldMissing(), Map.of("world", destination.worldId()));
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, msg));
            return false;
        }

        StoredLocation previous = captureLocation(player);
        boolean safeMode = requireSafe && config.safeTeleportEnabled();
        boolean moved = WorldUtil.teleportSafe(
                player,
                levelOpt.get(),
                destination.x(),
                destination.y(),
                destination.z(),
                destination.yaw(),
                destination.pitch(),
                safeMode
        );
        if (!moved) {
            CommandHelper.sendError(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(locale, locale.teleportUnsafe()));
            return false;
        }

        if (config.saveBackOnTeleport()) {
            recordBackLocation(player.getUUID(), previous);
        }

        boolean cooldownBypass = EssentialsPermissions.hasBypass(player, EssentialsPermissions.BYPASS_COOLDOWN);
        if (!shouldSkipCooldown(config.teleportCooldownSeconds(), instant, cooldownBypass)) {
            COOLDOWNS.setCooldown(player.getUUID(), Duration.ofSeconds(config.teleportCooldownSeconds()));
        }

        if (onTeleported != null) {
            onTeleported.run();
        }
        return true;
    }

    public static Optional<StoredLocation> resolveOfflineLocation(MinecraftServer server, UUID uuid) {
        if (uuid == null) {
            return Optional.empty();
        }
        Optional<StoredLocation> dbLoc = EssentialsDatabase.findLastLocation(uuid);
        if (dbLoc.isPresent() && dbLoc.get().isValid()) {
            return dbLoc;
        }
        if (server == null) {
            return Optional.empty();
        }
        Path playerDataDir = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        return readPlayerDataLocation(playerDataDir.resolve(uuid + ".dat"));
    }

    public static Optional<StoredLocation> readPlayerDataLocation(Path datFile) {
        if (datFile == null || !Files.isRegularFile(datFile)) {
            return Optional.empty();
        }
        try {
            CompoundTag tag = NbtIo.readCompressed(datFile, NbtAccounter.unlimitedHeap());
            if (!tag.contains("Pos", Tag.TAG_LIST)) {
                return Optional.empty();
            }
            ListTag posList = tag.getList("Pos", Tag.TAG_DOUBLE);
            if (posList.size() < 3) {
                return Optional.empty();
            }
            double x = posList.getDouble(0);
            double y = posList.getDouble(1);
            double z = posList.getDouble(2);
            float yaw = 0.0f;
            float pitch = 0.0f;
            if (tag.contains("Rotation", Tag.TAG_LIST)) {
                ListTag rotList = tag.getList("Rotation", Tag.TAG_FLOAT);
                if (rotList.size() >= 2) {
                    yaw = rotList.getFloat(0);
                    pitch = rotList.getFloat(1);
                }
            }
            String dim = tag.contains("Dimension", Tag.TAG_STRING)
                    ? tag.getString("Dimension")
                    : "minecraft:overworld";
            StoredLocation loc = new StoredLocation(dim, x, y, z, yaw, pitch);
            return loc.isValid() ? Optional.of(loc) : Optional.empty();
        } catch (Exception ex) {
            LOGGER.warn("[RareCandyEssentials] Failed reading offline playerdata '{}': {}", datFile.getFileName(), ex.getMessage());
            return Optional.empty();
        }
    }

    public static void cleanupPlayer(UUID uuid) {
        if (uuid != null) {
            WarmupManager.cancel(uuid, WarmupManager.CancelReason.LOGGED_OUT);
            COOLDOWNS.resetCooldown(uuid);
            BACK_LOCATIONS.remove(uuid);
            BACK_REASONS.remove(uuid);
        }
    }

    public static void clearAll() {
        BACK_LOCATIONS.clear();
        BACK_REASONS.clear();
    }
}
