package dev.lumenmc.cosmetics.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.lumenmc.cosmetics.LumenCosmetics;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** config/lumencosmetics.json: one toggle per module plus module options. */
public final class LumenCosmeticsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static LumenCosmeticsConfig instance = new LumenCosmeticsConfig();

    public boolean hat = true;
    public boolean particles = true;
    public boolean typing = true;
    public boolean pets = true;
    /** /lumen namecolor: name colours kept by this mod (team packets and display names, never the server's scoreboard). */
    public boolean nameColors = true;

    /** Pets one player may have out at once (summoning another replaces the oldest). */
    public int maxPetsPerPlayer = 1;
    /** Skin id (from pets.json) given to players who never chose, e.g. those without the client mod. "" = none. */
    public String defaultPetSkin = "";
    /** Blocks from the owner at which a following pet stops. */
    public double petFollowDistance = 2.0;

    /** Item ids nobody may wear with /lumen hat (e.g. "minecraft:tnt"), unless they have cosmetics.hat.prevent.bypass. */
    public List<String> hatBlockedItems = new ArrayList<>();

    public static LumenCosmeticsConfig get() {
        return instance;
    }

    public static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve("lumencosmetics");
    }

    public static void load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("lumencosmetics.json");
        try {
            if (Files.exists(file)) {
                LumenCosmeticsConfig read = GSON.fromJson(Files.readString(file), LumenCosmeticsConfig.class);
                if (read != null) instance = read;
            }
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(instance));
        } catch (IOException | RuntimeException e) {
            LumenCosmetics.LOGGER.error("Could not read {}, using defaults", file, e);
        }
        instance.sanitize();
    }

    /** Keeps hand edited values usable (the file itself is left as the admin wrote it). */
    public void sanitize() {
        if (hatBlockedItems == null) hatBlockedItems = new ArrayList<>();
        maxPetsPerPlayer = Math.max(0, Math.min(maxPetsPerPlayer, dev.lumenmc.cosmetics.net.PetCatalogPayload.MAX_ACTIVE));
        petFollowDistance = Double.isNaN(petFollowDistance) ? 2.0 : Math.max(0.5, Math.min(petFollowDistance, 10.0));
    }
}
