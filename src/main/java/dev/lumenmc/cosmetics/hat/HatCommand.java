package dev.lumenmc.cosmetics.hat;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.lumenmc.cosmetics.config.LumenCosmeticsConfig;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** /hat (alias /head): wear the held item. /hat remove: take the hat off. */
public final class HatCommand {
    private HatCommand() {
    }

    public static void register(com.mojang.brigadier.CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralCommandNode<CommandSourceStack> hat = dispatcher.register(build("hat"));
        dispatcher.register(Commands.literal("head")
                .requires(src -> Permissions.check(src, "cosmetics.hat", true)).redirect(hat));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> build(String name) {
        return Commands.literal(name)
                .requires(src -> Permissions.check(src, "cosmetics.hat", true))
                .executes(ctx -> wear(ctx.getSource().getPlayerOrException()))
                .then(Commands.literal("remove").executes(ctx -> remove(ctx.getSource().getPlayerOrException())));
    }

    private static boolean bound(ItemStack s) {
        return !s.isEmpty() && EnchantmentHelper.has(s, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
    }

    private static boolean bypass(ServerPlayer p, String node) {
        return p.isCreative() || Permissions.check(p, node, false);
    }

    private static int wear(ServerPlayer p) {
        ItemStack hand = p.getMainHandItem();
        ItemStack head = p.getItemBySlot(EquipmentSlot.HEAD);
        String id = BuiltInRegistries.ITEM.getKey(hand.getItem()).toString();
        boolean blocked = !hand.isEmpty() && HatLogic.isBlocked(LumenCosmeticsConfig.get().hatBlockedItems, id)
                && !Permissions.check(p, "cosmetics.hat.prevent.bypass", false);
        switch (HatLogic.decide(hand.isEmpty(), head.isEmpty(), bound(head), bypass(p, "cosmetics.hat.bypassbinding"), blocked)) {
            case NOTHING_TO_WEAR -> {
                return fail(p, "nothing", "Hold an item to wear it as a hat.");
            }
            case BOUND -> {
                return fail(p, "bound", "Your hat is cursed with binding.");
            }
            case BLOCKED -> {
                return fail(p, "blocked", "You can't wear that as a hat.");
            }
            case TAKE_OFF -> {
                return remove(p);
            }
            case WEAR -> {
                ItemStack newHat = hand.split(1);
                p.setItemSlot(EquipmentSlot.HEAD, newHat);
                if (!head.isEmpty()) give(p, head);
                p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.hat.worn", "Enjoy your new hat!"));
                return 1;
            }
        }
        return 0;
    }

    private static int remove(ServerPlayer p) {
        ItemStack head = p.getItemBySlot(EquipmentSlot.HEAD);
        if (head.isEmpty()) return fail(p, "none", "You aren't wearing a hat.");
        if (bound(head) && !bypass(p, "cosmetics.hat.bypassbinding")) return fail(p, "bound", "Your hat is cursed with binding.");
        p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        give(p, head);
        p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.hat.removed", "Hat removed."));
        return 1;
    }

    private static void give(ServerPlayer p, ItemStack stack) {
        // not Inventory.add: with a full inventory it voids the stack in creative and keeps a partial remainder nowhere
        p.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
    }

    private static int fail(ServerPlayer p, String key, String fallback) {
        p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.hat." + key, fallback));
        return 0;
    }
}
