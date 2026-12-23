package com.rarecandy.essentials.service;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.essentials.storage.EssentialsDatabase;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.text.MessageUtil;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class MessagingService {

    public enum BlockReason {
        NONE,
        SELF,
        TARGET_TOGGLED,
        IGNORED
    }

    private static final ConcurrentHashMap<UUID, UUID> LAST_REPLY = new ConcurrentHashMap<>();
    private static final Set<UUID> MSG_TOGGLED = ConcurrentHashMap.newKeySet();
    private static final Set<UUID> SOCIAL_SPY = ConcurrentHashMap.newKeySet();

    private MessagingService() {
    }

    public static BlockReason evaluateSend(
            UUID senderId,
            UUID targetId,
            boolean targetMsgToggled,
            boolean senderBypassToggle,
            boolean targetIgnoresSender,
            boolean senderIgnoreExempt
    ) {
        if (senderId != null && senderId.equals(targetId)) {
            return BlockReason.SELF;
        }
        if (targetMsgToggled && !senderBypassToggle) {
            return BlockReason.TARGET_TOGGLED;
        }
        if (targetIgnoresSender && !senderIgnoreExempt) {
            return BlockReason.IGNORED;
        }
        return BlockReason.NONE;
    }

    public static boolean shouldReceiveSocialSpy(
            UUID viewerId,
            boolean viewerSpyEnabled,
            boolean viewerHasPerm,
            UUID senderId,
            UUID targetId
    ) {
        if (viewerId == null || !viewerSpyEnabled || !viewerHasPerm) {
            return false;
        }
        if (viewerId.equals(senderId) || viewerId.equals(targetId)) {
            return false;
        }
        return true;
    }

    public static void applyLoadedProfile(EssentialsDatabase.SocialProfile profile) {
        if (profile == null || profile.uuid() == null) {
            return;
        }
        if (profile.msgToggle()) {
            MSG_TOGGLED.add(profile.uuid());
        } else {
            MSG_TOGGLED.remove(profile.uuid());
        }
        if (profile.socialSpy()) {
            SOCIAL_SPY.add(profile.uuid());
        } else {
            SOCIAL_SPY.remove(profile.uuid());
        }
    }

    public static void persistSocialProfile(UUID uuid) {
        if (uuid == null) {
            return;
        }
        EssentialsDatabase.SocialProfile profile = new EssentialsDatabase.SocialProfile(
                uuid,
                NicknameService.getNickname(uuid).orElse(null),
                isMsgToggled(uuid),
                isSocialSpyEnabled(uuid),
                System.currentTimeMillis()
        );
        EssentialsDatabase.saveSocialProfileAsync(profile);
    }

    public static boolean toggleMsg(UUID uuid) {
        if (uuid == null) {
            return false;
        }
        boolean enabled;
        if (MSG_TOGGLED.remove(uuid)) {
            enabled = false;
        } else {
            MSG_TOGGLED.add(uuid);
            enabled = true;
        }
        persistSocialProfile(uuid);
        return enabled;
    }

    public static boolean isMsgToggled(UUID uuid) {
        return uuid != null && MSG_TOGGLED.contains(uuid);
    }

    public static boolean toggleSocialSpy(UUID uuid) {
        if (uuid == null) {
            return false;
        }
        boolean enabled;
        if (SOCIAL_SPY.remove(uuid)) {
            enabled = false;
        } else {
            SOCIAL_SPY.add(uuid);
            enabled = true;
        }
        persistSocialProfile(uuid);
        return enabled;
    }

    public static boolean isSocialSpyEnabled(UUID uuid) {
        return uuid != null && SOCIAL_SPY.contains(uuid);
    }

    public static void setReplyPartner(UUID a, UUID b) {
        if (a != null && b != null) {
            LAST_REPLY.put(a, b);
            LAST_REPLY.put(b, a);
        }
    }

    public static Optional<UUID> getReplyPartner(UUID uuid) {
        return uuid == null ? Optional.empty() : Optional.ofNullable(LAST_REPLY.get(uuid));
    }

    public static void setLocalMsgToggle(UUID uuid, boolean blocked) {
        if (uuid == null) {
            return;
        }
        if (blocked) {
            MSG_TOGGLED.add(uuid);
        } else {
            MSG_TOGGLED.remove(uuid);
        }
    }

    public static void setLocalSocialSpy(UUID uuid, boolean enabled) {
        if (uuid == null) {
            return;
        }
        if (enabled) {
            SOCIAL_SPY.add(uuid);
        } else {
            SOCIAL_SPY.remove(uuid);
        }
    }

    public static int sendPrivateMessage(CommandSourceStack senderSource, ServerPlayer target, String rawMessage) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        ServerPlayer senderPlayer = senderSource.getEntity() instanceof ServerPlayer sp ? sp : null;
        UUID senderId = senderPlayer != null ? senderPlayer.getUUID() : null;
        String senderName = senderPlayer != null ? senderPlayer.getGameProfile().getName() : "Console";
        String targetName = target.getGameProfile().getName();

        boolean bypassToggle = senderPlayer == null || EssentialsPermissions.hasBypass(senderPlayer, EssentialsPermissions.MSGTOGGLE_BYPASS);
        boolean ignoreExempt = senderPlayer == null || EssentialsPermissions.hasBypass(senderPlayer, EssentialsPermissions.IGNORE_EXEMPT);
        boolean ignored = senderId != null && IgnoreService.isIgnoring(target.getUUID(), senderId);

        BlockReason reason = evaluateSend(
                senderId,
                target.getUUID(),
                isMsgToggled(target.getUUID()),
                bypassToggle,
                ignored,
                ignoreExempt
        );
        if (reason == BlockReason.SELF) {
            CommandHelper.sendError(senderSource, LocaleConfig.withPrefix(locale, locale.msgSelf()));
            return 0;
        }
        if (reason == BlockReason.TARGET_TOGGLED) {
            CommandHelper.sendError(senderSource, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.msgTargetToggled(), Map.of("player", targetName))));
            return 0;
        }
        if (reason == BlockReason.IGNORED) {
            CommandHelper.sendError(senderSource, LocaleConfig.withPrefix(locale,
                    LocaleConfig.render(locale.ignoreBlocked(), Map.of("player", targetName))));
            return 0;
        }

        boolean allowColor = senderPlayer == null || EssentialsPermissions.hasBypass(senderPlayer, EssentialsPermissions.MSG_COLOR);
        String renderedBody = allowColor ? rawMessage : ColorUtils.stripColors(rawMessage);

        String sentLine = LocaleConfig.render(locale.msgSent(), Map.of(
                "target", targetName,
                "message", renderedBody
        ));
        String recvLine = LocaleConfig.render(locale.msgReceived(), Map.of(
                "sender", senderName,
                "message", renderedBody
        ));

        CommandHelper.sendSuccess(senderSource, sentLine);
        MessageUtil.send(target, recvLine);

        if (senderId != null) {
            setReplyPartner(senderId, target.getUUID());
        }

        MinecraftServer server = senderSource.getServer();
        if (server != null) {
            String spyLine = LocaleConfig.render(locale.socialSpyFormat(), Map.of(
                    "prefix", EssentialsConfig.get().socialSpyPrefix(),
                    "sender", senderName,
                    "target", targetName,
                    "message", ColorUtils.stripColors(rawMessage)
            ));
            for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
                boolean hasPerm = EssentialsPermissions.has(viewer, EssentialsPermissions.CMD_SOCIALSPY);
                if (shouldReceiveSocialSpy(viewer.getUUID(), isSocialSpyEnabled(viewer.getUUID()), hasPerm, senderId, target.getUUID())) {
                    MessageUtil.send(viewer, spyLine);
                }
            }
        }
        return 1;
    }

    public static void unloadPlayer(UUID uuid) {
        if (uuid == null) {
            return;
        }
        LAST_REPLY.remove(uuid);
        LAST_REPLY.values().removeIf(uuid::equals);
        MSG_TOGGLED.remove(uuid);
        SOCIAL_SPY.remove(uuid);
    }

    public static void clearAll() {
        LAST_REPLY.clear();
        MSG_TOGGLED.clear();
        SOCIAL_SPY.clear();
    }
}
