package dev.lumenmc.cosmetics;

import dev.lumenmc.cosmetics.typing.TypingTimeouts;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TypingTimeoutsTest {
    @Test
    void startRefreshStop() {
        TypingTimeouts t = new TypingTimeouts(1000);
        UUID a = UUID.randomUUID();
        assertTrue(t.set(a, true, 0));
        assertFalse(t.set(a, true, 500), "heartbeat is not a state change");
        assertTrue(t.isTyping(a));
        assertTrue(t.set(a, false, 600));
        assertFalse(t.set(a, false, 700));
    }

    @Test
    void expiresWithoutHeartbeat() {
        TypingTimeouts t = new TypingTimeouts(1000);
        UUID a = UUID.randomUUID();
        t.set(a, true, 0);
        assertEquals(List.of(), t.expire(999));
        assertEquals(List.of(a), t.expire(1000));
        assertFalse(t.isTyping(a));
    }
}
