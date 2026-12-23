package com.rarecandy.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rarecandy.essentials.config.EssentialsConfig;
import com.rarecandy.essentials.config.LocaleConfig;
import com.rarecandy.essentials.config.TextFileStore;
import com.rarecandy.essentials.permission.EssentialsPermissions;
import com.rarecandy.rarecandyapi.command.CommandHelper;
import com.rarecandy.rarecandyapi.text.MessageUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;

public final class InfoCommands {

    private InfoCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("motd")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_MOTD))
                .executes(ctx -> sendTextLines(ctx.getSource(), TextFileStore.get().motd())));

        dispatcher.register(Commands.literal("rules")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_RULES))
                .executes(ctx -> sendTextLines(ctx.getSource(), TextFileStore.get().rules())));

        dispatcher.register(Commands.literal("info")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_INFO))
                .executes(ctx -> sendTextLines(ctx.getSource(), TextFileStore.get().info()))
                .then(Commands.argument("page", StringArgumentType.word())
                        .suggests(CommandHelper.suggest(() -> TextFileStore.get().customPageNames()))
                        .executes(ctx -> sendCustomPage(ctx.getSource(), StringArgumentType.getString(ctx, "page")))));

        dispatcher.register(Commands.literal("ehelp")
                .requires(EssentialsPermissions.require(EssentialsPermissions.CMD_HELP))
                .executes(ctx -> sendHelpPage(ctx.getSource(), 1))
                .then(Commands.argument("page", IntegerArgumentType.integer(1))
                        .executes(ctx -> sendHelpPage(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "page")))));
    }

    public static void sendMotdToPlayer(ServerPlayer player) {
        if (player == null) {
            return;
        }
        MinecraftServer server = player.getServer();
        int online = server != null ? server.getPlayerCount() : 1;
        int maxPlayers = server != null ? server.getMaxPlayers() : 1;
        String world = player.serverLevel().dimension().location().toString();
        String playerName = player.getGameProfile().getName();
        for (String raw : TextFileStore.get().motd()) {
            String rendered = TextFileStore.applyPlaceholders(raw, playerName, online, maxPlayers, world);
            MessageUtil.send(player, rendered);
        }
    }

    private static int sendTextLines(CommandSourceStack source, List<String> lines) {
        MinecraftServer server = source.getServer();
        int online = server != null ? server.getPlayerCount() : 0;
        int maxPlayers = server != null ? server.getMaxPlayers() : 0;
        String playerName = source.getEntity() instanceof ServerPlayer sp ? sp.getGameProfile().getName() : "Console";
        String world = source.getEntity() instanceof ServerPlayer sp
                ? sp.serverLevel().dimension().location().toString()
                : (server != null ? server.overworld().dimension().location().toString() : "unknown");

        for (String raw : lines) {
            String rendered = TextFileStore.applyPlaceholders(raw, playerName, online, maxPlayers, world);
            CommandHelper.sendSuccess(source, rendered);
        }
        return 1;
    }

    private static int sendCustomPage(CommandSourceStack source, String pageKey) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        List<String> lines = TextFileStore.get().getCustomPage(pageKey);
        if (lines == null) {
            String msg = LocaleConfig.render(locale.customTextNotFound(), Map.of("page", pageKey));
            CommandHelper.sendError(source, LocaleConfig.withPrefix(locale, msg));
            return 0;
        }
        return sendTextLines(source, lines);
    }

    private static int sendHelpPage(CommandSourceStack source, int requestedPage) {
        LocaleConfig.LocaleSnapshot locale = LocaleConfig.get();
        int perPage = EssentialsConfig.get().helpLinesPerPage();
        List<CommandRegistrar.HelpEntry> visible = CommandRegistrar.buildVisibleHelpEntries(source);
        TextFileStore.PageResult<CommandRegistrar.HelpEntry> page = TextFileStore.paginate(visible, requestedPage, perPage);

        String header = LocaleConfig.render(locale.helpHeader(), Map.of(
                "page", String.valueOf(page.page()),
                "pages", String.valueOf(page.totalPages())
        ));
        CommandHelper.sendSuccess(source, header);
        for (CommandRegistrar.HelpEntry entry : page.items()) {
            String line = LocaleConfig.render(locale.helpEntry(), Map.of(
                    "command", entry.command(),
                    "description", entry.description()
            ));
            CommandHelper.sendSuccess(source, line);
        }
        if (page.totalPages() > 1) {
            CommandHelper.sendSuccess(source, locale.helpFooter());
        }
        return 1;
    }
}
