package dev.lumenmc.cosmetics;

import dev.lumenmc.cosmetics.net.PetCatalogPayload;
import dev.lumenmc.cosmetics.pets.PetChoice;
import dev.lumenmc.cosmetics.pets.PetLogic;
import dev.lumenmc.cosmetics.pets.PetService;
import dev.lumenmc.cosmetics.pets.PetSkin;
import dev.lumenmc.cosmetics.pets.PetSkins;
import dev.lumenmc.cosmetics.pets.PetStore;
import dev.lumenmc.cosmetics.pets.PetVariants;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PetTest {
    @Test
    void limitDropsOldest() {
        List<PetChoice> l = List.of();
        l = PetLogic.add(l, new PetChoice("cat", ""), 1);
        l = PetLogic.add(l, new PetChoice("fox", "Rex"), 1);
        assertEquals(List.of(new PetChoice("fox", "Rex")), l);
        l = PetLogic.add(l, new PetChoice("bee", ""), 2);
        l = PetLogic.add(l, new PetChoice("cat", ""), 2);
        assertEquals(2, l.size());
        assertEquals("bee", l.get(0).skin());
        assertEquals(1, PetLogic.add(List.of(), new PetChoice("cat", ""), 0).size(), "max below 1 acts as 1");
    }

    @Test
    void clampKeepsFirst() {
        List<PetChoice> l = List.of(new PetChoice("a", ""), new PetChoice("b", ""), new PetChoice("c", ""));
        assertEquals(2, PetLogic.clamp(l, 2).size());
        assertEquals("a", PetLogic.clamp(l, 2).get(0).skin());
        assertTrue(PetLogic.clamp(l, 0).isEmpty());
    }

    @Test
    void namesAreSanitized() {
        assertEquals("Rex", PetLogic.sanitizeName("  R§cex\n "));
        assertEquals("", PetLogic.sanitizeName(null));
        assertEquals(PetLogic.MAX_NAME, PetLogic.sanitizeName("x".repeat(100)).length());
    }

    @Test
    void petsStayPutNearbyAndFollowWhenLeftBehind() {
        assertEquals(PetLogic.Move.IDLE, PetLogic.decide(false, 2.9, 2.9, 0, false, 2));
        assertEquals(PetLogic.Move.FOLLOW, PetLogic.decide(false, 3.1, 3.1, 0, false, 2));
        // once walking it keeps going down to the stop distance
        assertEquals(PetLogic.Move.FOLLOW, PetLogic.decide(true, 2.5, 2.5, 0, false, 2));
        assertEquals(PetLogic.Move.IDLE, PetLogic.decide(true, 2.0, 2.0, 0, false, 2));
    }

    @Test
    void petsTeleportWhenFarStuckOrCarriedWhenTheOwnerFlies() {
        assertEquals(PetLogic.Move.TELEPORT, PetLogic.decide(true, 12.5, 12.5, 0, false, 2));
        assertEquals(PetLogic.Move.TELEPORT, PetLogic.decide(false, 1, 13, 0, false, 2), "far straight below counts");
        assertEquals(PetLogic.Move.TELEPORT, PetLogic.decide(true, 5, 5, PetLogic.STUCK_TICKS, false, 2));
        assertEquals(PetLogic.Move.CARRY, PetLogic.decide(false, 1, 1, 0, true, 2));
        assertEquals(PetLogic.Move.CARRY, PetLogic.decide(true, 40, 40, 0, true, 2));
    }

    @Test
    void speedIsCappedAndNeverOvershoots() {
        assertEquals(0.35, PetLogic.speed(11, 2), 1e-9);
        assertTrue(PetLogic.speed(4, 2) < 0.28);
        assertEquals(0.05, PetLogic.speed(2.05, 2), 1e-9);
        assertEquals(0, PetLogic.speed(1, 2), 1e-9);
    }

    @Test
    void facingAndFlyers() {
        assertEquals(0, PetLogic.yawTo(0, 1), 1e-3);
        assertEquals(-90, PetLogic.yawTo(1, 0), 1e-3);
        assertEquals(90, PetLogic.yawTo(-1, 0), 1e-3);
        for (String s : new String[]{"parrot", "bee", "allay", "item_display"}) assertTrue(PetLogic.flies("minecraft:" + s), s);
        assertFalse(PetLogic.flies("minecraft:cat"));
        assertTrue(PetLogic.stopDistance(2, 1) > PetLogic.stopDistance(2, 0), "two pets do not wait on the same ring");
    }

    @Test
    void anglesTakeTheShortWay() {
        assertEquals(190f, PetLogic.lerpAngle(170f, -170f, 1f), 1e-3, "takes the short way round (190 = -170)");
        assertEquals(180f, PetLogic.lerpAngle(170f, -170f, 0.5f), 1e-3);
    }

    @Test
    void storeRoundTripAndEmptyMeansDismissed(@TempDir Path dir) {
        Path f = dir.resolve("sub/pet-selection.json");
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        PetStore s = new PetStore(f);
        assertNull(s.get(a));
        s.set(a, List.of(new PetChoice("fox", "Rex")));
        s.set(b, List.of());
        PetStore again = new PetStore(f);
        again.load();
        assertEquals(List.of(new PetChoice("fox", "Rex")), again.get(a));
        assertEquals(List.of(), again.get(b), "empty list is kept: dismissed, not 'never chose'");
        assertNull(again.get(UUID.randomUUID()));
    }

    @Test
    void storeSurvivesGarbage(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("pet-selection.json");
        java.nio.file.Files.writeString(f, "{\"not-a-uuid\":[{\"skin\":\"cat\"}],\"" + UUID.randomUUID() + "\":null}");
        PetStore s = new PetStore(f);
        s.load();
        assertNull(s.get(UUID.randomUUID()));
    }

    @Test
    void skinParsingFiltersBadEntries() {
        var m = PetSkins.parse(List.of(
                new PetSkin("cat", "Cat", "minecraft:cat", null, 0),
                new PetSkin("cat", "Dup", "minecraft:fox", "", 1),
                new PetSkin("", "x", "minecraft:cat", "", 1),
                new PetSkin("dragon", "D", "minecraft:ender_dragon", "", 1),
                new PetSkin("noent", "N", "", "", 1),
                new PetSkin("big", "", "minecraft:pig", "", 99)));
        assertEquals(List.of("cat", "big"), List.copyOf(m.keySet()));
        assertEquals("Cat", m.get("cat").name());
        assertEquals(1.0, m.get("cat").scale());
        assertEquals("big", m.get("big").name(), "blank name falls back to id");
        assertEquals(4.0, m.get("big").scale(), "scale is capped");
        assertEquals(PetSkins.defaults().size(), PetSkins.parse(PetSkins.defaults()).size(), "defaults are all valid");
    }

    @Test
    void catalogRespectsPermissions() {
        var skins = PetSkins.parse(PetSkins.defaults());
        PetCatalogPayload p = PetService.buildCatalog(skins, id -> id.equals("cat") || id.equals("fox"),
                List.of(new PetChoice("cat", "Mimi")), 0);
        assertEquals(2, p.skins().size());
        assertEquals(1, p.max());
        assertEquals("Mimi", p.active().get(0).name());
    }

    @Test
    void commandNamesAreChecked() {
        assertEquals(PetLogic.NameStatus.OK, PetLogic.checkName("Rex").status());
        assertEquals("Doña María-José", PetLogic.checkName("  Doña   María-José ").name());
        assertEquals(PetLogic.NameStatus.EMPTY, PetLogic.checkName("   ").status());
        assertEquals(PetLogic.NameStatus.EMPTY, PetLogic.checkName(null).status());
        assertEquals(PetLogic.NameStatus.TOO_LONG, PetLogic.checkName("x".repeat(PetLogic.MAX_NAME + 1)).status());
        assertEquals(PetLogic.NameStatus.OK, PetLogic.checkName("x".repeat(PetLogic.MAX_NAME)).status());
        for (String bad : new String[]{"§cRex", "Re\nx", "<red>", "{\"text\":\"x\"}", "Re\u0000x", "\uD83D\uDC31", "@a", "a/b"})
            assertEquals(PetLogic.NameStatus.BAD_CHARS, PetLogic.checkName(bad).status(), bad);
    }

    @Test
    void variantsAreRealAndSpecific() {
        assertEquals(11, PetVariants.of("minecraft:cat").size());
        assertEquals(11, PetVariants.of("cat").size(), "namespace is optional");
        assertTrue(PetVariants.of("minecraft:ocelot").isEmpty());
        assertTrue(PetVariants.of("minecraft:item_display").isEmpty());
        assertEquals("{variant:\"minecraft:tabby\"}", PetVariants.nbt("minecraft:cat", "tabby"));
        assertEquals("{Type:\"snow\"}", PetVariants.nbt("minecraft:fox", "snow"));
        assertEquals("{Variant:1}", PetVariants.nbt("minecraft:parrot", "blue"));
        assertEquals("{RabbitType:4}", PetVariants.nbt("minecraft:rabbit", "gold"));
        assertEquals("{RabbitType:99}", PetVariants.nbt("minecraft:rabbit", "evil"));
        assertEquals("{Variant:4}", PetVariants.nbt("minecraft:axolotl", "blue"));
        assertNull(PetVariants.nbt("minecraft:cat", "snow"), "a fox variant is not a cat variant");
        assertNull(PetVariants.nbt("minecraft:cat", ""));
        assertNull(PetVariants.nbt("minecraft:bee", "tabby"));
        assertFalse(PetVariants.valid("minecraft:cat", "tabby\"}"), "no SNBT injection");
        for (PetSkin s : PetSkins.defaults())
            for (var v : PetVariants.of(s.entity())) assertNotNull(v.english(), s.id());
    }

    @Test
    void variantSurvivesRestartAndOldFilesStillLoad(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("pet-selection.json");
        UUID a = UUID.randomUUID(), old = UUID.randomUUID();
        PetStore s = new PetStore(f);
        s.set(a, List.of(new PetChoice("cat", "Mimi", "siamese")));
        PetStore again = new PetStore(f);
        again.load();
        assertEquals(List.of(new PetChoice("cat", "Mimi", "siamese")), again.get(a));
        java.nio.file.Files.writeString(f, "{\"" + old + "\":[{\"skin\":\"fox\",\"name\":\"Rex\"}]}");
        PetStore legacy = new PetStore(f);
        legacy.load();
        assertEquals(List.of(new PetChoice("fox", "Rex", "")), legacy.get(old), "pre-0.5.0 file has no variant");
    }

    @Test
    void choiceEquality() {
        PetChoice c = new PetChoice("cat", "A", "red");
        assertEquals(c, c.withName("A"));
        assertNotEquals(c, c.withVariant("black"), "a variant change makes the pet respawn");
        assertNotEquals(c, c.withName("B"), "a rename makes the pet respawn");
    }
}
