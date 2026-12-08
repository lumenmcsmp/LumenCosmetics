package dev.lumenmc.cosmetics.particles;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.lumenmc.cosmetics.LumenCosmetics;
import dev.lumenmc.cosmetics.config.BrokenFiles;
import dev.lumenmc.cosmetics.config.LumenCosmeticsConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Per-player selected particle, persisted in config/lumencosmetics/particle-selection.json (uuid -> preset id). */
public final class ParticleStore {
    private static final Gson GSON = new Gson();
    private static final Map<UUID, String> SELECTED = new ConcurrentHashMap<>();

    private ParticleStore() {
    }

    private static Path file() {
        return LumenCosmeticsConfig.dir().resolve("particle-selection.json");
    }

    public static void load() {
        SELECTED.clear();
        try {
            if (!Files.exists(file())) return;
            Map<String, String> raw = GSON.fromJson(Files.readString(file()), new TypeToken<Map<String, String>>() {}.getType());
            if (raw != null) raw.forEach((k, v) -> {
                try {
                    if (v != null) SELECTED.put(UUID.fromString(k), v);
                } catch (IllegalArgumentException e) {
                    LumenCosmetics.LOGGER.warn("Skipping bad uuid in {}", file());
                    BrokenFiles.preserve(file());
                }
            });
        } catch (IOException | RuntimeException e) {
            LumenCosmetics.LOGGER.error("Could not read particle selections", e);
            BrokenFiles.preserve(file());
        }
    }

    public static String get(UUID id) {
        return SELECTED.get(id);
    }

    public static void set(UUID id, String preset) {
        if (preset == null) SELECTED.remove(id);
        else SELECTED.put(id, preset);
        save();
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(file().getParent());
            Map<String, String> raw = new java.util.TreeMap<>();
            SELECTED.forEach((k, v) -> raw.put(k.toString(), v));
            Files.writeString(file(), GSON.toJson(raw));
        } catch (IOException e) {
            LumenCosmetics.LOGGER.error("Could not save particle selections", e);
        }
    }
}
