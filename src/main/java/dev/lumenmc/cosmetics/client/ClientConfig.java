package dev.lumenmc.cosmetics.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.lumenmc.cosmetics.LumenCosmetics;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** config/lumencosmetics-client.json. Edited from the options screen (Mod Menu) or the Chat tab. */
public final class ClientConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static ClientConfig instance = new ClientConfig();
    private static final java.util.Set<String> ANCHORS = java.util.Set.of("TOP_LEFT", "TOP_RIGHT", "BOTTOM_LEFT", "BOTTOM_RIGHT");

    // Typing
    public boolean sendTyping = true;
    public boolean ignoreCommands = true;
    public boolean showOwnTyping = false;
    public boolean showTypingList = true;
    public String listAnchor = "TOP_RIGHT";
    public boolean showBubble = true;
    public double bubbleScale = 1.0;
    // Particles
    public List<String> favorites = new ArrayList<>();
    public boolean rememberPreset = true;
    public String lastPreset = "";
    // Hat
    public boolean showHatButton = true;
    public boolean confirmHatReplace = true;
    // Interface
    public boolean toasts = true;

    public static ClientConfig get() {
        return instance;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("lumencosmetics-client.json");
    }

    public static void load() {
        LumenCosmetics.migrateConfig();
        load(file());
    }

    /** A broken file is left untouched (defaults apply for this session), so the user can fix it. */
    public static void load(Path file) {
        try {
            if (Files.exists(file)) {
                ClientConfig read = GSON.fromJson(Files.readString(file), ClientConfig.class);
                if (read != null) instance = read;
            }
        } catch (IOException | RuntimeException e) {
            LumenCosmetics.LOGGER.error("Could not read {}, using defaults", file, e);
            instance.clamp();
            return;
        }
        instance.clamp();
        save(file);
    }

    public void clamp() {
        if (favorites == null) favorites = new ArrayList<>();
        if (lastPreset == null) lastPreset = "";
        // the options screen does Anchor.valueOf(listAnchor): anything else would crash it
        if (listAnchor == null || !ANCHORS.contains(listAnchor)) listAnchor = "TOP_RIGHT";
        bubbleScale = Double.isNaN(bubbleScale) ? 1.0 : Math.max(0.5, Math.min(2.0, bubbleScale));
    }

    public static void save() {
        save(file());
    }

    private static void save(Path file) {
        try {
            Files.writeString(file, GSON.toJson(instance));
        } catch (IOException e) {
            LumenCosmetics.LOGGER.error("Could not save {}", file, e);
        }
    }
}
