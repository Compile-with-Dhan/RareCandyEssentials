package com.rarecandy.essentials.permission;

import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.rarecandyapi.permission.PermissionHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

public final class EssentialsPermissions {

    public static final int OP_PLAYER = 0;
    public static final int OP_ADMIN = 2;

    public static final String ADMIN = "rarecandyessentials.admin";
    public static final String CMD_SPAWN = "rarecandyessentials.command.spawn";
    public static final String CMD_SPAWN_OTHERS = "rarecandyessentials.command.spawn.others";
    public static final String CMD_SETSPAWN = "rarecandyessentials.command.setspawn";
    public static final String CMD_MOTD = "rarecandyessentials.command.motd";
    public static final String CMD_RULES = "rarecandyessentials.command.rules";
    public static final String CMD_INFO = "rarecandyessentials.command.info";
    public static final String CMD_HELP = "rarecandyessentials.command.help";
    public static final String CMD_RELOAD = "rarecandyessentials.command.reload";
    public static final String CMD_MODULE = "rarecandyessentials.command.module";
    public static final String CMD_DEBUG = "rarecandyessentials.command.debug";

    public static final String CMD_BACK = "rarecandyessentials.command.back";
    public static final String CMD_TPA = "rarecandyessentials.command.tpa";
    public static final String CMD_TPAHERE = "rarecandyessentials.command.tpahere";
    public static final String CMD_TPACCEPT = "rarecandyessentials.command.tpaccept";
    public static final String CMD_TPDENY = "rarecandyessentials.command.tpdeny";
    public static final String CMD_TPCANCEL = "rarecandyessentials.command.tpcancel";
    public static final String CMD_TPTOGGLE = "rarecandyessentials.command.tptoggle";
    public static final String CMD_TPAUTO = "rarecandyessentials.command.tpauto";

    public static final String CMD_TP = "rarecandyessentials.command.tp";
    public static final String CMD_TPO = "rarecandyessentials.command.tpo";
    public static final String CMD_TPHERE = "rarecandyessentials.command.tphere";
    public static final String CMD_TPOHERE = "rarecandyessentials.command.tpohere";
    public static final String CMD_TPPOS = "rarecandyessentials.command.tppos";
    public static final String CMD_TPALL = "rarecandyessentials.command.tpall";

    public static final String CMD_SETHOME = "rarecandyessentials.command.sethome";
    public static final String CMD_HOME = "rarecandyessentials.command.home";
    public static final String CMD_DELHOME = "rarecandyessentials.command.delhome";
    public static final String CMD_HOMES = "rarecandyessentials.command.homes";
    public static final String HOME_OTHERS = "rarecandyessentials.home.others";
    public static final String DELHOME_OTHERS = "rarecandyessentials.delhome.others";
    public static final String HOMES_OTHERS = "rarecandyessentials.homes.others";
    public static final String HOME_UNLIMITED = "rarecandyessentials.sethome.multiple.unlimited";
    public static final String HOME_MULTIPLE_PREFIX = "rarecandyessentials.sethome.multiple.";

    public static final String CMD_WARP = "rarecandyessentials.command.warp";
    public static final String CMD_WARPS = "rarecandyessentials.command.warps";
    public static final String CMD_SETWARP = "rarecandyessentials.command.setwarp";
    public static final String CMD_DELWARP = "rarecandyessentials.command.delwarp";
    public static final String CMD_WARP_OTHERS = "rarecandyessentials.command.warp.others";
    public static final String WARP_WILDCARD = "rarecandyessentials.warps.*";
    public static final String WARP_NODE_PREFIX = "rarecandyessentials.warps.";

    public static final String CMD_TOP = "rarecandyessentials.command.top";
    public static final String CMD_JUMP = "rarecandyessentials.command.jump";
    public static final String CMD_THRU = "rarecandyessentials.command.thru";
    public static final String CMD_ASCEND = "rarecandyessentials.command.ascend";
    public static final String CMD_DESCEND = "rarecandyessentials.command.descend";

    public static final String BYPASS_WARMUP = "rarecandyessentials.teleport.warmup.bypass";
    public static final String BYPASS_COOLDOWN = "rarecandyessentials.teleport.cooldown.bypass";
    public static final String BYPASS_INBATTLE = "rarecandyessentials.teleport.inbattle.bypass";

    public static final String CMD_MSG = "rarecandyessentials.command.msg";
    public static final String CMD_REPLY = "rarecandyessentials.command.reply";
    public static final String CMD_MSGTOGGLE = "rarecandyessentials.command.msgtoggle";
    public static final String CMD_IGNORE = "rarecandyessentials.command.ignore";
    public static final String CMD_AFK = "rarecandyessentials.command.afk";
    public static final String CMD_MAIL = "rarecandyessentials.command.mail";
    public static final String CMD_LIST = "rarecandyessentials.command.list";
    public static final String CMD_PING = "rarecandyessentials.command.ping";
    public static final String CMD_SUICIDE = "rarecandyessentials.command.suicide";
    public static final String CMD_HELPOP = "rarecandyessentials.command.helpop";
    public static final String CMD_ME = "rarecandyessentials.command.me";

    public static final String CMD_SOCIALSPY = "rarecandyessentials.socialspy";
    public static final String CMD_NICK = "rarecandyessentials.command.nick";
    public static final String CMD_NICK_OTHERS = "rarecandyessentials.nick.others";
    public static final String CMD_REALNAME = "rarecandyessentials.command.realname";
    public static final String CMD_BROADCAST = "rarecandyessentials.command.broadcast";
    public static final String CMD_BROADCASTWORLD = "rarecandyessentials.command.broadcastworld";
    public static final String CMD_SEEN = "rarecandyessentials.command.seen";
    public static final String SEEN_EXTRA = "rarecandyessentials.seen.extra";
    public static final String CMD_WHOIS = "rarecandyessentials.command.whois";
    public static final String CMD_NEAR = "rarecandyessentials.command.near";
    public static final String CMD_PING_OTHERS = "rarecandyessentials.command.ping.others";
    public static final String CMD_MAIL_SENDALL = "rarecandyessentials.mail.sendall";
    public static final String HELPOP_RECEIVE = "rarecandyessentials.helpop.receive";

    public static final String MSG_COLOR = "rarecandyessentials.msg.color";
    public static final String MSGTOGGLE_BYPASS = "rarecandyessentials.msgtoggle.bypass";
    public static final String IGNORE_EXEMPT = "rarecandyessentials.ignore.exempt";
    public static final String NICK_COLOR = "rarecandyessentials.nick.color";
    public static final String NICK_RGB = "rarecandyessentials.nick.rgb";
    public static final String NICK_HEX = "rarecandyessentials.nick.hex";
    public static final String NICK_FORMAT = "rarecandyessentials.nick.format";
    public static final String NICK_IMPERSONATE = "rarecandyessentials.nick.impersonate";
    public static final String AFK_KICKEXEMPT = "rarecandyessentials.afk.kickexempt";
    public static final String CHAT_COLOR = "rarecandyessentials.chat.color";

    public static final String CMD_BAN = "rarecandyessentials.command.ban";
    public static final String CMD_TEMPBAN = "rarecandyessentials.command.tempban";
    public static final String CMD_UNBAN = "rarecandyessentials.command.unban";
    public static final String CMD_BANIP = "rarecandyessentials.command.banip";
    public static final String CMD_UNBANIP = "rarecandyessentials.command.unbanip";
    public static final String CMD_KICK = "rarecandyessentials.command.kick";
    public static final String CMD_KICKALL = "rarecandyessentials.command.kickall";
    public static final String CMD_MUTE = "rarecandyessentials.command.mute";
    public static final String CMD_UNMUTE = "rarecandyessentials.command.unmute";
    public static final String CMD_HISTORY = "rarecandyessentials.command.history";
    public static final String CMD_SETJAIL = "rarecandyessentials.command.setjail";
    public static final String CMD_DELJAIL = "rarecandyessentials.command.deljail";
    public static final String CMD_JAILS = "rarecandyessentials.command.jails";
    public static final String CMD_JAIL = "rarecandyessentials.command.jail";
    public static final String CMD_UNJAIL = "rarecandyessentials.command.unjail";
    public static final String CMD_VANISH = "rarecandyessentials.command.vanish";
    public static final String CMD_VANISH_OTHERS = "rarecandyessentials.command.vanish.others";
    public static final String VANISH_SEE = "rarecandyessentials.vanish.see";
    public static final String CMD_INVSEE = "rarecandyessentials.command.invsee";
    public static final String INVSEE_MODIFY = "rarecandyessentials.invsee.modify";
    public static final String CMD_ENDERCHEST = "rarecandyessentials.command.enderchest";
    public static final String ENDERCHEST_OTHERS = "rarecandyessentials.enderchest.others";
    public static final String ENDERCHEST_MODIFY_OTHERS = "rarecandyessentials.enderchest.modify.others";
    public static final String CMD_CLEAR = "rarecandyessentials.command.clearinventory";
    public static final String CLEAR_OTHERS = "rarecandyessentials.clearinventory.others";
    public static final String CLEAR_EXEMPT = "rarecandyessentials.clearinventory.exempt";
    public static final String CMD_SUDO = "rarecandyessentials.command.sudo";
    public static final String BAN_EXEMPT = "rarecandyessentials.ban.exempt";
    public static final String KICK_EXEMPT = "rarecandyessentials.kick.exempt";
    public static final String MUTE_EXEMPT = "rarecandyessentials.mute.exempt";
    public static final String JAIL_EXEMPT = "rarecandyessentials.jail.exempt";
    public static final String SUDO_EXEMPT = "rarecandyessentials.sudo.exempt";

    public static final String CMD_KIT = "rarecandyessentials.kit";
    public static final String CMD_KITS = "rarecandyessentials.kits";
    public static final String CMD_KIT_OTHERS = "rarecandyessentials.kit.others";
    public static final String CMD_CREATEKIT = "rarecandyessentials.command.createkit";
    public static final String CMD_DELKIT = "rarecandyessentials.command.delkit";
    public static final String KIT_ADMIN = "rarecandyessentials.kit.admin";
    public static final String KIT_SINGLE_NODE_PREFIX = "rarecandyessentials.kit.";
    public static final String KIT_COOLDOWN_BYPASS_NEW = "rarecandyessentials.kit.cooldown.bypass";
    public static final String KIT_COST_BYPASS = "rarecandyessentials.kit.cost.bypass";
    public static final String KITS_WILDCARD = "rarecandyessentials.kits.*";
    public static final String KIT_NODE_PREFIX = "rarecandyessentials.kits.";
    public static final String KIT_BYPASS = "rarecandyessentials.kits.bypass";
    public static final String KIT_COOLDOWN_BYPASS = "rarecandyessentials.kits.cooldown.bypass";
    public static final String CUSTOM_NODE_PREFIX = "rarecandyessentials.custom.";
    public static final String CUSTOM_COOLDOWN_BYPASS = "rarecandyessentials.custom.cooldown.bypass";
    public static final String CUSTOM_COST_BYPASS = "rarecandyessentials.custom.cost.bypass";

    public static final String CMD_COMPASS = "rarecandyessentials.compass";
    public static final String CMD_DEPTH = "rarecandyessentials.depth";
    public static final String CMD_GETPOS = "rarecandyessentials.getpos";
    public static final String CMD_DISPOSAL = "rarecandyessentials.disposal";
    public static final String CMD_RECIPE = "rarecandyessentials.recipe";
    public static final String CMD_HAT = "rarecandyessentials.hat";
    public static final String CMD_CONDENSE = "rarecandyessentials.condense";
    public static final String CMD_WORKBENCH = "rarecandyessentials.workbench";

    public static final String CMD_ANVIL = "rarecandyessentials.anvil";
    public static final String CMD_CARTOGRAPHY = "rarecandyessentials.cartography";
    public static final String CMD_GRINDSTONE = "rarecandyessentials.grindstone";
    public static final String CMD_LOOM = "rarecandyessentials.loom";
    public static final String CMD_SMITHING = "rarecandyessentials.smithingtable";
    public static final String CMD_STONECUTTER = "rarecandyessentials.stonecutter";

    public static final String CMD_HEAL = "rarecandyessentials.command.heal";
    public static final String CMD_HEAL_OTHERS = "rarecandyessentials.command.heal.others";
    public static final String CMD_FEED = "rarecandyessentials.command.feed";
    public static final String CMD_FEED_OTHERS = "rarecandyessentials.command.feed.others";
    public static final String CMD_FLY = "rarecandyessentials.command.fly";
    public static final String CMD_FLY_OTHERS = "rarecandyessentials.command.fly.others";
    public static final String CMD_SPEED = "rarecandyessentials.command.speed";
    public static final String CMD_GOD = "rarecandyessentials.command.god";
    public static final String CMD_GOD_OTHERS = "rarecandyessentials.command.god.others";
    public static final String CMD_GAMEMODE = "rarecandyessentials.command.gamemode";
    public static final String CMD_EXT = "rarecandyessentials.command.ext";
    public static final String CMD_BURN = "rarecandyessentials.command.burn";
    public static final String CMD_EXP = "rarecandyessentials.command.exp";
    public static final String CMD_REST = "rarecandyessentials.command.rest";
    public static final String CMD_REPAIR = "rarecandyessentials.command.repair";
    public static final String CMD_RENAME = "rarecandyessentials.command.rename";
    public static final String RENAME_COLOR = "rarecandyessentials.rename.color";
    public static final String RENAME_RGB = "rarecandyessentials.rename.rgb";
    public static final String RENAME_FORMAT = "rarecandyessentials.rename.format";
    public static final String CMD_LORE = "rarecandyessentials.command.lore";
    public static final String CMD_ENCHANT = "rarecandyessentials.command.enchant";
    public static final String ENCHANT_UNSAFE = "rarecandyessentials.enchant.unsafe";
    public static final String CMD_GIVE = "rarecandyessentials.command.give";
    public static final String CMD_ITEM = "rarecandyessentials.command.item";
    public static final String CMD_MORE = "rarecandyessentials.command.more";
    public static final String CMD_SKULL = "rarecandyessentials.command.skull";
    public static final String CMD_BOOK = "rarecandyessentials.command.book";
    public static final String BOOK_OTHERS = "rarecandyessentials.book.others";
    public static final String CMD_BREAK = "rarecandyessentials.command.break";
    public static final String BREAK_BEDROCK = "rarecandyessentials.break.bedrock";
    public static final String CMD_POWERTOOL = "rarecandyessentials.command.powertool";
    public static final String CMD_UNLIMITED = "rarecandyessentials.command.unlimited";
    public static final String BYPASS_HEAL_COOLDOWN = "rarecandyessentials.heal.cooldown.bypass";
    public static final String BYPASS_FEED_COOLDOWN = "rarecandyessentials.feed.cooldown.bypass";
    public static final String BYPASS_REPAIR_COOLDOWN = "rarecandyessentials.repair.cooldown.bypass";

    public static final String CMD_ITEMDB = "rarecandyessentials.itemdb";
    public static final String CMD_TIME = "rarecandyessentials.command.time";
    public static final String CMD_WEATHER = "rarecandyessentials.command.weather";
    public static final String CMD_PTIME = "rarecandyessentials.command.ptime";
    public static final String CMD_PTIME_OTHERS = "rarecandyessentials.command.ptime.others";
    public static final String CMD_PWEATHER = "rarecandyessentials.command.pweather";
    public static final String CMD_PWEATHER_OTHERS = "rarecandyessentials.command.pweather.others";
    public static final String CMD_KILL = "rarecandyessentials.command.kill";
    public static final String KILL_EXEMPT = "rarecandyessentials.kill.exempt";
    public static final String CMD_KILLALL = "rarecandyessentials.command.killall";
    public static final String KILLALL_PIXELMON = "rarecandyessentials.killall.pixelmon";
    public static final String CMD_BUTCHER = "rarecandyessentials.command.butcher";
    public static final String CMD_REMOVE = "rarecandyessentials.command.remove";
    public static final String CMD_SPAWNMOB = "rarecandyessentials.command.spawnmob";
    public static final String CMD_LIGHTNING = "rarecandyessentials.command.lightning";
    public static final String CMD_FIREBALL = "rarecandyessentials.command.fireball";
    public static final String CMD_NUKE = "rarecandyessentials.command.nuke";
    public static final String CMD_ANTIOCH = "rarecandyessentials.command.antioch";
    public static final String CMD_KITTYCANNON = "rarecandyessentials.command.kittycannon";
    public static final String CMD_BEEZOOKA = "rarecandyessentials.command.beezooka";
    public static final String CMD_SPAWNER = "rarecandyessentials.command.spawner";
    public static final String CMD_TREE = "rarecandyessentials.command.tree";
    public static final String CMD_ICE = "rarecandyessentials.command.ice";
    public static final String CMD_SNOW = "rarecandyessentials.command.snow";
    public static final String CMD_GC = "rarecandyessentials.command.gc";
    public static final String CMD_WORLD = "rarecandyessentials.world";
    public static final String CMD_WORLD_OTHERS = "rarecandyessentials.world.others";
    public static final String CMD_WORLDS = "rarecandyessentials.worlds";
    public static final String KEEPINV = "rarecandyessentials.keepinv";
    public static final String KEEPXP = "rarecandyessentials.keepxp";

    public static final String CMD_BALANCE = "rarecandyessentials.balance";
    public static final String CMD_BALANCE_OTHERS = "rarecandyessentials.balance.others";
    public static final String CMD_BALANCETOP = "rarecandyessentials.balancetop";
    public static final String CMD_PAY = "rarecandyessentials.pay";
    public static final String CMD_PAYTOGGLE = "rarecandyessentials.paytoggle";
    public static final String PAYTOGGLE_BYPASS = "rarecandyessentials.paytoggle.bypass";
    public static final String CMD_PAYCONFIRMTOGGLE = "rarecandyessentials.payconfirmtoggle";
    public static final String CMD_WORTH = "rarecandyessentials.worth";
    public static final String CMD_SETWORTH = "rarecandyessentials.command.setworth";
    public static final String CMD_SELL = "rarecandyessentials.sell";
    public static final String CMD_SELLGUI = "rarecandyessentials.sellgui";
    public static final String COMMANDCOST_BYPASS = "rarecandyessentials.commandcost.bypass";
    public static final String SIGN_CREATE_PREFIX = "rarecandyessentials.signs.create.";
    public static final String SIGN_USE_PREFIX = "rarecandyessentials.signs.use.";
    public static final String SIGN_BREAK_PREFIX = "rarecandyessentials.signs.break.";

    public static final String CMD_STAFFCHAT = "rarecandyessentials.staffchat";
    public static final String CHAT_SHOUT = "rarecandyessentials.chat.shout";
    public static final String CMD_PLAYTIME = "rarecandyessentials.playtime";
    public static final String CMD_PLAYTIME_OTHERS = "rarecandyessentials.playtime.others";
    public static final String CMD_TPOFFLINE = "rarecandyessentials.command.tpoffline";
    public static final String CMD_TPAALL = "rarecandyessentials.command.tpaall";
    public static final String CMD_EDITSIGN = "rarecandyessentials.command.editsign";
    public static final String CMD_NIGHTVISION = "rarecandyessentials.command.nightvision";
    public static final String COMMANDCOOLDOWN_BYPASS = "rarecandyessentials.commandcooldown.bypass";
    public static final String COMMANDCOOLDOWN_BYPASS_PREFIX = "rarecandyessentials.commandcooldown.bypass.";

    public static final String CMD_DISCORD = "rarecandyessentials.command.discord";
    public static final String CMD_DISCORD_LINK = "rarecandyessentials.discord.link";
    public static final String CMD_DISCORD_ADMIN = "rarecandyessentials.command.discord.admin";

    public static final String CMD_RTP = "rarecandyessentials.rtp";
    public static final String RTP_ANYWORLD = "rarecandyessentials.rtp.anyworld";
    public static final String RTP_COOLDOWN_BYPASS = "rarecandyessentials.rtp.cooldown.bypass";
    public static final String CMD_SET_TPR = "rarecandyessentials.settpr";
    public static final String CMD_RENAMEHOME = "rarecandyessentials.renamehome";
    public static final String CMD_HOME_BED = "rarecandyessentials.home.bed";
    public static final String BACK_ON_TELEPORT = "rarecandyessentials.back.onteleport";
    public static final String BACK_ON_DEATH = "rarecandyessentials.back.ondeath";
    public static final String CMD_CI_CONFIRM_TOGGLE = "rarecandyessentials.clearinventoryconfirmtoggle";
    public static final String CMD_STAFFGUI = "rarecandyessentials.staffgui";
    public static final String DISCORD_BROADCAST = "rarecandyessentials.discord.broadcast";
    public static final String DISCORD_RESYNC = "rarecandyessentials.discord.resync";
    public static final String DISCORD_LINK_BYPASS = "rarecandyessentials.discord.linkbypass";
    public static final String SETHOME_UNSAFE = "rarecandyessentials.sethome.unsafe";
    public static final String HOME_UNSAFE = "rarecandyessentials.home.unsafe";
    public static final String CMD_TPOFF = "rarecandyessentials.tpoff";
    public static final String CMD_TELL = "rarecandyessentials.tell";
    public static final String CMD_SAY = "rarecandyessentials.say";

    private static final Map<String, Integer> FALLBACK_LEVELS = Map.ofEntries(
            Map.entry(CMD_SPAWN, OP_PLAYER),
            Map.entry(CMD_MOTD, OP_PLAYER),
            Map.entry(CMD_RULES, OP_PLAYER),
            Map.entry(CMD_INFO, OP_PLAYER),
            Map.entry(CMD_HELP, OP_PLAYER),
            Map.entry(CMD_BACK, OP_PLAYER),
            Map.entry(CMD_TPA, OP_PLAYER),
            Map.entry(CMD_TPAHERE, OP_PLAYER),
            Map.entry(CMD_TPACCEPT, OP_PLAYER),
            Map.entry(CMD_TPDENY, OP_PLAYER),
            Map.entry(CMD_TPCANCEL, OP_PLAYER),
            Map.entry(CMD_TPTOGGLE, OP_PLAYER),
            Map.entry(CMD_TPAUTO, OP_PLAYER),
            Map.entry(CMD_SETHOME, OP_PLAYER),
            Map.entry(CMD_HOME, OP_PLAYER),
            Map.entry(CMD_DELHOME, OP_PLAYER),
            Map.entry(CMD_HOMES, OP_PLAYER),
            Map.entry(CMD_WARP, OP_PLAYER),
            Map.entry(CMD_WARPS, OP_PLAYER),
            Map.entry(CMD_MSG, OP_PLAYER),
            Map.entry(CMD_REPLY, OP_PLAYER),
            Map.entry(CMD_MSGTOGGLE, OP_PLAYER),
            Map.entry(CMD_IGNORE, OP_PLAYER),
            Map.entry(CMD_AFK, OP_PLAYER),
            Map.entry(CMD_MAIL, OP_PLAYER),
            Map.entry(CMD_LIST, OP_PLAYER),
            Map.entry(CMD_PING, OP_PLAYER),
            Map.entry(CMD_SUICIDE, OP_PLAYER),
            Map.entry(CMD_HELPOP, OP_PLAYER),
            Map.entry(CMD_ME, OP_PLAYER),
            Map.entry(ADMIN, OP_ADMIN),
            Map.entry(CMD_SPAWN_OTHERS, OP_ADMIN),
            Map.entry(CMD_SETSPAWN, OP_ADMIN),
            Map.entry(CMD_RELOAD, OP_ADMIN),
            Map.entry(CMD_MODULE, OP_ADMIN),
            Map.entry(CMD_DEBUG, OP_ADMIN),
            Map.entry(CMD_TP, OP_ADMIN),
            Map.entry(CMD_TPO, OP_ADMIN),
            Map.entry(CMD_TPHERE, OP_ADMIN),
            Map.entry(CMD_TPOHERE, OP_ADMIN),
            Map.entry(CMD_TPPOS, OP_ADMIN),
            Map.entry(CMD_TPALL, OP_ADMIN),
            Map.entry(HOME_OTHERS, OP_ADMIN),
            Map.entry(DELHOME_OTHERS, OP_ADMIN),
            Map.entry(HOMES_OTHERS, OP_ADMIN),
            Map.entry(HOME_UNLIMITED, OP_ADMIN),
            Map.entry(CMD_SETWARP, OP_ADMIN),
            Map.entry(CMD_DELWARP, OP_ADMIN),
            Map.entry(CMD_WARP_OTHERS, OP_ADMIN),
            Map.entry(WARP_WILDCARD, OP_ADMIN),
            Map.entry(CMD_TOP, OP_ADMIN),
            Map.entry(CMD_JUMP, OP_ADMIN),
            Map.entry(CMD_THRU, OP_ADMIN),
            Map.entry(CMD_ASCEND, OP_ADMIN),
            Map.entry(CMD_DESCEND, OP_ADMIN),
            Map.entry(BYPASS_WARMUP, OP_ADMIN),
            Map.entry(BYPASS_COOLDOWN, OP_ADMIN),
            Map.entry(BYPASS_INBATTLE, OP_ADMIN),
            Map.entry(CMD_SOCIALSPY, OP_ADMIN),
            Map.entry(CMD_NICK, OP_ADMIN),
            Map.entry(CMD_NICK_OTHERS, OP_ADMIN),
            Map.entry(CMD_REALNAME, OP_ADMIN),
            Map.entry(CMD_BROADCAST, OP_ADMIN),
            Map.entry(CMD_BROADCASTWORLD, OP_ADMIN),
            Map.entry(CMD_SEEN, OP_ADMIN),
            Map.entry(SEEN_EXTRA, OP_ADMIN),
            Map.entry(CMD_WHOIS, OP_ADMIN),
            Map.entry(CMD_NEAR, OP_ADMIN),
            Map.entry(CMD_PING_OTHERS, OP_ADMIN),
            Map.entry(CMD_MAIL_SENDALL, OP_ADMIN),
            Map.entry(HELPOP_RECEIVE, OP_ADMIN),
            Map.entry(MSG_COLOR, OP_ADMIN),
            Map.entry(MSGTOGGLE_BYPASS, OP_ADMIN),
            Map.entry(IGNORE_EXEMPT, OP_ADMIN),
            Map.entry(NICK_COLOR, OP_ADMIN),
            Map.entry(NICK_RGB, OP_ADMIN),
            Map.entry(NICK_HEX, OP_ADMIN),
            Map.entry(NICK_FORMAT, OP_ADMIN),
            Map.entry(NICK_IMPERSONATE, OP_ADMIN),
            Map.entry(AFK_KICKEXEMPT, OP_ADMIN),
            Map.entry(CHAT_COLOR, OP_ADMIN),
            Map.entry(CMD_BAN, OP_ADMIN),
            Map.entry(CMD_TEMPBAN, OP_ADMIN),
            Map.entry(CMD_UNBAN, OP_ADMIN),
            Map.entry(CMD_BANIP, OP_ADMIN),
            Map.entry(CMD_UNBANIP, OP_ADMIN),
            Map.entry(CMD_KICK, OP_ADMIN),
            Map.entry(CMD_KICKALL, OP_ADMIN),
            Map.entry(CMD_MUTE, OP_ADMIN),
            Map.entry(CMD_UNMUTE, OP_ADMIN),
            Map.entry(CMD_HISTORY, OP_ADMIN),
            Map.entry(CMD_SETJAIL, OP_ADMIN),
            Map.entry(CMD_DELJAIL, OP_ADMIN),
            Map.entry(CMD_JAILS, OP_ADMIN),
            Map.entry(CMD_JAIL, OP_ADMIN),
            Map.entry(CMD_UNJAIL, OP_ADMIN),
            Map.entry(CMD_VANISH, OP_ADMIN),
            Map.entry(CMD_VANISH_OTHERS, OP_ADMIN),
            Map.entry(VANISH_SEE, OP_ADMIN),
            Map.entry(CMD_INVSEE, OP_ADMIN),
            Map.entry(INVSEE_MODIFY, OP_ADMIN),
            Map.entry(CMD_ENDERCHEST, OP_ADMIN),
            Map.entry(ENDERCHEST_OTHERS, OP_ADMIN),
            Map.entry(ENDERCHEST_MODIFY_OTHERS, OP_ADMIN),
            Map.entry(CMD_CLEAR, OP_ADMIN),
            Map.entry(CLEAR_OTHERS, OP_ADMIN),
            Map.entry(CLEAR_EXEMPT, OP_ADMIN),
            Map.entry(CMD_SUDO, OP_ADMIN),
            Map.entry(BAN_EXEMPT, OP_ADMIN),
            Map.entry(KICK_EXEMPT, OP_ADMIN),
            Map.entry(MUTE_EXEMPT, OP_ADMIN),
            Map.entry(JAIL_EXEMPT, OP_ADMIN),
            Map.entry(SUDO_EXEMPT, OP_ADMIN),
            Map.entry(CMD_KIT, OP_PLAYER),
            Map.entry(CMD_KITS, OP_PLAYER),
            Map.entry(CMD_COMPASS, OP_PLAYER),
            Map.entry(CMD_DEPTH, OP_PLAYER),
            Map.entry(CMD_GETPOS, OP_PLAYER),
            Map.entry(CMD_DISPOSAL, OP_PLAYER),
            Map.entry(CMD_RECIPE, OP_PLAYER),
            Map.entry(CMD_HAT, OP_PLAYER),
            Map.entry(CMD_CONDENSE, OP_PLAYER),
            Map.entry(CMD_WORKBENCH, OP_PLAYER),
            Map.entry(CMD_KIT_OTHERS, OP_ADMIN),
            Map.entry(CMD_CREATEKIT, OP_ADMIN),
            Map.entry(CMD_DELKIT, OP_ADMIN),
            Map.entry(KIT_ADMIN, OP_ADMIN),
            Map.entry(KIT_COOLDOWN_BYPASS_NEW, OP_ADMIN),
            Map.entry(KIT_COST_BYPASS, OP_ADMIN),
            Map.entry(KITS_WILDCARD, OP_ADMIN),
            Map.entry(KIT_BYPASS, OP_ADMIN),
            Map.entry(KIT_COOLDOWN_BYPASS, OP_ADMIN),
            Map.entry(CUSTOM_COOLDOWN_BYPASS, OP_ADMIN),
            Map.entry(CUSTOM_COST_BYPASS, OP_ADMIN),
            Map.entry(CMD_ANVIL, OP_ADMIN),
            Map.entry(CMD_CARTOGRAPHY, OP_ADMIN),
            Map.entry(CMD_GRINDSTONE, OP_ADMIN),
            Map.entry(CMD_LOOM, OP_ADMIN),
            Map.entry(CMD_SMITHING, OP_ADMIN),
            Map.entry(CMD_STONECUTTER, OP_ADMIN),
            Map.entry(CMD_HEAL, OP_ADMIN),
            Map.entry(CMD_HEAL_OTHERS, OP_ADMIN),
            Map.entry(CMD_FEED, OP_ADMIN),
            Map.entry(CMD_FEED_OTHERS, OP_ADMIN),
            Map.entry(CMD_FLY, OP_ADMIN),
            Map.entry(CMD_FLY_OTHERS, OP_ADMIN),
            Map.entry(CMD_SPEED, OP_ADMIN),
            Map.entry(CMD_GOD, OP_ADMIN),
            Map.entry(CMD_GOD_OTHERS, OP_ADMIN),
            Map.entry(CMD_GAMEMODE, OP_ADMIN),
            Map.entry(CMD_EXT, OP_ADMIN),
            Map.entry(CMD_BURN, OP_ADMIN),
            Map.entry(CMD_EXP, OP_ADMIN),
            Map.entry(CMD_REST, OP_ADMIN),
            Map.entry(CMD_REPAIR, OP_ADMIN),
            Map.entry(CMD_RENAME, OP_ADMIN),
            Map.entry(RENAME_COLOR, OP_ADMIN),
            Map.entry(RENAME_RGB, OP_ADMIN),
            Map.entry(RENAME_FORMAT, OP_ADMIN),
            Map.entry(CMD_LORE, OP_ADMIN),
            Map.entry(CMD_ENCHANT, OP_ADMIN),
            Map.entry(ENCHANT_UNSAFE, OP_ADMIN),
            Map.entry(CMD_GIVE, OP_ADMIN),
            Map.entry(CMD_ITEM, OP_ADMIN),
            Map.entry(CMD_MORE, OP_ADMIN),
            Map.entry(CMD_SKULL, OP_ADMIN),
            Map.entry(CMD_BOOK, OP_ADMIN),
            Map.entry(BOOK_OTHERS, OP_ADMIN),
            Map.entry(CMD_BREAK, OP_ADMIN),
            Map.entry(BREAK_BEDROCK, OP_ADMIN),
            Map.entry(CMD_POWERTOOL, OP_ADMIN),
            Map.entry(CMD_UNLIMITED, OP_ADMIN),
            Map.entry(BYPASS_HEAL_COOLDOWN, OP_ADMIN),
            Map.entry(BYPASS_FEED_COOLDOWN, OP_ADMIN),
            Map.entry(BYPASS_REPAIR_COOLDOWN, OP_ADMIN),
            Map.entry(CMD_ITEMDB, OP_PLAYER),
            Map.entry(CMD_TIME, OP_ADMIN),
            Map.entry(CMD_WEATHER, OP_ADMIN),
            Map.entry(CMD_PTIME, OP_ADMIN),
            Map.entry(CMD_PTIME_OTHERS, OP_ADMIN),
            Map.entry(CMD_PWEATHER, OP_ADMIN),
            Map.entry(CMD_PWEATHER_OTHERS, OP_ADMIN),
            Map.entry(CMD_KILL, OP_ADMIN),
            Map.entry(KILL_EXEMPT, OP_ADMIN),
            Map.entry(CMD_KILLALL, OP_ADMIN),
            Map.entry(KILLALL_PIXELMON, OP_ADMIN),
            Map.entry(CMD_BUTCHER, OP_ADMIN),
            Map.entry(CMD_REMOVE, OP_ADMIN),
            Map.entry(CMD_SPAWNMOB, OP_ADMIN),
            Map.entry(CMD_LIGHTNING, OP_ADMIN),
            Map.entry(CMD_FIREBALL, OP_ADMIN),
            Map.entry(CMD_NUKE, OP_ADMIN),
            Map.entry(CMD_ANTIOCH, OP_ADMIN),
            Map.entry(CMD_KITTYCANNON, OP_ADMIN),
            Map.entry(CMD_BEEZOOKA, OP_ADMIN),
            Map.entry(CMD_SPAWNER, OP_ADMIN),
            Map.entry(CMD_TREE, OP_ADMIN),
            Map.entry(CMD_ICE, OP_ADMIN),
            Map.entry(CMD_SNOW, OP_ADMIN),
            Map.entry(CMD_GC, OP_ADMIN),
            Map.entry(CMD_WORLD, OP_ADMIN),
            Map.entry(CMD_WORLD_OTHERS, OP_ADMIN),
            Map.entry(CMD_WORLDS, OP_ADMIN),
            Map.entry(KEEPINV, OP_ADMIN),
            Map.entry(KEEPXP, OP_ADMIN),
            Map.entry(CMD_BALANCE, OP_PLAYER),
            Map.entry(CMD_BALANCETOP, OP_PLAYER),
            Map.entry(CMD_PAY, OP_PLAYER),
            Map.entry(CMD_PAYTOGGLE, OP_PLAYER),
            Map.entry(CMD_PAYCONFIRMTOGGLE, OP_PLAYER),
            Map.entry(CMD_WORTH, OP_PLAYER),
            Map.entry(CMD_SELL, OP_PLAYER),
            Map.entry(CMD_SELLGUI, OP_PLAYER),
            Map.entry(CMD_BALANCE_OTHERS, OP_ADMIN),
            Map.entry(PAYTOGGLE_BYPASS, OP_ADMIN),
            Map.entry(CMD_SETWORTH, OP_ADMIN),
            Map.entry(COMMANDCOST_BYPASS, OP_ADMIN),
            Map.entry(CMD_PLAYTIME, OP_PLAYER),
            Map.entry(CHAT_SHOUT, OP_PLAYER),
            Map.entry(CMD_STAFFCHAT, OP_ADMIN),
            Map.entry(CMD_PLAYTIME_OTHERS, OP_ADMIN),
            Map.entry(CMD_TPOFFLINE, OP_ADMIN),
            Map.entry(CMD_TPAALL, OP_ADMIN),
            Map.entry(CMD_EDITSIGN, OP_ADMIN),
            Map.entry(CMD_NIGHTVISION, OP_ADMIN),
            Map.entry(COMMANDCOOLDOWN_BYPASS, OP_ADMIN),
            Map.entry(CMD_DISCORD, OP_PLAYER),
            Map.entry(CMD_DISCORD_LINK, OP_PLAYER),
            Map.entry(CMD_DISCORD_ADMIN, OP_ADMIN),
            Map.entry(CMD_RTP, OP_PLAYER),
            Map.entry(RTP_ANYWORLD, OP_ADMIN),
            Map.entry(RTP_COOLDOWN_BYPASS, OP_ADMIN),
            Map.entry(CMD_SET_TPR, OP_ADMIN),
            Map.entry(CMD_RENAMEHOME, OP_PLAYER),
            Map.entry(CMD_HOME_BED, OP_PLAYER),
            Map.entry(BACK_ON_TELEPORT, OP_PLAYER),
            Map.entry(BACK_ON_DEATH, OP_ADMIN),
            Map.entry(CMD_CI_CONFIRM_TOGGLE, OP_PLAYER),
            Map.entry(CMD_STAFFGUI, OP_ADMIN),
            Map.entry(DISCORD_BROADCAST, OP_ADMIN),
            Map.entry(DISCORD_RESYNC, OP_ADMIN),
            Map.entry(DISCORD_LINK_BYPASS, OP_ADMIN),
            Map.entry(SETHOME_UNSAFE, OP_ADMIN),
            Map.entry(HOME_UNSAFE, OP_ADMIN),
            Map.entry(CMD_TPOFF, OP_ADMIN),
            Map.entry(CMD_TELL, OP_PLAYER),
            Map.entry(CMD_SAY, OP_ADMIN)
    );

    private EssentialsPermissions() {
    }

    public static boolean evaluateStrictPermission(
            boolean luckPermsPresent,
            boolean strictMode,
            boolean opBypass,
            Boolean tristateValue,
            boolean playerHasRequiredOp,
            int playerOpLevel,
            int fallbackOpLevel
    ) {
        if (tristateValue != null) {
            return tristateValue;
        }
        if (strictMode && luckPermsPresent) {
            if (!opBypass) {
                return false;
            }
            return playerOpLevel >= Math.max(2, fallbackOpLevel) || playerOpLevel >= 4;
        }
        return playerHasRequiredOp;
    }

    private static boolean checkNode(ServerPlayer player, String node, int fallbackOpLevel) {
        if (player == null) {
            return false;
        }
        EssentialsConfig.ConfigSnapshot config = EssentialsConfig.get();
        boolean lpPresent = isLuckPermsProviderAvailable();
        if (config.strictLuckPermsMode() && lpPresent) {
            Boolean lpResult = queryLuckPermsTristate(player.getUUID(), node);
            int opLevel = resolvePlayerOpLevel(player);
            return evaluateStrictPermission(
                    true,
                    true,
                    config.strictLuckPermsOpBypass(),
                    lpResult,
                    player.hasPermissions(fallbackOpLevel),
                    opLevel,
                    fallbackOpLevel
            );
        }
        return PermissionHelper.hasPermission(player, node, fallbackOpLevel);
    }

    private static boolean isLuckPermsProviderAvailable() {
        for (String id : PermissionHelper.getAvailableProviders()) {
            if ("luckperms".equalsIgnoreCase(id)) {
                return true;
            }
        }
        return false;
    }

    private static int resolvePlayerOpLevel(ServerPlayer player) {
        if (player.hasPermissions(4)) {
            return 4;
        }
        if (player.hasPermissions(3)) {
            return 3;
        }
        if (player.hasPermissions(2)) {
            return 2;
        }
        if (player.hasPermissions(1)) {
            return 1;
        }
        return 0;
    }

    private static Boolean queryLuckPermsTristate(UUID uuid, String node) {
        if (uuid == null || node == null || node.isBlank()) {
            return null;
        }
        try {
            Class<?> providerClass = Class.forName("net.luckperms.api.LuckPermsProvider");
            Method getMethod = providerClass.getMethod("get");
            Object lp = getMethod.invoke(null);
            if (lp == null) {
                return null;
            }
            Object userManager = lp.getClass().getMethod("getUserManager").invoke(lp);
            Object user = userManager.getClass().getMethod("getUser", UUID.class).invoke(userManager, uuid);
            if (user == null) {
                return null;
            }
            Object cachedData = user.getClass().getMethod("getCachedData").invoke(user);
            Object permData = cachedData.getClass().getMethod("getPermissionData").invoke(cachedData);
            Object tristate = permData.getClass().getMethod("checkPermission", String.class).invoke(permData, node);
            return parseLuckPermsTristate(tristate);
        } catch (ReflectiveOperationException | IllegalStateException ex) {
            return null;
        }
    }

    public static Boolean parseLuckPermsTristate(Object tristate) {
        if (tristate == null) {
            return null;
        }
        String name = String.valueOf(tristate);
        if ("TRUE".equalsIgnoreCase(name)) {
            return Boolean.TRUE;
        }
        if ("FALSE".equalsIgnoreCase(name)) {
            return Boolean.FALSE;
        }
        return null;
    }

    public static int fallbackOpLevel(String node) {
        if (node == null) {
            return OP_ADMIN;
        }
        return FALLBACK_LEVELS.getOrDefault(node, OP_ADMIN);
    }

    public static boolean has(ServerPlayer player, String node) {
        if (player == null) {
            return false;
        }
        return checkNode(player, node, fallbackOpLevel(node));
    }

    public static boolean hasBypass(ServerPlayer player, String node) {
        return player != null && checkNode(player, node, OP_ADMIN);
    }

    public static boolean hasWarpAccess(ServerPlayer player, String warpName, boolean perWarpPermission) {
        if (!perWarpPermission) {
            return true;
        }
        if (player == null) {
            return false;
        }
        return checkNode(player, WARP_NODE_PREFIX + warpName, OP_ADMIN);
    }

    public static boolean hasKitAccess(ServerPlayer player, String kitName) {
        if (player == null) {
            return false;
        }
        return checkNode(player, KIT_SINGLE_NODE_PREFIX + kitName, OP_PLAYER)
                || checkNode(player, KIT_NODE_PREFIX + kitName, OP_PLAYER);
    }

    public static boolean hasKitAccess(ServerPlayer player, String kitId, String customPermission, String categoryPermission) {
        if (player == null) {
            return false;
        }
        if (categoryPermission != null && !categoryPermission.isBlank() && !checkNode(player, categoryPermission, OP_PLAYER)) {
            return false;
        }
        String node = (customPermission != null && !customPermission.isBlank())
                ? customPermission.trim()
                : (KIT_SINGLE_NODE_PREFIX + kitId);
        if (checkNode(player, node, OP_PLAYER)) {
            return true;
        }
        String legacyNode = KIT_NODE_PREFIX + kitId;
        if (!legacyNode.equalsIgnoreCase(node) && checkNode(player, legacyNode, OP_PLAYER)) {
            return true;
        }
        return false;
    }

    public static boolean hasCategoryAccess(ServerPlayer player, String categoryPermission) {
        if (player == null) {
            return false;
        }
        if (categoryPermission == null || categoryPermission.isBlank()) {
            return true;
        }
        return checkNode(player, categoryPermission.trim(), OP_PLAYER);
    }

    public static boolean hasKitCooldownBypass(ServerPlayer player) {
        return player != null && (hasBypass(player, KIT_COOLDOWN_BYPASS_NEW) || hasBypass(player, KIT_COOLDOWN_BYPASS));
    }

    public static boolean hasKitCostBypass(ServerPlayer player) {
        return player != null && hasBypass(player, KIT_COST_BYPASS);
    }

    public static boolean hasCustomCommandAccess(ServerPlayer player, String permissionNode) {
        if (player == null || permissionNode == null || permissionNode.isBlank()) {
            return false;
        }
        return checkNode(player, permissionNode.trim(), OP_ADMIN);
    }

    public static boolean canCreateSign(ServerPlayer player, String signType) {
        return player != null && checkNode(player, SIGN_CREATE_PREFIX + signType, OP_ADMIN);
    }

    public static boolean canBreakSign(ServerPlayer player, String signType) {
        return player != null && checkNode(player, SIGN_BREAK_PREFIX + signType, OP_ADMIN);
    }

    public static boolean canUseSign(ServerPlayer player, String signType) {
        if (player == null || signType == null) {
            return false;
        }
        int fallback = isAdminSignType(signType) ? OP_ADMIN : OP_PLAYER;
        return checkNode(player, SIGN_USE_PREFIX + signType, fallback);
    }

    public static boolean isAdminSignType(String signType) {
        if (signType == null) {
            return true;
        }
        return switch (signType) {
            case "time", "weather", "gamemode", "enchant", "spawnmob" -> true;
            default -> false;
        };
    }

    public static boolean has(CommandSourceStack source, String node) {
        return require(node).test(source);
    }

    public static Predicate<CommandSourceStack> require(String node) {
        int fallback = fallbackOpLevel(node);
        return source -> {
            if (source == null) {
                return false;
            }
            if (source.getEntity() instanceof ServerPlayer player) {
                return checkNode(player, node, fallback);
            }
            return source.hasPermission(fallback);
        };
    }

    public static Map<String, Integer> allFallbackLevels() {
        return FALLBACK_LEVELS;
    }
}
