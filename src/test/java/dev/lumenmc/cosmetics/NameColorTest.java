package dev.lumenmc.cosmetics;

import dev.lumenmc.cosmetics.namecolor.NameColors;
import net.minecraft.world.scores.TeamColor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NameColorTest {
    @Test
    void parsesVanillaSpanishAndOldTeamNames() {
        assertEquals(TeamColor.DARK_AQUA, NameColors.parse("dark_aqua").orElseThrow());
        assertEquals(TeamColor.DARK_AQUA, NameColors.parse(" Celeste ").orElseThrow());
        assertEquals(TeamColor.DARK_AQUA, NameColors.parse("lightblue").orElseThrow());
        assertEquals(TeamColor.GOLD, NameColors.parse("orange").orElseThrow());
        assertEquals(TeamColor.DARK_PURPLE, NameColors.parse("Purple").orElseThrow());
        assertEquals(TeamColor.DARK_BLUE, NameColors.parse("azul").orElseThrow());
        assertEquals(TeamColor.GRAY, NameColors.parse("gris").orElseThrow());
        assertTrue(NameColors.parse("#ff0000").isEmpty());
        assertTrue(NameColors.parse("bold").isEmpty());
        assertTrue(NameColors.parse(null).isEmpty());
    }

    @Test
    void everyPaletteColourHasAStyleAndIsUnique() {
        assertEquals(16, NameColors.PALETTE.stream().distinct().count());
        for (TeamColor c : NameColors.PALETTE) {
            assertNotNull(NameColors.style(c));
            assertEquals(c, NameColors.parse(c.getSerializedName()).orElseThrow());
        }
    }
}
