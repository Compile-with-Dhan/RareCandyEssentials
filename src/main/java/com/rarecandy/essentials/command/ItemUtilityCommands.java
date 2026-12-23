package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.ItemUtilityService;
import com.rarecandy.essentials.service.PlayerUtilityService;
import com.rarecandy.essentials.service.WorkstationAndMiscService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.item.ItemUtil;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class ItemUtilityCommands {

    private ItemUtilityCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        boolean overrideVanilla = EssentialsConfig.get().overrideVanillaUtility();

        dispatcher.register(Commands.literal("repair")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_REPAIR))
                .executes(ctx -> executeRepair(ctx.getSource(), false))
                .then(Commands.literal("hand").executes(ctx -> executeRepair(ctx.getSource(), false)))
                .then(Commands.literal("all").executes(ctx -> executeRepair(ctx.getSource(), true))));

        dispatcher.register(Commands.literal("hat")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_HAT))
                .executes(ctx -> executeHat(ctx.getSource())));

        dispatcher.register(Commands.literal("rename")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_RENAME))
                .then(Commands.literal("clear").executes(ctx -> executeRename(ctx.getSource(), "")))
                .then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(ctx -> executeRename(ctx.getSource(), StringArgumentType.getString(ctx, "name")))));

        dispatcher.register(Commands.literal("lore")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_LORE))
                .then(Commands.literal("clear").executes(ctx -> executeLoreClear(ctx.getSource())))
                .then(Commands.literal("add")
                        .then(Commands.argument("text", StringArgumentType.greedyString())
                                .executes(ctx -> executeLoreAdd(ctx.getSource(), StringArgumentType.getString(ctx, "text")))))
                .then(Commands.literal("set")
                        .then(Commands.argument("line", IntegerArgumentType.integer(1, 50))
                                .then(Commands.argument("text", StringArgumentType.greedyString())
                                        .executes(ctx -> executeLoreSet(ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "line"),
                                                StringArgumentType.getString(ctx, "text"))))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("line", IntegerArgumentType.integer(1, 50))
                                .executes(ctx -> executeLoreRemove(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "line"))))));

        registerEnchantTree(dispatcher, "eenchant");
        if (overrideVanilla) {
            registerEnchantTree(dispatcher, "enchant");
        }

        registerGiveTree(dispatcher, "egive");
        if (overrideVanilla) {
            registerGiveTree(dispatcher, "give");
        }

        registerSelfItemTree(dispatcher, "item");
        registerSelfItemTree(dispatcher, "i");

        dispatcher.register(Commands.literal("more")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_MORE))
                .executes(ctx -> executeMore(ctx.getSource())));

        dispatcher.register(Commands.literal("skull")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_SKULL))
                .executes(ctx -> executeSkull(ctx.getSource(), null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeSkull(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        dispatcher.register(Commands.literal("condense")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_CONDENSE))
                .executes(ctx -> executeCondense(ctx.getSource(), false))
                .then(Commands.literal("hand").executes(ctx -> executeCondense(ctx.getSource(), true)))
                .then(Commands.literal("all").executes(ctx -> executeCondense(ctx.getSource(), false))));

        dispatcher.register(Commands.literal("book")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_BOOK))
                .executes(ctx -> executeBook(ctx.getSource())));
    }

    private static void registerEnchantTree(CommandDispatcher<CommandSourceStack> dispatcher, String literal) {
        dispatcher.register(Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_ENCHANT))
                .then(Commands.argument("enchantment", StringArgumentType.word())
                        .then(Commands.argument("level", IntegerArgumentType.integer(0, 255))
                                .executes(ctx -> executeEnchant(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "enchantment"),
                                        IntegerArgumentType.getInteger(ctx, "level"))))));
    }

    private static void registerGiveTree(CommandDispatcher<CommandSourceStack> dispatcher, String literal) {
        dispatcher.register(Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_GIVE))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .then(Commands.argument("item", StringArgumentType.word())
                                .executes(ctx -> executeGive(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "player"),
                                        StringArgumentType.getString(ctx, "item"),
                                        ItemUtilityService.resolveDefaultGiveAmount()))
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, ItemUtilityService.MAX_GIVE_AMOUNT))
                                        .executes(ctx -> executeGive(ctx.getSource(),
                                                StringArgumentType.getString(ctx, "player"),
                                                StringArgumentType.getString(ctx, "item"),
                                                IntegerArgumentType.getInteger(ctx, "amount")))))));
    }

    private static void registerSelfItemTree(CommandDispatcher<CommandSourceStack> dispatcher, String literal) {
        dispatcher.register(Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_ITEM))
                .then(Commands.argument("item", StringArgumentType.word())
                        .executes(ctx -> executeSelfItem(ctx.getSource(),
                                StringArgumentType.getString(ctx, "item"),
                                ItemUtilityService.resolveDefaultGiveAmount()))
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, ItemUtilityService.MAX_GIVE_AMOUNT))
                                .executes(ctx -> executeSelfItem(ctx.getSource(),
                                        StringArgumentType.getString(ctx, "item"),
                                        IntegerArgumentType.getInteger(ctx, "amount"))))));
    }

    private static int executeRepair(CommandSourceStack source, boolean all) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        boolean bypass = EssentialsPermissions.hasBypass(player, EssentialsPermissions.BYPASS_REPAIR_COOLDOWN);
        long rem = PlayerUtilityService.checkAndApplyRepairCooldown(player.getUUID(), bypass);
        if (rem > 0L) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.utilityCooldown(), Map.of("remaining", TimeUtil.formatDuration(rem)))));
            return 0;
        }
        int repaired = all ? ItemUtilityService.repairAll(player) : ItemUtilityService.repairHand(player);
        if (repaired <= 0) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.repairNone()));
            return 0;
        }
        player.inventoryMenu.broadcastChanges();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.repairDone(), Map.of("count", String.valueOf(repaired)))));
        return 1;
    }

    private static int executeHat(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        if (!ItemUtilityService.swapHat(player)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cHold an item in your main hand."));
            return 0;
        }
        player.inventoryMenu.broadcastChanges();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.hatDone()));
        return 1;
    }

    private static int executeRename(CommandSourceStack source, String rawName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cHold an item in your main hand."));
            return 0;
        }
        if (rawName.isBlank()) {
            ItemUtilityService.applyRename(held, "");
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.renameCleared()));
            return 1;
        }
        ItemUtilityService.TextValidationResult res = ItemUtilityService.validateItemText(
                rawName,
                EssentialsConfig.get().renameMaxLength(),
                EssentialsPermissions.hasBypass(player, EssentialsPermissions.RENAME_COLOR),
                EssentialsPermissions.hasBypass(player, EssentialsPermissions.RENAME_RGB),
                EssentialsPermissions.hasBypass(player, EssentialsPermissions.RENAME_FORMAT)
        );
        if (!res.valid()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    "&cRename must be 1-" + EssentialsConfig.get().renameMaxLength() + " visible characters."));
            return 0;
        }
        ItemUtilityService.applyRename(held, res.sanitized());
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.renameDone(), Map.of("name", res.sanitized()))));
        return 1;
    }

    private static int executeLoreClear(CommandSourceStack source) {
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
        ItemUtilityService.writeLoreLines(held, List.of());
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.loreUpdated(), Map.of("lines", "0"))));
        return 1;
    }

    private static int executeLoreAdd(CommandSourceStack source, String rawText) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cHold an item in your main hand."));
            return 0;
        }
        List<Component> lines = ItemUtilityService.readLoreLines(held);
        if (lines.size() >= EssentialsConfig.get().loreMaxLines()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    "&cMax lore lines reached (" + EssentialsConfig.get().loreMaxLines() + ")."));
            return 0;
        }
        ItemUtilityService.TextValidationResult res = validateLoreText(player, rawText);
        if (!res.valid()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    "&cLore line must be 1-" + EssentialsConfig.get().loreMaxLineLength() + " visible characters."));
            return 0;
        }
        lines.add(ColorUtils.formatNoItalic(res.sanitized()));
        ItemUtilityService.writeLoreLines(held, lines);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.loreUpdated(), Map.of("lines", String.valueOf(lines.size())))));
        return 1;
    }

    private static int executeLoreSet(CommandSourceStack source, int lineNumber, String rawText) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cHold an item in your main hand."));
            return 0;
        }
        int maxLines = EssentialsConfig.get().loreMaxLines();
        if (lineNumber < 1 || lineNumber > maxLines) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cLine must be between 1 and " + maxLines + "."));
            return 0;
        }
        ItemUtilityService.TextValidationResult res = validateLoreText(player, rawText);
        if (!res.valid()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    "&cLore line must be 1-" + EssentialsConfig.get().loreMaxLineLength() + " visible characters."));
            return 0;
        }
        List<Component> lines = ItemUtilityService.readLoreLines(held);
        while (lines.size() < lineNumber) {
            lines.add(Component.empty());
        }
        lines.set(lineNumber - 1, ColorUtils.formatNoItalic(res.sanitized()));
        ItemUtilityService.writeLoreLines(held, lines);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.loreUpdated(), Map.of("lines", String.valueOf(lines.size())))));
        return 1;
    }

    private static int executeLoreRemove(CommandSourceStack source, int lineNumber) {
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
        List<Component> lines = ItemUtilityService.readLoreLines(held);
        if (lineNumber < 1 || lineNumber > lines.size()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cLore line " + lineNumber + " does not exist."));
            return 0;
        }
        lines.remove(lineNumber - 1);
        ItemUtilityService.writeLoreLines(held, lines);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.loreUpdated(), Map.of("lines", String.valueOf(lines.size())))));
        return 1;
    }

    private static ItemUtilityService.TextValidationResult validateLoreText(ServerPlayer player, String rawText) {
        return ItemUtilityService.validateItemText(
                rawText,
                EssentialsConfig.get().loreMaxLineLength(),
                EssentialsPermissions.hasBypass(player, EssentialsPermissions.RENAME_COLOR),
                EssentialsPermissions.hasBypass(player, EssentialsPermissions.RENAME_RGB),
                EssentialsPermissions.hasBypass(player, EssentialsPermissions.RENAME_FORMAT)
        );
    }

    private static int executeEnchant(CommandSourceStack source, String rawEnchant, int level) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cHold an item in your main hand."));
            return 0;
        }
        String normalized = rawEnchant.trim().toLowerCase(Locale.ROOT);
        if (!normalized.contains(":")) {
            normalized = "minecraft:" + normalized;
        }
        ResourceLocation id = ResourceLocation.tryParse(normalized);
        boolean allowUnsafe = EssentialsConfig.get().unsafeEnchantmentsAllowed()
                && EssentialsPermissions.hasBypass(player, EssentialsPermissions.ENCHANT_UNSAFE);
        String result = ItemUtilityService.applyEnchant(
                source.getServer(),
                held,
                id,
                level,
                allowUnsafe,
                EssentialsConfig.get().maxUnsafeEnchantLevel()
        );
        if ("applied".equals(result)) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.enchantDone(), Map.of(
                    "enchant", normalized,
                    "level", String.valueOf(level)
            ))));
            return 1;
        }
        if ("removed".equals(result)) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.enchantRemoved(), Map.of("enchant", normalized))));
            return 1;
        }
        if ("incompatible".equals(result)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.enchantIncompatible()));
            return 0;
        }
        if (result.startsWith("level_high:")) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.enchantUnsafeDenied()));
            return 0;
        }
        CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cEnchantment '" + normalized + "' not found."));
        return 0;
    }

    private static int executeGive(CommandSourceStack source, String targetName, String rawItem, int amount) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> targetOpt = PlayerUtil.resolveOnline(source.getServer(), targetName);
        if (targetOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
            return 0;
        }
        Optional<Item> itemOpt = WorkstationAndMiscService.resolveItem(rawItem);
        if (itemOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cUnknown item '" + rawItem + "'."));
            return 0;
        }
        ServerPlayer target = targetOpt.get();
        Item item = itemOpt.get();
        int given = ItemUtilityService.giveItem(target, item, amount);
        String itemId = BuiltInRegistries.ITEM.getKey(item).toString();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.giveDone(), Map.of(
                "amount", String.valueOf(given),
                "item", itemId,
                "player", target.getGameProfile().getName()
        ))));
        return 1;
    }

    private static int executeSelfItem(CommandSourceStack source, String rawItem, int amount) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        Optional<Item> itemOpt = WorkstationAndMiscService.resolveItem(rawItem);
        if (itemOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cUnknown item '" + rawItem + "'."));
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        Item item = itemOpt.get();
        int given = ItemUtilityService.giveItem(player, item, amount);
        String itemId = BuiltInRegistries.ITEM.getKey(item).toString();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.giveDone(), Map.of(
                "amount", String.valueOf(given),
                "item", itemId,
                "player", player.getGameProfile().getName()
        ))));
        return 1;
    }

    private static int executeMore(CommandSourceStack source) {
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
        ItemUtilityService.fillHeldToMax(held);
        playerOpt.get().inventoryMenu.broadcastChanges();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.moreDone(), Map.of("amount", String.valueOf(held.getCount())))));
        return 1;
    }

    private static int executeSkull(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        String owner = (targetName == null || targetName.isBlank()) ? player.getGameProfile().getName() : targetName;
        ItemStack head = ItemUtilityService.createPlayerHead(source.getServer(), owner);
        ItemUtil.giveOrDrop(player, head);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.skullDone(), Map.of("player", owner))));
        return 1;
    }

    private static int executeCondense(CommandSourceStack source, boolean handOnly) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        int created = ItemUtilityService.condenseInventory(playerOpt.get(), handOnly);
        if (created <= 0) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.condenseNone()));
            return 0;
        }
        playerOpt.get().inventoryMenu.broadcastChanges();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.condenseDone(), Map.of(
                "consumed", "plain",
                "created", String.valueOf(created)
        ))));
        return 1;
    }

    private static int executeBook(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        boolean canOthers = EssentialsPermissions.hasBypass(player, EssentialsPermissions.BOOK_OTHERS);
        String result = ItemUtilityService.unlockWrittenBook(player, canOthers);
        if ("ok".equals(result)) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, locale.bookUnlocked()));
            return 1;
        }
        if ("not_author".equals(result)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cYou can only unlock books you authored."));
            return 0;
        }
        CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cHold a written book in your main hand."));
        return 0;
    }
}
