package dev.lumenmc.cosmetics;

import dev.lumenmc.cosmetics.config.ConfigMigration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ConfigMigrationTest {
    @Test
    void copiesOnceAndKeepsOld(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("cosmetics.json"), "{\"hat\":false}");
        Files.writeString(dir.resolve("cosmetics-client.json"), "{\"toasts\":false}");
        Files.createDirectories(dir.resolve("cosmetics/particles"));
        Files.writeString(dir.resolve("cosmetics/particle-selection.json"), "{\"u\":\"heart\"}");
        Files.writeString(dir.resolve("cosmetics/particles/heart.json"), "{}");

        assertEquals(3, ConfigMigration.migrate(dir).size());
        assertEquals("{\"hat\":false}", Files.readString(dir.resolve("lumencosmetics.json")));
        assertEquals("{\"toasts\":false}", Files.readString(dir.resolve("lumencosmetics-client.json")));
        assertEquals("{\"u\":\"heart\"}", Files.readString(dir.resolve("lumencosmetics/particle-selection.json")));
        assertTrue(Files.exists(dir.resolve("lumencosmetics/particles/heart.json")));
        assertTrue(Files.exists(dir.resolve("cosmetics.json")));
        assertTrue(Files.exists(dir.resolve("cosmetics/particle-selection.json")));

        Files.writeString(dir.resolve("lumencosmetics.json"), "{\"hat\":true}");
        assertTrue(ConfigMigration.migrate(dir).isEmpty());
        assertEquals("{\"hat\":true}", Files.readString(dir.resolve("lumencosmetics.json")));
    }

    @Test
    void noOldFilesIsNoop(@TempDir Path dir) throws Exception {
        assertTrue(ConfigMigration.migrate(dir).isEmpty());
    }
}
