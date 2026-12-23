package com.rarecandy.essentials.listener;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.service.EconomyService;
import com.rarecandy.essentials.service.EssentialsSignService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

import java.math.BigDecimal;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class EconomyAndSignListener {

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onCommandCost(CommandEvent event) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("economy") || !config.commandCostsEnabled()) {
            return;
        }
        if (!(event.getParseResults().getContext().getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (EssentialsPermissions.hasBypass(player, EssentialsPermissions.COMMANDCOST_BYPASS)) {
            return;
        }
        String raw = event.getParseResults().getReader().getString();
        Optional<BigDecimal> costOpt = EconomyService.lookupCommandCost(raw);
        if (costOpt.isEmpty()) {
            return;
        }
        BigDecimal cost = costOpt.get();
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        String cmdName = EconomyService.normalizeCostCommand(raw);
        if (!EconomyService.withdraw(player.getUUID(), null, cost)) {
            event.setCanceled(true);
            CommandHelper.sendError(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.commandCostInsufficient(), Map.of(
                            "amount", EconomyService.format(null, cost),
                            "command", cmdName
                    ))));
            return;
        }
        CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                LocaleConfig.render(locale.commandCostCharged(), Map.of(
                        "amount", EconomyService.format(null, cost),
                        "command", cmdName
                ))));
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (!EssentialsConfig.get().isModuleEnabled("signs")) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos pos = event.getPos();
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof SignBlockEntity sign)) {
            return;
        }
        String worldId = level.dimension().location().toString();
        Optional<EssentialsDatabase.SignRow> existingOpt = EssentialsSignService.getSign(worldId, pos);
        if (existingOpt.isPresent()) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            EssentialsSignService.useRegisteredSign(player, existingOpt.get());
            return;
        }
        if (EssentialsSignService.tryActivateUnregisteredSign(player, level, pos, sign)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("signs")) {
            return;
        }
        if (!(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        BlockPos pos = event.getPos();
        ServerLevel level = player.serverLevel();
        String worldId = level.dimension().location().toString();
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        Optional<EssentialsDatabase.SignRow> signOpt = EssentialsSignService.getSign(worldId, pos);
        if (signOpt.isPresent()) {
            EssentialsDatabase.SignRow row = signOpt.get();
            if (!EssentialsPermissions.canBreakSign(player, row.signType())) {
                event.setCanceled(true);
                CommandHelper.sendError(player.createCommandSourceStack(),
                        LocaleConfig.withPrefix(locale, locale.signNoPermission()));
                return;
            }
            if (config.signRequireSneakToBreak() && !player.isShiftKeyDown()) {
                event.setCanceled(true);
                CommandHelper.sendError(player.createCommandSourceStack(),
                        LocaleConfig.withPrefix(locale, locale.signProtected()));
                return;
            }
            EssentialsSignService.removeSign(worldId, pos);
            CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.signRemoved(), Map.of("type", row.signType()))));
            return;
        }

        List<Map.Entry<BlockPos, EssentialsDatabase.SignRow>> attached =
                EssentialsSignService.findAttachedRegisteredSigns(worldId, pos, level);
        if (attached.isEmpty()) {
            return;
        }
        for (Map.Entry<BlockPos, EssentialsDatabase.SignRow> entry : attached) {
            EssentialsDatabase.SignRow row = entry.getValue();
            if (!EssentialsPermissions.canBreakSign(player, row.signType())) {
                event.setCanceled(true);
                CommandHelper.sendError(player.createCommandSourceStack(),
                        LocaleConfig.withPrefix(locale, locale.signNoPermission()));
                return;
            }
            if (config.signRequireSneakToBreak() && !player.isShiftKeyDown()) {
                event.setCanceled(true);
                CommandHelper.sendError(player.createCommandSourceStack(),
                        LocaleConfig.withPrefix(locale, locale.signProtected()));
                return;
            }
        }
        for (Map.Entry<BlockPos, EssentialsDatabase.SignRow> entry : attached) {
            EssentialsSignService.removeSign(worldId, entry.getKey());
            CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.signRemoved(), Map.of("type", entry.getValue().signType()))));
        }
    }

    @SubscribeEvent
    public void onExplosionDetonate(ExplosionEvent.Detonate event) {
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("signs") || !config.signProtectFromExplosions()) {
            return;
        }
        Level level = event.getLevel();
        if (level.isClientSide()) {
            return;
        }
        String worldId = level.dimension().location().toString();
        Iterator<BlockPos> it = event.getAffectedBlocks().iterator();
        while (it.hasNext()) {
            BlockPos pos = it.next();
            if (EssentialsSignService.isProtectedAt(worldId, pos)) {
                it.remove();
                continue;
            }
            if (EssentialsSignService.isProtectedAt(worldId, pos.above())) {
                it.remove();
                continue;
            }
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos adj = pos.relative(dir);
                if (EssentialsSignService.isProtectedAt(worldId, adj)) {
                    BlockState adjState = level.getBlockState(adj);
                    if (adjState.hasProperty(WallSignBlock.FACING) && adjState.getValue(WallSignBlock.FACING) == dir) {
                        it.remove();
                        break;
                    }
                }
            }
        }
    }
}
