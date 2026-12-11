package dev.lumenmc.cosmetics.pets;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * /lumenpet nombre [texto]: name (or unname) your pet. /lumenpet lista | invocar <mascota> [nombre] | quitar: no screen needed. /lumenpet skin: chest menu with the real variants of its kind.
 * Both act on the pet you summoned last. English alias: /lumenpet.
 */
public final class PetCommand {
    private static final String PERM = "cosmetics.pet";

    private PetCommand() {
    }

    public static void register(com.mojang.brigadier.CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(build("lumenpet"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> build(String name) {
        return Commands.literal(name)
                .requires(src -> Permissions.check(src, PERM, true))
                .then(Commands.literal("nombre")
                        .executes(ctx -> rename(ctx.getSource().getPlayerOrException(), ""))
                        .then(Commands.argument("texto", StringArgumentType.greedyString())
                                .executes(ctx -> rename(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "texto")))))
                .then(Commands.literal("lista").executes(ctx -> list(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("invocar")
                        .then(Commands.argument("mascota", StringArgumentType.word())
                                .suggests((ctx, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(PetSkins.all().keySet(), b))
                                .executes(ctx -> summon(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "mascota"), ""))
                                .then(Commands.argument("texto", StringArgumentType.greedyString())
                                        .executes(ctx -> summon(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "mascota"),
                                                StringArgumentType.getString(ctx, "texto"))))))
                .then(Commands.literal("quitar").executes(ctx -> dismiss(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("skin").executes(ctx -> skin(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("variante").executes(ctx -> skin(ctx.getSource().getPlayerOrException())));
    }

    private static int say(ServerPlayer p, String key, String fallback, Object... args) {
        p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet." + key, fallback, args));
        return 0;
    }

    static int rename(ServerPlayer p, String raw) {
        PetLogic.NameCheck check = PetLogic.checkName(raw);
        switch (check.status()) {
            case TOO_LONG -> {
                return say(p, "name.too_long", "That name is too long (max %s characters).", PetLogic.MAX_NAME);
            }
            case BAD_CHARS -> {
                return say(p, "name.bad_chars", "Names can only use letters, numbers, spaces and - _ . ' ! ? ,");
            }
            default -> {
            }
        }
        if (PetService.rename(p, check.name()) != PetService.Edit.OK) {
            return say(p, "none", "You have no pet. Summon one first.");
        }
        if (check.name().isEmpty()) say(p, "name.removed", "Pet name removed.");
        else p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet.name.set", "Your pet is now called %s.", Component.literal(check.name())));
        return 1;
    }

    /** Same path as the screen: the server validates skin, permission and name, then answers in chat. */
    static int summon(ServerPlayer p, String skin, String name) {
        if (!PetService.admit(p)) return 0;
        PetService.handleChoose(p, new dev.lumenmc.cosmetics.net.PetChoosePayload(dev.lumenmc.cosmetics.net.PetChoosePayload.PROTOCOL,
                dev.lumenmc.cosmetics.net.PetChoosePayload.Action.SUMMON, skin, name, ""));
        return 1;
    }

    static int dismiss(ServerPlayer p) {
        PetService.handleChoose(p, new dev.lumenmc.cosmetics.net.PetChoosePayload(dev.lumenmc.cosmetics.net.PetChoosePayload.PROTOCOL,
                dev.lumenmc.cosmetics.net.PetChoosePayload.Action.DISMISS, "", "", ""));
        return 1;
    }

    static int list(ServerPlayer p) {
        p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet.list", "Pets: %s",
                String.join(", ", PetSkins.all().keySet().stream().filter(id -> PetService.canUse(p, id)).toList())));
        return 1;
    }

    static int skin(ServerPlayer p) {
        PetChoice target = PetService.target(p);
        if (target == null) return say(p, "none", "You have no pet. Summon one first.");
        PetSkin skin = PetSkins.get(target.skin());
        if (skin == null || PetVariants.of(skin.entity()).isEmpty()) return say(p, "variant.none", "This pet has no other looks.");
        PetVariantMenu.open(p, target, skin);
        return 1;
    }
}
