package dev.lumenmc.cosmetics.client;

import dev.lumenmc.cosmetics.client.gui.LumenCosmeticsScreen;
import net.minecraft.client.Minecraft;

/** Only touched when LumenUI is installed: keeps the screen class (and the lib) out of the main client class. */
final class LibGate {
    private LibGate() {
    }

    static void openCosmetics(Minecraft mc) {
        mc.setScreenAndShow(new LumenCosmeticsScreen(null));
    }
}
