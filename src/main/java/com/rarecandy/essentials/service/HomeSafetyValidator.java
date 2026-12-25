package com.rarecandy.essentials.service;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import java.util.List;

public final class HomeSafetyValidator {

    public static final int MAX_SET_HOME_AIR_GAP = 3;

    public enum BlockKind {
        AIR,
        SOLID_SAFE,
        LAVA,
        HAZARD,
        NON_SOLID_SAFE
    }

    public record SafetyResult(boolean safe, String reason) {
        public static SafetyResult ok() {
            return new SafetyResult(true, "");
        }

        public static SafetyResult unsafe(String reason) {
            return new SafetyResult(false, reason);
        }
    }

    private HomeSafetyValidator() {
    }

    public static SafetyResult validateColumn(
            int feetY,
            int minBuildHeight,
            BlockKind feetKind,
            BlockKind headKind,
            List<BlockKind> belowColumn,
            boolean enforceMaxAirGap
    ) {
        if (feetY < minBuildHeight) {
            return SafetyResult.unsafe("below world minimum height (void)");
        }
        if (isHazardKind(feetKind)) {
            return SafetyResult.unsafe(feetKind == BlockKind.LAVA ? "inside lava" : "inside a hazardous block");
        }
        if (isHazardKind(headKind)) {
            return SafetyResult.unsafe(headKind == BlockKind.LAVA ? "head inside lava" : "head inside a hazardous block");
        }
        if (headKind == BlockKind.SOLID_SAFE) {
            return SafetyResult.unsafe("suffocating block at head level");
        }
        if (belowColumn == null || belowColumn.isEmpty()) {
            return SafetyResult.unsafe("open void below location");
        }

        int airGap = 0;
        for (BlockKind kind : belowColumn) {
            if (kind == BlockKind.AIR || kind == BlockKind.NON_SOLID_SAFE) {
                airGap++;
                continue;
            }
            if (kind == BlockKind.LAVA) {
                return SafetyResult.unsafe("lava directly below location");
            }
            if (kind == BlockKind.HAZARD) {
                return SafetyResult.unsafe("hazardous block directly below location");
            }
            if (kind == BlockKind.SOLID_SAFE) {
                if (enforceMaxAirGap && airGap > MAX_SET_HOME_AIR_GAP) {
                    return SafetyResult.unsafe("too high above solid ground (more than " + MAX_SET_HOME_AIR_GAP + " blocks)");
                }
                return SafetyResult.ok();
            }
        }
        return SafetyResult.unsafe("open void below location");
    }

    public static SafetyResult validate(ServerLevel level, double x, double y, double z, boolean enforceMaxAirGap) {
        if (level == null) {
            return SafetyResult.unsafe("world is not loaded");
        }
        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        int minBuildHeight = level.getMinBuildHeight();
        if (by < minBuildHeight) {
            return SafetyResult.unsafe("below world minimum height (void)");
        }

        BlockPos feetPos = new BlockPos(bx, by, bz);
        BlockPos headPos = feetPos.above();
        level.getChunkAt(feetPos);

        BlockKind feetKind = classify(level, feetPos);
        BlockKind headKind = classify(level, headPos);

        int maxScan = Math.max(0, by - minBuildHeight);
        java.util.ArrayList<BlockKind> below = new java.util.ArrayList<>(Math.min(maxScan, 128));
        for (int cy = by - 1; cy >= minBuildHeight; cy--) {
            BlockKind k = classify(level, new BlockPos(bx, cy, bz));
            below.add(k);
            if (k == BlockKind.SOLID_SAFE || k == BlockKind.LAVA || k == BlockKind.HAZARD) {
                break;
            }
        }
        return validateColumn(by, minBuildHeight, feetKind, headKind, below, enforceMaxAirGap);
    }

    private static boolean isHazardKind(BlockKind kind) {
        return kind == BlockKind.LAVA || kind == BlockKind.HAZARD;
    }

    private static BlockKind classify(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        FluidState fluid = state.getFluidState();
        if (fluid.is(FluidTags.LAVA) || state.is(Blocks.LAVA) || state.is(Blocks.LAVA_CAULDRON)) {
            return BlockKind.LAVA;
        }
        Block block = state.getBlock();
        if (block == Blocks.FIRE
                || block == Blocks.SOUL_FIRE
                || block == Blocks.MAGMA_BLOCK
                || block == Blocks.POWDER_SNOW
                || block == Blocks.CACTUS
                || block == Blocks.WITHER_ROSE
                || block == Blocks.SWEET_BERRY_BUSH
                || block == Blocks.CAMPFIRE
                || block == Blocks.SOUL_CAMPFIRE) {
            return BlockKind.HAZARD;
        }
        if (state.isAir()) {
            return BlockKind.AIR;
        }
        if (!state.getCollisionShape(level, pos).isEmpty()) {
            return BlockKind.SOLID_SAFE;
        }
        return BlockKind.NON_SOLID_SAFE;
    }
}
