package com.rarecandy.essentials.ui;

import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.KitService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.gui.GuiItem;
import com.rarecandy.rarecandyapi.gui.PageableGui;
import com.rarecandy.rarecandyapi.item.ItemBuilder;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;

public final class KitListGui {

    private KitListGui() {
    }

    public static void open(ServerPlayer viewer) {
        if (viewer == null) {
            return;
        }
        List<EssentialsDatabase.KitRow> kits = KitService.listAccessibleKits(viewer);
        long now = System.currentTimeMillis();
        boolean bypassOneTime = EssentialsPermissions.hasBypass(viewer, EssentialsPermissions.KIT_BYPASS);
        boolean bypassCooldown = EssentialsPermissions.hasBypass(viewer, EssentialsPermissions.KIT_COOLDOWN_BYPASS);

        PageableGui<EssentialsDatabase.KitRow> gui = PageableGui.create(6, "<#33CCFF>Available Kits");
        gui.setElements(kits);
        gui.setPreviousButton(45, GuiItem.of(ItemBuilder.of(Items.ARROW).name("&ePrevious Page").build()));
        gui.setNextButton(53, GuiItem.of(ItemBuilder.of(Items.ARROW).name("&eNext Page").build()));
        gui.setPageInfo(49, (page, total) -> GuiItem.of(ItemBuilder.of(Items.BOOK)
                .name("&bPage " + page + "/" + total)
                .build()));
        gui.setTitleFunction((page, total) -> ColorUtils.format("<#33CCFF>Kits &7(" + page + "/" + total + ")"));
        gui.setItemMapper((kit, index) -> {
            EssentialsDatabase.KitClaimRow claim = KitService.getClaim(viewer.getUUID(), kit.name()).orElse(null);
            KitService.ClaimCheck check = KitService.evaluateClaim(kit, claim, now, bypassOneTime, bypassCooldown);
            String status = switch (check.status()) {
                case OK -> "&aReady to claim";
                case ALREADY_CLAIMED -> "&cAlready claimed (one-time)";
                case ON_COOLDOWN -> "&eCooldown: " + TimeUtil.formatDuration(check.remainingMillis());
            };
            ItemBuilder builder = ItemBuilder.of(Items.CHEST)
                    .name("&e" + kit.name())
                    .lore(
                            status,
                            "&7Cooldown: &f" + (kit.cooldownSeconds() > 0L ? TimeUtil.formatDuration(kit.cooldownSeconds() * 1000L) : "none"),
                            "&7Left-click: &aclaim",
                            "&7Right-click: &bpreview"
                    );
            return GuiItem.of(builder.build(), ctx -> {
                if (ctx.getButton() == 1) {
                    KitPreviewGui.open(viewer, kit);
                    return;
                }
                viewer.closeContainer();
                LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                KitService.ClaimCheck fresh = KitService.evaluateClaim(
                        kit,
                        KitService.getClaim(viewer.getUUID(), kit.name()).orElse(null),
                        System.currentTimeMillis(),
                        bypassOneTime,
                        bypassCooldown
                );
                switch (fresh.status()) {
                    case ALREADY_CLAIMED -> CommandHelper.sendError(viewer.createCommandSourceStack(),
                            LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.kitAlreadyClaimed(), Map.of("name", kit.name()))));
                    case ON_COOLDOWN -> CommandHelper.sendError(viewer.createCommandSourceStack(),
                            LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.kitCooldown(), Map.of(
                                    "name", kit.name(),
                                    "remaining", TimeUtil.formatDuration(fresh.remainingMillis())
                            ))));
                    case OK -> {
                        KitService.deliverKit(viewer, kit, true);
                        CommandHelper.sendSuccess(viewer.createCommandSourceStack(),
                                LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.kitGivenSelf(), Map.of("name", kit.name()))));
                    }
                }
            });
        });
        gui.open(viewer);
    }
}
