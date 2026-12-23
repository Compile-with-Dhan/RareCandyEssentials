package com.rarecandy.essentials.service;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

public final class InventoryInspectionService {

    private InventoryInspectionService() {
    }

    public static boolean isSudoChat(String input) {
        return input != null && input.startsWith("c:");
    }

    public static String stripSudoChatPrefix(String input) {
        if (!isSudoChat(input)) {
            return input == null ? "" : input;
        }
        return input.substring(2).trim();
    }

    public static void openInvsee(ServerPlayer viewer, ServerPlayer target, boolean allowModify) {
        if (viewer == null || target == null) {
            return;
        }
        String suffix = allowModify ? "" : " (Read-Only)";
        Component title = Component.literal(target.getGameProfile().getName() + "'s Inventory" + suffix);
        Container adapter = new TargetInventoryContainer(target);

        viewer.openMenu(new SimpleMenuProvider((containerId, viewerInv, player) -> {
            if (allowModify) {
                return new TargetLiveChestMenu(MenuType.GENERIC_9x5, containerId, viewerInv, adapter, 5, target);
            }
            return new ReadOnlyChestMenu(MenuType.GENERIC_9x5, containerId, viewerInv, adapter, 5, target);
        }, title));
    }

    public static void openEnderChest(ServerPlayer viewer, ServerPlayer target, boolean allowModify) {
        if (viewer == null || target == null) {
            return;
        }
        String suffix = allowModify ? "" : " (Read-Only)";
        Component title = Component.literal(target.getGameProfile().getName() + "'s EnderChest" + suffix);
        Container container = target.getEnderChestInventory();

        viewer.openMenu(new SimpleMenuProvider((containerId, viewerInv, player) -> {
            if (allowModify) {
                return new TargetLiveChestMenu(MenuType.GENERIC_9x3, containerId, viewerInv, container, 3, target);
            }
            return new ReadOnlyChestMenu(MenuType.GENERIC_9x3, containerId, viewerInv, container, 3, target);
        }, title));
    }

    public static int clearInventory(ServerPlayer target, String optionalItemId) {
        if (target == null) {
            return 0;
        }
        Inventory inv = target.getInventory();
        Item filter = null;
        if (optionalItemId != null && !optionalItemId.isBlank()) {
            ResourceLocation id = ResourceLocation.tryParse(optionalItemId.trim());
            if (id == null) {
                return -1;
            }
            Optional<Item> itemOpt = BuiltInRegistries.ITEM.getOptional(id);
            if (itemOpt.isEmpty()) {
                return -1;
            }
            filter = itemOpt.get();
        }
        int removed = 0;
        int size = inv.getContainerSize();
        for (int i = 0; i < size; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (filter == null || stack.is(filter)) {
                removed += stack.getCount();
                inv.setItem(i, ItemStack.EMPTY);
            }
        }
        inv.setChanged();
        target.inventoryMenu.broadcastChanges();
        return removed;
    }

    private static final class TargetInventoryContainer implements Container {
        private final ServerPlayer target;

        TargetInventoryContainer(ServerPlayer target) {
            this.target = target;
        }

        @Override
        public int getContainerSize() {
            return 45;
        }

        @Override
        public boolean isEmpty() {
            return target.getInventory().isEmpty();
        }

        @Override
        public ItemStack getItem(int slot) {
            if (slot < 0 || slot >= 41) {
                return ItemStack.EMPTY;
            }
            return target.getInventory().getItem(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            if (slot < 0 || slot >= 41) {
                return ItemStack.EMPTY;
            }
            ItemStack result = target.getInventory().removeItem(slot, amount);
            target.inventoryMenu.broadcastChanges();
            return result;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            if (slot < 0 || slot >= 41) {
                return ItemStack.EMPTY;
            }
            return target.getInventory().removeItemNoUpdate(slot);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (slot < 0 || slot >= 41) {
                return;
            }
            target.getInventory().setItem(slot, stack);
            target.inventoryMenu.broadcastChanges();
        }

        @Override
        public void setChanged() {
            target.getInventory().setChanged();
            target.inventoryMenu.broadcastChanges();
        }

        @Override
        public boolean stillValid(Player player) {
            return target.isAlive() && !target.hasDisconnected();
        }

        @Override
        public void clearContent() {
            target.getInventory().clearContent();
            target.inventoryMenu.broadcastChanges();
        }
    }

    private static final class TargetLiveChestMenu extends ChestMenu {
        private final ServerPlayer target;

        TargetLiveChestMenu(MenuType<?> type, int containerId, Inventory viewerInv, Container container, int rows, ServerPlayer target) {
            super(type, containerId, viewerInv, container, rows);
            this.target = target;
        }

        @Override
        public boolean stillValid(Player player) {
            return target.isAlive() && !target.hasDisconnected();
        }
    }

    private static final class ReadOnlyChestMenu extends ChestMenu {
        private final ServerPlayer target;

        ReadOnlyChestMenu(MenuType<?> type, int containerId, Inventory viewerInv, Container container, int rows, ServerPlayer target) {
            super(type, containerId, viewerInv, container, rows);
            this.target = target;
        }

        @Override
        public void clicked(int slotId, int button, ClickType clickType, Player player) {
            this.broadcastFullState();
        }

        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(Player player) {
            return target.isAlive() && !target.hasDisconnected();
        }
    }
}
