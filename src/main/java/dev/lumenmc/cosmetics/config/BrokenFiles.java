package dev.lumenmc.cosmetics.config;

import dev.lumenmc.cosmetics.LumenCosmetics;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Keeps a copy of a file we could not fully read, because the next save would overwrite it. */
public final class BrokenFiles {
    private BrokenFiles() {
    }

    public static void preserve(Path file) {
        try {
            if (!Files.isRegularFile(file)) return;
            Path copy = file.resolveSibling(file.getFileName() + ".broken");
            Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
            LumenCosmetics.LOGGER.warn("Kept a copy of the unreadable file as {}", copy);
        } catch (IOException e) {
            LumenCosmetics.LOGGER.error("Could not back up {}", file, e);
        }
    }
}
