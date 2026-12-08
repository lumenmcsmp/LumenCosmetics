package dev.lumenmc.cosmetics.pets;

/** A player's saved pet: a skin id plus an optional custom name ("" = none). */
public record PetChoice(String skin, String name) {
    public PetChoice {
        if (name == null) name = "";
    }
}
