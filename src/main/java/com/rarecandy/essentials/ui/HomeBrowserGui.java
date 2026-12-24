package com.rarecandy.essentials.ui;

import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.service.HomeService;
import com.rarecandy.essentials.service.TeleportService;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.gui.ConfirmGui;
import com.rarecandy.rarecandyapi.gui.GuiItem;
import com.rarecandy.rarecandyapi.gui.PageableGui;
import com.rarecandy.rarecandyapi.item.ItemBuilder;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class HomeBrowserGui {

    public record HomeEntry(String name, StoredLocation location) {
    }

    private HomeBrowserGui() {
    }

    public static Item iconForWorld(String worldId) {
        if (worldId == null) {
            return Items.GRASS_BLOCK;
        }
        String lower = worldId.toLowerCase();
        if (lower.contains("nether")) {
            return Items.NETHERRACK;
        }
        if (lower.contains("the_end") || lower.endsWith(":end")) {
            return Items.END_STONE;
        }
        if (lower.contains("ultra")) {
            return Items.PURPUR_BLOCK;
        }
        return Items.GRASS_BLOCK;
    }

    public static void open(ServerPlayer viewer) {
        if (viewer == null) {
            return;
        }
        Map<String, StoredLocation> homes = HomeService.getHomes(viewer.getUUID());
        List<HomeEntry> entries = new ArrayList<>();
        for (Map.Entry<String, StoredLocation> e : homes.entrySet()) {
            entries.add(new HomeEntry(e.getKey(), e.getValue()));
        }
        entries.sort(Comparator.comparing(HomeEntry::name));

        PageableGui<HomeEntry> gui = PageableGui.create(6, "<#33CCFF>Your Homes");
        gui.setElements(entries);
        gui.setPreviousButton(45, GuiItem.of(ItemBuilder.of(Items.ARROW).name("&ePrevious Page").build()));
        gui.setNextButton(53, GuiItem.of(ItemBuilder.of(Items.ARROW).name("&eNext Page").build()));
        gui.setPageInfo(49, (page, total) -> GuiItem.of(ItemBuilder.of(Items.BOOK)
                .name("&bPage " + page + "/" + total)
                .build()));
        gui.setTitleFunction((page, total) -> ColorUtils.format("<#33CCFF>Homes &7(" + page + "/" + total + ")"));
        gui.setItemMapper((entry, index) -> {
            StoredLocation loc = entry.location();
            ItemBuilder builder = ItemBuilder.of(iconForWorld(loc.worldId()))
                    .name("&e" + entry.name())
                    .lore(
                            "&7World: &f" + loc.worldId(),
                            "&7Coords: &f" + loc.formatX() + ", " + loc.formatY() + ", " + loc.formatZ(),
                            "&7Left-click: &ateleport",
                            "&7Right-click: &cdelete"
                    );
            return GuiItem.of(builder.build(), ctx -> {
                if (ctx.getButton() == 1) {
                    ConfirmGui.create("&cDelete home " + entry.name() + "?")
                            .displayItem(ItemBuilder.of(iconForWorld(loc.worldId())).name("&e" + entry.name()))
                            .confirmItem(ItemBuilder.of(Items.LIME_WOOL).name("&aConfirm Delete"))
                            .cancelItem(ItemBuilder.of(Items.RED_WOOL).name("&cCancel"))
                            .onConfirm(p -> {
                                LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                                if (HomeService.deleteHome(p.getUUID(), entry.name())) {
                                    CommandHelper.sendSuccess(p.createCommandSourceStack(),
                                            LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.homeDeleted(), Map.of("name", entry.name()))));
                                }
                                open(p);
                            })
                            .onCancel(HomeBrowserGui::open)
                            .open(viewer);
                    return;
                }
                viewer.closeContainer();
                TeleportService.requestTeleport(viewer, loc, false, true, () -> {
                    LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                    CommandHelper.sendSuccess(viewer.createCommandSourceStack(),
                            LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.homeTeleport(), Map.of("name", entry.name()))));
                });
            });
        });
        gui.open(viewer);
    }
}
