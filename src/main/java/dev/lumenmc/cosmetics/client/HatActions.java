package dev.lumenmc.cosmetics.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Client side of /lumen hat: just sends the commands, the server decides (permissions, binding, blocked items). */
public final class HatActions {
    private HatActions() {
    }

    public static boolean wouldReplace(Minecraft mc) {
        return mc.player != null && !mc.player.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && !mc.player.getMainHandItem().isEmpty();
    }

    public static boolean headBound(Minecraft mc) {
        if (mc.player == null) return false;
        ItemStack head = mc.player.getItemBySlot(EquipmentSlot.HEAD);
        return !head.isEmpty() && EnchantmentHelper.has(head, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
    }

    /** Wear the held item; asks first when it would replace a hat (needs LumenUI for the dialog). */
    public static void wear(Minecraft mc) {
        if (mc.player == null) return;
        if (ClientConfig.get().confirmHatReplace && wouldReplace(mc)
                && FabricLoader.getInstance().isModLoaded("lumenui")) {
            Dialogs.confirmReplace(mc, () -> mc.player.connection.sendCommand("lumen hat"));
            return;
        }
        mc.player.connection.sendCommand("lumen hat");
    }

    public static void remove(Minecraft mc) {
        if (mc.player != null) mc.player.connection.sendCommand("lumen hat remove");
    }
}
