package dev.lumenmc.cosmetics.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * One-time copy of the pre-0.3.0 config (mod id was "cosmetics") to the new "lumencosmetics" names.
 * Never deletes the old files and never overwrites a new one, so it is safe to call on every start.
 * Includes the per-player particle selections (particle-selection.json lives inside the folder).
 */
public final class ConfigMigration {
    private ConfigMigration() {
    }

    /** Returns the names (relative to configDir) that were copied. */
    public static List<String> migrate(Path configDir) throws IOException {
        List<String> copied = new java.util.ArrayList<>();
        copyFile(configDir, "cosmetics.json", "lumencosmetics.json", copied);
        copyFile(configDir, "cosmetics-client.json", "lumencosmetics-client.json", copied);
        Path oldDir = configDir.resolve("cosmetics");
        Path newDir = configDir.resolve("lumencosmetics");
        if (Files.isDirectory(oldDir) && !Files.exists(newDir)) {
            try (Stream<Path> walk = Files.walk(oldDir)) {
                for (Path p : (Iterable<Path>) walk::iterator) {
                    Path target = newDir.resolve(oldDir.relativize(p).toString());
                    if (Files.isDirectory(p)) Files.createDirectories(target);
                    else Files.copy(p, target);
                }
            }
            copied.add("cosmetics/");
        }
        return copied;
    }

    private static void copyFile(Path dir, String from, String to, List<String> copied) throws IOException {
        Path src = dir.resolve(from);
        Path dst = dir.resolve(to);
        if (Files.isRegularFile(src) && !Files.exists(dst)) {
            Files.copy(src, dst);
            copied.add(from);
        }
    }
}
