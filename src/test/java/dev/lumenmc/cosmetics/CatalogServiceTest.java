package dev.lumenmc.cosmetics;

import dev.lumenmc.cosmetics.net.CatalogPayload;
import dev.lumenmc.cosmetics.particles.CatalogService;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CatalogServiceTest {
    private static final Map<String, String> NAMES = Map.of("heart", "Heart", "flames", "Flames", "secret", "Secret");

    @Test
    void filtersByPermissionAndSorts() {
        CatalogPayload p = CatalogService.build(NAMES, id -> !id.equals("secret"), "heart");
        assertEquals(2, p.presets().size());
        assertEquals("flames", p.presets().get(0).id());
        assertEquals("heart", p.selected());
    }

    @Test
    void selectionNotAllowedIsCleared() {
        assertEquals("", CatalogService.build(NAMES, id -> !id.equals("secret"), "secret").selected());
        assertEquals("", CatalogService.build(NAMES, id -> true, null).selected());
    }
}
