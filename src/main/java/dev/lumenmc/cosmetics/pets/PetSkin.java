package dev.lumenmc.cosmetics.pets;

/**
 * One entry of config/lumencosmetics/pets.json. {@code entity} is any vanilla Mob, display entity or armor stand;
 * {@code nbt} is optional SNBT merged into the entity (variant, item of an item_display, ...); {@code scale} resizes living entities.
 */
public record PetSkin(String id, String name, String entity, String nbt, double scale) {
    public PetSkin {
        if (nbt == null) nbt = "";
        if (scale <= 0 || Double.isNaN(scale)) scale = 1.0;
        scale = Math.min(scale, 4.0);
    }
}
