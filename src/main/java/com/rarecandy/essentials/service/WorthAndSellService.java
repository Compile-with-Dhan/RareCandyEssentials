package com.rarecandy.essentials.service;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.WorthConfig;
import com.rarecandy.rarecandyapi.item.ItemUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class WorthAndSellService {

    public record SellResult(int soldCount, int skippedProtected, BigDecimal totalEarned, boolean depositSucceeded) {
    }

    private WorthAndSellService() {
    }

    public static Optional<BigDecimal> lookupWorth(String itemId) {
        return WorthConfig.get().lookup(itemId);
    }

    public static Optional<BigDecimal> lookupWorth(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return lookupWorth(id);
    }

    public static boolean isProtectedFromSell(ItemStack stack) {
        if (!EssentialsConfig.get().sellProtectCustomItems()) {
            return false;
        }
        if (stack == null || stack.isEmpty()) {
            return true;
        }
        return stack.has(DataComponents.CUSTOM_NAME)
                || stack.has(DataComponents.LORE)
                || stack.has(DataComponents.ENCHANTMENTS)
                || stack.has(DataComponents.STORED_ENCHANTMENTS)
                || stack.has(DataComponents.CUSTOM_MODEL_DATA);
    }

    public static SellResult sellHand(ServerPlayer player) {
        if (player == null) {
            return new SellResult(0, 0, BigDecimal.ZERO, true);
        }
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            return new SellResult(0, 0, BigDecimal.ZERO, true);
        }
        if (isProtectedFromSell(held)) {
            return new SellResult(0, held.getCount(), BigDecimal.ZERO, true);
        }
        Optional<BigDecimal> unitOpt = lookupWorth(held);
        if (unitOpt.isEmpty()) {
            return new SellResult(0, 0, BigDecimal.ZERO, true);
        }
        int count = held.getCount();
        BigDecimal total = unitOpt.get().multiply(BigDecimal.valueOf(count));
        ItemStack backup = held.copy();
        held.setCount(0);
        if (!EconomyService.deposit(player.getUUID(), null, total)) {
            ItemUtil.giveOrDrop(player, backup);
            return new SellResult(0, 0, BigDecimal.ZERO, false);
        }
        player.inventoryMenu.broadcastChanges();
        return new SellResult(count, 0, total, true);
    }

    public static SellResult sellInventory(ServerPlayer player, boolean blocksOnly, Item filterItem, int maxAmount) {
        if (player == null) {
            return new SellResult(0, 0, BigDecimal.ZERO, true);
        }
        Inventory inv = player.getInventory();
        int soldCount = 0;
        int skippedProtected = 0;
        int remainingLimit = maxAmount > 0 ? maxAmount : Integer.MAX_VALUE;
        BigDecimal total = BigDecimal.ZERO;
        List<ItemStack> removedBackups = new ArrayList<>();
        List<Integer> matchedSlots = new ArrayList<>();
        List<Integer> takeCounts = new ArrayList<>();

        for (int i = 0; i < 36 && remainingLimit > 0; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (blocksOnly && !(stack.getItem() instanceof BlockItem)) {
                continue;
            }
            if (filterItem != null && !stack.is(filterItem)) {
                continue;
            }
            if (isProtectedFromSell(stack)) {
                skippedProtected += stack.getCount();
                continue;
            }
            Optional<BigDecimal> unitOpt = lookupWorth(stack);
            if (unitOpt.isEmpty()) {
                continue;
            }
            int take = Math.min(stack.getCount(), remainingLimit);
            matchedSlots.add(i);
            takeCounts.add(take);
            removedBackups.add(stack.copyWithCount(take));
            soldCount += take;
            remainingLimit -= take;
            total = total.add(unitOpt.get().multiply(BigDecimal.valueOf(take)));
        }

        if (soldCount <= 0 || total.compareTo(BigDecimal.ZERO) <= 0) {
            return new SellResult(0, skippedProtected, BigDecimal.ZERO, true);
        }

        for (int idx = 0; idx < matchedSlots.size(); idx++) {
            int slot = matchedSlots.get(idx);
            int take = takeCounts.get(idx);
            ItemStack stack = inv.getItem(slot);
            stack.shrink(take);
            if (stack.isEmpty()) {
                inv.setItem(slot, ItemStack.EMPTY);
            }
        }

        if (!EconomyService.deposit(player.getUUID(), null, total)) {
            for (ItemStack backup : removedBackups) {
                ItemUtil.giveOrDrop(player, backup);
            }
            player.inventoryMenu.broadcastChanges();
            return new SellResult(0, skippedProtected, BigDecimal.ZERO, false);
        }

        player.inventoryMenu.broadcastChanges();
        return new SellResult(soldCount, skippedProtected, total, true);
    }

    public static int removePlainItems(ServerPlayer player, Item item, int count) {
        if (player == null || item == null || count <= 0) {
            return 0;
        }
        Inventory inv = player.getInventory();
        int available = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.is(item) && !isProtectedFromSell(stack)) {
                available += stack.getCount();
            }
        }
        if (available < count) {
            return 0;
        }
        int remaining = count;
        for (int i = 0; i < 36 && remaining > 0; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.is(item) && !isProtectedFromSell(stack)) {
                int take = Math.min(remaining, stack.getCount());
                stack.shrink(take);
                if (stack.isEmpty()) {
                    inv.setItem(i, ItemStack.EMPTY);
                }
                remaining -= take;
            }
        }
        player.inventoryMenu.broadcastChanges();
        return count;
    }

    public static int countPlainItems(ServerPlayer player, Item item) {
        if (player == null || item == null) {
            return 0;
        }
        Inventory inv = player.getInventory();
        int total = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.is(item) && !isProtectedFromSell(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }
}
