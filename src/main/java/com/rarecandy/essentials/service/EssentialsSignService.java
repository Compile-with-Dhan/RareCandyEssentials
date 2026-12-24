package com.rarecandy.essentials.service;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.item.ItemUtil;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class EssentialsSignService {

    public record SignPosKey(String worldId, int x, int y, int z) {
    }

    private static final ConcurrentHashMap<SignPosKey, EssentialsDatabase.SignRow> SIGNS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, Long> LAST_SIGN_USE_MS = new ConcurrentHashMap<>();

    private EssentialsSignService() {
    }

    public static int reloadFromDatabase() {
        List<EssentialsDatabase.SignRow> loaded = EssentialsDatabase.loadAllSignsSync();
        SIGNS.clear();
        for (EssentialsDatabase.SignRow row : loaded) {
            SIGNS.put(new SignPosKey(row.worldId(), row.x(), row.y(), row.z()), row);
        }
        return SIGNS.size();
    }

    public static int size() {
        return SIGNS.size();
    }

    public static Optional<EssentialsDatabase.SignRow> getSign(String worldId, BlockPos pos) {
        if (worldId == null || pos == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(SIGNS.get(new SignPosKey(worldId, pos.getX(), pos.getY(), pos.getZ())));
    }

    public static boolean isProtectedAt(String worldId, BlockPos pos) {
        return getSign(worldId, pos).isPresent();
    }

    public static boolean removeSign(String worldId, BlockPos pos) {
        SignPosKey key = new SignPosKey(worldId, pos.getX(), pos.getY(), pos.getZ());
        if (SIGNS.remove(key) == null) {
            return false;
        }
        EssentialsDatabase.deleteSignAsync(worldId, pos.getX(), pos.getY(), pos.getZ());
        return true;
    }

    public static boolean tryActivateUnregisteredSign(ServerPlayer player, ServerLevel level, BlockPos pos, SignBlockEntity sign) {
        if (player == null || level == null || pos == null || sign == null) {
            return false;
        }
        SignText front = sign.getFrontText();
        String l1 = front.getMessage(0, false).getString();
        Optional<String> headerOpt = SignLineParser.parseHeaderType(l1);
        if (headerOpt.isEmpty()) {
            return false;
        }
        String type = headerOpt.get();
        if (!EssentialsPermissions.canCreateSign(player, type)) {
            return false;
        }
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (!config.enabledSigns().contains(type)) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.signDisabled(), Map.of("type", type))));
            return true;
        }
        String l2 = front.getMessage(1, false).getString();
        String l3 = front.getMessage(2, false).getString();
        String l4 = front.getMessage(3, false).getString();
        Optional<SignLineParser.ParsedSign> parsedOpt = SignLineParser.parse(l1, l2, l3, l4);
        if (parsedOpt.isEmpty()) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.signInvalidFormat(), Map.of("type", type))));
            return true;
        }
        SignLineParser.ParsedSign parsed = parsedOpt.get();
        SignText updatedText = front.setMessage(0, ColorUtils.format(SignLineParser.formatHeaderDisplay(type)));
        String savedLine4 = parsed.line4();
        if ("trade".equals(type)) {
            savedLine4 = player.getGameProfile().getName();
            updatedText = updatedText.setMessage(3, ColorUtils.format("&8" + savedLine4));
        }
        sign.setText(updatedText, true);
        sign.setWaxed(true);
        sign.setChanged();
        BlockState state = level.getBlockState(pos);
        level.sendBlockUpdated(pos, state, state, 3);

        String worldId = level.dimension().location().toString();
        EssentialsDatabase.SignRow row = new EssentialsDatabase.SignRow(
                worldId,
                pos.getX(),
                pos.getY(),
                pos.getZ(),
                type,
                player.getUUID(),
                player.getGameProfile().getName(),
                parsed.line1(),
                parsed.line2(),
                parsed.line3(),
                savedLine4,
                System.currentTimeMillis()
        );
        SIGNS.put(new SignPosKey(worldId, pos.getX(), pos.getY(), pos.getZ()), row);
        EssentialsDatabase.saveSignAsync(row);
        CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.signCreated(), Map.of("type", type))));
        return true;
    }

    public static void useRegisteredSign(ServerPlayer player, EssentialsDatabase.SignRow row) {
        if (player == null || row == null) {
            return;
        }
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        String type = row.signType();

        if (!config.enabledSigns().contains(type)) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.signDisabled(), Map.of("type", type))));
            return;
        }
        if (!EssentialsPermissions.canUseSign(player, type)) {
            CommandHelper.sendError(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(locale, locale.signNoPermission()));
            return;
        }
        long now = System.currentTimeMillis();
        long cooldown = config.signUseCooldownMillis();
        Long last = LAST_SIGN_USE_MS.get(player.getUUID());
        if (cooldown > 0L && last != null && (now - last) < cooldown) {
            CommandHelper.sendError(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(locale, locale.signCooldown()));
            return;
        }
        LAST_SIGN_USE_MS.put(player.getUUID(), now);

        Optional<SignLineParser.ParsedSign> parsedOpt = SignLineParser.parse(
                "[" + type + "]", row.line2(), row.line3(), row.line4()
        );
        if (parsedOpt.isEmpty()) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.signInvalidFormat(), Map.of("type", type))));
            return;
        }
        SignLineParser.ParsedSign parsed = parsedOpt.get();
        SignLineParser.CostSpec cost = parsed.cost();
        String currency = cost.currency().isBlank() ? null : cost.currency();

        switch (type) {
            case "buy" -> executeBuy(player, parsed, currency);
            case "sell" -> executeSell(player, parsed, currency);
            case "balance" -> {
                BigDecimal bal = EconomyService.getBalance(player.getUUID(), currency);
                CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.balanceSelf(), Map.of("balance", EconomyService.format(currency, bal)))));
            }
            case "free" -> executeFree(player, parsed);
            case "disposal" -> WorkstationAndMiscService.openDisposal(player);
            case "kit" -> executeKit(player, parsed, currency);
            case "warp" -> executeWarp(player, parsed, currency);
            case "heal" -> executeHeal(player, cost, currency);
            case "repair" -> executeRepair(player, parsed, currency);
            case "time" -> executeTime(player, parsed, currency);
            case "weather" -> executeWeather(player, parsed, currency);
            case "gamemode" -> executeGamemode(player, parsed, currency);
            case "enchant" -> executeEnchant(player, parsed, currency);
            case "mail" -> player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "mail read");
            case "spawnmob" -> executeSpawnMob(player, parsed, currency);
            case "trade" -> executeTrade(player, row, parsed);
            default -> CommandHelper.sendError(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(locale, LocaleConfig.render(locale.signDisabled(), Map.of("type", type))));
        }
    }

    private static boolean chargeIfNeeded(ServerPlayer player, SignLineParser.CostSpec cost, String currency) {
        if (!cost.hasCost()) {
            return true;
        }
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (!EconomyService.withdraw(player.getUUID(), currency, cost.amount())) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.payInsufficient(), Map.of("amount", EconomyService.format(currency, cost.amount())))));
            return false;
        }
        return true;
    }

    private static void refundIfNeeded(ServerPlayer player, SignLineParser.CostSpec cost, String currency) {
        if (cost.hasCost()) {
            EconomyService.deposit(player.getUUID(), currency, cost.amount());
        }
    }

    private static void executeBuy(ServerPlayer player, SignLineParser.ParsedSign parsed, String currency) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        int amount = SignLineParser.parsePositiveInt(parsed.line2());
        Optional<Item> itemOpt = WorkstationAndMiscService.resolveItem(parsed.line3());
        if (amount <= 0 || itemOpt.isEmpty()) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.signInvalidFormat(), Map.of("type", "buy"))));
            return;
        }
        if (!chargeIfNeeded(player, parsed.cost(), currency)) {
            return;
        }
        ItemUtilityService.giveItem(player, itemOpt.get(), amount);
        CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.giveDone(), Map.of(
                        "amount", String.valueOf(amount),
                        "item", parsed.line3(),
                        "player", player.getGameProfile().getName()
                ))));
    }

    private static void executeSell(ServerPlayer player, SignLineParser.ParsedSign parsed, String currency) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<Item> itemOpt = WorkstationAndMiscService.resolveItem(parsed.line3());
        if (itemOpt.isEmpty()) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.signInvalidFormat(), Map.of("type", "sell"))));
            return;
        }
        Item item = itemOpt.get();
        boolean sellAll = parsed.line2().equalsIgnoreCase("all");
        int count = sellAll ? WorthAndSellService.countPlainItems(player, item) : SignLineParser.parsePositiveInt(parsed.line2());
        if (count <= 0) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, locale.sellNothing()));
            return;
        }
        BigDecimal payout;
        if (parsed.cost().hasCost()) {
            payout = sellAll
                    ? parsed.cost().amount().multiply(BigDecimal.valueOf(count))
                    : parsed.cost().amount();
        } else {
            Optional<BigDecimal> unitOpt = WorthAndSellService.lookupWorth(new ItemStack(item));
            if (unitOpt.isEmpty()) {
                CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, locale.sellNothing()));
                return;
            }
            payout = unitOpt.get().multiply(BigDecimal.valueOf(count));
        }
        if (WorthAndSellService.removePlainItems(player, item, count) <= 0) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, locale.sellNothing()));
            return;
        }
        if (!EconomyService.deposit(player.getUUID(), currency, payout)) {
            ItemUtilityService.giveItem(player, item, count);
            CommandHelper.sendError(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(locale, "&cEconomy deposit failed; items returned."));
            return;
        }
        CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.sellSuccess(), Map.of(
                        "count", String.valueOf(count),
                        "total", EconomyService.format(currency, payout)
                ))));
    }

    private static void executeFree(ServerPlayer player, SignLineParser.ParsedSign parsed) {
        Optional<Item> itemOpt = WorkstationAndMiscService.resolveItem(parsed.line2());
        if (itemOpt.isEmpty()) {
            return;
        }
        Item item = itemOpt.get();
        int maxStack = new ItemStack(item).getMaxStackSize();
        SimpleContainer container = new SimpleContainer(27);
        for (int i = 0; i < 27; i++) {
            container.setItem(i, new ItemStack(item, maxStack));
        }
        player.openMenu(new SimpleMenuProvider(
                (id, inv, p) -> new ChestMenu(MenuType.GENERIC_9x3, id, inv, container, 3),
                ColorUtils.format("&aFree: &f" + parsed.line2())
        ));
    }

    private static void executeKit(ServerPlayer player, SignLineParser.ParsedSign parsed, String currency) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<EssentialsDatabase.KitRow> kitOpt = KitService.getKit(parsed.line2());
        if (kitOpt.isEmpty()) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNotFound(), Map.of("name", parsed.line2()))));
            return;
        }
        EssentialsDatabase.KitRow kit = kitOpt.get();
        if (!EssentialsPermissions.hasKitAccess(player, kit.name())) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.kitNoPermission(), Map.of("name", kit.name()))));
            return;
        }
        KitService.ClaimCheck check = KitService.evaluateClaim(
                kit,
                KitService.getClaim(player.getUUID(), kit.name()).orElse(null),
                System.currentTimeMillis(),
                EssentialsPermissions.hasBypass(player, EssentialsPermissions.KIT_BYPASS),
                EssentialsPermissions.hasBypass(player, EssentialsPermissions.KIT_COOLDOWN_BYPASS)
        );
        if (check.status() != KitService.ClaimStatus.OK) {
            String msg = check.status() == KitService.ClaimStatus.ALREADY_CLAIMED
                    ? LocaleConfig.render(locale.kitAlreadyClaimed(), Map.of("name", kit.name()))
                    : LocaleConfig.render(locale.kitCooldown(), Map.of(
                    "name", kit.name(),
                    "remaining", TimeUtil.formatDuration(check.remainingMillis())));
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, msg));
            return;
        }
        if (!chargeIfNeeded(player, parsed.cost(), currency)) {
            return;
        }
        KitService.deliverKit(player, kit, true);
        CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.kitGivenSelf(), Map.of("name", kit.name()))));
    }

    private static void executeWarp(ServerPlayer player, SignLineParser.ParsedSign parsed, String currency) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<StoredLocation> warpOpt = WarpService.getWarp(parsed.line2());
        if (warpOpt.isEmpty()) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.warpNotFound(), Map.of("name", parsed.line2()))));
            return;
        }
        if (!EssentialsPermissions.hasWarpAccess(player, WarpService.normalizeName(parsed.line2()),
                EssentialsConfig.get().perWarpPermission())) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.warpNoPermission(), Map.of("name", parsed.line2()))));
            return;
        }
        if (!chargeIfNeeded(player, parsed.cost(), currency)) {
            return;
        }
        boolean started = TeleportService.requestTeleport(player, warpOpt.get(), false, true, () ->
                CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.warpTeleportSelf(), Map.of("name", parsed.line2())))));
        if (!started) {
            refundIfNeeded(player, parsed.cost(), currency);
        }
    }

    private static void executeHeal(ServerPlayer player, SignLineParser.CostSpec cost, String currency) {
        if (!chargeIfNeeded(player, cost, currency)) {
            return;
        }
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(20.0f);
        player.clearFire();
        List<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> toRemove = new ArrayList<>();
        for (MobEffectInstance inst : player.getActiveEffects()) {
            if (inst.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                toRemove.add(inst.getEffect());
            }
        }
        for (var effect : toRemove) {
            player.removeEffect(effect);
        }
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, locale.healSelf()));
    }

    private static void executeRepair(ServerPlayer player, SignLineParser.ParsedSign parsed, String currency) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        if (!chargeIfNeeded(player, parsed.cost(), currency)) {
            return;
        }
        boolean all = parsed.line2().equalsIgnoreCase("all");
        int count = all ? ItemUtilityService.repairAll(player) : ItemUtilityService.repairHand(player);
        if (count <= 0) {
            refundIfNeeded(player, parsed.cost(), currency);
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, locale.repairNone()));
            return;
        }
        player.inventoryMenu.broadcastChanges();
        CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.repairDone(), Map.of("count", String.valueOf(count)))));
    }

    private static void executeTime(ServerPlayer player, SignLineParser.ParsedSign parsed, String currency) {
        OptionalLong ticks = WorldTimeWeatherService.parseTimeTicks(parsed.line2());
        if (ticks.isEmpty() || !chargeIfNeeded(player, parsed.cost(), currency)) {
            return;
        }
        WorldTimeWeatherService.setWorldTime(player.serverLevel(), ticks.getAsLong());
    }

    private static void executeWeather(ServerPlayer player, SignLineParser.ParsedSign parsed, String currency) {
        Optional<WorldTimeWeatherService.WeatherType> weather = WorldTimeWeatherService.parseWeather(parsed.line2());
        if (weather.isEmpty() || !chargeIfNeeded(player, parsed.cost(), currency)) {
            return;
        }
        WorldTimeWeatherService.setWorldWeather(player.serverLevel(), weather.get(), 600);
    }

    private static void executeGamemode(ServerPlayer player, SignLineParser.ParsedSign parsed, String currency) {
        GameType mode = switch (parsed.line2().toLowerCase(Locale.ROOT)) {
            case "survival", "s", "0" -> GameType.SURVIVAL;
            case "creative", "c", "1" -> GameType.CREATIVE;
            case "adventure", "a", "2" -> GameType.ADVENTURE;
            case "spectator", "sp", "3" -> GameType.SPECTATOR;
            default -> null;
        };
        if (mode == null || !chargeIfNeeded(player, parsed.cost(), currency)) {
            return;
        }
        player.setGameMode(mode);
        PlayerUtilityService.applyFlyAndSpeeds(player, PlayerUtilityService.getOrCreate(player.getUUID()));
    }

    private static void executeEnchant(ServerPlayer player, SignLineParser.ParsedSign parsed, String currency) {
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            return;
        }
        int colon = parsed.line3().lastIndexOf(':');
        if (colon <= 0) {
            return;
        }
        String enchantName = parsed.line3().substring(0, colon);
        int level = SignLineParser.parsePositiveInt(parsed.line3().substring(colon + 1));
        if (level <= 0) {
            return;
        }
        if (!enchantName.contains(":")) {
            enchantName = "minecraft:" + enchantName;
        }
        ResourceLocation id = ResourceLocation.tryParse(enchantName.toLowerCase(Locale.ROOT));
        if (id == null) {
            return;
        }
        if (!chargeIfNeeded(player, parsed.cost(), currency)) {
            return;
        }
        String result = ItemUtilityService.applyEnchant(player.server, held, id, level, false, 10);
        if (!"applied".equals(result)) {
            refundIfNeeded(player, parsed.cost(), currency);
            CommandHelper.sendError(player.createCommandSourceStack(),
                    LocaleConfig.withPrefix(LocaleConfig.get(), LocaleConfig.get().enchantIncompatible()));
        }
    }

    private static void executeSpawnMob(ServerPlayer player, SignLineParser.ParsedSign parsed, String currency) {
        int amount = SignLineParser.parsePositiveInt(parsed.line2());
        Optional<EntityType<?>> typeOpt = EntityControlService.resolveEntityType(parsed.line3());
        if (amount <= 0 || typeOpt.isEmpty() || !typeOpt.get().canSummon()) {
            return;
        }
        if (!chargeIfNeeded(player, parsed.cost(), currency)) {
            return;
        }
        EntityControlService.spawnMobs(player.serverLevel(), typeOpt.get(), player.position(), amount);
    }

    private static void executeTrade(ServerPlayer player, EssentialsDatabase.SignRow row, SignLineParser.ParsedSign parsed) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<SignLineParser.TradeSpec> specOpt = SignLineParser.parseTradeSpec(parsed.line2(), parsed.line3());
        if (specOpt.isEmpty()) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.signInvalidFormat(), Map.of("type", "trade"))));
            return;
        }
        SignLineParser.TradeSpec spec = specOpt.get();
        boolean isOwner = player.getUUID().equals(row.creatorUuid());

        if (isOwner) {
            if (spec.offeredIsMoney()) {
                if (!EconomyService.withdraw(player.getUUID(), null, spec.offeredMoney())) {
                    CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                            LocaleConfig.render(locale.payInsufficient(), Map.of("amount", EconomyService.format(null, spec.offeredMoney())))));
                    return;
                }
            } else {
                Optional<Item> offItemOpt = WorkstationAndMiscService.resolveItem(spec.offeredItemId());
                if (offItemOpt.isEmpty() || WorthAndSellService.removePlainItems(player, offItemOpt.get(), spec.offeredAmount()) <= 0) {
                    CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, locale.sellNothing()));
                    return;
                }
            }
            updateTradeStock(player.serverLevel(), row, spec, spec.stock() + 1);
            CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.tradeStocked(), Map.of("stock", String.valueOf(spec.stock() + 1)))));
            return;
        }

        if (spec.stock() <= 0) {
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, locale.tradeOutOfStock()));
            return;
        }

        if (spec.requestedIsMoney()) {
            if (!EconomyService.transferTransactional(player.getUUID(), row.creatorUuid(), null, spec.requestedMoney())) {
                CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                        LocaleConfig.render(locale.payInsufficient(), Map.of("amount", EconomyService.format(null, spec.requestedMoney())))));
                return;
            }
        } else {
            Optional<Item> reqItemOpt = WorkstationAndMiscService.resolveItem(spec.requestedItemId());
            if (reqItemOpt.isEmpty() || WorthAndSellService.removePlainItems(player, reqItemOpt.get(), spec.requestedAmount()) <= 0) {
                CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, locale.sellNothing()));
                return;
            }
            ServerPlayer ownerOnline = player.server.getPlayerList().getPlayer(row.creatorUuid());
            if (ownerOnline != null) {
                ItemUtilityService.giveItem(ownerOnline, reqItemOpt.get(), spec.requestedAmount());
            } else {
                EconomyService.deposit(row.creatorUuid(), null,
                        WorthAndSellService.lookupWorth(spec.requestedItemId()).orElse(BigDecimal.ZERO)
                                .multiply(BigDecimal.valueOf(spec.requestedAmount())));
            }
        }

        if (spec.offeredIsMoney()) {
            if (!EconomyService.deposit(player.getUUID(), null, spec.offeredMoney())) {
                if (spec.requestedIsMoney()) {
                    EconomyService.transferTransactional(row.creatorUuid(), player.getUUID(), null, spec.requestedMoney());
                }
                CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, "&cTrade failed; refunded."));
                return;
            }
        } else {
            Optional<Item> offItemOpt = WorkstationAndMiscService.resolveItem(spec.offeredItemId());
            if (offItemOpt.isEmpty()) {
                if (spec.requestedIsMoney()) {
                    EconomyService.transferTransactional(row.creatorUuid(), player.getUUID(), null, spec.requestedMoney());
                }
                CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, "&cTrade item invalid; refunded."));
                return;
            }
            ItemUtilityService.giveItem(player, offItemOpt.get(), spec.offeredAmount());
        }

        updateTradeStock(player.serverLevel(), row, spec, spec.stock() - 1);
        CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, locale.tradeSuccess()));
    }

    private static void updateTradeStock(ServerLevel level, EssentialsDatabase.SignRow row, SignLineParser.TradeSpec spec, int newStock) {
        String newLine3 = SignLineParser.formatTradeLine3(spec, newStock);
        EssentialsDatabase.SignRow updated = new EssentialsDatabase.SignRow(
                row.worldId(), row.x(), row.y(), row.z(), row.signType(),
                row.creatorUuid(), row.creatorName(), row.line1(), row.line2(), newLine3, row.line4(), row.createdAtMs()
        );
        SIGNS.put(new SignPosKey(row.worldId(), row.x(), row.y(), row.z()), updated);
        EssentialsDatabase.saveSignAsync(updated);
        BlockPos pos = new BlockPos(row.x(), row.y(), row.z());
        if (level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            SignText updatedText = sign.getFrontText().setMessage(2, ColorUtils.format(newLine3));
            sign.setText(updatedText, true);
            sign.setChanged();
            BlockState state = level.getBlockState(pos);
            level.sendBlockUpdated(pos, state, state, 3);
        }
    }

    public static boolean isSignAttachedToSupport(BlockState signState, BlockPos signPos, BlockPos supportPos) {
        if (signState == null || signPos == null || supportPos == null) {
            return false;
        }
        if (signState.getBlock() instanceof StandingSignBlock) {
            return signPos.below().equals(supportPos);
        }
        if (signState.getBlock() instanceof CeilingHangingSignBlock) {
            return signPos.above().equals(supportPos);
        }
        if (signState.getBlock() instanceof WallSignBlock && signState.hasProperty(WallSignBlock.FACING)) {
            Direction facing = signState.getValue(WallSignBlock.FACING);
            return signPos.relative(facing.getOpposite()).equals(supportPos);
        }
        return false;
    }

    public static List<Map.Entry<BlockPos, EssentialsDatabase.SignRow>> findAttachedRegisteredSigns(
            String worldId,
            BlockPos brokenSupportPos,
            ServerLevel level
    ) {
        List<Map.Entry<BlockPos, EssentialsDatabase.SignRow>> attached = new ArrayList<>();
        if (worldId == null || brokenSupportPos == null || level == null) {
            return attached;
        }
        List<BlockPos> candidates = List.of(
                brokenSupportPos.above(),
                brokenSupportPos.below(),
                brokenSupportPos.north(),
                brokenSupportPos.south(),
                brokenSupportPos.east(),
                brokenSupportPos.west()
        );
        for (BlockPos candidate : candidates) {
            Optional<EssentialsDatabase.SignRow> rowOpt = getSign(worldId, candidate);
            if (rowOpt.isEmpty()) {
                continue;
            }
            BlockState state = level.getBlockState(candidate);
            if (isSignAttachedToSupport(state, candidate, brokenSupportPos)) {
                attached.add(Map.entry(candidate, rowOpt.get()));
            }
        }
        return attached;
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid != null) {
            LAST_SIGN_USE_MS.remove(uuid);
        }
    }

    public static void clearAll() {
        SIGNS.clear();
        LAST_SIGN_USE_MS.clear();
    }
}
