package com.rarecandy.essentials.ui;

import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.service.TeleportService;
import com.rarecandy.essentials.service.WarpService;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.gui.GuiItem;
import com.rarecandy.rarecandyapi.gui.PageableGui;
import com.rarecandy.rarecandyapi.item.ItemBuilder;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class WarpBrowserGui {

    public record WarpEntry(String name, StoredLocation location) {
    }

    private WarpBrowserGui() {
    }

    public static void open(ServerPlayer viewer) {
        if (viewer == null) {
            return;
        }
        List<String> names = WarpService.listAccessibleWarpNames(viewer);
        List<WarpEntry> entries = new ArrayList<>();
        for (String name : names) {
            Optional<StoredLocation> locOpt = WarpService.getWarp(name);
            locOpt.ifPresent(loc -> entries.add(new WarpEntry(name, loc)));
        }

        PageableGui<WarpEntry> gui = PageableGui.create(6, "<#33CCFF>Server Warps");
        gui.setElements(entries);
        gui.setPreviousButton(45, GuiItem.of(ItemBuilder.of(Items.ARROW).name("&ePrevious Page").build()));
        gui.setNextButton(53, GuiItem.of(ItemBuilder.of(Items.ARROW).name("&eNext Page").build()));
        gui.setPageInfo(49, (page, total) -> GuiItem.of(ItemBuilder.of(Items.BOOK)
                .name("&bPage " + page + "/" + total)
                .build()));
        gui.setTitleFunction((page, total) -> ColorUtils.format("<#33CCFF>Warps &7(" + page + "/" + total + ")"));
        gui.setItemMapper((entry, index) -> {
            StoredLocation loc = entry.location();
            ItemBuilder builder = ItemBuilder.of(HomeBrowserGui.iconForWorld(loc.worldId()))
                    .name("&e" + entry.name())
                    .lore(
                            "&7World: &f" + loc.worldId(),
                            "&7Coords: &f" + loc.formatX() + ", " + loc.formatY() + ", " + loc.formatZ(),
                            "&7Click: &ateleport"
                    );
            return GuiItem.of(builder.build(), ctx -> {
                viewer.closeContainer();
                TeleportService.requestTeleport(viewer, loc, false, true, () -> {
                    LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                    CommandHelper.sendSuccess(viewer.createCommandSourceStack(),
                            LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.warpTeleportSelf(), Map.of("name", entry.name()))));
                });
            });
        });
        gui.open(viewer);
    }
}
