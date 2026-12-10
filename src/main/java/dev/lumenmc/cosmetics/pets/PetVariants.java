package dev.lumenmc.cosmetics.pets;

import java.util.List;
import java.util.Map;

/**
 * The real vanilla variants of each pet entity (26.3): the cat's coats, wolf, fox, parrot, rabbit and axolotl colours, and the
 * temperate/cold/warm variants of chicken, pig, cow and frog. Pure data: no Minecraft types, so it is unit tested. A variant is
 * applied by merging a one-key SNBT compound into the entity before it is created.
 */
public final class PetVariants {
    /** {@code icon} is a vanilla item id shown in the chooser menu; {@code english} is the text for clients without the mod. */
    public record Variant(String id, String english, String icon) {
    }

    /** How the variant id is written into the entity's NBT: {@code key:"prefix+id"}. */
    private record Spec(String key, String prefix, List<Variant> list, List<Integer> numbers, String template) {
        Spec(String key, String prefix, List<Variant> list) {
            this(key, prefix, list, null, null);
        }

        Spec(String key, String prefix, List<Variant> list, List<Integer> numbers) {
            this(key, prefix, list, numbers, null);
        }
    }

    /** A variant that needs more than one NBT key (a panda's two genes, a villager's data): {@code %s} is the variant id. */
    private static Spec templated(String template, List<Variant> list) {
        return new Spec("", "", list, null, template);
    }

    private static Variant v(String id, String english, String icon) {
        return new Variant(id, english, icon);
    }

    private static final List<Variant> CLIMATE = List.of(v("temperate", "Temperate", "minecraft:grass_block"),
            v("cold", "Cold", "minecraft:snow_block"), v("warm", "Warm", "minecraft:sand"));

    private static final Map<String, Spec> SPECS = Map.ofEntries(
            Map.entry("minecraft:cat", new Spec("variant", "minecraft:", List.of(
                    v("tabby", "Tabby", "minecraft:brown_wool"), v("black", "Black", "minecraft:black_wool"),
                    v("red", "Red", "minecraft:orange_wool"), v("siamese", "Siamese", "minecraft:light_gray_wool"),
                    v("british_shorthair", "British Shorthair", "minecraft:gray_wool"), v("calico", "Calico", "minecraft:yellow_wool"),
                    v("persian", "Persian", "minecraft:white_wool"), v("ragdoll", "Ragdoll", "minecraft:light_blue_wool"),
                    v("white", "White", "minecraft:white_concrete"), v("jellie", "Jellie", "minecraft:cyan_wool"),
                    v("all_black", "All black", "minecraft:black_concrete")))),
            Map.entry("minecraft:wolf", new Spec("variant", "minecraft:", List.of(
                    v("pale", "Pale", "minecraft:white_wool"), v("spotted", "Spotted", "minecraft:yellow_terracotta"),
                    v("snowy", "Snowy", "minecraft:snow_block"), v("black", "Black", "minecraft:black_wool"),
                    v("ashen", "Ashen", "minecraft:light_gray_wool"), v("rusty", "Rusty", "minecraft:red_terracotta"),
                    v("woods", "Woods", "minecraft:brown_terracotta"), v("chestnut", "Chestnut", "minecraft:brown_wool"),
                    v("striped", "Striped", "minecraft:orange_terracotta")))),
            Map.entry("minecraft:fox", new Spec("Type", "", List.of(
                    v("red", "Red", "minecraft:orange_wool"), v("snow", "Snow", "minecraft:snow_block")))),
            Map.entry("minecraft:parrot", new Spec("Variant", "", List.of(
                    v("red_blue", "Red and blue", "minecraft:red_dye"), v("blue", "Blue", "minecraft:blue_dye"),
                    v("green", "Green", "minecraft:green_dye"), v("yellow_blue", "Yellow and blue", "minecraft:yellow_dye"),
                    v("gray", "Gray", "minecraft:gray_dye")), List.of(0, 1, 2, 3, 4))),
            Map.entry("minecraft:rabbit", new Spec("RabbitType", "", List.of(
                    v("brown", "Brown", "minecraft:brown_wool"), v("white", "White", "minecraft:white_wool"),
                    v("black", "Black", "minecraft:black_wool"), v("white_splotched", "Splotched", "minecraft:light_gray_wool"),
                    v("gold", "Gold", "minecraft:gold_ingot"), v("salt", "Salt and pepper", "minecraft:gray_wool"),
                    v("evil", "Evil", "minecraft:redstone")), List.of(0, 1, 2, 3, 4, 5, 99))),
            Map.entry("minecraft:axolotl", new Spec("Variant", "", List.of(
                    v("lucy", "Lucy", "minecraft:pink_dye"), v("wild", "Wild", "minecraft:brown_dye"),
                    v("gold", "Gold", "minecraft:yellow_dye"), v("cyan", "Cyan", "minecraft:cyan_dye"),
                    v("blue", "Blue", "minecraft:blue_dye")), List.of(0, 1, 2, 3, 4))),
            Map.entry("minecraft:chicken", new Spec("variant", "minecraft:", CLIMATE)),
            Map.entry("minecraft:pig", new Spec("variant", "minecraft:", CLIMATE)),
            Map.entry("minecraft:cow", new Spec("variant", "minecraft:", CLIMATE)),
            Map.entry("minecraft:frog", new Spec("variant", "minecraft:", CLIMATE)),
            // ---- added in 0.7.0 (the roster of decorative pets of SimplePets, as vanilla looks only) ----
            Map.entry("minecraft:sheep", new Spec("Color", "", List.of(
                    v("white", "White", "minecraft:white_wool"), v("orange", "Orange", "minecraft:orange_wool"),
                    v("magenta", "Magenta", "minecraft:magenta_wool"), v("light_blue", "Light blue", "minecraft:light_blue_wool"),
                    v("yellow", "Yellow", "minecraft:yellow_wool"), v("lime", "Lime", "minecraft:lime_wool"),
                    v("pink", "Pink", "minecraft:pink_wool"), v("gray", "Gray", "minecraft:gray_wool"),
                    v("light_gray", "Light gray", "minecraft:light_gray_wool"), v("cyan", "Cyan", "minecraft:cyan_wool"),
                    v("purple", "Purple", "minecraft:purple_wool"), v("blue", "Blue", "minecraft:blue_wool"),
                    v("brown", "Brown", "minecraft:brown_wool"), v("green", "Green", "minecraft:green_wool"),
                    v("red", "Red", "minecraft:red_wool"), v("black", "Black", "minecraft:black_wool")),
                    List.of(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15))),
            Map.entry("minecraft:llama", new Spec("Variant", "", List.of(
                    v("creamy", "Creamy", "minecraft:sand"), v("white", "White", "minecraft:white_wool"),
                    v("brown", "Brown", "minecraft:brown_wool"), v("gray", "Gray", "minecraft:gray_wool")), List.of(0, 1, 2, 3))),
            Map.entry("minecraft:horse", new Spec("Variant", "", List.of(
                    v("white", "White", "minecraft:white_wool"), v("creamy", "Creamy", "minecraft:sand"),
                    v("chestnut", "Chestnut", "minecraft:brown_terracotta"), v("brown", "Brown", "minecraft:brown_wool"),
                    v("black", "Black", "minecraft:black_wool"), v("gray", "Gray", "minecraft:gray_wool"),
                    v("dark_brown", "Dark brown", "minecraft:dark_oak_planks")), List.of(0, 1, 2, 3, 4, 5, 6))),
            Map.entry("minecraft:mooshroom", new Spec("Type", "", List.of(
                    v("red", "Red", "minecraft:red_mushroom"), v("brown", "Brown", "minecraft:brown_mushroom")))),
            Map.entry("minecraft:panda", templated("{MainGene:\"%s\",HiddenGene:\"%s\"}", List.of(
                    v("normal", "Normal", "minecraft:bamboo"), v("aggressive", "Aggressive", "minecraft:iron_sword"),
                    v("lazy", "Lazy", "minecraft:white_bed"), v("worried", "Worried", "minecraft:cobweb"),
                    v("playful", "Playful", "minecraft:slime_ball"), v("weak", "Weak", "minecraft:string"),
                    v("brown", "Brown", "minecraft:brown_wool")))),
            Map.entry("minecraft:villager", templated("{VillagerData:{type:\"minecraft:%s\",profession:\"minecraft:none\",level:1}}", List.of(
                    v("plains", "Plains", "minecraft:grass_block"), v("desert", "Desert", "minecraft:sand"),
                    v("jungle", "Jungle", "minecraft:jungle_log"), v("savanna", "Savanna", "minecraft:acacia_log"),
                    v("snow", "Snow", "minecraft:snow_block"), v("swamp", "Swamp", "minecraft:lily_pad"),
                    v("taiga", "Taiga", "minecraft:spruce_log")))));

    private PetVariants() {
    }

    private static String normalize(String entity) {
        return entity == null ? "" : entity.indexOf(':') < 0 ? "minecraft:" + entity : entity;
    }

    /** The variants of this entity type, empty when it has none (ocelot, bee, slime, allay, displays, ...). */
    public static List<Variant> of(String entity) {
        Spec s = SPECS.get(normalize(entity));
        return s == null ? List.of() : s.list();
    }

    public static boolean valid(String entity, String variant) {
        return find(entity, variant) != null;
    }

    public static Variant find(String entity, String variant) {
        for (Variant x : of(entity)) if (x.id().equals(variant)) return x;
        return null;
    }

    /** SNBT compound to merge over the skin's own NBT, or null for "" / an unknown variant (the skin's look stays). */
    public static String nbt(String entity, String variant) {
        Spec s = SPECS.get(normalize(entity));
        if (s == null || find(entity, variant) == null) return null;
        if (s.template() != null) return s.template().replace("%s", variant);
        if (s.numbers() != null) {
            // parrot, rabbit and axolotl still read their variant as the legacy number, not a name
            for (int i = 0; i < s.list().size(); i++) if (s.list().get(i).id().equals(variant)) return "{" + s.key() + ":" + s.numbers().get(i) + "}";
        }
        return "{" + s.key() + ":\"" + s.prefix() + variant + "\"}";
    }

    /** Lang key of a variant's name (shared across entities: "black" is the same word for cats and wolves). */
    public static String langKey(String variantId) {
        return "lumencosmetics.pet.variant." + variantId;
    }
}
