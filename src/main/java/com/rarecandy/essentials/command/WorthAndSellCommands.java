package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.config.WorthConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.EconomyService;
import com.rarecandy.essentials.service.WorkstationAndMiscService;
import com.rarecandy.essentials.service.WorthAndSellService;
import com.rarecandy.essentials.ui.SellChestGui;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLPaths;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class WorthAndSellCommands {

    private WorthAndSellCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("worth")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_WORTH))
                .executes(ctx -> executeWorthHand(ctx.getSource()))
                .then(Commands.literal("hand").executes(ctx -> executeWorthHand(ctx.getSource())))
                .then(Commands.argument("item", StringArgumentType.word())
                        .executes(ctx -> executeWorthItem(ctx.getSource(), StringArgumentType.getString(ctx, "item"), 1))
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 2304))
                                .executes(ctx -> executeWorthItem(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "item"),
                                        IntegerArgumentType.getInteger(ctx, "amount"))))));

        dispatcher.register(Commands.literal("setworth")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SETWORTH))
                .then(Commands.argument("item", StringArgumentType.word())
                        .then(Commands.argument("price", StringArgumentType.word())
                                .executes(ctx -> executeSetWorth(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "item"),
                                        StringArgumentType.getString(ctx, "price"))))));

        dispatcher.register(Commands.literal("sell")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SELL))
                .executes(ctx -> executeSell(ctx.getSource(), "hand", 0))
                .then(Commands.argument("target", StringArgumentType.word())
                        .suggests(CommandHelper.suggest(List.of("hand", "all", "blocks", "inventory")))
                        .executes(ctx -> executeSell(ctx.getSource(), StringArgumentType.getString(ctx, "target"), 0))
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 2304))
                                .executes(ctx -> executeSell(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "target"),
                                        IntegerArgumentType.getInteger(ctx, "amount"))))));

        dispatcher.register(Commands.literal("sellgui")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SELLGUI))
                .executes(ctx -> {
                    LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                    if (!EssentialsConfig.get().sellGuiEnabled()) {
                        CommandHelper.sendError(ctx.getSource(), LocaleConfig.withPrefix(locale, "&cSell GUI is disabled in config."));
                        return 0;
                    }
                    Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(ctx.getSource(), LocaleConfig.withPrefix(locale, locale.playerOnly()));
                    if (playerOpt.isEmpty()) {
                        return 0;
                    }
                    SellChestGui.open(playerOpt.get());
                    return 1;
                }));
    }

    private static int executeWorthHand(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ItemStack held = playerOpt.get().getMainHandItem();
        if (held.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cHold an item in your main hand."));
            return 0;
        }
        String itemId = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        return printWorth(source, itemId, held.getCount());
    }

    private static int executeWorthItem(CommandSourceStack source, String rawItem, int amount) {
        Optional<Item> opt = WorkstationAndMiscService.resolveItem(rawItem);
        if (opt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(LocaleConfig.get(), "&cUnknown item '" + rawItem + "'."));
            return 0;
        }
        String itemId = BuiltInRegistries.ITEM.getKey(opt.get()).toString();
        return printWorth(source, itemId, amount);
    }

    private static int printWorth(CommandSourceStack source, String itemId, int amount) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<BigDecimal> unitOpt = WorthAndSellService.lookupWorth(itemId);
        if (unitOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.worthNone(), Map.of("item", itemId))));
            return 0;
        }
        BigDecimal unit = unitOpt.get();
        BigDecimal total = unit.multiply(BigDecimal.valueOf(amount));
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.worthFound(), Map.of(
                "amount", String.valueOf(amount),
                "item", itemId,
                "unit", EconomyService.format(null, unit),
                "total", EconomyService.format(null, total)
        ))));
        return 1;
    }

    private static int executeSetWorth(CommandSourceStack source, String rawItem, String rawPrice) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        String itemId;
        if ("hand".equalsIgnoreCase(rawItem)) {
            Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
            if (playerOpt.isEmpty()) {
                return 0;
            }
            ItemStack held = playerOpt.get().getMainHandItem();
            if (held.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cHold an item in your main hand."));
                return 0;
            }
            itemId = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        } else {
            Optional<Item> opt = WorkstationAndMiscService.resolveItem(rawItem);
            if (opt.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cUnknown item '" + rawItem + "'."));
                return 0;
            }
            itemId = BuiltInRegistries.ITEM.getKey(opt.get()).toString();
        }

        BigDecimal newPrice;
        if ("remove".equalsIgnoreCase(rawPrice) || "0".equals(rawPrice)) {
            newPrice = BigDecimal.ZERO;
        } else {
            Optional<BigDecimal> parsed = EconomyService.parseAmount(rawPrice);
            if (parsed.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.payInvalidAmount(), Map.of("input", rawPrice))));
                return 0;
            }
            newPrice = parsed.get();
        }

        WorthConfig.WorthSnapshot updated = WorthConfig.get().withPrice(itemId, newPrice);
        if (!WorthConfig.save(FMLPaths.CONFIGDIR.get(), updated)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cFailed to write worth.json."));
            return 0;
        }
        if (newPrice.compareTo(BigDecimal.ZERO) <= 0) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.worthRemoved(), Map.of("item", itemId))));
        } else {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.worthSet(), Map.of(
                    "item", itemId,
                    "price", EconomyService.format(null, newPrice)
            ))));
        }
        return 1;
    }

    private static int executeSell(CommandSourceStack source, String target, int maxAmount) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        WorthAndSellService.SellResult result;
        if ("hand".equalsIgnoreCase(target)) {
            result = WorthAndSellService.sellHand(player);
        } else if ("all".equalsIgnoreCase(target) || "inventory".equalsIgnoreCase(target)) {
            result = WorthAndSellService.sellInventory(player, false, null, maxAmount);
        } else if ("blocks".equalsIgnoreCase(target)) {
            result = WorthAndSellService.sellInventory(player, true, null, maxAmount);
        } else {
            Optional<Item> opt = WorkstationAndMiscService.resolveItem(target);
            if (opt.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cUnknown item '" + target + "'."));
                return 0;
            }
            result = WorthAndSellService.sellInventory(player, false, opt.get(), maxAmount);
        }

        if (!result.depositSucceeded()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cEconomy deposit failed; items returned."));
            return 0;
        }
        if (result.soldCount() > 0) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.sellSuccess(), Map.of(
                    "count", String.valueOf(result.soldCount()),
                    "total", EconomyService.format(null, result.totalEarned())
            ))));
        } else {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.sellNothing()));
        }
        if (result.skippedProtected() > 0) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.sellProtectedSkipped(), Map.of("count", String.valueOf(result.skippedProtected())))));
        }
        return result.soldCount() > 0 ? 1 : 0;
    }
}
