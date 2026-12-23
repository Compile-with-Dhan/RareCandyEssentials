package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.PlayerUtilityService;
import com.rarecandy.essentials.service.WorkstationAndMiscService;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.player.PlayerUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

public final class WorkstationAndMiscCommands {

    private WorkstationAndMiscCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        registerStation(dispatcher, "workbench", EssentialsPermissions.CMD_WORKBENCH, WorkstationAndMiscService::openWorkbench);
        registerStation(dispatcher, "wb", EssentialsPermissions.CMD_WORKBENCH, WorkstationAndMiscService::openWorkbench);
        registerStation(dispatcher, "craft", EssentialsPermissions.CMD_WORKBENCH, WorkstationAndMiscService::openWorkbench);
        registerStation(dispatcher, "anvil", EssentialsPermissions.CMD_ANVIL, WorkstationAndMiscService::openAnvil);
        registerStation(dispatcher, "cartography", EssentialsPermissions.CMD_CARTOGRAPHY, WorkstationAndMiscService::openCartography);
        registerStation(dispatcher, "grindstone", EssentialsPermissions.CMD_GRINDSTONE, WorkstationAndMiscService::openGrindstone);
        registerStation(dispatcher, "loom", EssentialsPermissions.CMD_LOOM, WorkstationAndMiscService::openLoom);
        registerStation(dispatcher, "smithingtable", EssentialsPermissions.CMD_SMITHING, WorkstationAndMiscService::openSmithingTable);
        registerStation(dispatcher, "stonecutter", EssentialsPermissions.CMD_STONECUTTER, WorkstationAndMiscService::openStonecutter);
        registerStation(dispatcher, "disposal", EssentialsPermissions.CMD_DISPOSAL, WorkstationAndMiscService::openDisposal);
        registerStation(dispatcher, "trash", EssentialsPermissions.CMD_DISPOSAL, WorkstationAndMiscService::openDisposal);

        dispatcher.register(Commands.literal("break")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_BREAK))
                .executes(ctx -> executeBreak(ctx.getSource())));

        dispatcher.register(Commands.literal("compass")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_COMPASS))
                .executes(ctx -> executeCompass(ctx.getSource())));

        dispatcher.register(Commands.literal("depth")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_DEPTH))
                .executes(ctx -> executeDepth(ctx.getSource())));

        dispatcher.register(Commands.literal("getpos")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_GETPOS))
                .executes(ctx -> executeGetPos(ctx.getSource(), null))
                .then(Commands.argument("player", StringArgumentType.word())
                        .suggests(CommandHelper.suggestOnlinePlayers())
                        .executes(ctx -> executeGetPos(ctx.getSource(), StringArgumentType.getString(ctx, "player")))));

        dispatcher.register(Commands.literal("recipe")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_RECIPE))
                .executes(ctx -> executeRecipe(ctx.getSource(), null))
                .then(Commands.argument("item", StringArgumentType.word())
                        .executes(ctx -> executeRecipe(ctx.getSource(), StringArgumentType.getString(ctx, "item")))));

        registerPowerTool(dispatcher, "powertool");
        registerPowerTool(dispatcher, "pt");
        registerPowerToolToggle(dispatcher, "powertooltoggle");
        registerPowerToolToggle(dispatcher, "pttoggle");

        dispatcher.register(Commands.literal("unlimited")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_UNLIMITED))
                .executes(ctx -> executeUnlimitedHeld(ctx.getSource()))
                .then(Commands.literal("list").executes(ctx -> executeUnlimitedList(ctx.getSource())))
                .then(Commands.literal("clear").executes(ctx -> executeUnlimitedClear(ctx.getSource())))
                .then(Commands.argument("item", StringArgumentType.word())
                        .executes(ctx -> executeUnlimitedItem(ctx.getSource(), StringArgumentType.getString(ctx, "item")))));
    }

    private static void registerStation(
            CommandDispatcher<CommandSourceStack> dispatcher,
            String literal,
            String permission,
            Consumer<ServerPlayer> opener
    ) {
        dispatcher.register(Commands.literal(literal)
                .requires(EssentialsPermissions.require(permission))
                .executes(ctx -> {
                    LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                    Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(ctx.getSource(), LocaleConfig.withPrefix(locale, locale.playerOnly()));
                    if (playerOpt.isEmpty()) {
                        return 0;
                    }
                    opener.accept(playerOpt.get());
                    return 1;
                }));
    }

    private static void registerPowerTool(CommandDispatcher<CommandSourceStack> dispatcher, String literal) {
        dispatcher.register(Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_POWERTOOL))
                .executes(ctx -> executePowerToolClear(ctx.getSource()))
                .then(Commands.literal("clear").executes(ctx -> executePowerToolClear(ctx.getSource())))
                .then(Commands.literal("list").executes(ctx -> executePowerToolList(ctx.getSource())))
                .then(Commands.argument("command", StringArgumentType.greedyString())
                        .executes(ctx -> executePowerToolBind(ctx.getSource(), StringArgumentType.getString(ctx, "command")))));
    }

    private static void registerPowerToolToggle(CommandDispatcher<CommandSourceStack> dispatcher, String literal) {
        dispatcher.register(Commands.literal(literal)
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_POWERTOOL))
                .executes(ctx -> {
                    LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
                    Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(ctx.getSource(), LocaleConfig.withPrefix(locale, locale.playerOnly()));
                    if (playerOpt.isEmpty()) {
                        return 0;
                    }
                    boolean enabled = PlayerUtilityService.togglePowerTools(playerOpt.get().getUUID());
                    CommandHelper.sendSuccess(ctx.getSource(), LocaleConfig.withPrefix(locale,
                            LocaleConfig.render(locale.powerToolToggle(), Map.of("state", enabled ? "enabled" : "disabled"))));
                    return 1;
                }));
    }

    private static int executeBreak(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        boolean allowBedrock = EssentialsPermissions.hasBypass(player, EssentialsPermissions.BREAK_BEDROCK);
        String result = WorkstationAndMiscService.breakLookedAtBlock(player, allowBedrock);
        if ("ok".equals(result)) {
            BlockPos pos = player.blockPosition();
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.breakDone(), Map.of(
                    "x", String.valueOf(pos.getX()),
                    "y", String.valueOf(pos.getY()),
                    "z", String.valueOf(pos.getZ())
            ))));
            return 1;
        }
        if ("jailed".equals(result)) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.jailBlockedAction()));
            return 0;
        }
        CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, locale.breakUnbreakable()));
        return 0;
    }

    private static int executeCompass(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        ServerPlayer player = playerOpt.get();
        float yaw = player.getYRot();
        String dir = WorkstationAndMiscService.bearingToCardinal(yaw);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.compassInfo(), Map.of(
                "dir", dir,
                "yaw", String.format(Locale.ROOT, "%.1f", ((yaw % 360.0f) + 360.0f) % 360.0f)
        ))));
        return 1;
    }

    private static int executeDepth(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        int y = playerOpt.get().blockPosition().getY();
        int diff = WorkstationAndMiscService.computeDepthFromSeaLevel(y);
        String diffLabel = diff >= 0 ? "+" + diff : String.valueOf(diff);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.depthInfo(), Map.of(
                "y", String.valueOf(y),
                "diff", diffLabel
        ))));
        return 1;
    }

    private static int executeGetPos(CommandSourceStack source, String targetName) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        ServerPlayer target;
        if (targetName == null) {
            Optional<ServerPlayer> selfOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
            if (selfOpt.isEmpty()) {
                return 0;
            }
            target = selfOpt.get();
        } else {
            Optional<ServerPlayer> opt = PlayerUtil.resolveOnline(source.getServer(), targetName);
            if (opt.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.unknownPlayer(), Map.of("player", targetName))));
                return 0;
            }
            target = opt.get();
        }
        BlockPos bp = target.blockPosition();
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.posInfo(), Map.of(
                "player", target.getGameProfile().getName(),
                "world", target.serverLevel().dimension().location().toString(),
                "x", String.format(Locale.ROOT, "%.1f", target.getX()),
                "y", String.format(Locale.ROOT, "%.1f", target.getY()),
                "z", String.format(Locale.ROOT, "%.1f", target.getZ()),
                "yaw", String.format(Locale.ROOT, "%.1f", target.getYRot()),
                "pitch", String.format(Locale.ROOT, "%.1f", target.getXRot()),
                "cx", String.valueOf(bp.getX() >> 4),
                "cz", String.valueOf(bp.getZ() >> 4)
        ))));
        return 1;
    }

    private static int executeRecipe(CommandSourceStack source, String rawItem) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Item targetItem;
        if (rawItem == null) {
            Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
            if (playerOpt.isEmpty()) {
                return 0;
            }
            ItemStack held = playerOpt.get().getMainHandItem();
            if (held.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cHold an item or specify an item ID."));
                return 0;
            }
            targetItem = held.getItem();
        } else {
            Optional<Item> opt = WorkstationAndMiscService.resolveItem(rawItem);
            if (opt.isEmpty()) {
                CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cUnknown item '" + rawItem + "'."));
                return 0;
            }
            targetItem = opt.get();
        }
        List<String> matches = WorkstationAndMiscService.lookupRecipes(source.getServer(), targetItem);
        String itemId = BuiltInRegistries.ITEM.getKey(targetItem).toString();
        if (matches.isEmpty()) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, "&7No recipes found for &f" + itemId + "&7."));
            return 0;
        }
        CommandHelper.sendSuccess(source, "<#33CCFF>--- Recipes for " + itemId + " ---");
        for (String line : matches) {
            CommandHelper.sendSuccess(source, "&7- &f" + line);
        }
        return 1;
    }

    private static int executePowerToolBind(CommandSourceStack source, String rawCommand) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (!EssentialsConfig.get().powerToolEnabled()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cPowerTools are disabled in config."));
            return 0;
        }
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
        String normalized = WorkstationAndMiscService.normalizePowerToolCommand(rawCommand);
        if (normalized.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cCommand cannot be empty."));
            return 0;
        }
        String itemId = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        PlayerUtilityService.bindPowerTool(player.getUUID(), itemId, normalized);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.powerToolBound(), Map.of(
                "command", normalized,
                "item", itemId
        ))));
        return 1;
    }

    private static int executePowerToolClear(CommandSourceStack source) {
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
        String itemId = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        PlayerUtilityService.clearPowerTool(player.getUUID(), itemId);
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.powerToolCleared(), Map.of("item", itemId))));
        return 1;
    }

    private static int executePowerToolList(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        Map<String, String> tools = PlayerUtilityService.getOrCreate(playerOpt.get().getUUID()).snapshotPowerTools();
        if (tools.isEmpty()) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, "&7No powertools bound."));
            return 1;
        }
        CommandHelper.sendSuccess(source, "<#33CCFF>--- PowerTools (" + tools.size() + ") ---");
        for (Map.Entry<String, String> entry : tools.entrySet()) {
            CommandHelper.sendSuccess(source, "&e" + entry.getKey() + " &7-> &f/" + entry.getValue());
        }
        return 1;
    }

    private static int executeUnlimitedHeld(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (!EssentialsConfig.get().allowUnlimitedItems()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cUnlimited items are disabled in config."));
            return 0;
        }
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
        String itemId = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        return toggleUnlimited(source, player, itemId);
    }

    private static int executeUnlimitedItem(CommandSourceStack source, String rawItem) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (!EssentialsConfig.get().allowUnlimitedItems()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cUnlimited items are disabled in config."));
            return 0;
        }
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        Optional<Item> itemOpt = WorkstationAndMiscService.resolveItem(rawItem);
        if (itemOpt.isEmpty()) {
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, "&cUnknown item '" + rawItem + "'."));
            return 0;
        }
        String itemId = BuiltInRegistries.ITEM.getKey(itemOpt.get()).toString();
        return toggleUnlimited(source, playerOpt.get(), itemId);
    }

    private static int toggleUnlimited(CommandSourceStack source, ServerPlayer player, String itemId) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        boolean enabled;
        if (WorkstationAndMiscService.hasUnlimitedItem(player.getUUID(), itemId)) {
            WorkstationAndMiscService.removeUnlimitedItem(player.getUUID(), itemId);
            enabled = false;
        } else {
            WorkstationAndMiscService.addUnlimitedItem(player.getUUID(), itemId);
            enabled = true;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.unlimitedUpdated(), Map.of(
                "item", itemId,
                "state", enabled ? "enabled" : "disabled"
        ))));
        return 1;
    }

    private static int executeUnlimitedList(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        Set<String> items = WorkstationAndMiscService.getUnlimitedItems(playerOpt.get().getUUID());
        if (items.isEmpty()) {
            CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, "&7No unlimited items active."));
            return 1;
        }
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, "&7Unlimited items: &f" + String.join(", ", items)));
        return 1;
    }

    private static int executeUnlimitedClear(CommandSourceStack source) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<ServerPlayer> playerOpt = CommandHelper.requirePlayerOrSendError(source, LocaleConfig.withPrefix(locale, locale.playerOnly()));
        if (playerOpt.isEmpty()) {
            return 0;
        }
        WorkstationAndMiscService.clearUnlimitedItems(playerOpt.get().getUUID());
        CommandHelper.sendSuccess(source, LocaleConfig.withPrefix(locale, "&aCleared all unlimited item flags."));
        return 1;
    }
}
