package com.rarecandy.essentials.service;

import com.rarecandy.essentials.config.EssentialsConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class WorkstationAndMiscService {

    public static final int SEA_LEVEL = 63;

    private static final ConcurrentHashMap<UUID, Long> LAST_POWERTOOL_MS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, Set<String>> UNLIMITED_ITEMS = new ConcurrentHashMap<>();

    private WorkstationAndMiscService() {
    }

    public static String bearingToCardinal(float yaw) {
        double normalized = ((yaw % 360.0) + 360.0) % 360.0;
        if (normalized >= 337.5 || normalized < 22.5) {
            return "S";
        }
        if (normalized < 67.5) {
            return "SW";
        }
        if (normalized < 112.5) {
            return "W";
        }
        if (normalized < 157.5) {
            return "NW";
        }
        if (normalized < 202.5) {
            return "N";
        }
        if (normalized < 247.5) {
            return "NE";
        }
        if (normalized < 292.5) {
            return "E";
        }
        return "SE";
    }

    public static int computeDepthFromSeaLevel(int blockY) {
        return blockY - SEA_LEVEL;
    }

    public static String normalizePowerToolCommand(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1).trim();
        }
        return trimmed;
    }

    public static boolean canTriggerPowerTool(long lastTriggerMs, long nowMs, long cooldownMillis) {
        long safeCooldown = Math.max(0L, cooldownMillis);
        return (nowMs - lastTriggerMs) >= safeCooldown;
    }

    public static boolean tryConsumePowerToolCooldown(UUID uuid, long nowMs) {
        long cooldown = EssentialsConfig.get().powerToolCooldownMillis();
        Long last = LAST_POWERTOOL_MS.get(uuid);
        if (last != null && !canTriggerPowerTool(last, nowMs, cooldown)) {
            return false;
        }
        LAST_POWERTOOL_MS.put(uuid, nowMs);
        return true;
    }

    public static void addUnlimitedItem(UUID uuid, String itemId) {
        if (uuid == null || itemId == null || itemId.isBlank()) {
            return;
        }
        UNLIMITED_ITEMS.computeIfAbsent(uuid, k -> ConcurrentHashMap.newKeySet()).add(itemId.toLowerCase(Locale.ROOT));
    }

    public static boolean removeUnlimitedItem(UUID uuid, String itemId) {
        Set<String> set = uuid != null ? UNLIMITED_ITEMS.get(uuid) : null;
        return set != null && itemId != null && set.remove(itemId.toLowerCase(Locale.ROOT));
    }

    public static void clearUnlimitedItems(UUID uuid) {
        if (uuid != null) {
            UNLIMITED_ITEMS.remove(uuid);
        }
    }

    public static Set<String> getUnlimitedItems(UUID uuid) {
        Set<String> set = uuid != null ? UNLIMITED_ITEMS.get(uuid) : null;
        return set == null ? Set.of() : Set.copyOf(set);
    }

    public static boolean hasUnlimitedItem(UUID uuid, String itemId) {
        Set<String> set = uuid != null ? UNLIMITED_ITEMS.get(uuid) : null;
        return set != null && itemId != null && set.contains(itemId.toLowerCase(Locale.ROOT));
    }

    public static void openWorkbench(ServerPlayer player) {
        ContainerLevelAccess access = ContainerLevelAccess.create(player.serverLevel(), player.blockPosition());
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new CraftingMenu(id, inv, access) {
                    @Override
                    public boolean stillValid(Player viewer) {
                        return true;
                    }
                },
                Component.literal("Workbench")
        ));
    }

    public static void openAnvil(ServerPlayer player) {
        ContainerLevelAccess access = ContainerLevelAccess.create(player.serverLevel(), player.blockPosition());
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new AnvilMenu(id, inv, access) {
                    @Override
                    public boolean stillValid(Player viewer) {
                        return true;
                    }
                },
                Component.literal("Anvil")
        ));
    }

    public static void openCartography(ServerPlayer player) {
        ContainerLevelAccess access = ContainerLevelAccess.create(player.serverLevel(), player.blockPosition());
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new CartographyTableMenu(id, inv, access) {
                    @Override
                    public boolean stillValid(Player viewer) {
                        return true;
                    }
                },
                Component.literal("Cartography Table")
        ));
    }

    public static void openGrindstone(ServerPlayer player) {
        ContainerLevelAccess access = ContainerLevelAccess.create(player.serverLevel(), player.blockPosition());
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new GrindstoneMenu(id, inv, access) {
                    @Override
                    public boolean stillValid(Player viewer) {
                        return true;
                    }
                },
                Component.literal("Grindstone")
        ));
    }

    public static void openLoom(ServerPlayer player) {
        ContainerLevelAccess access = ContainerLevelAccess.create(player.serverLevel(), player.blockPosition());
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new LoomMenu(id, inv, access) {
                    @Override
                    public boolean stillValid(Player viewer) {
                        return true;
                    }
                },
                Component.literal("Loom")
        ));
    }

    public static void openSmithingTable(ServerPlayer player) {
        ContainerLevelAccess access = ContainerLevelAccess.create(player.serverLevel(), player.blockPosition());
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new SmithingMenu(id, inv, access) {
                    @Override
                    public boolean stillValid(Player viewer) {
                        return true;
                    }
                },
                Component.literal("Smithing Table")
        ));
    }

    public static void openStonecutter(ServerPlayer player) {
        ContainerLevelAccess access = ContainerLevelAccess.create(player.serverLevel(), player.blockPosition());
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new StonecutterMenu(id, inv, access) {
                    @Override
                    public boolean stillValid(Player viewer) {
                        return true;
                    }
                },
                Component.literal("Stonecutter")
        ));
    }

    public static void openDisposal(ServerPlayer player) {
        SimpleContainer trash = new SimpleContainer(36);
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new ChestMenu(MenuType.GENERIC_9x4, id, inv, trash, 4),
                Component.literal("Disposal")
        ));
    }

    public static String breakLookedAtBlock(ServerPlayer player, boolean allowBedrock) {
        if (JailService.isJailed(player.getUUID())) {
            return "jailed";
        }
        int maxDist = Math.max(1, EssentialsConfig.get().maxBreakDistance());
        ServerLevel level = player.serverLevel();
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(maxDist));
        BlockHitResult hit = level.clip(new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return "no_target";
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return "no_target";
        }
        float speed = state.getDestroySpeed(level, pos);
        if (speed < 0.0f && !allowBedrock) {
            return "unbreakable";
        }
        level.destroyBlock(pos, false, player);
        return "ok";
    }

    public static List<String> lookupRecipes(MinecraftServer server, Item targetItem) {
        List<String> lines = new ArrayList<>();
        if (server == null || targetItem == null) {
            return lines;
        }
        int found = 0;
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            ItemStack result = holder.value().getResultItem(server.registryAccess());
            if (result.isEmpty() || !result.is(targetItem)) {
                continue;
            }
            String typeName = BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType()).toString();
            Set<String> ingredients = new LinkedHashSet<>();
            for (Ingredient ing : holder.value().getIngredients()) {
                if (ing.isEmpty()) {
                    continue;
                }
                ItemStack[] matching = ing.getItems();
                if (matching.length > 0) {
                    ingredients.add(matching[0].getHoverName().getString());
                }
            }
            String ingSummary = ingredients.isEmpty() ? "special" : String.join(", ", ingredients);
            lines.add(typeName + " -> " + result.getCount() + "x " + result.getHoverName().getString() + " [" + ingSummary + "]");
            found++;
            if (found >= 5) {
                break;
            }
        }
        return lines;
    }

    public static Optional<Item> resolveItem(String rawId) {
        if (rawId == null || rawId.isBlank()) {
            return Optional.empty();
        }
        String normalized = rawId.trim().toLowerCase(Locale.ROOT);
        if (!normalized.contains(":")) {
            normalized = "minecraft:" + normalized;
        }
        ResourceLocation id = ResourceLocation.tryParse(normalized);
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) {
            return Optional.empty();
        }
        return Optional.of(BuiltInRegistries.ITEM.get(id));
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid != null) {
            LAST_POWERTOOL_MS.remove(uuid);
            UNLIMITED_ITEMS.remove(uuid);
        }
    }

    public static void clearAll() {
        LAST_POWERTOOL_MS.clear();
        UNLIMITED_ITEMS.clear();
    }
}
