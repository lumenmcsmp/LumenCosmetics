package dev.lumenmc.cosmetics.pets;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Pure rules for pets: limits, names, follow maths. No Minecraft types so it is unit tested. */
public final class PetLogic {
    public static final int MAX_NAME = 32;
    /** Never spawned as a pet: bosses with boss bars and sky-high hitboxes. */
    public static final Set<String> BLOCKED_ENTITIES = Set.of("minecraft:ender_dragon", "minecraft:wither", "minecraft:player",
            "minecraft:warden", "minecraft:giant");

    private PetLogic() {
    }

    /** Strips control and formatting characters, trims, caps the length. */
    public static String sanitizeName(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\u00a7') {
                i++;   // formatting code: drop the code letter too
                continue;
            }
            if (!Character.isISOControl(c)) sb.append(c);
        }
        String s = sb.toString().trim();
        return truncate(s, MAX_NAME).trim();
    }

    /** At most {@code max} chars, never cutting a surrogate pair (emoji) in half. */
    public static String truncate(String s, int max) {
        if (s.length() <= max) return s;
        return s.substring(0, Character.isHighSurrogate(s.charAt(max - 1)) ? max - 1 : max);
    }

    /** A failed spawn is retried only after a pause; a new choice or a new dimension is applied at once. */
    public static boolean mayRespawn(boolean changed, long tick, long retryAt) {
        return changed || tick >= retryAt;
    }

    /** Adds a pet, dropping the oldest ones so the list never exceeds max (max below 1 is treated as 1). */
    public static List<PetChoice> add(List<PetChoice> current, PetChoice added, int max) {
        List<PetChoice> out = new ArrayList<>(current);
        out.add(added);
        int cap = Math.max(1, max);
        while (out.size() > cap) out.remove(0);
        return out;
    }

    /** Keeps only the first max entries (config lowered after pets were saved). */
    public static List<PetChoice> clamp(List<PetChoice> current, int max) {
        int cap = Math.max(0, max);
        return current.size() <= cap ? current : new ArrayList<>(current.subList(0, cap));
    }

    /** Where pet {@code index} of {@code count} floats: {@code dist} blocks behind the owner, fanned out sideways. Returns {dx, dz}. */
    public static double[] offset(double ownerYawDeg, double dist, int index, int count) {
        double spread = count <= 1 ? 0 : (index - (count - 1) / 2.0) * 0.9;
        double yaw = Math.toRadians(ownerYawDeg);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);   // forward
        double rx = -fz, rz = fx;                          // right-hand side
        return new double[]{-fx * dist + rx * spread, -fz * dist + rz * spread};
    }

    /** One smoothing step toward the target; factor in (0,1]. */
    public static double lerp(double from, double to, double factor) {
        return from + (to - from) * Math.max(0, Math.min(1, factor));
    }

    public static boolean shouldTeleport(double dx, double dy, double dz, double limit) {
        return dx * dx + dy * dy + dz * dz > limit * limit;
    }

    /** Shortest-path angle smoothing in degrees. */
    public static float lerpAngle(float from, float to, float factor) {
        float d = ((to - from) % 360f + 540f) % 360f - 180f;
        return from + d * Math.max(0f, Math.min(1f, factor));
    }
}
