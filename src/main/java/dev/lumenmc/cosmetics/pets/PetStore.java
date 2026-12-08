package dev.lumenmc.cosmetics.pets;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.lumenmc.cosmetics.LumenCosmetics;
import dev.lumenmc.cosmetics.config.BrokenFiles;
import dev.lumenmc.cosmetics.config.LumenCosmeticsConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Per-player saved pets, config/lumencosmetics/pet-selection.json (uuid -> list of {skin, name}). An empty list means "dismissed". */
public final class PetStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static PetStore instance;

    private final Path file;
    private final Map<UUID, List<PetChoice>> data = new ConcurrentHashMap<>();

    public PetStore(Path file) {
        this.file = file;
    }

    public static PetStore get() {
        if (instance == null) {
            instance = new PetStore(LumenCosmeticsConfig.dir().resolve("pet-selection.json"));
            instance.load();
        }
        return instance;
    }

    public void load() {
        data.clear();
        try {
            if (!Files.exists(file)) return;
            Map<String, List<PetChoice>> raw = GSON.fromJson(Files.readString(file), new TypeToken<Map<String, List<PetChoice>>>() {}.getType());
            if (raw == null) return;
            raw.forEach((k, v) -> {
                try {
                    if (v == null) return;
                    List<PetChoice> pets = new ArrayList<>(v);
                    pets.removeIf(java.util.Objects::isNull);
                    data.put(UUID.fromString(k), pets);
                } catch (IllegalArgumentException e) {
                    LumenCosmetics.LOGGER.warn("Skipping bad uuid in {}", file);
                    BrokenFiles.preserve(file);
                }
            });
        } catch (IOException | RuntimeException e) {
            LumenCosmetics.LOGGER.error("Could not read pet selections", e);
            BrokenFiles.preserve(file);
        }
    }

    /** Saved pets, or null when the player never chose (the config default applies). */
    public List<PetChoice> get(UUID id) {
        List<PetChoice> l = data.get(id);
        return l == null ? null : List.copyOf(l);
    }

    public void set(UUID id, List<PetChoice> pets) {
        data.put(id, new ArrayList<>(pets));
        save();
    }

    private synchronized void save() {
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Map<String, List<PetChoice>> raw = new TreeMap<>();
            data.forEach((k, v) -> raw.put(k.toString(), v));
            Files.writeString(file, GSON.toJson(raw));
        } catch (IOException e) {
            LumenCosmetics.LOGGER.error("Could not save pet selections", e);
        }
    }
}
