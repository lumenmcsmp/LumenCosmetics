package dev.lumenmc.cosmetics.client.hud;

import dev.lumenmc.cosmetics.client.ClientConfig;
import dev.lumenmc.cosmetics.client.ClientState;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** "Who is typing" list in a screen corner, for players whose client has the mod. */
public final class TypingHud {
    private static final int PAD = 4;
    private static final int MARGIN = 6;

    private TypingHud() {
    }

    /** Names to show, sorted, without ourselves unless asked. Pure given the lookup. */
    public static List<String> names(java.util.Collection<UUID> typing, UUID self, boolean showOwn,
                                     java.util.function.Function<UUID, String> nameOf) {
        List<String> out = new ArrayList<>();
        for (UUID id : typing) {
            if (id.equals(self) && !showOwn) continue;
            String n = nameOf.apply(id);
            if (n != null) out.add(n);
        }
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    /** Top-left corner of the box for an anchor name (TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT; else TOP_RIGHT). */
    public static int[] place(String anchor, int screenW, int screenH, int w, int h) {
        String a = anchor == null ? "" : anchor;
        int x = a.endsWith("LEFT") ? MARGIN : screenW - w - MARGIN;
        int y = a.startsWith("BOTTOM") ? screenH - h - MARGIN : MARGIN;
        return new int[]{Math.max(0, x), Math.max(0, y)};
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        ClientConfig cfg = ClientConfig.get();
        if (!cfg.showTypingList || mc.player == null || mc.gui.hud.isHidden() || mc.getConnection() == null) return;
        List<String> names = names(ClientState.typing(), mc.player.getUUID(), cfg.showOwnTyping, id -> {
            PlayerInfo info = mc.getConnection().getPlayerInfo(id);
            return info == null ? null : info.getProfile().name();
        });
        if (names.isEmpty()) return;
        int shown = Math.min(names.size(), 6);
        int w = 0;
        for (int i = 0; i < shown; i++) w = Math.max(w, mc.font.width("✎ " + names.get(i)));
        if (names.size() > shown) w = Math.max(w, mc.font.width("+" + (names.size() - shown)));
        int lines = shown + (names.size() > shown ? 1 : 0);
        int h = lines * 10 + PAD * 2 - 2;
        int bw = w + PAD * 2;
        int[] pos = place(cfg.listAnchor, g.guiWidth(), g.guiHeight(), bw, h);
        g.fill(pos[0], pos[1], pos[0] + bw, pos[1] + h, 0x88000000);
        int y = pos[1] + PAD;
        for (int i = 0; i < shown; i++, y += 10) g.text(mc.font, "\u270E " + names.get(i), pos[0] + PAD, y, 0xFFFFFFFF, true);
        if (names.size() > shown) g.text(mc.font, "+" + (names.size() - shown), pos[0] + PAD, y, 0xFFAAAAAA, true);
    }
}
