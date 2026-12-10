package dev.lumenmc.cosmetics.namecolor;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.lumenmc.cosmetics.LumenCosmetics;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.world.scores.TeamColor;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.List;

/**
 * /namecolor &lt;color&gt; (alias /colornombre), /namecolor reset, /namecolor list; for operators /namecolor set &lt;player&gt; &lt;color&gt;|reset and
 * /namecolor migrate-teams [remove], which turns the colour of the server's old scoreboard teams into name colours (and with {@code remove}
 * deletes those teams). Nothing here ever creates or edits a scoreboard team.
 */
public final class NameColorCommand {
    private static final String PERM = "cosmetics.namecolor";

    private NameColorCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralCommandNode<CommandSourceStack> main = dispatcher.register(build("namecolor"));
        dispatcher.register(Commands.literal("colornombre").requires(src -> Permissions.check(src, PERM, true)).redirect(main));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> build(String name) {
        return Commands.literal(name)
                .requires(src -> Permissions.check(src, PERM, true))
                .then(Commands.literal("reset").executes(ctx -> choose(ctx.getSource().getPlayerOrException(), null)))
                .then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
                .then(Commands.literal("set").requires(src -> Permissions.check(src, "cosmetics.namecolor.others", 2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.literal("reset").executes(ctx -> choose(EntityArgument.getPlayer(ctx, "player"), null)))
                                .then(Commands.argument("color", StringArgumentType.word()).suggests(NameColorCommand::suggest)
                                        .executes(ctx -> choose(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), StringArgumentType.getString(ctx, "color"))))))
                .then(Commands.literal("migrate-teams").requires(src -> Permissions.check(src, "cosmetics.namecolor.migrate", 3))
                        .executes(ctx -> migrate(ctx.getSource(), false))
                        .then(Commands.literal("remove").executes(ctx -> migrate(ctx.getSource(), true))))
                .then(Commands.argument("color", StringArgumentType.word()).suggests(NameColorCommand::suggest)
                        .executes(ctx -> choose(ctx.getSource(), ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "color"))));
    }

    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggest(
            com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx, com.mojang.brigadier.suggestion.SuggestionsBuilder b) {
        return net.minecraft.commands.SharedSuggestionProvider.suggest(NameColors.PALETTE.stream().map(TeamColor::getSerializedName), b);
    }

    private static int say(CommandSourceStack src, String key, String fallback, Object... args) {
        src.sendSuccess(() -> Component.translatableWithFallback("lumencosmetics.namecolor." + key, fallback, args), false);
        return 1;
    }

    private static int fail(CommandSourceStack src, String key, String fallback, Object... args) {
        src.sendFailure(Component.translatableWithFallback("lumencosmetics.namecolor." + key, fallback, args));
        return 0;
    }

    private static int choose(CommandSourceStack src, ServerPlayer target, String raw) {
        var color = NameColors.parse(raw);
        if (color.isEmpty()) return fail(src, "unknown", "That is not one of the 16 colours. Use /namecolor list.");
        return apply(src, target, color.get());
    }

    private static int choose(ServerPlayer p, TeamColor color) {
        return apply(p.createCommandSourceStack(), p, color);
    }

    private static int apply(CommandSourceStack src, ServerPlayer target, TeamColor color) {
        NameColors.set(target.getUUID(), color);
        dev.lumenmc.cosmetics.typing.TypingService.nameColorChanged(target);
        if (color == null) return say(src, "cleared", "Name colour removed.");
        Component swatch = Component.literal(color.getSerializedName()).withStyle(NameColors.style(color));
        return say(src, "set", "Your name is now %s.", swatch);
    }

    private static int list(CommandSourceStack src) {
        List<Component> parts = new ArrayList<>();
        for (TeamColor c : NameColors.PALETTE) parts.add(Component.literal(c.getSerializedName()).withStyle(NameColors.style(c)));
        Component all = Component.empty();
        for (int i = 0; i < parts.size(); i++) all = ((net.minecraft.network.chat.MutableComponent) all).append(i == 0 ? Component.empty() : Component.literal(", ")).append(parts.get(i));
        Component shown = all;
        return say(src, "list", "Colours: %s", shown);
    }

    /** Every server scoreboard team that has a colour gives that colour to its members; with {@code remove} the teams are deleted afterwards. */
    private static int migrate(CommandSourceStack src, boolean remove) {
        Scoreboard board = src.getServer().getScoreboard();
        int players = 0, teams = 0;
        List<PlayerTeam> done = new ArrayList<>();
        for (PlayerTeam t : new ArrayList<>(board.getPlayerTeams())) {
            TeamColor c = t.getColor().orElse(null);
            if (c == null) continue;
            teams++;
            for (String member : t.getPlayers()) {
                var profile = src.getServer().services().nameToIdCache().get(member);
                if (profile.isEmpty()) {
                    LumenCosmetics.LOGGER.warn("migrate-teams: no known uuid for '{}' (team {}), skipped", member, t.getName());
                    continue;
                }
                NameColors.set(profile.get().id(), c);
                players++;
                ServerPlayer online = src.getServer().getPlayerList().getPlayer(profile.get().id());
                if (online != null) dev.lumenmc.cosmetics.typing.TypingService.nameColorChanged(online);
            }
            done.add(t);
        }
        if (remove) for (PlayerTeam t : done) board.removePlayerTeam(t);
        LumenCosmetics.LOGGER.info("migrate-teams: {} team(s), {} player colour(s){}", teams, players, remove ? ", teams removed" : "");
        return say(src, "migrated", "Name colours taken from %s team(s) for %s player(s)%s.", teams, players, remove ? " (teams removed)" : " (teams left in place)");
    }
}
