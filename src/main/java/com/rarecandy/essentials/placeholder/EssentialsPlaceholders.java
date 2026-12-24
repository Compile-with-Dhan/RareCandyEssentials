package com.rarecandy.essentials.placeholder;

import com.rarecandy.essentials.discord.DiscordBridgeService;
import com.rarecandy.essentials.service.AfkService;
import com.rarecandy.essentials.service.EconomyService;
import com.rarecandy.essentials.service.HomeService;
import com.rarecandy.essentials.service.JailService;
import com.rarecandy.essentials.service.MailService;
import com.rarecandy.essentials.service.NicknameService;
import com.rarecandy.essentials.service.PlayerUtilityService;
import com.rarecandy.essentials.service.PunishmentService;
import com.rarecandy.essentials.service.VanishService;
import com.rarecandy.essentials.service.WarpService;
import com.rarecandy.essentials.storage.UserData;
import com.rarecandy.essentials.storage.UserRepository;
import com.rarecandy.rarecandyapi.placeholder.PlaceholderRegistry;
import com.rarecandy.rarecandyapi.util.ColorUtils;
import com.rarecandy.rarecandyapi.util.TimeUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public final class EssentialsPlaceholders {

    public static final String PREFIX = "ess";

    private EssentialsPlaceholders() {
    }

    public static void register() {
        PlaceholderRegistry.register(PREFIX, EssentialsPlaceholders::resolve);
    }

    public static String resolve(ServerPlayer player, String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return null;
        }
        String key = rawKey.trim().toLowerCase(Locale.ROOT);
        if ("warps_count".equals(key)) {
            return String.valueOf(WarpService.size());
        }
        if ("online_visible".equals(key)) {
            MinecraftServer server = player != null ? player.getServer() : ServerLifecycleHooks.getCurrentServer();
            if (server == null) {
                return "0";
            }
            int count = 0;
            for (ServerPlayer online : server.getPlayerList().getPlayers()) {
                if (!VanishService.isVanished(online.getUUID())) {
                    count++;
                }
            }
            return String.valueOf(count);
        }
        if (player == null) {
            return isKnownPlayerKey(key) ? "" : null;
        }

        UUID uuid = player.getUUID();
        String realName = player.getGameProfile().getName();
        long now = System.currentTimeMillis();

        return switch (key) {
            case "nick" -> NicknameService.getFormattedDisplayName(uuid, realName);
            case "nick_stripped" -> ColorUtils.stripColors(NicknameService.getFormattedDisplayName(uuid, realName));
            case "realname" -> realName;
            case "homes_used" -> String.valueOf(HomeService.getHomes(uuid).size());
            case "homes_max" -> {
                int max = HomeService.resolveMaxHomes(player);
                yield max == Integer.MAX_VALUE ? "Unlimited" : String.valueOf(max);
            }
            case "afk" -> String.valueOf(AfkService.isAfk(uuid));
            case "afk_tag" -> AfkService.isAfk(uuid) ? "[AFK]" : "";
            case "vanished" -> String.valueOf(VanishService.isVanished(uuid));
            case "playtime" -> {
                Optional<UserData> user = UserRepository.getCached(uuid);
                long ms = user.map(u -> u.computeTotalPlaytimeMs(now)).orElse(0L);
                yield TimeUtil.formatCompact(ms);
            }
            case "playtime_hours" -> {
                Optional<UserData> user = UserRepository.getCached(uuid);
                long ms = user.map(u -> u.computeTotalPlaytimeMs(now)).orElse(0L);
                yield String.valueOf(ms / 3_600_000L);
            }
            case "mail_unread" -> String.valueOf(MailService.getCachedUnreadCount(uuid));
            case "bal" -> {
                BigDecimal bal = EconomyService.getBalance(uuid, null);
                yield bal.stripTrailingZeros().toPlainString();
            }
            case "bal_formatted" -> EconomyService.format(null, EconomyService.getBalance(uuid, null));
            case "world" -> player.serverLevel().dimension().location().getPath();
            case "jail" -> JailService.getActiveJail(uuid).map(JailService.ActiveJail::jailName).orElse("none");
            case "muted" -> String.valueOf(PunishmentService.getActiveMute(uuid, now).isPresent());
            case "god" -> String.valueOf(PlayerUtilityService.isGodMode(uuid));
            case "fly" -> String.valueOf(PlayerUtilityService.getOrCreate(uuid).isFlyEnabled());
            case "discord_linked" -> String.valueOf(DiscordBridgeService.isLinked(uuid));
            default -> null;
        };
    }

    public static boolean isKnownPlayerKey(String key) {
        return switch (key) {
            case "nick", "nick_stripped", "realname", "homes_used", "homes_max",
                 "afk", "afk_tag", "vanished", "playtime", "playtime_hours",
                 "mail_unread", "bal", "bal_formatted", "world", "jail",
                 "muted", "god", "fly", "discord_linked" -> true;
            default -> false;
        };
    }
}
