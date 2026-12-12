package dev.lumenmc.cosmetics.client;

import dev.lumenmc.cosmetics.net.CatalogPayload.Entry;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Pure logic of the particle picker: favorites first, then by name; case-insensitive search on id and name. */
public final class PresetList {
    private PresetList() {
    }

    /**
     * Preset to re-apply on the next join after a catalog update: follows changes made by command during the session
     * (otherwise "/lumen particles disable" would be undone on rejoin). The first catalog has previous = "" and keeps it.
     */
    public static String remember(String last, String previous, String selected) {
        if (!selected.isEmpty()) return selected;
        return previous.isEmpty() ? last : "";
    }

    public static List<Entry> view(List<Entry> all, Set<String> favorites, String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        Comparator<Entry> order = Comparator.<Entry, Boolean>comparing(e -> !favorites.contains(e.id()))
                .thenComparing(e -> e.name().toLowerCase(Locale.ROOT)).thenComparing(Entry::id);
        return all.stream()
                .filter(e -> q.isEmpty() || e.id().toLowerCase(Locale.ROOT).contains(q) || e.name().toLowerCase(Locale.ROOT).contains(q))
                .sorted(order).toList();
    }
}
