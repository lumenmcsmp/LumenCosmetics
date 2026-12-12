package dev.lumenmc.cosmetics.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.lumenmc.cosmetics.LumenCosmetics;
import dev.lumenmc.cosmetics.client.hud.TypingHud;
import dev.lumenmc.cosmetics.client.render.TypingBubble;
import dev.lumenmc.cosmetics.mixin.AbstractContainerScreenAccessor;
import dev.lumenmc.cosmetics.net.CatalogPayload;
import dev.lumenmc.cosmetics.net.TypingStatePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Keys, the hat button, typing indicator and the Cosmetics screen. All decisions stay on the server. */
public class LumenCosmeticsClient implements ClientModInitializer {
    private static final int BUTTON_SIZE = 20;
    private static KeyMapping openKey;
    private static KeyMapping hatKey;
    private static boolean pendingOpen;

    @Override
    public void onInitializeClient() {
        ClientConfig.load();
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(LumenCosmetics.ID, "main"));
        openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.lumencosmetics.open",
                InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
        hatKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.lumencosmetics.hat",
                InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));

        ClientPlayNetworking.registerGlobalReceiver(CatalogPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> onCatalog(ctx.client(), payload)));
        ClientPlayNetworking.registerGlobalReceiver(dev.lumenmc.cosmetics.net.PetCatalogPayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> ClientState.setPets(payload)));
        ClientPlayNetworking.registerGlobalReceiver(dev.lumenmc.cosmetics.net.PetCatalogV2Payload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> ClientState.setPets(payload)));
        ClientPlayNetworking.registerGlobalReceiver(TypingStatePayload.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> ClientState.setTyping(payload.player(), payload.typing())));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientState.reset();
            TypingSender.reset();
        });

        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) ->
                dispatcher.register(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("lumenui").then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("cosmetics")
                        .executes(ctx -> {
                            pendingOpen = true; // the chat screen closes after the command, so open ours on the next tick
                            return 1;
                        })
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal("hat").executes(ctx -> {
                            HatActions.wear(Minecraft.getInstance());
                            return 1;
                        })))));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            TypingSender.tick(mc);
            if (pendingOpen) {
                pendingOpen = false;
                openScreen(mc);
            }
            while (openKey.consumeClick()) openScreen(mc);
            while (hatKey.consumeClick()) HatActions.wear(mc);
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(LumenCosmetics.ID, "typing"), TypingHud::render);
        LevelRenderEvents.COLLECT_SUBMITS.register(TypingBubble::collect);

        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof InventoryScreen) || !ClientConfig.get().showHatButton) return;
            SpriteIconButton hat = SpriteIconButton.builder(Component.translatable("lumencosmetics.button.hat", hatKey.getTranslatedKeyMessage()),
                    b -> HatActions.wear(client), true).size(BUTTON_SIZE, BUTTON_SIZE)
                    .sprite(Identifier.fromNamespaceAndPath(LumenCosmetics.ID, "hat"), 16, 16).build();
            hat.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                    Component.translatable("lumencosmetics.button.hat", hatKey.getTranslatedKeyMessage())));
            // The player can hide or drag it (Mod Menu, LumenUI, "Screen buttons").
            UiButtons.add(screen, LumenCosmetics.ID + ":hat", "lumencosmetics.screen_button.hat", hat, () -> defaultPos(screen));
        });
    }

    /** Left of the inventory window, level with the head slot; follows the window when the recipe book opens. */
    private static int[] defaultPos(net.minecraft.client.gui.screens.Screen screen) {
        AbstractContainerScreenAccessor win = (AbstractContainerScreenAccessor) screen;
        return new int[]{Math.max(2, win.lumencosmetics$leftPos() - BUTTON_SIZE - 2), win.lumencosmetics$topPos() + 8};
    }

    private static void openScreen(Minecraft mc) {
        if (mc.gui.screen() != null) return;
        if (!FabricLoader.getInstance().isModLoaded("lumenui")) {
            if (mc.player != null) mc.player.sendOverlayMessage(Component.translatable("lumencosmetics.need_lumenui"));
            return;
        }
        LibGate.openCosmetics(mc);
    }

    private static void onCatalog(Minecraft mc, CatalogPayload payload) {
        String previous = ClientState.selected();
        ClientState.setCatalog(payload);
        ClientConfig cfg = ClientConfig.get();
        String remembered = PresetList.remember(cfg.lastPreset, previous, payload.selected());
        if (!remembered.equals(cfg.lastPreset)) {
            cfg.lastPreset = remembered;
            ClientConfig.save();
        }
        // first catalog of a connection: bring back the preset the player had last time
        if (ClientState.takeAutoApply() && cfg.rememberPreset && payload.selected().isEmpty() && !cfg.lastPreset.isEmpty()
                && payload.presets().stream().anyMatch(e -> e.id().equals(cfg.lastPreset)) && mc.player != null) {
            mc.player.connection.sendCommand("lumen particles set \"" + cfg.lastPreset + "\"");
        }
    }
}
