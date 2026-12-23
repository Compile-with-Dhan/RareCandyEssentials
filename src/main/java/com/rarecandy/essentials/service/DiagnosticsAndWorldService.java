package com.rarecandy.essentials.service;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.lang.management.ManagementFactory;
import java.util.Locale;
import java.util.Optional;

public final class DiagnosticsAndWorldService {

    private DiagnosticsAndWorldService() {
    }

    public static double computeMspt(long averageTickTimeNanos) {
        if (averageTickTimeNanos <= 0L) {
            return 0.0;
        }
        return averageTickTimeNanos / 1_000_000.0;
    }

    public static double computeTps(long averageTickTimeNanos) {
        double mspt = computeMspt(averageTickTimeNanos);
        if (mspt <= 50.0) {
            return 20.0;
        }
        return Math.max(0.0, Math.min(20.0, 1000.0 / mspt));
    }

    public static long getUptimeMillis() {
        return Math.max(0L, ManagementFactory.getRuntimeMXBean().getUptime());
    }

    public static ResourceLocation resolveDimensionId(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        return switch (lower) {
            case "overworld", "world" -> ResourceLocation.fromNamespaceAndPath("minecraft", "overworld");
            case "nether", "the_nether" -> ResourceLocation.fromNamespaceAndPath("minecraft", "the_nether");
            case "end", "the_end" -> ResourceLocation.fromNamespaceAndPath("minecraft", "the_end");
            case "ultra_space", "ultraspace" -> ResourceLocation.fromNamespaceAndPath("pixelmon", "ultra_space");
            default -> ResourceLocation.tryParse(lower.contains(":") ? lower : "minecraft:" + lower);
        };
    }

    public static Optional<ServerLevel> resolveWorld(MinecraftServer server, String raw) {
        if (server == null) {
            return Optional.empty();
        }
        ResourceLocation id = resolveDimensionId(raw);
        if (id == null) {
            return Optional.empty();
        }
        ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, id);
        return Optional.ofNullable(server.getLevel(key));
    }

    public static int countEntities(ServerLevel level) {
        if (level == null) {
            return 0;
        }
        int count = 0;
        for (var entity : level.getEntities().getAll()) {
            if (entity != null) {
                count++;
            }
        }
        return count;
    }
}
