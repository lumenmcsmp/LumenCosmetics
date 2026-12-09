package dev.lumenmc.cosmetics.pets;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** One request per player per cooldown. Thread safe: it is checked on the network thread, before anything is queued. */
public final class PetRateLimit {
    private final long cooldownMs;
    private final Map<UUID, Long> last = new ConcurrentHashMap<>();

    public PetRateLimit(long cooldownMs) {
        this.cooldownMs = cooldownMs;
    }

    /** True (and the request is counted) when enough time has passed since the player's last accepted request. */
    public boolean allow(UUID player, long nowMs) {
        boolean[] ok = {false};
        last.compute(player, (k, prev) -> {
            if (prev == null || nowMs - prev >= cooldownMs || nowMs < prev) {
                ok[0] = true;
                return nowMs;
            }
            return prev;
        });
        return ok[0];
    }

    public void forget(UUID player) {
        last.remove(player);
    }
}
