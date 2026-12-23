package com.rarecandy.essentials.service;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.rarecandyapi.world.WorldUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.IntPredicate;

public final class NavigationService {

    private NavigationService() {
    }

    public static OptionalInt findTopY(int minSafeY, int maxSafeY, IntPredicate safeStandCheck) {
        if (safeStandCheck == null || minSafeY > maxSafeY) {
            return OptionalInt.empty();
        }
        for (int y = maxSafeY; y >= minSafeY; y--) {
            if (safeStandCheck.test(y)) {
                return OptionalInt.of(y);
            }
        }
        return OptionalInt.empty();
    }

    public static OptionalInt findAscendY(int startY, int maxSafeY, int levels, IntPredicate safeStandCheck) {
        if (safeStandCheck == null || startY >= maxSafeY) {
            return OptionalInt.empty();
        }
        int targetLevels = Math.max(1, Math.min(16, levels));
        int currentY = startY;
        int lastFound = Integer.MIN_VALUE;
        for (int step = 0; step < targetLevels; step++) {
            boolean foundStep = false;
            boolean leftCurrentAir = false;
            for (int y = currentY + 1; y <= maxSafeY; y++) {
                boolean safe = safeStandCheck.test(y);
                if (!safe) {
                    leftCurrentAir = true;
                    continue;
                }
                if (leftCurrentAir || y - currentY >= 2) {
                    lastFound = y;
                    currentY = y;
                    foundStep = true;
                    break;
                }
            }
            if (!foundStep) {
                break;
            }
        }
        return lastFound != Integer.MIN_VALUE ? OptionalInt.of(lastFound) : OptionalInt.empty();
    }

    public static OptionalInt findDescendY(int startY, int minSafeY, int levels, IntPredicate safeStandCheck) {
        if (safeStandCheck == null || startY <= minSafeY) {
            return OptionalInt.empty();
        }
        int targetLevels = Math.max(1, Math.min(16, levels));
        int currentY = startY;
        int lastFound = Integer.MIN_VALUE;
        for (int step = 0; step < targetLevels; step++) {
            boolean foundStep = false;
            boolean leftCurrentAir = false;
            for (int y = currentY - 1; y >= minSafeY; y--) {
                boolean safe = safeStandCheck.test(y);
                if (!safe) {
                    leftCurrentAir = true;
                    continue;
                }
                if (leftCurrentAir || currentY - y >= 2) {
                    lastFound = y;
                    currentY = y;
                    foundStep = true;
                    break;
                }
            }
            if (!foundStep) {
                break;
            }
        }
        return lastFound != Integer.MIN_VALUE ? OptionalInt.of(lastFound) : OptionalInt.empty();
    }

    public static OptionalInt findThruStep(int maxDistance, IntPredicate isSolidAtStep, IntPredicate isSafeAtStep) {
        if (isSolidAtStep == null || isSafeAtStep == null || maxDistance < 2) {
            return OptionalInt.empty();
        }
        boolean enteredWall = false;
        for (int d = 1; d <= maxDistance; d++) {
            if (isSolidAtStep.test(d)) {
                enteredWall = true;
                continue;
            }
            if (enteredWall && isSafeAtStep.test(d)) {
                return OptionalInt.of(d);
            }
        }
        return OptionalInt.empty();
    }

    public static Optional<StoredLocation> findTop(ServerPlayer player) {
        if (player == null) {
            return Optional.empty();
        }
        ServerLevel level = player.serverLevel();
        int x = player.blockPosition().getX();
        int z = player.blockPosition().getZ();
        int minSafeY = level.getMinBuildHeight() + 1;
        int maxSafeY = WorldUtil.getEffectiveMaxBuildY(level);
        level.getChunk(x >> 4, z >> 4);
        OptionalInt y = findTopY(minSafeY, maxSafeY, candidate -> WorldUtil.isSafeStandPosition(level, x, candidate, z));
        return y.isPresent()
                ? Optional.of(new StoredLocation(level.dimension().location().toString(), x + 0.5, y.getAsInt(), z + 0.5, player.getYRot(), player.getXRot()))
                : Optional.empty();
    }

    public static Optional<StoredLocation> findJump(ServerPlayer player) {
        if (player == null) {
            return Optional.empty();
        }
        ServerLevel level = player.serverLevel();
        int maxDist = EssentialsConfig.get().maxJumpDistance();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(maxDist));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return Optional.empty();
        }
        BlockPos target = hit.getBlockPos().above();
        Optional<BlockPos> safe = WorldUtil.findSafeLocation(level, target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 3);
        return safe.map(pos -> new StoredLocation(
                level.dimension().location().toString(),
                pos.getX() + 0.5,
                pos.getY(),
                pos.getZ() + 0.5,
                player.getYRot(),
                player.getXRot()
        ));
    }

    public static Optional<StoredLocation> findThru(ServerPlayer player) {
        if (player == null) {
            return Optional.empty();
        }
        ServerLevel level = player.serverLevel();
        int maxDist = EssentialsConfig.get().maxThruDistance();
        Vec3 eye = player.getEyePosition();
        Vec3 dir = player.getLookAngle().normalize();

        OptionalInt stepOpt = findThruStep(
                maxDist,
                step -> {
                    Vec3 p = eye.add(dir.scale(step));
                    BlockPos pos = BlockPos.containing(p);
                    return !WorldUtil.isSafePassable(level.getBlockState(pos));
                },
                step -> {
                    Vec3 p = eye.add(dir.scale(step));
                    BlockPos pos = BlockPos.containing(p);
                    return WorldUtil.isSafeStandPosition(level, pos.getX(), pos.getY(), pos.getZ())
                            || WorldUtil.isSafeStandPosition(level, pos.getX(), pos.getY() - 1, pos.getZ());
                }
        );
        if (stepOpt.isEmpty()) {
            return Optional.empty();
        }
        Vec3 destVec = eye.add(dir.scale(stepOpt.getAsInt()));
        BlockPos raw = BlockPos.containing(destVec);
        int standY = WorldUtil.isSafeStandPosition(level, raw.getX(), raw.getY(), raw.getZ())
                ? raw.getY()
                : raw.getY() - 1;
        return Optional.of(new StoredLocation(
                level.dimension().location().toString(),
                raw.getX() + 0.5,
                standY,
                raw.getZ() + 0.5,
                player.getYRot(),
                player.getXRot()
        ));
    }

    public static Optional<StoredLocation> findAscend(ServerPlayer player, int levels) {
        if (player == null) {
            return Optional.empty();
        }
        ServerLevel level = player.serverLevel();
        BlockPos pos = player.blockPosition();
        int maxSafeY = WorldUtil.getEffectiveMaxBuildY(level);
        OptionalInt y = findAscendY(pos.getY(), maxSafeY, levels,
                candidate -> WorldUtil.isSafeStandPosition(level, pos.getX(), candidate, pos.getZ()));
        return y.isPresent()
                ? Optional.of(new StoredLocation(level.dimension().location().toString(), pos.getX() + 0.5, y.getAsInt(), pos.getZ() + 0.5, player.getYRot(), player.getXRot()))
                : Optional.empty();
    }

    public static Optional<StoredLocation> findDescend(ServerPlayer player, int levels) {
        if (player == null) {
            return Optional.empty();
        }
        ServerLevel level = player.serverLevel();
        BlockPos pos = player.blockPosition();
        int minSafeY = level.getMinBuildHeight() + 1;
        OptionalInt y = findDescendY(pos.getY(), minSafeY, levels,
                candidate -> WorldUtil.isSafeStandPosition(level, pos.getX(), candidate, pos.getZ()));
        return y.isPresent()
                ? Optional.of(new StoredLocation(level.dimension().location().toString(), pos.getX() + 0.5, y.getAsInt(), pos.getZ() + 0.5, player.getYRot(), player.getXRot()))
                : Optional.empty();
    }
}
