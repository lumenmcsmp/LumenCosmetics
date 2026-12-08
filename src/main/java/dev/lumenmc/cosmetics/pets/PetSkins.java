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

    public static void load() {
        Path file = LumenCosmeticsConfig.dir().resolve("pets.json");
        List<PetSkin> list;
        try {
            if (Files.exists(file)) {
                list = GSON.fromJson(Files.readString(file), new TypeToken<List<PetSkin>>() {}.getType());
            } else {
                list = defaults();
                Files.createDirectories(file.getParent());
                Files.writeString(file, GSON.toJson(list));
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
