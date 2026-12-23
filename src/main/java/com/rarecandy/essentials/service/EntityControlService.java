package com.rarecandy.essentials.service;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public final class EntityControlService {

    public static final String FUN_EXPLOSIVE_TAG = "rce_fun_explosive";

    public enum EntityCategory {
        ALL,
        HOSTILE,
        PASSIVE,
        ITEMS,
        ARROWS,
        XP,
        BOATS,
        MINECARTS,
        PROJECTILES,
        SPECIFIC_TYPE
    }

    public record ProtectionPolicy(
            boolean protectPixelmon,
            boolean protectNamed,
            boolean protectTamedOrLeashed,
            boolean protectDisplayAndHolograms,
            boolean allowExplicitPixelmonOverride
    ) {
        public static ProtectionPolicy fromConfig(EssentialsConfig.ConfigSnapshot config, boolean allowPixelmonOverride) {
            return new ProtectionPolicy(
                    config.protectPixelmonOnKillAll(),
                    config.protectNamedEntitiesOnKillAll(),
                    config.protectTamedAndLeashedOnKillAll(),
                    config.protectDisplayAndHologramsOnKillAll(),
                    allowPixelmonOverride
            );
        }
    }

    private EntityControlService() {
    }

    public static EntityCategory parseCategory(String raw) {
        if (raw == null || raw.isBlank()) {
            return EntityCategory.ALL;
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "all", "mobs" -> EntityCategory.ALL;
            case "hostile", "hostiles", "monster", "monsters" -> EntityCategory.HOSTILE;
            case "passive", "animal", "animals" -> EntityCategory.PASSIVE;
            case "item", "items", "drop", "drops" -> EntityCategory.ITEMS;
            case "arrow", "arrows" -> EntityCategory.ARROWS;
            case "xp", "exp", "experience" -> EntityCategory.XP;
            case "boat", "boats" -> EntityCategory.BOATS;
            case "minecart", "minecarts", "cart", "carts" -> EntityCategory.MINECARTS;
            case "projectile", "projectiles" -> EntityCategory.PROJECTILES;
            default -> EntityCategory.SPECIFIC_TYPE;
        };
    }

    public static boolean isProtectedEntityMetadata(
            String entityTypeId,
            boolean isPlayer,
            boolean hasCustomName,
            boolean isTamedOrOwned,
            boolean isLeashed,
            boolean isDisplayOrHologram,
            Set<String> tags,
            EntityCategory category,
            ProtectionPolicy policy
    ) {
        if (isPlayer) {
            return true;
        }
        if (tags != null) {
            for (String tag : tags) {
                if (tag != null && (tag.startsWith("pixelmonraid_") || tag.startsWith("rclq_"))) {
                    return true;
                }
            }
        }
        if (policy.protectDisplayAndHolograms() && isDisplayOrHologram) {
            return true;
        }
        if (policy.protectNamed() && hasCustomName) {
            return true;
        }
        if (policy.protectTamedOrLeashed() && (isTamedOrOwned || isLeashed)) {
            return true;
        }
        boolean isPixelmon = entityTypeId != null && entityTypeId.toLowerCase(Locale.ROOT).startsWith("pixelmon:");
        if (isPixelmon && policy.protectPixelmon()) {
            return !(category == EntityCategory.SPECIFIC_TYPE && policy.allowExplicitPixelmonOverride());
        }
        return false;
    }

    public static int clampSpawnCount(int requested, int maxAllowed) {
        int safeMax = Math.max(1, maxAllowed);
        return Math.max(1, Math.min(safeMax, requested));
    }

    public static int clampRadius(int requested, int maxAllowed) {
        int safeMax = Math.max(1, maxAllowed);
        return Math.max(1, Math.min(safeMax, requested));
    }

    public static int removeMatching(
            ServerLevel level,
            Vec3 origin,
            double radius,
            String targetArg,
            ProtectionPolicy policy
    ) {
        if (level == null || targetArg == null || targetArg.isBlank()) {
            return 0;
        }
        EntityCategory category = parseCategory(targetArg);
        String normalizedType = targetArg.trim().toLowerCase(Locale.ROOT);
        if (category == EntityCategory.SPECIFIC_TYPE && !normalizedType.contains(":")) {
            normalizedType = "minecraft:" + normalizedType;
        }
        double radiusSq = radius > 0.0 ? radius * radius : -1.0;
        List<Entity> toRemove = new ArrayList<>();
        for (Entity entity : level.getEntities().getAll()) {
            if (entity == null || !entity.isAlive()) {
                continue;
            }
            if (origin != null && radiusSq > 0.0 && entity.position().distanceToSqr(origin) > radiusSq) {
                continue;
            }
            String typeId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
            if (!matchesCategory(entity, typeId, category, normalizedType)) {
                continue;
            }
            boolean isPlayer = entity instanceof ServerPlayer;
            boolean tamedOrOwned = (entity instanceof TamableAnimal tame && tame.isTame())
                    || (entity instanceof OwnableEntity own && own.getOwnerUUID() != null);
            boolean leashed = entity instanceof Leashable leash && leash.isLeashed();
            boolean hologram = entity instanceof Display
                    || (entity instanceof ArmorStand stand && (stand.isMarker() || stand.isInvisible()));
            if (isProtectedEntityMetadata(
                    typeId,
                    isPlayer,
                    entity.hasCustomName(),
                    tamedOrOwned,
                    leashed,
                    hologram,
                    entity.getTags(),
                    category,
                    policy
            )) {
                continue;
            }
            toRemove.add(entity);
        }
        for (Entity entity : toRemove) {
            entity.discard();
        }
        return toRemove.size();
    }

    private static boolean matchesCategory(Entity entity, String typeId, EntityCategory category, String normalizedType) {
        return switch (category) {
            case ALL -> true;
            case HOSTILE -> entity instanceof Enemy;
            case PASSIVE -> entity instanceof Animal;
            case ITEMS -> entity instanceof ItemEntity;
            case ARROWS -> entity instanceof AbstractArrow;
            case XP -> entity instanceof ExperienceOrb;
            case BOATS -> entity instanceof Boat;
            case MINECARTS -> entity instanceof AbstractMinecart;
            case PROJECTILES -> entity instanceof Projectile;
            case SPECIFIC_TYPE -> typeId.equalsIgnoreCase(normalizedType);
        };
    }

    public static Optional<EntityType<?>> resolveEntityType(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (!normalized.contains(":")) {
            normalized = "minecraft:" + normalized;
        }
        return EntityType.byString(normalized);
    }

    public static int spawnMobs(ServerLevel level, EntityType<?> type, Vec3 pos, int requestedCount) {
        if (level == null || type == null || !type.canSummon()) {
            return 0;
        }
        int count = clampSpawnCount(requestedCount, EssentialsConfig.get().maxSpawnMobCount());
        int spawned = 0;
        BlockPos blockPos = BlockPos.containing(pos);
        for (int i = 0; i < count; i++) {
            Entity entity = type.create(level, null, blockPos, MobSpawnType.COMMAND, true, false);
            if (entity != null) {
                entity.moveTo(pos.x, pos.y, pos.z, level.random.nextFloat() * 360.0f, 0.0f);
                if (level.addFreshEntity(entity)) {
                    spawned++;
                }
            }
        }
        return spawned;
    }

    public static void strikeLightning(ServerLevel level, Vec3 pos, boolean visualOnly) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) {
            return;
        }
        bolt.moveTo(pos.x, pos.y, pos.z);
        bolt.setVisualOnly(visualOnly);
        level.addFreshEntity(bolt);
    }

    public static void launchFireball(ServerPlayer player, double speed) {
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 spawn = player.getEyePosition().add(look.scale(1.5));
        double safeSpeed = Math.max(0.2, Math.min(3.0, speed));
        LargeFireball fireball = new LargeFireball(level, player, look.scale(safeSpeed), 2);
        fireball.setPos(spawn.x, spawn.y, spawn.z);
        fireball.addTag(FUN_EXPLOSIVE_TAG);
        level.addFreshEntity(fireball);
    }

    public static void spawnNuke(ServerLevel level, Vec3 center, ServerPlayer owner) {
        double radius = 3.0;
        for (int i = 0; i < 6; i++) {
            double angle = (Math.PI * 2.0 * i) / 6.0;
            double x = center.x + Math.cos(angle) * radius;
            double z = center.z + Math.sin(angle) * radius;
            PrimedTnt tnt = new PrimedTnt(level, x, center.y + 8.0, z, owner);
            tnt.setFuse(60);
            tnt.addTag(FUN_EXPLOSIVE_TAG);
            level.addFreshEntity(tnt);
        }
    }

    public static boolean spawnAntioch(ServerPlayer player) {
        Vec3 hit = raycastBlockPos(player, 64);
        if (hit == null) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        PrimedTnt tnt = new PrimedTnt(level, hit.x, hit.y + 0.5, hit.z, player);
        tnt.setFuse(40);
        tnt.addTag(FUN_EXPLOSIVE_TAG);
        level.addFreshEntity(tnt);
        return true;
    }

    public static void launchKittyCannon(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Cat cat = EntityType.CAT.create(level);
        if (cat == null) {
            return;
        }
        Vec3 look = player.getLookAngle().normalize();
        Vec3 start = player.getEyePosition().add(look.scale(1.0));
        cat.moveTo(start.x, start.y, start.z, player.getYRot(), player.getXRot());
        cat.setDeltaMovement(look.scale(1.8));
        cat.setInvulnerable(true);
        level.addFreshEntity(cat);
        scheduleSafePop(level, cat);
    }

    public static void launchBeezooka(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Bee bee = EntityType.BEE.create(level);
        if (bee == null) {
            return;
        }
        Vec3 look = player.getLookAngle().normalize();
        Vec3 start = player.getEyePosition().add(look.scale(1.0));
        bee.moveTo(start.x, start.y, start.z, player.getYRot(), player.getXRot());
        bee.setDeltaMovement(look.scale(1.8));
        bee.setInvulnerable(true);
        level.addFreshEntity(bee);
        scheduleSafePop(level, bee);
    }

    private static void scheduleSafePop(ServerLevel level, Entity entity) {
        Scheduler.syncDelayed(() -> {
            if (entity.isAlive()) {
                Vec3 pos = entity.position();
                level.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y + 0.3, pos.z, 3, 0.2, 0.2, 0.2, 0.0);
                level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 0.8f, 1.2f);
                entity.discard();
            }
        }, 20L);
    }

    public static boolean updateLookedAtSpawner(ServerPlayer player, EntityType<?> type) {
        ServerLevel level = player.serverLevel();
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(32.0));
        BlockHitResult hit = level.clip(new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return false;
        }
        BlockPos pos = hit.getBlockPos();
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof SpawnerBlockEntity spawner)) {
            return false;
        }
        spawner.setEntityId(type, level.random);
        spawner.setChanged();
        BlockState state = level.getBlockState(pos);
        level.sendBlockUpdated(pos, state, state, 3);
        return true;
    }

    public static boolean placeTree(ServerPlayer player, String typeName, boolean big) {
        ServerLevel level = player.serverLevel();
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(32.0));
        BlockHitResult hit = level.clip(new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return false;
        }
        BlockPos target = hit.getBlockPos().above();
        ResourceKey<ConfiguredFeature<?, ?>> key = resolveTreeFeature(typeName, big);
        if (key == null) {
            return false;
        }
        Registry<ConfiguredFeature<?, ?>> registry = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        Optional<Holder.Reference<ConfiguredFeature<?, ?>>> holderOpt = registry.getHolder(key);
        if (holderOpt.isEmpty()) {
            return false;
        }
        return holderOpt.get().value().place(level, level.getChunkSource().getGenerator(), level.random, target);
    }

    private static ResourceKey<ConfiguredFeature<?, ?>> resolveTreeFeature(String rawType, boolean big) {
        String lower = rawType == null ? "oak" : rawType.trim().toLowerCase(Locale.ROOT);
        return switch (lower) {
            case "oak" -> big ? TreeFeatures.FANCY_OAK : TreeFeatures.OAK;
            case "birch" -> big ? TreeFeatures.SUPER_BIRCH_BEES_0002 : TreeFeatures.BIRCH;
            case "spruce" -> big ? TreeFeatures.MEGA_SPRUCE : TreeFeatures.SPRUCE;
            case "pine" -> big ? TreeFeatures.MEGA_PINE : TreeFeatures.PINE;
            case "jungle" -> big ? TreeFeatures.MEGA_JUNGLE_TREE : TreeFeatures.JUNGLE_TREE;
            case "acacia" -> TreeFeatures.ACACIA;
            case "dark_oak", "darkoak" -> TreeFeatures.DARK_OAK;
            case "cherry" -> TreeFeatures.CHERRY;
            case "mangrove" -> big ? TreeFeatures.TALL_MANGROVE : TreeFeatures.MANGROVE;
            case "azalea" -> TreeFeatures.AZALEA_TREE;
            default -> null;
        };
    }

    public static int freezeWater(ServerPlayer player, int requestedRadius) {
        int radius = clampRadius(requestedRadius, EssentialsConfig.get().iceSnowMaxRadius());
        ServerLevel level = player.serverLevel();
        BlockPos center = player.blockPosition();
        int changed = 0;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if ((dx * dx) + (dz * dz) > radius * radius) {
                    continue;
                }
                for (int dy = -2; dy <= 2; dy++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.is(Blocks.WATER) && state.getFluidState().isSource() && level.getBlockState(pos.above()).isAir()) {
                        level.setBlock(pos, Blocks.ICE.defaultBlockState(), 3);
                        changed++;
                    }
                }
            }
        }
        return changed;
    }

    public static int coverSnow(ServerPlayer player, int requestedRadius) {
        int radius = clampRadius(requestedRadius, EssentialsConfig.get().iceSnowMaxRadius());
        ServerLevel level = player.serverLevel();
        BlockPos center = player.blockPosition();
        int changed = 0;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if ((dx * dx) + (dz * dz) > radius * radius) {
                    continue;
                }
                for (int dy = -3; dy <= 3; dy++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    BlockPos below = pos.below();
                    if (level.getBlockState(pos).isAir()
                            && level.getBlockState(below).isSolidRender(level, below)) {
                        level.setBlock(pos, Blocks.SNOW.defaultBlockState(), 3);
                        changed++;
                        break;
                    }
                }
            }
        }
        return changed;
    }

    public static Vec3 raycastBlockPos(ServerPlayer player, int maxDist) {
        ServerLevel level = player.serverLevel();
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(Math.max(1, maxDist)));
        BlockHitResult hit = level.clip(new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        return Vec3.atCenterOf(hit.getBlockPos().above());
    }
}
