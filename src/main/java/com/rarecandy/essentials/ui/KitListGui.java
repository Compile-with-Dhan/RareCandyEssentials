package com.rarecandy.essentials.ui;

import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.kits.KitCategory;
import com.rarecandy.essentials.kits.KitClaimState;
import com.rarecandy.essentials.kits.KitDefinition;
import com.rarecandy.essentials.kits.KitItemSerializer;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.KitService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.economy.EconomyHelper;
import com.rarecandy.rarecandyapi.gui.ConfirmGui;
import com.rarecandy.rarecandyapi.gui.GuiItem;
import com.rarecandy.rarecandyapi.gui.PageableGui;
import com.rarecandy.rarecandyapi.item.ItemBuilder;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class KitListGui {

    private KitListGui() {
    }

    public static void open(ServerPlayer viewer) {
        KitCategoryGui.open(viewer);
    }

    public static void open(ServerPlayer viewer, String categoryId) {
        if (viewer == null) {
            return;
        }
        String normCat = KitCategory.normalizeId(categoryId);
        KitCategory cat = KitService.getCategory(normCat).orElse(null);
        String title = cat != null ? cat.displayName() : "<#33CCFF>Kits";
        List<KitDefinition> kits = KitService.listDefinitionsInCategory(normCat, viewer);
        long now = System.currentTimeMillis();
        boolean bypassOneTime = EssentialsPermissions.hasBypass(viewer, EssentialsPermissions.KIT_BYPASS);
        boolean bypassCooldown = EssentialsPermissions.hasKitCooldownBypass(viewer);
        boolean bypassCost = EssentialsPermissions.hasKitCostBypass(viewer);

        PageableGui<KitDefinition> gui = PageableGui.create(6, title);
        gui.setElements(kits);
        gui.setPreviousButton(45, GuiItem.of(ItemBuilder.of(Items.ARROW).name("&ePrevious Page").build()));
        gui.setNextButton(53, GuiItem.of(ItemBuilder.of(Items.ARROW).name("&eNext Page").build()));
        gui.setPageInfo(49, (page, total) -> GuiItem.of(ItemBuilder.of(Items.BOOK)
                .name("&bPage " + page + "/" + total)
                .build()));
        gui.setItem(48, GuiItem.of(ItemBuilder.of(Items.OAK_DOOR).name("&eBack to Categories").build(),
                ctx -> KitCategoryGui.open(viewer)));
        gui.setTitleFunction((page, total) -> ColorUtils.format(title + " &7(" + page + "/" + total + ")"));

        gui.setItemMapper((kit, index) -> {
            EssentialsDatabase.KitClaimRow claim = KitService.getClaim(viewer.getUUID(), kit.id()).orElse(null);
            boolean hasPerm = KitService.hasAccess(viewer, kit);
            BigDecimal balance = (kit.hasCost() && !bypassCost)
                    ? safeBalance(viewer, kit.currency())
                    : BigDecimal.ZERO;
            KitClaimState.Evaluation eval = KitService.evaluateClaimState(
                    kit, claim, now, hasPerm, bypassOneTime, bypassCooldown, bypassCost, balance
            );
            String badge = formatStatusBadge(eval);
            List<String> lore = new ArrayList<>();
            lore.add(badge);
            if (!kit.description().isEmpty()) {
                lore.addAll(kit.description());
            }
            lore.add("&7Items: &f" + kit.itemsRaw().size()
                    + (kit.commands().isEmpty() ? "" : " &7| Rewards: &b" + kit.commands().size()));
            lore.add("&7Cooldown: &f" + (kit.cooldownSeconds() > 0L
                    ? TimeUtil.formatDuration(kit.cooldownSeconds() * 1000L)
                    : (kit.oneTime() ? "one-time" : "none")));
            if (kit.hasCost()) {
                lore.add("&7Cost: &e" + formatMoney(kit.currency(), kit.cost()));
            }
            lore.add("");
            lore.add("&7Left-click: &aclaim");
            lore.add("&7Right-click: &bpreview");

            ItemBuilder builder = ItemBuilder.of(KitItemSerializer.resolveIcon(kit.icon()))
                    .name(kit.displayName())
                    .lore(lore);
            return GuiItem.of(builder.build(), ctx -> {
                if (ctx.getButton() == 1) {
                    KitPreviewGui.open(viewer, kit, normCat);
                    return;
                }
                if (kit.hasCost() && !bypassCost && eval.isAvailable()) {
                    String priceLabel = formatMoney(kit.currency(), kit.cost());
                    ConfirmGui.create("&ePurchase " + kit.id() + "?")
                            .displayItem(ItemBuilder.of(KitItemSerializer.resolveIcon(kit.icon()))
                                    .name(kit.displayName())
                                    .lore("&7Cost: &e" + priceLabel))
                            .confirmItem(ItemBuilder.of(Items.LIME_WOOL).name("&aConfirm Claim"))
                            .cancelItem(ItemBuilder.of(Items.RED_WOOL).name("&cCancel"))
                            .onConfirm(p -> {
                                executeClaimFromGui(p, kit, bypassOneTime, bypassCooldown, bypassCost);
                                open(p, normCat);
                            })
                            .onCancel(p -> open(p, normCat))
                            .open(viewer);
                    return;
                }
                executeClaimFromGui(viewer, kit, bypassOneTime, bypassCooldown, bypassCost);
                open(viewer, normCat);
            });
        });
        gui.open(viewer);
    }

    public static String formatStatusBadge(KitClaimState.Evaluation eval) {
        if (eval == null) {
            return "&c[LOCKED]";
        }
        return switch (eval.state()) {
            case AVAILABLE -> eval.cost().compareTo(BigDecimal.ZERO) > 0
                    ? "&e[COST: " + formatMoney(eval.currency(), eval.cost()) + "]"
                    : "&a[AVAILABLE]";
            case ON_COOLDOWN -> "&e[COOLDOWN: " + TimeUtil.formatCompact(eval.remainingSeconds() * 1000L) + "]";
            case ONE_TIME_CLAIMED -> "&c[CLAIMED]";
            case LOCKED_PERMISSION -> "&c[LOCKED]";
            case INSUFFICIENT_FUNDS -> "&c[COST: " + formatMoney(eval.currency(), eval.cost()) + "]";
        };
    }

    private static void executeClaimFromGui(
            ServerPlayer viewer,
            KitDefinition kit,
            boolean bypassOneTime,
            boolean bypassCooldown,
            boolean bypassCost
    ) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        KitService.ClaimResult result = KitService.claimKit(viewer, kit, false, bypassOneTime, bypassCooldown, bypassCost);
        sendClaimResultMessage(viewer, kit, result, locale);
    }

    public static void sendClaimResultMessage(
            ServerPlayer player,
            KitDefinition kit,
            KitService.ClaimResult result,
            LocaleConfig.LocaleSnapshot locale
    ) {
        switch (result.outcome()) {
            case SUCCESS -> CommandHelper.sendSuccess(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.kitGivenSelf(), Map.of("name", kit.id()))));
            case DISABLED -> CommandHelper.sendError(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(locale, "&cKits are currently disabled."));
            case LOCKED_PERMISSION -> CommandHelper.sendError(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.kitNoPermission(), Map.of("name", kit.id()))));
            case ONE_TIME_CLAIMED -> CommandHelper.sendError(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.kitAlreadyClaimed(), Map.of("name", kit.id()))));
            case ON_COOLDOWN -> CommandHelper.sendError(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.kitCooldown(), Map.of(
                            "name", kit.id(),
                            "remaining", TimeUtil.formatDuration(result.remainingSeconds() * 1000L)
                    ))));
            case NO_INVENTORY_SPACE -> CommandHelper.sendError(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.kitNoSpace(), Map.of("name", kit.id()))));
            case INSUFFICIENT_FUNDS -> CommandHelper.sendError(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.kitInsufficientFunds(), Map.of(
                            "name", kit.id(),
                            "cost", formatMoney(result.currency(), result.cost())
                    ))));
            case PAYMENT_FAILED, DELIVERY_FAILED -> CommandHelper.sendError(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(locale, "&cFailed to deliver kit '" + kit.id() + "'. Any charge was refunded."));
        }
    }

    private static BigDecimal safeBalance(ServerPlayer player, String currency) {
        try {
            BigDecimal bal = EconomyHelper.getBalance(player.getUUID(), currency);
            return bal != null ? bal : BigDecimal.ZERO;
        } catch (Exception ex) {
            return BigDecimal.ZERO;
        }
    }

    private static String formatMoney(String currency, BigDecimal amount) {
        try {
            String formatted = EconomyHelper.format(currency, amount);
            if (formatted != null && !formatted.isBlank()) {
                return formatted;
            }
        } catch (Exception ex) {
            return amount.stripTrailingZeros().toPlainString() + " " + currency;
        }
        return amount.stripTrailingZeros().toPlainString() + " " + currency;
    }
}
