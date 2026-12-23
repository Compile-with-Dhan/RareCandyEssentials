package com.rarecandy.essentials.ui;

import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.service.EconomyService;
import com.rarecandy.essentials.service.WorthAndSellService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.item.ItemUtil;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class SellChestGui {

    private SellChestGui() {
    }

    public static void open(ServerPlayer player) {
        if (player == null) {
            return;
        }
        SimpleContainer container = new SimpleContainer(36);
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new ChestMenu(MenuType.GENERIC_9x4, id, inv, container, 4) {
                    private boolean processed = false;

                    @Override
                    public void removed(Player viewer) {
                        if (!processed && viewer instanceof ServerPlayer sp) {
                            processed = true;
                            processClose(sp, container);
                        }
                    }
                },
                ColorUtils.format(locale.sellGuiTitle())
        ));
    }

    private static void processClose(ServerPlayer player, SimpleContainer container) {
        List<ItemStack> toReturn = new ArrayList<>();
        List<ItemStack> toSell = new ArrayList<>();
        int soldCount = 0;
        int skippedProtected = 0;
        BigDecimal totalEarned = BigDecimal.ZERO;

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack copy = stack.copy();
            container.setItem(i, ItemStack.EMPTY);
            if (WorthAndSellService.isProtectedFromSell(copy)) {
                skippedProtected += copy.getCount();
                toReturn.add(copy);
                continue;
            }
            Optional<BigDecimal> unitOpt = WorthAndSellService.lookupWorth(copy);
            if (unitOpt.isEmpty()) {
                toReturn.add(copy);
                continue;
            }
            toSell.add(copy);
            soldCount += copy.getCount();
            totalEarned = totalEarned.add(unitOpt.get().multiply(BigDecimal.valueOf(copy.getCount())));
        }

        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (soldCount > 0 && totalEarned.compareTo(BigDecimal.ZERO) > 0) {
            if (EconomyService.deposit(player.getUUID(), null, totalEarned)) {
                CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.sellSuccess(), Map.of(
                                "count", String.valueOf(soldCount),
                                "total", EconomyService.format(null, totalEarned)
                        ))));
            } else {
                toReturn.addAll(toSell);
                CommandHelper.sendError(player.createCommandSourceStack(),
                        LocaleConfig.withPrefix(locale, "&cEconomy deposit failed; all items returned."));
            }
        } else {
            CommandHelper.sendSuccess(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(locale, locale.sellNothing()));
        }

        if (skippedProtected > 0) {
            CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.sellProtectedSkipped(), Map.of("count", String.valueOf(skippedProtected)))));
        }

        for (ItemStack returned : toReturn) {
            ItemUtil.giveOrDrop(player, returned);
        }
        player.inventoryMenu.broadcastChanges();
    }
}
