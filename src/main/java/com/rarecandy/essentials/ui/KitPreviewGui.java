package com.rarecandy.essentials.ui;

import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.kits.KitDefinition;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.KitService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.gui.GuiItem;
import com.rarecandy.rarecandyapi.gui.RareCandyGui;
import com.rarecandy.rarecandyapi.item.ItemBuilder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

public final class KitPreviewGui {

    private KitPreviewGui() {
    }

    public static void open(ServerPlayer viewer, EssentialsDatabase.KitRow kit) {
        if (viewer == null || kit == null) {
            return;
        }
        KitDefinition def = KitService.getDefinition(kit.name()).orElse(null);
        if (def != null) {
            open(viewer, def, def.category());
            return;
        }
        List<ItemStack> items = KitService.decodeKitItems(kit, viewer.registryAccess());
        int rows = Math.max(2, Math.min(6, (int) Math.ceil(Math.max(1, items.size()) / 9.0) + 1));
        RareCandyGui gui = RareCandyGui.of(rows, "<#33CCFF>Kit Preview: &f" + kit.name());
        int limit = Math.min(items.size(), (rows - 1) * 9);
        for (int i = 0; i < limit; i++) {
            gui.setItem(i, GuiItem.of(items.get(i).copy()));
        }
        gui.open(viewer);
    }

    public static void open(ServerPlayer viewer, KitDefinition kit, String returnCategory) {
        if (viewer == null || kit == null) {
            return;
        }
        List<ItemStack> items = KitService.decodeKitItems(kit, viewer.registryAccess());
        int contentRows = Math.max(1, Math.min(5, (int) Math.ceil(Math.max(1, items.size()) / 9.0)));
        int rows = contentRows + 1;
        RareCandyGui gui = RareCandyGui.of(rows, "<#33CCFF>Preview: &f" + kit.displayName());
        int limit = Math.min(items.size(), contentRows * 9);
        for (int i = 0; i < limit; i++) {
            gui.setItem(i, GuiItem.of(items.get(i).copy()));
        }

        int footerStart = contentRows * 9;
        GuiItem filler = GuiItem.of(ItemBuilder.of(Items.GRAY_STAINED_GLASS_PANE).name(" ").build());
        for (int i = 0; i < 9; i++) {
            gui.setItem(footerStart + i, filler);
        }

        gui.setItem(footerStart, GuiItem.of(
                ItemBuilder.of(Items.OAK_DOOR).name("&eBack").build(),
                ctx -> {
                    if (returnCategory != null && !returnCategory.isBlank()) {
                        KitListGui.open(viewer, returnCategory);
                    } else {
                        KitCategoryGui.open(viewer);
                    }
                }
        ));

        if (!kit.commands().isEmpty()) {
            List<String> lore = new ArrayList<>();
            if (!kit.commandDescriptions().isEmpty()) {
                lore.addAll(kit.commandDescriptions());
            } else {
                lore.add("&7Includes &f" + kit.commands().size() + " &7bonus command reward(s).");
            }
            gui.setItem(footerStart + 4, GuiItem.of(
                    ItemBuilder.of(Items.PAPER).name("&bCommand Rewards").lore(lore).build()
            ));
        }

        gui.setItem(footerStart + 8, GuiItem.of(
                ItemBuilder.of(Items.LIME_WOOL).name("&aClaim Kit").build(),
                ctx -> {
                    boolean bypassOneTime = EssentialsPermissions.hasBypass(viewer, EssentialsPermissions.KIT_BYPASS);
                    boolean bypassCooldown = EssentialsPermissions.hasKitCooldownBypass(viewer);
                    boolean bypassCost = EssentialsPermissions.hasKitCostBypass(viewer);
                    KitService.ClaimResult result = KitService.claimKit(viewer, kit, false, bypassOneTime, bypassCooldown, bypassCost);
                    KitListGui.sendClaimResultMessage(viewer, kit, result, LocaleConfig.get());
                    viewer.closeContainer();
                }
        ));
        gui.open(viewer);
    }
}
