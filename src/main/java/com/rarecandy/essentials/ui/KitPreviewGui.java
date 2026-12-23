package com.rarecandy.essentials.ui;

import com.rarecandy.essentials.service.KitService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.gui.GuiItem;
import com.rarecandy.rarecandyapi.gui.RareCandyGui;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class KitPreviewGui {

    private KitPreviewGui() {
    }

    public static void open(ServerPlayer viewer, EssentialsDatabase.KitRow kit) {
        if (viewer == null || kit == null) {
            return;
        }
        List<ItemStack> items = KitService.decodeKitItems(kit, viewer.registryAccess());
        int rows = Math.max(1, Math.min(6, (int) Math.ceil(Math.max(1, items.size()) / 9.0)));
        RareCandyGui gui = RareCandyGui.of(rows, "<#33CCFF>Kit Preview: &f" + kit.name());
        int limit = Math.min(items.size(), gui.getSize());
        for (int i = 0; i < limit; i++) {
            gui.setItem(i, GuiItem.of(items.get(i).copy()));
        }
        gui.open(viewer);
    }
}
