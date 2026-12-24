package com.rarecandy.essentials.ui;

import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.AfkService;
import com.rarecandy.essentials.service.InventoryInspectionService;
import com.rarecandy.essentials.service.JailService;
import com.rarecandy.essentials.service.PunishmentService;
import com.rarecandy.essentials.service.TeleportService;
import com.rarecandy.essentials.service.VanishService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.gui.GuiItem;
import com.rarecandy.rarecandyapi.gui.PageableGui;
import com.rarecandy.rarecandyapi.item.ItemBuilder;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class StaffPlayerBrowserGui {

    private StaffPlayerBrowserGui() {
    }

    public static void open(ServerPlayer viewer) {
        if (viewer == null || viewer.getServer() == null) {
            return;
        }
        MinecraftServer server = viewer.getServer();
        List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());
        players.sort(Comparator.comparing(p -> p.getGameProfile().getName().toLowerCase()));
        long now = System.currentTimeMillis();

        PageableGui<ServerPlayer> gui = PageableGui.create(6, "<#33CCFF>Staff Player Browser");
        gui.setElements(players);
        gui.setPreviousButton(45, GuiItem.of(ItemBuilder.of(Items.ARROW).name("&ePrevious Page").build()));
        gui.setNextButton(53, GuiItem.of(ItemBuilder.of(Items.ARROW).name("&eNext Page").build()));
        gui.setPageInfo(49, (page, total) -> GuiItem.of(ItemBuilder.of(Items.BOOK)
                .name("&bPage " + page + "/" + total)
                .build()));
        gui.setTitleFunction((page, total) -> ColorUtils.format("<#33CCFF>Staff GUI &7(" + page + "/" + total + ")"));
        gui.setItemMapper((target, index) -> {
            String name = target.getGameProfile().getName();
            boolean afk = AfkService.isAfk(target.getUUID());
            boolean vanished = VanishService.isVanished(target.getUUID());
            boolean muted = PunishmentService.getActiveMute(target.getUUID(), now).isPresent();
            boolean jailed = JailService.isJailed(target.getUUID());
            StringBuilder tags = new StringBuilder();
            if (afk) {
                tags.append("[AFK] ");
            }
            if (vanished) {
                tags.append("[VANISH] ");
            }
            if (muted) {
                tags.append("[MUTED] ");
            }
            if (jailed) {
                tags.append("[JAILED]");
            }
            String tagLine = tags.isEmpty() ? "Normal" : tags.toString().trim();
            ItemBuilder builder = ItemBuilder.of(Items.PLAYER_HEAD)
                    .name("&e" + name)
                    .lore(
                            "&7Status: &f" + tagLine,
                            "&7World: &f" + target.serverLevel().dimension().location().getPath(),
                            "&7Left-click: &ateleport",
                            "&7Right-click: &binvsee",
                            "&7Shift-click: &ewhois"
                    );
            return GuiItem.of(builder.build(), ctx -> {
                if (target.hasDisconnected()) {
                    CommandHelper.sendError(viewer.createCommandSourceStack(), "&cPlayer is no longer online.");
                    viewer.closeContainer();
                    return;
                }
                if (ctx.getClickType() == ClickType.QUICK_MOVE) {
                    viewer.closeContainer();
                    CommandHelper.sendSuccess(viewer.createCommandSourceStack(),
                            "&b[Whois] &f" + name + " &7| World: &f" + target.serverLevel().dimension().location()
                                    + " &7| Status: &f" + tagLine + " &7| Ping: &f" + target.connection.latency() + "ms");
                    return;
                }
                if (ctx.getButton() == 1) {
                    boolean allowModify = EssentialsPermissions.has(viewer, EssentialsPermissions.INVSEE_MODIFY);
                    InventoryInspectionService.openInvsee(viewer, target, allowModify);
                    return;
                }
                viewer.closeContainer();
                TeleportService.executeTeleportNow(viewer, TeleportService.captureLocation(target), true, true, () ->
                        CommandHelper.sendSuccess(viewer.createCommandSourceStack(), "&aTeleported to &f" + name + "&a."));
            });
        });
        gui.open(viewer);
    }
}
