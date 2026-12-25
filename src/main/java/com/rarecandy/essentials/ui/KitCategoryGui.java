package com.rarecandy.essentials.ui;

import com.rarecandy.essentials.kits.KitCategory;
import com.rarecandy.essentials.kits.KitItemSerializer;
import com.rarecandy.essentials.service.KitService;
import com.rarecandy.rarecandyapi.gui.GuiItem;
import com.rarecandy.rarecandyapi.gui.RareCandyGui;
import com.rarecandy.rarecandyapi.item.ItemBuilder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

public final class KitCategoryGui {

    private static final int[] CENTER_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25
    };

    private KitCategoryGui() {
    }

    public static void open(ServerPlayer viewer) {
        if (viewer == null) {
            return;
        }
        List<KitCategory> categories = KitService.listAccessibleCategories(viewer);
        if (KitService.getSettings().skipCategoryMenuWhenSingle() && categories.size() == 1) {
            KitListGui.open(viewer, categories.get(0).id());
            return;
        }
        int rows = categories.size() > 7 ? 4 : 3;
        RareCandyGui gui = RareCandyGui.of(rows, "<#33CCFF>Kit Categories");
        GuiItem border = GuiItem.of(ItemBuilder.of(Items.GRAY_STAINED_GLASS_PANE).name(" ").build());
        gui.fillBorder(border);

        int count = Math.min(categories.size(), CENTER_SLOTS.length);
        for (int i = 0; i < count; i++) {
            KitCategory cat = categories.get(i);
            int totalKits = KitService.listDefinitionsInCategory(cat.id(), viewer).size();
            int claimable = KitService.countClaimableInCategory(viewer, cat.id());
            List<String> lore = new ArrayList<>(cat.description());
            lore.add("");
            lore.add("&7Claimable now: &a" + claimable + "&7/&f" + totalKits);
            ItemBuilder builder = ItemBuilder.of(KitItemSerializer.resolveIcon(cat.icon()))
                    .name(cat.displayName())
                    .lore(lore);
            gui.setItem(CENTER_SLOTS[i], GuiItem.of(builder.build(), ctx -> KitListGui.open(viewer, cat.id())));
        }

        int closeSlot = (rows - 1) * 9 + 4;
        gui.setItem(closeSlot, GuiItem.of(ItemBuilder.of(Items.BARRIER).name("&cClose").build(), ctx -> viewer.closeContainer()));
        gui.open(viewer);
    }
}
