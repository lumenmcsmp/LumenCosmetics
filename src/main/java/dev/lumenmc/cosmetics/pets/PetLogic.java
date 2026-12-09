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

    public enum NameStatus { OK, EMPTY, TOO_LONG, BAD_CHARS }

    /** Result of {@link #checkName}: {@code name} is the cleaned text, only meaningful when the status is OK. */
    public record NameCheck(NameStatus status, String name) {
    }

    private static final String NAME_PUNCTUATION = " -_.'!?,";

    /**
     * Strict check for names typed in chat: letters (any language), digits, spaces and {@code - _ . ' ! ? ,} only; no formatting
     * codes, control characters or emoji. Surrounding and repeated spaces are cleaned up. An empty text means "no name".
     */
    public static NameCheck checkName(String raw) {
        if (raw == null) return new NameCheck(NameStatus.EMPTY, "");
        String text = raw.trim();
        if (text.isEmpty()) return new NameCheck(NameStatus.EMPTY, "");
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (!(Character.isLetterOrDigit(cp) || cp < 128 && NAME_PUNCTUATION.indexOf(cp) >= 0)) return new NameCheck(NameStatus.BAD_CHARS, "");
        }
        text = text.replaceAll(" {2,}", " ");
        if (text.codePointCount(0, text.length()) > MAX_NAME) return new NameCheck(NameStatus.TOO_LONG, "");
        return new NameCheck(NameStatus.OK, text);
    }

    public enum ChoiceStatus { OK, NAME_TOO_LONG, NAME_BAD_CHARS, NO_VARIANTS, BAD_VARIANT }

    /** Result of {@link #checkChoice}: cleaned name and variant, only meaningful when the status is OK. */
    public record ChoiceCheck(ChoiceStatus status, String name, String variant) {
    }

    /**
     * The one validation shared by the command, the chest menu and the v2 packet: strict name rules plus a variant that must be
     * one of the entity's real variants ("" = the skin's own look, always fine). A forged packet gets no other path.
     */
    public static ChoiceCheck checkChoice(String entity, String rawName, String rawVariant) {
        NameCheck n = checkName(rawName);
        if (n.status() == NameStatus.TOO_LONG) return new ChoiceCheck(ChoiceStatus.NAME_TOO_LONG, "", "");
        if (n.status() == NameStatus.BAD_CHARS) return new ChoiceCheck(ChoiceStatus.NAME_BAD_CHARS, "", "");
        String variant = rawVariant == null ? "" : rawVariant;
        if (!variant.isEmpty()) {
            if (PetVariants.of(entity).isEmpty()) return new ChoiceCheck(ChoiceStatus.NO_VARIANTS, "", "");
            if (!PetVariants.valid(entity, variant)) return new ChoiceCheck(ChoiceStatus.BAD_VARIANT, "", "");
        }
        return new ChoiceCheck(ChoiceStatus.OK, n.name(), variant);
    }

    /** Index after moving {@code step} places in a ring of {@code size} (an unknown index -1 starts from 0). */
    public static int cycle(int index, int step, int size) {
        if (size <= 0) return 0;
        return Math.floorMod(Math.max(index, 0) + step, size);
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

    // ---- following ---------------------------------------------------------------------------------------------------------

    public static final double TELEPORT_DISTANCE = 12;
    /** Ticks a pet may be blocked before it is teleported to its owner. */
    public static final int STUCK_TICKS = 60;
    /** How high above the owner's feet flying pets hover. */
    public static final double HOVER = 1.2;
    private static final Set<String> FLYERS = Set.of("minecraft:parrot", "minecraft:bee", "minecraft:allay", "minecraft:vex",
            "minecraft:bat", "minecraft:phantom", "minecraft:blaze", "minecraft:ghast", "minecraft:happy_ghast",
            "minecraft:breeze", "minecraft:item_display", "minecraft:block_display", "minecraft:text_display");

    public enum Move {
        /** Stay put and look at the owner. */
        IDLE,
        /** Walk (or fly) toward the owner. */
        FOLLOW,
        /** Jump to a safe spot next to the owner. */
        TELEPORT,
        /** The owner is flying or gliding: travel in the air beside them. */
        CARRY
    }

    public static boolean flies(String entityId) {
        return FLYERS.contains(entityId);
    }

    /** Distance at which pet {@code index} stops: each extra pet waits a bit further out. */
    public static double stopDistance(double configured, int index) {
        return configured + 0.7 * index;
    }

    /**
     * What a pet does this tick. It starts walking beyond {@code stop + 1} and keeps going until {@code stop}, so it stands still
     * while the owner moves around nearby.
     */
    public static Move decide(boolean wasFollowing, double horizontal, double distance, int blockedTicks, boolean ownerAirborne, double stop) {
        if (ownerAirborne) return Move.CARRY;
        if (distance > TELEPORT_DISTANCE || blockedTicks >= STUCK_TICKS) return Move.TELEPORT;
        return horizontal > (wasFollowing ? stop : stop + 1) ? Move.FOLLOW : Move.IDLE;
    }

    /** Blocks per tick: a brisk walk nearby, faster than a sprinting player when left behind, never past the stop line. */
    public static double speed(double horizontal, double stop) {
        double s = Math.min(0.35, 0.16 + Math.max(0, horizontal - stop - 1) * 0.04);
        return Math.max(0, Math.min(s, horizontal - stop));
    }

    /** Minecraft yaw (degrees) that faces along (dx, dz). */
    public static float yawTo(double dx, double dz) {
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /** Shortest-path angle smoothing in degrees. */
    public static float lerpAngle(float from, float to, float factor) {
        float d = ((to - from) % 360f + 540f) % 360f - 180f;
        return from + d * Math.max(0f, Math.min(1f, factor));
    }
}
