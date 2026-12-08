package dev.lumenmc.cosmetics.particles;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.lumenmc.cosmetics.LumenCosmetics;
import dev.lumenmc.cosmetics.config.LumenCosmeticsConfig;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

/** Loads particle presets from config/lumencosmetics/particles and plays each player's selected one every tick. */
public final class ParticleManager {
    public static final Path FOLDER = LumenCosmeticsConfig.dir().resolve("particles");
    private static final String SUFFIX = ".json";

    private static volatile Map<String, MagicParticle> particles = Map.of();

    private ParticleManager() {
    }

    private static boolean hooked;

    /** Called when a server (dedicated or integrated) is starting; safe to call on every start. */
    public static void init() {
        copyDefaults();
        load();
        ParticleStore.load();
        if (!hooked) {
            hooked = true;
            ServerTickEvents.START_SERVER_TICK.register(ParticleManager::tick);
        }
    }

    /** First run only: copy the bundled presets and images next to the config. */
    private static void copyDefaults() {
        if (Files.exists(FOLDER)) return;
        Path src = FabricLoader.getInstance().getModContainer(LumenCosmetics.ID).orElseThrow()
                .findPath("lumencosmetics-defaults/particles").orElse(null);
        if (src == null) {
            LumenCosmetics.LOGGER.warn("No default particles bundled");
            return;
        }
        try (Stream<Path> walk = Files.walk(src)) {
            for (Path p : (Iterable<Path>) walk::iterator) {
                Path target = FOLDER.resolve(src.relativize(p).toString());
                if (Files.isDirectory(p)) Files.createDirectories(target);
                else Files.copy(p, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            LumenCosmetics.LOGGER.error("Failed to copy default particles", e);
        }
    }

    /** Reads every preset; a broken file is logged and skipped instead of aborting the whole reload. */
    public static boolean load() {
        Map<String, MagicParticle> loaded = new TreeMap<>();
        boolean ok = true;
        try {
            Files.createDirectories(FOLDER);
        } catch (IOException e) {
            LumenCosmetics.LOGGER.error("Could not create {}", FOLDER, e);
            return false;
        }
        try (Stream<Path> files = Files.list(FOLDER)) {
            for (Path file : (Iterable<Path>) files.filter(f -> f.getFileName().toString().endsWith(SUFFIX))::iterator) {
                String name = file.getFileName().toString();
                String id = name.substring(0, name.length() - SUFFIX.length());
                try {
                    JsonElement json = JsonParser.parseString(Files.readString(file));
                    DataResult<MagicParticle> r = MagicParticle.CODEC.parse(JsonOps.INSTANCE, json);
                    loaded.put(id, r.getOrThrow());
                } catch (Exception e) {
                    LumenCosmetics.LOGGER.error("Failed to load particle \"{}\": {}", id, e.getMessage());
                    ok = false;
                }
            }
        } catch (IOException e) {
            LumenCosmetics.LOGGER.error("Could not read {}", FOLDER, e);
            return false;
        }
        particles = Map.copyOf(loaded);
        LumenCosmetics.LOGGER.info("Loaded {} particle presets", loaded.size());
        return ok;
    }

    private static void tick(MinecraftServer server) {
        if (!LumenCosmeticsConfig.get().particles) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator()) continue;
            String id = ParticleStore.get(player.getUUID());
            if (id == null) continue;
            MagicParticle p = particles.get(id);
            if (p != null && CatalogService.mayShow(id, node -> Permissions.check(player, node, true))) {
                p.display(player.createCommandSourceStack());
            }
        }
    }

    public static Map<String, MagicParticle> particles() {
        return particles;
    }

}
