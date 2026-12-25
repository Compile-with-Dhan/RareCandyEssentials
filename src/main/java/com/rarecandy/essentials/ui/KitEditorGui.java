package com.rarecandy.essentials.ui;

import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.kits.KitCategory;
import com.rarecandy.essentials.kits.KitDefinition;
import com.rarecandy.essentials.kits.KitItemSerializer;
import com.rarecandy.essentials.service.KitService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.gui.ConfirmGui;
import com.rarecandy.rarecandyapi.gui.GuiItem;
import com.rarecandy.rarecandyapi.gui.RareCandyGui;
import com.rarecandy.rarecandyapi.item.ItemBuilder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;

public final class KitEditorGui {

    private KitEditorGui() {
    }

    public static void open(ServerPlayer admin, KitDefinition kit) {
        if (admin == null || kit == null) {
            return;
        }
        RareCandyGui gui = RareCandyGui.of(3, "<#FFCC00>Edit Kit: &f" + kit.id());
        gui.fillBorder(GuiItem.of(ItemBuilder.of(Items.GRAY_STAINED_GLASS_PANE).name(" ").build()));

        gui.setItem(10, GuiItem.of(
                ItemBuilder.of(Items.CHEST).name("&aSave My Inventory")
                        .lore("&7Replace items with your current inventory.", "&7Current items: &f" + kit.itemsRaw().size())
                        .build(),
                ctx -> {
                    int count = KitService.setKitItemsFromInventory(admin, kit.id());
                    LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                    CommandHelper.sendSuccess(admin.createCommandSourceStack(),
                            LocaleConfig.withPrefix(locale, "&aSaved &f" + count + " &aitem(s) to kit '" + kit.id() + "'."));
                    KitService.getDefinition(kit.id()).ifPresent(updated -> open(admin, updated));
                }
        ));

        gui.setItem(11, GuiItem.of(
                ItemBuilder.of(KitItemSerializer.resolveIcon(kit.icon())).name("&bSet Icon From Hand")
                        .lore("&7Current icon: &f" + kit.icon(), "&7Hold an item and click.")
                        .build(),
                ctx -> {
                    ItemStack held = admin.getMainHandItem();
                    LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                    if (held.isEmpty()) {
                        CommandHelper.sendError(admin.createCommandSourceStack(),
                                LocaleConfig.withPrefix(locale, "&cHold an item in your main hand first."));
                        return;
                    }
                    String iconId = KitItemSerializer.describeItemId(held);
                    KitDefinition updated = kit.withIcon(iconId);
                    KitService.updateDefinition(updated);
                    CommandHelper.sendSuccess(admin.createCommandSourceStack(),
                            LocaleConfig.withPrefix(locale, "&aUpdated icon for '" + kit.id() + "' to &f" + iconId + "&a."));
                    open(admin, updated);
                }
        ));

        gui.setItem(12, GuiItem.of(
                ItemBuilder.of(Items.NAME_TAG).name("&eCycle Category")
                        .lore("&7Current: &f" + kit.category(), "&7Click to cycle category.")
                        .build(),
                ctx -> {
                    List<KitCategory> cats = KitService.listCategoriesSorted();
                    if (cats.isEmpty()) {
                        return;
                    }
                    int idx = 0;
                    for (int i = 0; i < cats.size(); i++) {
                        if (cats.get(i).id().equals(kit.category())) {
                            idx = (i + 1) % cats.size();
                            break;
                        }
                    }
                    KitDefinition updated = kit.withCategory(cats.get(idx).id());
                    KitService.updateDefinition(updated);
                    CommandHelper.sendSuccess(admin.createCommandSourceStack(),
                            LocaleConfig.withPrefix(LocaleConfig.get(), "&aSet category of '" + kit.id() + "' to &f" + updated.category() + "&a."));
                    open(admin, updated);
                }
        ));

        gui.setItem(13, GuiItem.of(
                ItemBuilder.of(kit.oneTime() ? Items.LIME_DYE : Items.GRAY_DYE).name("&dToggle One-Time")
                        .lore("&7Current: &f" + kit.oneTime())
                        .build(),
                ctx -> {
                    KitDefinition updated = kit.withOneTime(!kit.oneTime());
                    KitService.updateDefinition(updated);
                    CommandHelper.sendSuccess(admin.createCommandSourceStack(),
                            LocaleConfig.withPrefix(LocaleConfig.get(), "&aSet one_time of '" + kit.id() + "' to &f" + updated.oneTime() + "&a."));
                    open(admin, updated);
                }
        ));

        gui.setItem(15, GuiItem.of(
                ItemBuilder.of(Items.ENDER_EYE).name("&bPreview Kit")
                        .lore("&7Inspect items and command rewards.")
                        .build(),
                ctx -> KitPreviewGui.open(admin, kit, kit.category())
        ));

        gui.setItem(16, GuiItem.of(
                ItemBuilder.of(Items.TNT).name("&cDelete Kit")
                        .lore("&7Permanently removes kits/" + kit.id() + ".toml.")
                        .build(),
                ctx -> ConfirmGui.create("&cDelete kit " + kit.id() + "?")
                        .displayItem(ItemBuilder.of(KitItemSerializer.resolveIcon(kit.icon())).name(kit.displayName()))
                        .confirmItem(ItemBuilder.of(Items.LIME_WOOL).name("&aConfirm Delete"))
                        .cancelItem(ItemBuilder.of(Items.RED_WOOL).name("&cCancel"))
                        .onConfirm(p -> {
                            KitService.deleteKit(kit.id());
                            LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                            CommandHelper.sendSuccess(p.createCommandSourceStack(),
                                    LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.kitDeleted(), Map.of("name", kit.id()))));
                            p.closeContainer();
                        })
                        .onCancel(p -> open(p, kit))
                        .open(admin)
        ));

        gui.open(admin);
    }
}
