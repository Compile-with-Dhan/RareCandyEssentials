package com.rarecandy.essentials.service;

import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.rarecandyapi.bridge.OptionalMods;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.cooldown.CooldownManager;
import com.rarecandy.rarecandyapi.economy.EconomyHelper;
import com.rarecandy.rarecandyapi.pokemon.PokemonHelper;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import com.rarecandy.rarecandyapi.util.WarmupManager;
import com.rarecandy.rarecandyapi.world.WorldUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.Heightmap;
import org.slf4j.Logger;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class RtpService {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final CooldownManager<UUID> RTP_COOLDOWNS = CooldownManager.create();

    public record CandidateCoord(int x, int z) {
    }

    private RtpService() {
    }

    public static CandidateCoord pickRandomCoord(
            double centerX,
            double centerZ,
            int minRadius,
            int maxRadius,
            double angleRadians,
            double radiusFraction
    ) {
        int safeMin = Math.max(0, minRadius);
        int safeMax = Math.max(safeMin + 1, maxRadius);
        double clampedFrac = Math.max(0.0, Math.min(1.0, radiusFraction));
        double distance = safeMin + clampedFrac * (safeMax - safeMin);
        int x = (int) Math.floor(centerX + Math.cos(angleRadians) * distance);
        int z = (int) Math.floor(centerZ + Math.sin(angleRadians) * distance);
        return new CandidateCoord(x, z);
    }

    public static CandidateCoord clampToBorder(
            int x,
            int z,
            double borderCenterX,
            double borderCenterZ,
            double borderSize,
            int marginBlocks
    ) {
        double half = Math.max(1.0, (borderSize / 2.0) - Math.max(0, marginBlocks));
        int minX = (int) Math.ceil(borderCenterX - half);
        int maxX = (int) Math.floor(borderCenterX + half);
        int minZ = (int) Math.ceil(borderCenterZ - half);
        int maxZ = (int) Math.floor(borderCenterZ + half);
        int cx = Math.max(minX, Math.min(maxX, x));
        int cz = Math.max(minZ, Math.min(maxZ, z));
        return new CandidateCoord(cx, cz);
    }

    public static boolean isWorldAllowed(String worldId, List<String> allowedWorlds, boolean bypass) {
        if (bypass) {
            return true;
        }
        if (worldId == null || worldId.isBlank() || allowedWorlds == null || allowedWorlds.isEmpty()) {
            return false;
        }
        return allowedWorlds.contains(worldId.trim().toLowerCase(Locale.ROOT));
    }

    public static boolean isBiomeBlocked(String biomeId, List<String> blockedBiomes) {
        if (biomeId == null || biomeId.isBlank() || blockedBiomes == null || blockedBiomes.isEmpty()) {
            return false;
        }
        return blockedBiomes.contains(biomeId.trim().toLowerCase(Locale.ROOT));
    }

    public static boolean isUnsafeGroundBlock(Block block) {
        return block == null
                || block == Blocks.AIR
                || block == Blocks.CAVE_AIR
                || block == Blocks.VOID_AIR
                || block == Blocks.WATER
                || block == Blocks.LAVA
                || block == Blocks.MAGMA_BLOCK
                || block == Blocks.CACTUS
                || block == Blocks.FIRE
                || block == Blocks.SOUL_FIRE
                || block == Blocks.POWDER_SNOW
                || block == Blocks.SWEET_BERRY_BUSH
                || block == Blocks.BEDROCK;
    }

    public static boolean isSafeGroundState(BlockState floorState, BlockState feetState, BlockState headState, int y, boolean isNether) {
        if (floorState == null || feetState == null || headState == null) {
            return false;
        }
        if (isNether && y >= 120) {
            return false;
        }
        if (isUnsafeGroundBlock(floorState.getBlock())) {
            return false;
        }
        if (!floorState.getFluidState().isEmpty() || !feetState.getFluidState().isEmpty() || !headState.getFluidState().isEmpty()) {
            return false;
        }
        return WorldUtil.isSafeFloor(floorState)
                && WorldUtil.isSafePassable(feetState)
                && WorldUtil.isSafePassable(headState);
    }

    public static BigDecimal parseRtpCost(String rawCost) {
        if (rawCost == null || rawCost.isBlank()) {
            return BigDecimal.ZERO;
        }
        try {
            BigDecimal val = new BigDecimal(rawCost.trim());
            return val.compareTo(BigDecimal.ZERO) > 0 ? val : BigDecimal.ZERO;
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    public static Optional<StoredLocation> findSafeRtpDestination(ServerLevel level, EssentialsConfig.ConfigSnapshot config) {
        if (level == null || config == null) {
            return Optional.empty();
        }
        String worldId = level.dimension().location().toString().toLowerCase(Locale.ROOT);
        EssentialsConfig.RtpCenter centerCfg = config.rtpCenterByWorld().get(worldId);
        double centerX = centerCfg != null ? centerCfg.x() : level.getSharedSpawnPos().getX();
        double centerZ = centerCfg != null ? centerCfg.z() : level.getSharedSpawnPos().getZ();
        int minRadius = centerCfg != null ? centerCfg.minRadius() : config.rtpMinRadius();
        int maxRadius = centerCfg != null ? centerCfg.maxRadius() : config.rtpMaxRadius();
        boolean isNether = level.dimension().location().getPath().contains("nether");
        WorldBorder border = level.getWorldBorder();
        ThreadLocalRandom rng = ThreadLocalRandom.current();

        for (int attempt = 0; attempt < config.rtpMaxAttempts(); attempt++) {
            double angle = rng.nextDouble(0.0, Math.PI * 2.0);
            double frac = rng.nextDouble(0.0, 1.0);
            CandidateCoord raw = pickRandomCoord(centerX, centerZ, minRadius, maxRadius, angle, frac);
            CandidateCoord clamped = clampToBorder(raw.x(), raw.z(), border.getCenterX(), border.getCenterZ(), border.getSize(), 16);
            if (!border.isWithinBounds(clamped.x() + 0.5, clamped.z() + 0.5)) {
                continue;
            }
            BlockPos probe = new BlockPos(clamped.x(), Math.max(level.getMinBuildHeight() + 1, 64), clamped.z());
            Holder<Biome> biomeHolder = level.getBiome(probe);
            Optional<ResourceKey<Biome>> keyOpt = biomeHolder.unwrapKey();
            if (keyOpt.isPresent() && isBiomeBlocked(keyOpt.get().location().toString(), config.rtpBlockedBiomes())) {
                continue;
            }
            int groundY;
            if (isNether) {
                Optional<Integer> netherY = findNetherGroundY(level, clamped.x(), clamped.z());
                if (netherY.isEmpty()) {
                    continue;
                }
                groundY = netherY.get();
            } else {
                groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, clamped.x(), clamped.z()) - 1;
            }
            int standY = groundY + 1;
            if (standY <= level.getMinBuildHeight() || standY >= WorldUtil.getEffectiveMaxBuildY(level)) {
                continue;
            }
            BlockState floor = level.getBlockState(new BlockPos(clamped.x(), groundY, clamped.z()));
            BlockState feet = level.getBlockState(new BlockPos(clamped.x(), standY, clamped.z()));
            BlockState head = level.getBlockState(new BlockPos(clamped.x(), standY + 1, clamped.z()));
            if (isSafeGroundState(floor, feet, head, standY, isNether)) {
                return Optional.of(new StoredLocation(worldId, clamped.x() + 0.5, standY, clamped.z() + 0.5, 0.0f, 0.0f));
            }
        }
        return Optional.empty();
    }

    private static Optional<Integer> findNetherGroundY(ServerLevel level, int x, int z) {
        int minY = Math.max(level.getMinBuildHeight() + 2, 32);
        for (int y = 118; y >= minY; y--) {
            BlockState floor = level.getBlockState(new BlockPos(x, y, z));
            BlockState feet = level.getBlockState(new BlockPos(x, y + 1, z));
            BlockState head = level.getBlockState(new BlockPos(x, y + 2, z));
            if (isSafeGroundState(floor, feet, head, y + 1, true)) {
                return Optional.of(y);
            }
        }
        return Optional.empty();
    }

    public static boolean initiateRtp(ServerPlayer player, ServerLevel targetLevel, boolean instant) {
        if (player == null || targetLevel == null) {
            return false;
        }
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (!config.rtpEnabled()) {
            CommandHelper.sendError(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(locale, "&cRandom teleport is currently disabled."));
            return false;
        }
        String worldId = targetLevel.dimension().location().toString().toLowerCase(Locale.ROOT);
        boolean anyWorld = EssentialsPermissions.hasBypass(player, EssentialsPermissions.RTP_ANYWORLD);
        if (!isWorldAllowed(worldId, config.rtpAllowedWorlds(), anyWorld)) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.rtpWorldDisallowed(), Map.of("world", worldId))));
            return false;
        }
        if (!instant) {
            if (JailService.isJailed(player.getUUID())) {
                CommandHelper.sendError(player.createCommandSourceStack(),
                        LocaleConfig.withPrefix(locale, locale.jailBlockedAction()));
                return false;
            }
            if (config.blockTeleportInBattle() && OptionalMods.isPixelmonPresent()
                    && !EssentialsPermissions.hasBypass(player, EssentialsPermissions.BYPASS_INBATTLE)) {
                try {
                    if (PokemonHelper.isInBattle(player)) {
                        CommandHelper.sendError(player.createCommandSourceStack(),
                                LocaleConfig.withPrefix(locale, locale.teleportBlockedBattle()));
                        return false;
                    }
                } catch (Throwable ex) {
                    LOGGER.warn("[RareCandyEssentials] RTP battle check failed for {}: {}", player.getGameProfile().getName(), ex.getMessage());
                }
            }
            if (config.rtpCooldownSeconds() > 0 && !EssentialsPermissions.hasBypass(player, EssentialsPermissions.RTP_COOLDOWN_BYPASS)) {
                long remaining = RTP_COOLDOWNS.getRemainingMillis(player.getUUID());
                if (remaining > 0L) {
                    CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                            LocaleConfig.render(locale.rtpCooldown(), Map.of("remaining", TimeUtil.formatDuration(remaining)))));
                    return false;
                }
            }
        }

        BigDecimal cost = instant ? BigDecimal.ZERO : parseRtpCost(config.rtpCost());
        String currency = config.defaultCurrency();
        if (cost.compareTo(BigDecimal.ZERO) > 0 && !EconomyHelper.hasBalance(player.getUUID(), currency, cost)) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.rtpInsufficientFunds(), Map.of("cost", EconomyHelper.format(currency, cost)))));
            return false;
        }

        CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.rtpStart(), Map.of("world", worldId))));
        Optional<StoredLocation> destOpt = findSafeRtpDestination(targetLevel, config);
        if (destOpt.isEmpty()) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.rtpFailed(), Map.of("attempts", String.valueOf(config.rtpMaxAttempts())))));
            return false;
        }
        StoredLocation dest = destOpt.get();
        boolean charged = false;
        if (cost.compareTo(BigDecimal.ZERO) > 0) {
            if (!EconomyHelper.withdraw(player.getUUID(), currency, cost)) {
                CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.rtpInsufficientFunds(), Map.of("cost", EconomyHelper.format(currency, cost)))));
                return false;
            }
            charged = true;
        }
        final boolean didCharge = charged;

        Runnable finish = () -> {
            if (player.hasDisconnected()) {
                if (didCharge) {
                    EconomyHelper.deposit(player.getUUID(), currency, cost);
                }
                return;
            }
            StoredLocation previous = TeleportService.captureLocation(player);
            boolean moved = WorldUtil.teleportSafe(player, targetLevel, dest.x(), dest.y(), dest.z(), 0.0f, 0.0f, false);
            if (!moved) {
                if (didCharge) {
                    EconomyHelper.deposit(player.getUUID(), currency, cost);
                }
                CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(LocaleConfig.get(), LocaleConfig.get().teleportUnsafe()));
                return;
            }
            if (config.saveBackOnTeleport()) {
                TeleportService.recordBackLocation(player.getUUID(), previous, TeleportService.BackReason.TELEPORT);
            }
            if (!instant && config.rtpCooldownSeconds() > 0 && !EssentialsPermissions.hasBypass(player, EssentialsPermissions.RTP_COOLDOWN_BYPASS)) {
                RTP_COOLDOWNS.setCooldown(player.getUUID(), Duration.ofSeconds(config.rtpCooldownSeconds()));
            }
            CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(LocaleConfig.get(),
                    LocaleConfig.render(LocaleConfig.get().rtpSuccess(), Map.of(
                            "world", worldId,
                            "x", dest.formatX(),
                            "y", dest.formatY(),
                            "z", dest.formatZ()
                    ))));
        };

        if (instant || config.rtpWarmupSeconds() <= 0 || EssentialsPermissions.hasBypass(player, EssentialsPermissions.BYPASS_WARMUP)) {
            finish.run();
            return true;
        }

        double threshold = config.warmupMoveThresholdBlocks();
        WarmupManager.start(player, new WarmupManager.WarmupRequest(
                config.rtpWarmupSeconds(),
                config.cancelWarmupOnMove(),
                threshold * threshold,
                config.cancelWarmupOnDamage(),
                true,
                secondsLeft -> CommandHelper.sendSuccess(player.createCommandSourceStack(),
                        LocaleConfig.withPrefix(LocaleConfig.get(),
                                LocaleConfig.render(LocaleConfig.get().teleportWarmupTick(), Map.of("seconds", String.valueOf(secondsLeft))))),
                finish,
                reason -> {
                    if (didCharge) {
                        EconomyHelper.deposit(player.getUUID(), currency, cost);
                    }
                    if (!player.hasDisconnected() && reason != WarmupManager.CancelReason.REPLACED) {
                        LocaleConfig.LocaleSnapshot l = LocaleConfig.get();
                        String msg = switch (reason) {
                            case MOVED -> l.teleportCancelledMove();
                            case DAMAGED -> l.teleportCancelledDamage();
                            default -> l.teleportCancelledOther();
                        };
                        CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(l, msg));
                    }
                }
        ));
        return true;
    }

    public static void cleanupPlayer(UUID uuid) {
        if (uuid != null) {
            RTP_COOLDOWNS.resetCooldown(uuid);
        }
    }
}
