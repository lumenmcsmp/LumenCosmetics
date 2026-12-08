package dev.lumenmc.cosmetics.client;

import net.minecraft.client.resources.language.I18n;
import dev.lumenmc.ui.dialog.ConfirmDialog;
import net.minecraft.client.Minecraft;

/** Only touched when LumenUI is installed. */
final class Dialogs {
    private Dialogs() {
    }

    static void confirmReplace(Minecraft mc, Runnable onConfirm) {
        ConfirmDialog.open(mc.gui.screen(), I18n.get("lumencosmetics.ui.replace_hat"), I18n.get("lumencosmetics.ui.you_are_already_wearing_a_hat_it_goes_ba"),
                I18n.get("lumencosmetics.ui.replace"), false, onConfirm);
    }
}
