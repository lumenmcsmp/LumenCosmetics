package dev.lumenmc.cosmetics.namecolor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.lumenmc.cosmetics.LumenCosmetics;
import dev.lumenmc.cosmetics.config.LumenCosmeticsConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.world.scores.TeamColor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The colour of each player's name, kept by this mod in {@code config/lumencosmetics/name-colors.json} and shown without ever touching the
 * server's scoreboard: nametags and the tab list get per-client team packets ({@link NameTags}), chat and death messages get the colour in
 * the player's display name. The 16 vanilla chat colours only.
 */
public final class NameColors {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Map<UUID, TeamColor> colors = new LinkedHashMap<>();

    /** The chat style for a colour (TeamColor and ChatFormatting share their constant names). */
    public static ChatFormatting style(TeamColor c) {
        return ChatFormatting.valueOf(c.name());
    }

    private NameColors() {
    }

    /** The colours players can pick, in the order shown by tab completion. */
    public static final List<TeamColor> PALETTE = List.of(TeamColor.WHITE, TeamColor.YELLOW, TeamColor.GOLD,
            TeamColor.RED, TeamColor.DARK_RED, TeamColor.LIGHT_PURPLE, TeamColor.DARK_PURPLE,
            TeamColor.BLUE, TeamColor.DARK_BLUE, TeamColor.AQUA, TeamColor.DARK_AQUA,
            TeamColor.GREEN, TeamColor.DARK_GREEN, TeamColor.GRAY, TeamColor.DARK_GRAY, TeamColor.BLACK);

    /** Spanish names and the names the old scoreboard teams of the server used, so nobody has to learn the vanilla ids. */
    private static final Map<String, TeamColor> ALIASES = Map.ofEntries(
            Map.entry("blanco", TeamColor.WHITE), Map.entry("amarillo", TeamColor.YELLOW),
            Map.entry("naranja", TeamColor.GOLD), Map.entry("orange", TeamColor.GOLD), Map.entry("dorado", TeamColor.GOLD),
            Map.entry("rojo", TeamColor.RED), Map.entry("rojo_oscuro", TeamColor.DARK_RED),
            Map.entry("magenta", TeamColor.LIGHT_PURPLE), Map.entry("rosa", TeamColor.LIGHT_PURPLE),
            Map.entry("violeta", TeamColor.DARK_PURPLE), Map.entry("morado", TeamColor.DARK_PURPLE), Map.entry("purple", TeamColor.DARK_PURPLE),
            Map.entry("azul_claro", TeamColor.BLUE), Map.entry("azul", TeamColor.DARK_BLUE),
            Map.entry("cyan", TeamColor.AQUA), Map.entry("aguamarina", TeamColor.AQUA),
            Map.entry("celeste", TeamColor.DARK_AQUA), Map.entry("lightblue", TeamColor.DARK_AQUA),
            Map.entry("verde", TeamColor.GREEN), Map.entry("verde_oscuro", TeamColor.DARK_GREEN),
            Map.entry("gris", TeamColor.GRAY), Map.entry("gris_oscuro", TeamColor.DARK_GRAY), Map.entry("negro", TeamColor.BLACK));

    /** Pure: a colour from its vanilla id ("dark_aqua"), a Spanish name or an old team name; empty when it is not one of the 16. */
    public static Optional<TeamColor> parse(String raw) {
        if (raw == null) return Optional.empty();
        String s = raw.trim().toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        for (TeamColor c : PALETTE) if (c.getSerializedName().equals(s)) return Optional.of(c);
        return Optional.ofNullable(ALIASES.get(s));
    }

    public static TeamColor get(UUID id) {
        return colors.get(id);
    }

    public static boolean has(UUID id) {
        return colors.containsKey(id);
    }

    /** Sets (or, with null, clears) a colour and saves. */
    public static void set(UUID id, TeamColor color) {
        if (color == null) colors.remove(id);
        else colors.put(id, color);
        save();
    }

    public static Map<UUID, TeamColor> all() {
        return java.util.Collections.unmodifiableMap(colors);
    }

    private static Path file() {
        return LumenCosmeticsConfig.dir().resolve("name-colors.json");
    }

    public static void load() {
        colors = parseFile(file());
    }

    /** Pure-ish: reads the file; broken or unknown entries are dropped, a missing file is empty. */
    static Map<UUID, TeamColor> parseFile(Path file) {
        Map<UUID, TeamColor> out = new LinkedHashMap<>();
        try {
            if (!Files.exists(file)) return out;
            Map<String, String> raw = GSON.fromJson(Files.readString(file), new TypeToken<Map<String, String>>() {}.getType());
            if (raw == null) return out;
            for (var e : raw.entrySet()) {
                try {
                    parse(e.getValue()).ifPresent(c -> out.put(UUID.fromString(e.getKey()), c));
                } catch (IllegalArgumentException ignored) {
                    // not a uuid: skipped
                }
            }
        } catch (IOException | RuntimeException e) {
            LumenCosmetics.LOGGER.error("Could not read {}, name colours start empty", file, e);
        }
        return out;
    }

    private static void save() {
        Map<String, String> raw = new LinkedHashMap<>();
        colors.forEach((k, v) -> raw.put(k.toString(), v.getSerializedName()));
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(raw));
        } catch (IOException e) {
            LumenCosmetics.LOGGER.error("Could not save {}", file(), e);
        }
    }

    /** Test hook: replaces the in-memory table. */
    static void replaceForTest(Map<UUID, TeamColor> table) {
        colors = new LinkedHashMap<>(table);
    }
}
