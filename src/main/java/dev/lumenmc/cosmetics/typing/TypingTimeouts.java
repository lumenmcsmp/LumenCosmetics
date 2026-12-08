package dev.lumenmc.cosmetics.typing;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Pure bookkeeping: who is typing and until when. Testable without a server. */
public final class TypingTimeouts {
    private final Map<UUID, Long> until = new HashMap<>();
    private final long timeoutMs;

    public TypingTimeouts(long timeoutMs) {
        this.timeoutMs = timeoutMs;
    }

    /** @return true if the typing state of this player changed. */
    public boolean set(UUID id, boolean typing, long now) {
        if (typing) return until.put(id, now + timeoutMs) == null;
        return until.remove(id) != null;
    }

    /** Everyone currently marked as typing (including ones that have not expired yet). */
    public java.util.Set<UUID> active() {
        return java.util.Collections.unmodifiableSet(until.keySet());
    }

    public boolean isTyping(UUID id) {
        return until.containsKey(id);
    }

    /** Removes and returns everyone whose heartbeat expired. */
    public List<UUID> expire(long now) {
        List<UUID> out = new ArrayList<>();
        until.entrySet().removeIf(e -> {
            if (e.getValue() <= now) {
                out.add(e.getKey());
                return true;
            }
            return false;
        });
        return out;
    }
}
