package com.rarecandy.essentials.service;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.PropertyMap;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.rarecandyapi.item.ItemUtil;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class ItemUtilityService {

    public static final int MAX_GIVE_AMOUNT = 2304;

    public record CondenseRule(String sourceId, String targetId, int ratio) {
    }

    public record CondenseResult(int convertedBlocks, int remainingSource) {
    }

    public record TextValidationResult(boolean valid, String sanitized) {
    }

    private static final List<CondenseRule> CONDENSE_RULES = List.of(
            new CondenseRule("minecraft:iron_nugget", "minecraft:iron_ingot", 9),
            new CondenseRule("minecraft:gold_nugget", "minecraft:gold_ingot", 9),
            new CondenseRule("minecraft:iron_ingot", "minecraft:iron_block", 9),
            new CondenseRule("minecraft:gold_ingot", "minecraft:gold_block", 9),
            new CondenseRule("minecraft:diamond", "minecraft:diamond_block", 9),
            new CondenseRule("minecraft:emerald", "minecraft:emerald_block", 9),
            new CondenseRule("minecraft:coal", "minecraft:coal_block", 9),
            new CondenseRule("minecraft:redstone", "minecraft:redstone_block", 9),
            new CondenseRule("minecraft:lapis_lazuli", "minecraft:lapis_block", 9),
            new CondenseRule("minecraft:copper_ingot", "minecraft:copper_block", 9),
            new CondenseRule("minecraft:netherite_ingot", "minecraft:netherite_block", 9),
            new CondenseRule("minecraft:raw_iron", "minecraft:raw_iron_block", 9),
            new CondenseRule("minecraft:raw_gold", "minecraft:raw_gold_block", 9),
            new CondenseRule("minecraft:raw_copper", "minecraft:raw_copper_block", 9),
            new CondenseRule("minecraft:slime_ball", "minecraft:slime_block", 9),
            new CondenseRule("minecraft:wheat", "minecraft:hay_block", 9),
            new CondenseRule("minecraft:bone_meal", "minecraft:bone_block", 9),
            new CondenseRule("minecraft:melon_slice", "minecraft:melon", 9),
            new CondenseRule("minecraft:quartz", "minecraft:quartz_block", 4),
            new CondenseRule("minecraft:glowstone_dust", "minecraft:glowstone", 4),
            new CondenseRule("minecraft:snowball", "minecraft:snow_block", 4),
            new CondenseRule("minecraft:clay_ball", "minecraft:clay", 4)
    );

    private static final Map<String, CondenseRule> RULES_BY_SOURCE = buildRuleMap();

    private static Map<String, CondenseRule> buildRuleMap() {
        Map<String, CondenseRule> map = new LinkedHashMap<>();
        for (CondenseRule rule : CONDENSE_RULES) {
            map.put(rule.sourceId(), rule);
        }
        return Map.copyOf(map);
    }

    private ItemUtilityService() {
    }

    public static CondenseResult computeCondense(int sourceCount, int ratio) {
        if (sourceCount <= 0 || ratio <= 1) {
            return new CondenseResult(0, Math.max(0, sourceCount));
        }
        return new CondenseResult(sourceCount / ratio, sourceCount % ratio);
    }

    public static boolean isCondensableItemId(String itemId) {
        return itemId != null && RULES_BY_SOURCE.containsKey(itemId);
    }

    public static Optional<CondenseRule> getCondenseRule(String itemId) {
        return itemId == null ? Optional.empty() : Optional.ofNullable(RULES_BY_SOURCE.get(itemId));
    }

    public static boolean hasProtectedComponents(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return true;
        }
        return stack.has(DataComponents.CUSTOM_NAME)
                || stack.has(DataComponents.LORE)
                || stack.has(DataComponents.ENCHANTMENTS)
                || stack.has(DataComponents.STORED_ENCHANTMENTS)
                || stack.has(DataComponents.CUSTOM_MODEL_DATA)
                || stack.has(DataComponents.CUSTOM_DATA);
    }

    public static boolean isWithinStrippedLength(String text, int maxLength) {
        if (text == null) {
            return false;
        }
        return ColorUtils.stripColors(text).length() <= Math.max(1, maxLength);
    }

    public static TextValidationResult validateItemText(
            String raw,
            int maxLength,
            boolean allowColor,
            boolean allowRgb,
            boolean allowFormat
    ) {
        if (raw == null || raw.isBlank()) {
            return new TextValidationResult(false, "");
        }
        String sanitized = NicknameService.sanitizeFormatting(raw, true, allowColor, allowRgb, allowFormat);
        String stripped = ColorUtils.stripColors(sanitized);
        if (stripped.isEmpty() || stripped.length() > Math.max(1, maxLength)) {
            return new TextValidationResult(false, stripped);
        }
        return new TextValidationResult(true, sanitized);
    }

    public static int repairHand(ServerPlayer player) {
        if (player == null) {
            return 0;
        }
        ItemStack stack = player.getMainHandItem();
        if (!stack.isEmpty() && stack.isDamageableItem() && stack.isDamaged()) {
            stack.setDamageValue(0);
            return 1;
        }
        return 0;
    }

    public static int repairAll(ServerPlayer player) {
        if (player == null) {
            return 0;
        }
        int count = 0;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.isDamageableItem() && stack.isDamaged()) {
                stack.setDamageValue(0);
                count++;
            }
        }
        return count;
    }

    public static boolean swapHat(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        ItemStack hand = player.getMainHandItem().copy();
        if (hand.isEmpty()) {
            return false;
        }
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD).copy();
        player.setItemSlot(EquipmentSlot.HEAD, hand);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, helmet);
        return true;
    }

    public static boolean applyRename(ItemStack stack, String sanitizedName) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (sanitizedName == null || sanitizedName.isBlank()) {
            stack.remove(DataComponents.CUSTOM_NAME);
        } else {
            stack.set(DataComponents.CUSTOM_NAME, ColorUtils.formatNoItalic(sanitizedName));
        }
        return true;
    }

    public static List<Component> readLoreLines(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return new ArrayList<>();
        }
        ItemLore lore = stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
        return new ArrayList<>(lore.lines());
    }

    public static void writeLoreLines(ItemStack stack, List<Component> lines) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (lines == null || lines.isEmpty()) {
            stack.remove(DataComponents.LORE);
        } else {
            stack.set(DataComponents.LORE, new ItemLore(List.copyOf(lines)));
        }
    }

    public static int giveItem(ServerPlayer target, Item item, int requestedAmount) {
        if (target == null || item == null || item == Items.AIR) {
            return 0;
        }
        int clamped = Math.max(1, Math.min(MAX_GIVE_AMOUNT, requestedAmount));
        int maxStack = Math.max(1, new ItemStack(item).getMaxStackSize());
        int remaining = clamped;
        while (remaining > 0) {
            int count = Math.min(remaining, maxStack);
            ItemUtil.giveOrDrop(target, new ItemStack(item, count));
            remaining -= count;
        }
        return clamped;
    }

    public static int fillHeldToMax(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        int max = stack.getMaxStackSize();
        if (stack.getCount() >= max) {
            return 0;
        }
        int added = max - stack.getCount();
        stack.setCount(max);
        return added;
    }

    public static String applyEnchant(
            MinecraftServer server,
            ItemStack stack,
            ResourceLocation enchantId,
            int level,
            boolean allowUnsafe,
            int maxUnsafeLevel
    ) {
        if (server == null || stack == null || stack.isEmpty() || enchantId == null) {
            return "invalid";
        }
        Registry<Enchantment> registry = server.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        Optional<Holder.Reference<Enchantment>> holderOpt = registry.getHolder(enchantId);
        if (holderOpt.isEmpty()) {
            return "not_found";
        }
        Holder.Reference<Enchantment> holder = holderOpt.get();
        if (level <= 0) {
            EnchantmentHelper.updateEnchantments(stack, mutable -> mutable.removeIf(h -> h.is(enchantId)));
            return "removed";
        }
        Enchantment enchantment = holder.value();
        if (!allowUnsafe) {
            if (!stack.supportsEnchantment(holder)) {
                return "incompatible";
            }
            if (level > enchantment.getMaxLevel()) {
                return "level_high:" + enchantment.getMaxLevel();
            }
        } else if (level > Math.max(1, maxUnsafeLevel)) {
            return "level_high:" + Math.max(1, maxUnsafeLevel);
        }
        stack.enchant(holder, level);
        return "applied";
    }

    public static ItemStack createPlayerHead(MinecraftServer server, String targetName) {
        ItemStack head = new ItemStack(Items.PLAYER_HEAD, 1);
        if (targetName == null || targetName.isBlank()) {
            return head;
        }
        if (server != null) {
            ServerPlayer online = server.getPlayerList().getPlayerByName(targetName);
            if (online != null) {
                head.set(DataComponents.PROFILE, new ResolvableProfile(online.getGameProfile()));
                return head;
            }
            if (server.getProfileCache() != null) {
                Optional<GameProfile> cached = server.getProfileCache().get(targetName);
                if (cached.isPresent()) {
                    head.set(DataComponents.PROFILE, new ResolvableProfile(cached.get()));
                    return head;
                }
            }
        }
        head.set(DataComponents.PROFILE, new ResolvableProfile(
                Optional.of(targetName),
                Optional.<UUID>empty(),
                new PropertyMap()
        ));
        return head;
    }

    public static int condenseInventory(ServerPlayer player, boolean handOnly) {
        if (player == null) {
            return 0;
        }
        if (handOnly) {
            ItemStack held = player.getMainHandItem();
            if (held.isEmpty() || hasProtectedComponents(held)) {
                return 0;
            }
            String sourceId = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
            CondenseRule rule = RULES_BY_SOURCE.get(sourceId);
            if (rule == null) {
                return 0;
            }
            return condenseSingleRule(player, rule);
        }
        int totalBlocks = 0;
        for (CondenseRule rule : CONDENSE_RULES) {
            totalBlocks += condenseSingleRule(player, rule);
        }
        return totalBlocks;
    }

    private static int condenseSingleRule(ServerPlayer player, CondenseRule rule) {
        Item sourceItem = BuiltInRegistries.ITEM.get(ResourceLocation.parse(rule.sourceId()));
        Item targetItem = BuiltInRegistries.ITEM.get(ResourceLocation.parse(rule.targetId()));
        if (sourceItem == Items.AIR || targetItem == Items.AIR) {
            return 0;
        }
        Inventory inv = player.getInventory();
        int totalSource = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.is(sourceItem) && !hasProtectedComponents(stack)) {
                totalSource += stack.getCount();
            }
        }
        CondenseResult res = computeCondense(totalSource, rule.ratio());
        if (res.convertedBlocks() <= 0) {
            return 0;
        }
        int toRemove = res.convertedBlocks() * rule.ratio();
        for (int i = 0; i < 36 && toRemove > 0; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.is(sourceItem) && !hasProtectedComponents(stack)) {
                int take = Math.min(toRemove, stack.getCount());
                stack.shrink(take);
                if (stack.isEmpty()) {
                    inv.setItem(i, ItemStack.EMPTY);
                }
                toRemove -= take;
            }
        }
        giveItem(player, targetItem, res.convertedBlocks());
        return res.convertedBlocks();
    }

    public static String unlockWrittenBook(ServerPlayer player, boolean canUnlockOthers) {
        if (player == null) {
            return "not_book";
        }
        ItemStack held = player.getMainHandItem();
        if (!held.is(Items.WRITTEN_BOOK)) {
            return "not_book";
        }
        WrittenBookContent content = held.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (content == null) {
            return "not_book";
        }
        String ownName = player.getGameProfile().getName();
        if (!canUnlockOthers && (content.author() == null || !content.author().equalsIgnoreCase(ownName))) {
            return "not_author";
        }
        List<Filterable<String>> editablePages = new ArrayList<>();
        for (Filterable<Component> page : content.pages()) {
            editablePages.add(Filterable.passThrough(page.raw().getString()));
        }
        ItemStack writable = new ItemStack(Items.WRITABLE_BOOK, 1);
        writable.set(DataComponents.WRITABLE_BOOK_CONTENT, new WritableBookContent(editablePages));
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, writable);
        return "ok";
    }

    public static int resolveDefaultGiveAmount() {
        return Math.max(1, Math.min(MAX_GIVE_AMOUNT, EssentialsConfig.get().defaultGiveAmount()));
    }
}
