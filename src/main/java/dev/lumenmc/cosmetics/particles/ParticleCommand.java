package dev.lumenmc.cosmetics.particles;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** /particles [list] | set <id> | disable | reload  (alias /mp). */
public final class ParticleCommand {
    private ParticleCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralCommandNode<CommandSourceStack> root = dispatcher.register(Commands.literal("particles")
                .requires(s -> Permissions.check(s, "cosmetics.particles", true))
                .executes(ctx -> list(ctx.getSource()))
                .then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
                .then(Commands.literal("set").then(Commands.argument("particle", StringArgumentType.string())
                        .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                ParticleManager.particles().keySet().stream()
                                        .filter(id -> allowed(ctx.getSource(), id)).toList(), b))
                        .executes(ctx -> set(ctx.getSource(), StringArgumentType.getString(ctx, "particle")))))
                .then(Commands.literal("disable").executes(ctx -> {
                    var player = ctx.getSource().getPlayerOrException();
                    ParticleStore.set(player.getUUID(), null);
                    CatalogService.send(player);
                    ctx.getSource().sendSuccess(() -> Component.literal("Particle effect disabled."), false);
                    return 1;
                }))
                .then(Commands.literal("reload")
                        .requires(s -> Permissions.check(s, "cosmetics.particles.reload", net.minecraft.server.permissions.PermissionLevel.GAMEMASTERS))
                        .executes(ctx -> {
                            boolean ok = ParticleManager.load();
                            CatalogService.sendAll(ctx.getSource().getServer());
                            if (ok) ctx.getSource().sendSuccess(() -> Component.literal("Particles reloaded ("
                                    + ParticleManager.particles().size() + ")."), false);
                            else ctx.getSource().sendFailure(Component.literal("Reloaded with errors, see the server log."));
                            return ParticleManager.particles().size();
                        })));
        dispatcher.register(Commands.literal("mp").requires(s -> Permissions.check(s, "cosmetics.particles", true))
                .executes(ctx -> list(ctx.getSource())).redirect(root));
    }

    private static boolean allowed(CommandSourceStack src, String id) {
        return Permissions.check(src, "cosmetics.particles.preset." + id, true);
    }

    private static int list(CommandSourceStack src) {
        var all = ParticleManager.particles();
        src.sendSuccess(() -> Component.literal("Particles (" + all.size() + "): " + String.join(", ", all.keySet())), false);
        return all.size();
    }

    private static int set(CommandSourceStack src, String id) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        MagicParticle p = ParticleManager.particles().get(id);
        if (p == null) {
            src.sendFailure(Component.literal("Unknown particle '" + id + "'."));
            return 0;
        }
        if (!allowed(src, id)) {
            src.sendFailure(Component.literal("You don't have access to '" + p.name() + "'."));
            return 0;
        }
        ParticleStore.set(src.getPlayerOrException().getUUID(), id);
        CatalogService.send(src.getPlayerOrException());
        src.sendSuccess(() -> Component.literal("Particle set to " + p.name() + "."), false);
        return 1;
    }
}
