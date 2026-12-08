package dev.lumenmc.cosmetics;

import dev.lumenmc.cosmetics.client.TypingSender;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TypingSenderRuleTest {
    @Test
    void rule() {
        assertFalse(TypingSender.isTyping(null, true));
        assertFalse(TypingSender.isTyping("", true));
        assertFalse(TypingSender.isTyping("   ", true));
        assertFalse(TypingSender.isTyping("/gamemode creative", true));
        assertTrue(TypingSender.isTyping("hola", true));
    }
}
