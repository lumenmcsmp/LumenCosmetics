package dev.lumenmc.cosmetics.client;

import dev.lumenmc.cosmetics.mixin.ChatScreenAccessor;
import dev.lumenmc.cosmetics.typing.TypingPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;

/** Tells the server whether this player is typing a chat message. Optional: the server works without it. */
public final class TypingSender {
    private static final long HEARTBEAT_MS = 2000;
    private static boolean sentTyping;
    private static long lastSent;

    private TypingSender() {
    }

    /** Pure rule, unit tested: typing means non-blank text, and (if asked) not a /command. */
    public static boolean isTyping(String text, boolean ignoreCommands) {
        return text != null && !text.isBlank() && !(ignoreCommands && text.startsWith("/"));
    }

    public static void reset() {
        sentTyping = false;
    }

    public static void tick(Minecraft mc) {
        ClientConfig cfg = ClientConfig.get();
        boolean typing = cfg.sendTyping && mc.gui.screen() instanceof ChatScreen chat
                && isTyping(((ChatScreenAccessor) chat).lumencosmetics$input().getValue(), cfg.ignoreCommands);
        long now = System.currentTimeMillis();
        if (typing && (!sentTyping || now - lastSent >= HEARTBEAT_MS)) {
            send(true, now);
        } else if (!typing && sentTyping) {
            send(false, now);
        }
    }

    private static void send(boolean typing, long now) {
        if (ClientPlayNetworking.canSend(TypingPayload.TYPE)) {
            ClientPlayNetworking.send(new TypingPayload(typing));
            lastSent = now;
        }
        sentTyping = typing;
    }
}
