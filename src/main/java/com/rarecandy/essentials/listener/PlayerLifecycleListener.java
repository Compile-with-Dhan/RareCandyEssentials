package com.rarecandy.essentials.listener;

import com.mojang.logging.LogUtils;
import com.rarecandy.essentials.command.InfoCommands;
import com.rarecandy.essentials.command.SpawnCommand;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.customcmd.CustomCommandService;
import com.rarecandy.essentials.discord.DiscordBridgeService;
import com.rarecandy.essentials.service.AfkService;
import com.rarecandy.essentials.service.CommandCooldownService;
import com.rarecandy.essentials.service.DeathAndRespawnService;
import com.rarecandy.essentials.service.EconomyService;
import com.rarecandy.essentials.service.EssentialsSignService;
import com.rarecandy.essentials.service.HomeService;
import com.rarecandy.essentials.service.IgnoreService;
import com.rarecandy.essentials.service.InventoryInspectionService;
import com.rarecandy.essentials.service.JailService;
import com.rarecandy.essentials.service.KitService;
import com.rarecandy.essentials.service.MailService;
import com.rarecandy.essentials.service.MessagingService;
import com.rarecandy.essentials.service.NicknameService;
import com.rarecandy.essentials.service.PlayerUtilityService;
import com.rarecandy.essentials.service.PunishmentService;
import com.rarecandy.essentials.service.RtpService;
import com.rarecandy.essentials.service.StaffChatAndBroadcastService;
import com.rarecandy.essentials.service.TeleportService;
import com.rarecandy.essentials.service.TpaService;
import com.rarecandy.essentials.service.VanishService;
import com.rarecandy.essentials.service.WorkstationAndMiscService;
import com.rarecandy.essentials.service.WorldTimeWeatherService;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.essentials.storage.SpawnService;
import com.rarecandy.essentials.storage.StoredLocation;
import com.rarecandy.essentials.storage.UserRepository;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.scheduler.Scheduler;
import com.rarecandy.rarecandyapi.text.MessageUtil;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.slf4j.Logger;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class PlayerLifecycleListener {

    private static final Logger LOGGER = LogUtils.getLogger();

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        UUID uuid = player.getUUID();
        String name = player.getGameProfile().getName();
        StoredLocation joinLocation = TeleportService.captureLocation(player);
        long nowMs = System.currentTimeMillis();

        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (config.isModuleEnabled("moderation")) {
            Optional<String> banScreen = PunishmentService.checkLoginBan(player, nowMs);
            if (banScreen.isPresent()) {
                player.connection.disconnect(ColorUtils.format(banScreen.get()));
                return;
            }
            PunishmentService.loadMuteOnJoin(uuid, nowMs);
            JailService.loadJailOnJoin(player, nowMs);
            VanishService.loadVanishOnJoin(player);
            InventoryInspectionService.loadCiConfirmOnJoin(uuid);
        }
        Optional<String> linkGateKick = DiscordBridgeService.checkLinkToJoin(player);
        if (linkGateKick.isPresent()) {
            player.connection.disconnect(ColorUtils.format(linkGateKick.get()));
            return;
        }
        DiscordBridgeService.verifyRequiredDiscordRolesAsync(player);
        if (config.isModuleEnabled("homes")) {
            HomeService.loadUserHomesAsync(uuid);
        }
        if (config.isModuleEnabled("kits")) {
            KitService.loadPlayerClaimsAsync(uuid);
        }
        if (config.isModuleEnabled("utility")) {
            PlayerUtilityService.loadPlayerOnJoin(player);
        }
        if (config.isModuleEnabled("economy")) {
            EconomyService.loadPlayerOnJoin(uuid);
        }
        if (config.isModuleEnabled("afk")) {
            AfkService.initPlayer(uuid, joinLocation.worldId(), joinLocation.x(), joinLocation.y(), joinLocation.z(), nowMs);
        }
        if (config.isModuleEnabled("chat")) {
            IgnoreService.loadPlayerAsync(uuid);
            EssentialsDatabase.loadSocialProfileAsync(uuid).thenAccept(profileOpt -> {
                profileOpt.ifPresent(profile -> {
                    NicknameService.applyLoadedProfile(profile);
                    MessagingService.applyLoadedProfile(profile);
                    Scheduler.sync(() -> {
                        if (!player.hasDisconnected()) {
                            player.refreshDisplayName();
                            player.refreshTabListName();
                        }
                    });
                });
            });
        }

        UserRepository.loadOnLoginAsync(uuid, name, joinLocation, nowMs).whenComplete((userData, error) -> {
            if (error != null) {
                LOGGER.error("[RareCandyEssentials] Async login load failed for {} ({}): {}", name, uuid, error.getMessage());
                return;
            }
            Scheduler.sync(() -> {
                if (player.hasDisconnected()) {
                    return;
                }
                EssentialsConfig.ConfigSnapshot activeCfg = EssentialsConfig.get();
                LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();

                if (userData.isFirstJoinSession()) {
                    if (activeCfg.isModuleEnabled("spawn") && activeCfg.teleportToSpawnOnFirstJoin()) {
                        Optional<SpawnService.ResolvedSpawn> spawnOpt = SpawnService.resolveByGroup(activeCfg.firstJoinSpawnGroup());
                        spawnOpt.ifPresent(spawn -> SpawnCommand.teleportToResolvedSpawn(player, spawn));
                    }
                    if (activeCfg.announceFirstJoin() && !(activeCfg.vanishSuppressJoinQuit() && VanishService.isVanished(uuid))) {
                        String welcomeTpl = activeCfg.enableCustomJoinQuitMessages()
                                ? activeCfg.firstJoinMessage()
                                : locale.firstJoinBroadcast();
                        String welcome = LocaleConfig.render(welcomeTpl, Map.of("player", name));
                        MessageUtil.broadcast(welcome);
                    }
                    if (activeCfg.debug()) {
                        LOGGER.info("[RareCandyEssentials] Handled first join for {} ({}).", name, uuid);
                    }
                    if (activeCfg.isModuleEnabled("kits")) {
                        KitService.tryGiveFirstJoinKit(player);
                    }
                } else if (activeCfg.enableCustomJoinQuitMessages()
                        && !(activeCfg.vanishSuppressJoinQuit() && VanishService.isVanished(uuid))) {
                    String displayName = NicknameService.getFormattedDisplayName(uuid, name);
                    String joinMsg = LocaleConfig.render(activeCfg.joinMessage(), Map.of(
                            "player", name,
                            "displayname", displayName
                    ));
                    MessageUtil.broadcast(joinMsg);
                }

                if (activeCfg.isModuleEnabled("info") && activeCfg.showMotdOnJoin()) {
                    InfoCommands.sendMotdToPlayer(player);
                }

                MailService.notifyUnreadOnJoin(player);
                DiscordBridgeService.relayJoin(player, userData.isFirstJoinSession());
            });
        });
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        UUID uuid = player.getUUID();
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (config.enableCustomJoinQuitMessages()
                && !(config.vanishSuppressJoinQuit() && VanishService.isVanished(uuid))) {
            String name = player.getGameProfile().getName();
            String displayName = NicknameService.getFormattedDisplayName(uuid, name);
            String quitMsg = LocaleConfig.render(config.quitMessage(), Map.of(
                    "player", name,
                    "displayname", displayName
            ));
            MessageUtil.broadcast(quitMsg);
        }
        StoredLocation logoutLoc = TeleportService.captureLocation(player);
        UserRepository.recordQuit(uuid, logoutLoc, System.currentTimeMillis());
        DiscordBridgeService.relayQuit(player);
        HomeService.unloadPlayer(uuid);
        TpaService.cleanupPlayer(uuid);
        TeleportService.cleanupPlayer(uuid);
        RtpService.cleanupPlayer(uuid);
        InventoryInspectionService.unloadPlayer(uuid);
        IgnoreService.unloadPlayer(uuid);
        MessagingService.unloadPlayer(uuid);
        NicknameService.unloadPlayer(uuid);
        AfkService.unloadPlayer(uuid);
        PunishmentService.unloadPlayer(uuid);
        JailService.unloadPlayer(uuid);
        VanishService.unloadPlayer(uuid);
        KitService.unloadPlayer(uuid);
        CustomCommandService.unloadPlayer(uuid);
        PlayerUtilityService.unloadPlayer(uuid);
        WorkstationAndMiscService.unloadPlayer(uuid);
        WorldTimeWeatherService.unloadPlayer(uuid);
        DeathAndRespawnService.unloadPlayer(uuid);
        EconomyService.unloadPlayer(uuid);
        EssentialsSignService.unloadPlayer(uuid);
        MailService.unloadPlayer(uuid);
        CommandCooldownService.unloadPlayer(uuid);
        StaffChatAndBroadcastService.unloadPlayer(uuid);
    }

    @SubscribeEvent
    public void onPlayerDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("teleport") || !config.saveBackOnDeath()) {
            return;
        }
        StoredLocation deathLoc = TeleportService.captureLocation(player);
        TeleportService.recordBackLocation(player.getUUID(), deathLoc, TeleportService.BackReason.DEATH);
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        CommandHelper.sendSuccess(player.createCommandSourceStack(), LocaleConfig.withPrefix(locale, locale.backDeathSaved()));
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        if (!config.isModuleEnabled("spawn") || !config.respawnAtSpawn()) {
            return;
        }
        boolean hasBedOrAnchor = player.getRespawnPosition() != null;
        if (!DeathAndRespawnService.shouldTeleportToSpawn(config.respawnPriority(), hasBedOrAnchor, event.isEndConquered())) {
            return;
        }
        Optional<SpawnService.ResolvedSpawn> spawnOpt = SpawnService.resolveSpawn(player, null);
        if (spawnOpt.isEmpty()) {
            return;
        }
        SpawnService.ResolvedSpawn resolved = spawnOpt.get();
        Scheduler.sync(() -> {
            if (!player.hasDisconnected()) {
                SpawnCommand.teleportToResolvedSpawn(player, resolved);
            }
        });
    }
}
