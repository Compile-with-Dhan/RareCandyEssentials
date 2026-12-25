package com.rarecandy.essentials.kits;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import com.rarecandy.rarecandyapi.item.ItemUtil;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

public final class KitItemSerializer {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Pattern VALID_ITEM_ID = Pattern.compile("^[a-z0-9_.-]+:[a-z0-9_./-]+$");
    public static final int MAX_SHORTHAND_COUNT = 6400;

    public record ShorthandItem(String itemId, int count) {
    }

    private KitItemSerializer() {
    }

    public static boolean isSnbtEntry(String raw) {
        if (raw == null) {
            return false;
        }
        String trimmed = raw.trim();
        return trimmed.startsWith("{") && trimmed.endsWith("}");
    }

    public static Optional<ShorthandItem> parseShorthand(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("{")) {
            return Optional.empty();
        }
        String[] parts = trimmed.split("\\s+");
        if (parts.length == 0 || parts.length > 2) {
            return Optional.empty();
        }
        String id = parts[0].toLowerCase(Locale.ROOT);
        if (!id.contains(":")) {
            id = "minecraft:" + id;
        }
        if (!VALID_ITEM_ID.matcher(id).matches()) {
            return Optional.empty();
        }
        int count = 1;
        if (parts.length == 2) {
            String token = parts[1].toLowerCase(Locale.ROOT);
            if (token.startsWith("x")) {
                token = token.substring(1);
            } else {
                return Optional.empty();
            }
            if (token.isEmpty()) {
                return Optional.empty();
            }
            try {
                count = Integer.parseInt(token);
            } catch (NumberFormatException ex) {
                return Optional.empty();
            }
            if (count <= 0 || count > MAX_SHORTHAND_COUNT) {
                return Optional.empty();
            }
        }
        return Optional.of(new ShorthandItem(id, count));
    }

    public static Optional<String> serializeItemStack(ItemStack stack, HolderLookup.Provider registries) {
        if (stack == null || stack.isEmpty() || registries == null) {
            return Optional.empty();
        }
        try {
            RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
            DataResult<Tag> result = ItemStack.CODEC.encodeStart(ops, stack);
            Optional<Tag> tagOpt = result.resultOrPartial(err ->
                    LOGGER.warn("[RareCandyEssentials] Kit ItemStack encode warning: {}", err));
            return tagOpt.map(Tag::getAsString);
        } catch (Exception ex) {
            LOGGER.error("[RareCandyEssentials] Failed serializing kit ItemStack: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    public static List<String> serializeInventory(ServerPlayer player) {
        List<String> entries = new ArrayList<>();
        if (player == null) {
            return entries;
        }
        int size = player.getInventory().getContainerSize();
        for (int i = 0; i < size; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty()) {
                serializeItemStack(stack.copy(), player.registryAccess()).ifPresent(entries::add);
            }
        }
        return entries;
    }

    public static Optional<ItemStack> deserializeItemEntry(String raw, HolderLookup.Provider registries) {
        if (raw == null || raw.isBlank() || registries == null) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        if (isSnbtEntry(trimmed)) {
            return deserializeSnbt(trimmed, registries);
        }
        Optional<ShorthandItem> shortOpt = parseShorthand(trimmed);
        if (shortOpt.isEmpty()) {
            LOGGER.warn("[RareCandyEssentials] Invalid kit item shorthand entry '{}'; skipping.", trimmed);
            return Optional.empty();
        }
        ShorthandItem parsed = shortOpt.get();
        Optional<Item> itemOpt = ItemUtil.parseItem(parsed.itemId());
        if (itemOpt.isEmpty() || itemOpt.get() == Items.AIR) {
            LOGGER.warn("[RareCandyEssentials] Unknown or uninstalled kit item '{}'; skipping.", parsed.itemId());
            return Optional.empty();
        }
        ItemStack stack = new ItemStack(itemOpt.get());
        int maxStack = Math.max(1, stack.getMaxStackSize());
        stack.setCount(Math.min(parsed.count(), maxStack));
        return Optional.of(stack);
    }

    public static List<ItemStack> deserializeItems(List<String> rawEntries, HolderLookup.Provider registries) {
        List<ItemStack> out = new ArrayList<>();
        if (rawEntries == null || registries == null) {
            return out;
        }
        for (String raw : rawEntries) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String trimmed = raw.trim();
            if (isSnbtEntry(trimmed)) {
                deserializeSnbt(trimmed, registries).ifPresent(stack -> {
                    if (!stack.isEmpty()) {
                        out.add(stack);
                    }
                });
                continue;
            }
            Optional<ShorthandItem> shortOpt = parseShorthand(trimmed);
            if (shortOpt.isEmpty()) {
                LOGGER.warn("[RareCandyEssentials] Invalid kit item shorthand entry '{}'; skipping.", trimmed);
                continue;
            }
            ShorthandItem parsed = shortOpt.get();
            Optional<Item> itemOpt = ItemUtil.parseItem(parsed.itemId());
            if (itemOpt.isEmpty() || itemOpt.get() == Items.AIR) {
                LOGGER.warn("[RareCandyEssentials] Unknown or uninstalled kit item '{}'; skipping.", parsed.itemId());
                continue;
            }
            Item item = itemOpt.get();
            int maxStack = Math.max(1, new ItemStack(item).getMaxStackSize());
            int remaining = parsed.count();
            while (remaining > 0) {
                int batch = Math.min(remaining, maxStack);
                out.add(new ItemStack(item, batch));
                remaining -= batch;
            }
        }
        return out;
    }

    private static Optional<ItemStack> deserializeSnbt(String snbt, HolderLookup.Provider registries) {
        try {
            CompoundTag tag = TagParser.parseTag(snbt);
            RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
            DataResult<ItemStack> decoded = ItemStack.CODEC.parse(ops, tag);
            Optional<ItemStack> stackOpt = decoded.resultOrPartial(err ->
                    LOGGER.warn("[RareCandyEssentials] Kit SNBT decode warning (possible uninstalled item): {}", err));
            return stackOpt.filter(stack -> !stack.isEmpty());
        } catch (Exception ex) {
            LOGGER.warn("[RareCandyEssentials] Failed parsing kit SNBT item entry: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    public static Item resolveIcon(String iconId) {
        if (iconId == null || iconId.isBlank()) {
            return Items.CHEST;
        }
        String normalized = iconId.trim().toLowerCase(Locale.ROOT);
        if (!normalized.contains(":")) {
            normalized = "minecraft:" + normalized;
        }
        return ItemUtil.parseItem(normalized)
                .filter(item -> item != Items.AIR)
                .orElse(Items.CHEST);
    }

    public static String describeItemId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "minecraft:chest";
        }
        ResourceLocation id = ItemUtil.getItemId(stack.getItem());
        return id != null ? id.toString() : "minecraft:chest";
    }

    public static int countRequiredSlots(List<ItemStack> items) {
        if (items == null || items.isEmpty()) {
            return 0;
        }
        int slots = 0;
        for (ItemStack stack : items) {
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            int maxStack = Math.max(1, stack.getMaxStackSize());
            slots += (int) Math.ceil(stack.getCount() / (double) maxStack);
        }
        return slots;
    }

    public static boolean hasInventorySpace(ServerPlayer player, List<ItemStack> items) {
        if (player == null) {
            return false;
        }
        if (items == null || items.isEmpty()) {
            return true;
        }
        int required = countRequiredSlots(items);
        return ItemUtil.getFreeSlots(player) >= required;
    }

    public static String formatCommand(String rawCommand, String playerName, UUID uuid, String kitId) {
        if (rawCommand == null) {
            return "";
        }
        String out = rawCommand.trim();
        if (out.startsWith("/")) {
            out = out.substring(1).trim();
        }
        if (playerName != null) {
            out = out.replace("{player}", playerName);
        }
        if (uuid != null) {
            out = out.replace("{uuid}", uuid.toString());
        }
        if (kitId != null) {
            out = out.replace("{kit}", kitId);
        }
        return out;
    }
}
