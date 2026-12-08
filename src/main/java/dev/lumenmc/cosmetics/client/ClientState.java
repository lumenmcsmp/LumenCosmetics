package dev.lumenmc.cosmetics.client;

import dev.lumenmc.cosmetics.net.CatalogPayload;
import dev.lumenmc.cosmetics.typing.TypingTimeouts;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/** What the connected server told us. Reset on disconnect. */
public final class ClientState {
    /** The server sends explicit stop events; this only covers a lost packet. */
    private static final TypingTimeouts TYPING = new TypingTimeouts(8000);
    private static List<CatalogPayload.Entry> presets = List.of();
    private static String selected = "";
    private static boolean catalogSeen;
    private static boolean autoApplied;
    private static dev.lumenmc.cosmetics.net.PetCatalogPayload pets;

    private ClientState() {
    }

    public static void reset() {
        presets = List.of();
        selected = "";
        catalogSeen = false;
        autoApplied = false;
        pets = null;
        TYPING.expire(Long.MAX_VALUE);
    }

    public static void setCatalog(CatalogPayload p) {
        presets = List.copyOf(p.presets());
        selected = p.selected();
        catalogSeen = true;
    }

    public static void setPets(dev.lumenmc.cosmetics.net.PetCatalogPayload p) {
        pets = p;
    }

    /** The server's pet catalog, or null when the server has no pets module. */
    public static dev.lumenmc.cosmetics.net.PetCatalogPayload pets() {
        return pets;
    }

    public static boolean hasCatalog() {
        return catalogSeen;
    }

    public static List<CatalogPayload.Entry> presets() {
        return presets;
    }

    public static String selected() {
        return selected;
    }

    /** True once per connection, when the remembered preset should be re-applied. */
    public static boolean takeAutoApply() {
        if (autoApplied) return false;
        autoApplied = true;
        return true;
    }

    public static void setTyping(UUID id, boolean typing) {
        TYPING.set(id, typing, System.currentTimeMillis());
    }

    /** Players typing right now (expired ones are dropped). */
    public static Set<UUID> typing() {
        TYPING.expire(System.currentTimeMillis());
        return new java.util.HashSet<>(TYPING.active());
    }

    public static boolean isTyping(UUID id) {
        TYPING.expire(System.currentTimeMillis());
        return TYPING.isTyping(id);
    }

}
