package dev.lumenmc.cosmetics.pets;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.lumenmc.cosmetics.LumenCosmetics;
import dev.lumenmc.cosmetics.config.LumenCosmeticsConfig;
import dev.lumenmc.cosmetics.net.PetCatalogPayload;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The selectable looks, config/lumencosmetics/pets.json. Written with defaults on first run. */
public final class PetSkins {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static Map<String, PetSkin> skins = new LinkedHashMap<>();

    private PetSkins() {
    }

    public static List<PetSkin> defaults() {
        return List.of(
                new PetSkin("cat", "Kitten", "minecraft:cat", "", 0.6),
                new PetSkin("ocelot", "Ocelot", "minecraft:ocelot", "", 0.6),
                new PetSkin("fox", "Fox", "minecraft:fox", "", 0.7),
                new PetSkin("parrot", "Parrot", "minecraft:parrot", "{Variant:2}", 1.0),
                new PetSkin("bunny", "Bunny", "minecraft:rabbit", "", 1.0),
                new PetSkin("chick", "Chick", "minecraft:chicken", "", 0.7),
                new PetSkin("slime", "Tiny slime", "minecraft:slime", "{Size:0}", 1.0),
                new PetSkin("allay", "Allay", "minecraft:allay", "", 0.8),
                new PetSkin("bee", "Bee", "minecraft:bee", "", 1.0),
                new PetSkin("axolotl", "Axolotl", "minecraft:axolotl", "", 0.8),
                new PetSkin("star", "Floating star", "minecraft:item_display",
                        "{item:{id:\"minecraft:nether_star\",count:1},teleport_duration:3,billboard:\"center\"}", 1.0));
    }

    /** Version of the default list. A pets.json written by an older version gets the skins added since (once), never overwritten. */
    public static final int DEFAULTS_VERSION = 2;

    /** Skins added in version 2 (0.7.0), on top of {@link #defaults()}: more of the animals players asked for. */
    public static List<PetSkin> addedInV2() {
        return List.of(
                new PetSkin("wolf", "Puppy", "minecraft:wolf", "", 0.6),
                new PetSkin("pig", "Piglet", "minecraft:pig", "", 0.5),
                new PetSkin("cow", "Calf", "minecraft:cow", "", 0.5),
                new PetSkin("mooshroom", "Mooshroom", "minecraft:mooshroom", "", 0.5),
                new PetSkin("sheep", "Lamb", "minecraft:sheep", "", 0.6),
                new PetSkin("frog", "Frog", "minecraft:frog", "", 1.0),
                new PetSkin("llama", "Llama", "minecraft:llama", "", 0.45),
                new PetSkin("horse", "Pony", "minecraft:horse", "", 0.45),
                new PetSkin("panda", "Panda", "minecraft:panda", "", 0.5),
                new PetSkin("villager", "Tiny villager", "minecraft:villager", "", 0.5),
                new PetSkin("turtle", "Turtle", "minecraft:turtle", "", 0.8),
                new PetSkin("goat", "Goat", "minecraft:goat", "", 0.55),
                new PetSkin("polar_bear", "Polar cub", "minecraft:polar_bear", "", 0.45),
                new PetSkin("armadillo", "Armadillo", "minecraft:armadillo", "", 0.9),
                new PetSkin("snow_golem", "Snowman", "minecraft:snow_golem", "", 0.5),
                new PetSkin("glow_squid", "Glow squid", "minecraft:glow_squid", "", 0.5),
                new PetSkin("bat", "Bat", "minecraft:bat", "", 1.0),
                new PetSkin("magma", "Tiny magma cube", "minecraft:magma_cube", "{Size:0}", 1.0),
                new PetSkin("vex", "Vex", "minecraft:vex", "", 0.7),
                new PetSkin("heart", "Floating heart", "minecraft:item_display",
                        "{item:{id:\"minecraft:heart_of_the_sea\",count:1},teleport_duration:3,billboard:\"center\"}", 1.0),
                new PetSkin("totem", "Floating totem", "minecraft:item_display",
                        "{item:{id:\"minecraft:totem_of_undying\",count:1},teleport_duration:3,billboard:\"center\"}", 1.0),
                new PetSkin("flame", "Floating flame", "minecraft:item_display",
                        "{item:{id:\"minecraft:blaze_powder\",count:1},teleport_duration:3,billboard:\"center\"}", 1.0));
    }

    /** Pure: the default skins of every version up to now. */
    public static List<PetSkin> allDefaults() {
        List<PetSkin> out = new ArrayList<>(defaults());
        out.addAll(addedInV2());
        return out;
    }

    /** Pure: {@code existing} plus the defaults whose id it does not have yet (a skin Lei removed by hand comes back only through this one-time migration). */
    public static List<PetSkin> withMissingDefaults(List<PetSkin> existing) {
        List<PetSkin> out = new ArrayList<>(existing == null ? List.of() : existing);
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (PetSkin s : out) if (s != null && s.id() != null) ids.add(s.id());
        for (PetSkin d : allDefaults()) if (ids.add(d.id())) out.add(d);
        return out;
    }

    public static void load() {
        Path file = LumenCosmeticsConfig.dir().resolve("pets.json");
        List<PetSkin> list;
        try {
            Path marker = file.resolveSibling("pets.defaults-version");
            if (Files.exists(file)) {
                list = GSON.fromJson(Files.readString(file), new TypeToken<List<PetSkin>>() {}.getType());
                int seen = 1;
                try {
                    if (Files.exists(marker)) seen = Integer.parseInt(Files.readString(marker).trim());
                } catch (NumberFormatException ignored) {
                    // unreadable marker: treated as the first version
                }
                if (seen < DEFAULTS_VERSION && list != null) {
                    list = withMissingDefaults(list);
                    Files.writeString(file, GSON.toJson(list));
                    Files.writeString(marker, Integer.toString(DEFAULTS_VERSION));
                    LumenCosmetics.LOGGER.info("pets.json: added the pet looks introduced in version {}", DEFAULTS_VERSION);
                }
            } else {
                list = allDefaults();
                Files.createDirectories(file.getParent());
                Files.writeString(file, GSON.toJson(list));
                Files.writeString(marker, Integer.toString(DEFAULTS_VERSION));
            }
        } catch (IOException | RuntimeException e) {
            LumenCosmetics.LOGGER.error("Could not read {}, using defaults", file, e);
            list = defaults();
        }
        skins = parse(list);
    }

    /** Pure: drops entries with a missing id or entity and blocked entities; later duplicates lose. */
    public static Map<String, PetSkin> parse(List<PetSkin> list) {
        Map<String, PetSkin> out = new LinkedHashMap<>();
        if (list == null) return out;
        for (PetSkin s : new ArrayList<>(list)) {
            if (s == null || s.id() == null || s.id().isBlank() || s.entity() == null || s.entity().isBlank()) continue;
            // "wither" and "minecraft:wither" are the same entity
            String entity = s.entity().indexOf(':') < 0 ? "minecraft:" + s.entity() : s.entity();
            if (PetLogic.BLOCKED_ENTITIES.contains(entity)) continue;
            if (s.id().length() > PetCatalogPayload.MAX_STRING || entity.length() > PetCatalogPayload.MAX_STRING) {
                LumenCosmetics.LOGGER.warn("Skipping pet skin with an id or entity longer than {} characters", PetCatalogPayload.MAX_STRING);
                continue;
            }
            String name = s.name() == null || s.name().isBlank() ? s.id() : s.name();
            out.putIfAbsent(s.id(), new PetSkin(s.id(), PetLogic.truncate(name, PetCatalogPayload.MAX_STRING), entity, s.nbt(), s.scale()));
        }
        return out;
    }

    public static Map<String, PetSkin> all() {
        return skins;
    }

    public static PetSkin get(String id) {
        return skins.get(id);
    }
}
