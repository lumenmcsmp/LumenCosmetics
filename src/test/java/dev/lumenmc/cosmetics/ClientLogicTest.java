package dev.lumenmc.cosmetics;

import dev.lumenmc.cosmetics.client.PresetList;
import dev.lumenmc.cosmetics.client.hud.TypingHud;
import dev.lumenmc.cosmetics.net.CatalogPayload.Entry;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ClientLogicTest {
    private static final List<Entry> ALL = List.of(new Entry("heart", "Heart"), new Entry("flames", "Flames"), new Entry("zap", "Alpha Zap"));

    @Test
    void favoritesFirstThenByName() {
        List<String> ids = PresetList.view(ALL, Set.of("heart"), "").stream().map(Entry::id).toList();
        assertEquals(List.of("heart", "zap", "flames"), ids);
    }

    @Test
    void searchMatchesIdAndNameIgnoringCase() {
        assertEquals(List.of("zap"), PresetList.view(ALL, Set.of(), "ALPHA").stream().map(Entry::id).toList());
        assertEquals(List.of("flames"), PresetList.view(ALL, Set.of(), " flam ").stream().map(Entry::id).toList());
        assertEquals(3, PresetList.view(ALL, Set.of(), null).size());
    }

    @Test
    void typingNamesSkipSelfUnlessAskedAndUnknown() {
        UUID me = UUID.randomUUID(), a = UUID.randomUUID(), b = UUID.randomUUID(), ghost = UUID.randomUUID();
        var names = java.util.Map.of(me, "Me", a, "bob", b, "Alice");
        List<UUID> typing = List.of(me, a, b, ghost);
        assertEquals(List.of("Alice", "bob"), TypingHud.names(typing, me, false, names::get));
        assertEquals(List.of("Alice", "bob", "Me"), TypingHud.names(typing, me, true, names::get));
    }

    @Test
    void hudAnchors() {
        assertArrayEquals(new int[]{6, 6}, TypingHud.place("TOP_LEFT", 400, 300, 50, 20));
        assertArrayEquals(new int[]{344, 6}, TypingHud.place("TOP_RIGHT", 400, 300, 50, 20));
        assertArrayEquals(new int[]{6, 274}, TypingHud.place("BOTTOM_LEFT", 400, 300, 50, 20));
        assertArrayEquals(new int[]{344, 274}, TypingHud.place("BOTTOM_RIGHT", 400, 300, 50, 20));
        assertArrayEquals(new int[]{344, 6}, TypingHud.place("nonsense", 400, 300, 50, 20));
    }
}
