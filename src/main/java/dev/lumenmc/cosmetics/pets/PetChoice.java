package dev.lumenmc.cosmetics.pets;

/**
 * A player's saved pet: a skin id, an optional custom name ("" = none) and an optional variant id ("" = the skin's own look),
 * e.g. {@code tabby} for a cat. Files written before 0.5.0 have no variant and load as "".
 */
public record PetChoice(String skin, String name, String variant) {
    public PetChoice {
        if (name == null) name = "";
        if (variant == null) variant = "";
    }

    public PetChoice(String skin, String name) {
        this(skin, name, "");
    }

    public PetChoice withName(String newName) {
        return new PetChoice(skin, newName, variant);
    }

    public PetChoice withVariant(String newVariant) {
        return new PetChoice(skin, name, newVariant);
    }
}
