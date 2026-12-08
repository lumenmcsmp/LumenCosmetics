package dev.lumenmc.cosmetics.client.gui;

import net.minecraft.client.resources.language.I18n;
import dev.lumenmc.cosmetics.client.ClientConfig;
import dev.lumenmc.ui.config.ConfigBuilder;
import dev.lumenmc.ui.layout.Anchor;
import dev.lumenmc.ui.logic.SliderMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Client options, opened from Mod Menu or from the Cosmetics screen. Built with LumenUI. */
public final class OptionsScreen {
    private OptionsScreen() {
    }

    private static Component t(String key) {
        return Component.translatable("lumencosmetics.options." + key);
    }

    public static Screen create(Screen parent) {
        ClientConfig c = ClientConfig.get();
        return ConfigBuilder.create(Component.translatable("lumencosmetics.options.title"))
                .onSave(ClientConfig::save)
                .section(I18n.get("lumencosmetics.ui.typing"))
                .toggle(t("send_typing"), () -> c.sendTyping, v -> c.sendTyping = v, true).tooltip(t("send_typing_tip"))
                .toggle(t("ignore_commands"), () -> c.ignoreCommands, v -> c.ignoreCommands = v, true).tooltip(t("ignore_commands_tip"))
                .toggle(t("show_own"), () -> c.showOwnTyping, v -> c.showOwnTyping = v, false).tooltip(t("show_own_tip"))
                .toggle(t("show_list"), () -> c.showTypingList, v -> c.showTypingList = v, true).tooltip(t("show_list_tip"))
                .choice(t("list_anchor"), List.of(Anchor.TOP_LEFT, Anchor.TOP_RIGHT, Anchor.BOTTOM_LEFT, Anchor.BOTTOM_RIGHT),
                        () -> Anchor.valueOf(c.listAnchor), v -> c.listAnchor = v.name(), Anchor.TOP_RIGHT,
                        a -> Component.literal(a.name().toLowerCase().replace('_', ' ')))
                .toggle(t("show_bubble"), () -> c.showBubble, v -> c.showBubble = v, true).tooltip(t("show_bubble_tip"))
                .slider(t("bubble_scale"), SliderMapping.linear(0.5, 2.0, 0.1), () -> c.bubbleScale, v -> c.bubbleScale = v, 1.0,
                        v -> Component.literal(String.format("%.1fx", v)))
                .section(I18n.get("lumencosmetics.ui.particles"))
                .toggle(t("remember_preset"), () -> c.rememberPreset, v -> c.rememberPreset = v, true).tooltip(t("remember_preset_tip"))
                .action(Component.translatable("lumencosmetics.options.clear_favorites", c.favorites.size()), () -> {
                    c.favorites.clear();
                    ClientConfig.save();
                })
                .section(I18n.get("lumencosmetics.ui.hat"))
                .toggle(t("hat_button"), () -> c.showHatButton, v -> c.showHatButton = v, true).tooltip(t("hat_button_tip"))
                .toggle(t("confirm_replace"), () -> c.confirmHatReplace, v -> c.confirmHatReplace = v, true).tooltip(t("confirm_replace_tip"))
                .section(I18n.get("lumencosmetics.ui.interface"))
                .toggle(t("toasts"), () -> c.toasts, v -> c.toasts = v, true).tooltip(t("toasts_tip"))
                .build(parent);
    }
}
