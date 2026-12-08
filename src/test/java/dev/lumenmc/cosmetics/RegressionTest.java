package dev.lumenmc.cosmetics;

import dev.lumenmc.cosmetics.client.ClientConfig;
import dev.lumenmc.cosmetics.client.PresetList;
import dev.lumenmc.cosmetics.config.LumenCosmeticsConfig;
import dev.lumenmc.cosmetics.hat.HatLogic;
import dev.lumenmc.cosmetics.net.CatalogPayload;
import dev.lumenmc.cosmetics.net.PetCatalogPayload;
import dev.lumenmc.cosmetics.particles.CatalogService;
import dev.lumenmc.cosmetics.pets.PetChoice;
import dev.lumenmc.cosmetics.pets.PetLogic;
import dev.lumenmc.cosmetics.pets.PetService;
import dev.lumenmc.cosmetics.pets.PetSkin;
import dev.lumenmc.cosmetics.pets.PetSkins;
import dev.lumenmc.cosmetics.pets.PetStore;
import dev.lumenmc.cosmetics.typing.TypingService;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class RegressionTest {
    private static RegistryFriendlyByteBuf buf() {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
    }

    @Test
    void oversizedPetConfigStillEncodes() {
        List<PetSkin> list = new ArrayList<>();
        list.add(new PetSkin("long", "n".repeat(200), "minecraft:cat", "", 1));
        list.add(new PetSkin("i".repeat(100), "x", "minecraft:cat", "", 1));
        for (int i = 0; i < 300; i++) list.add(new PetSkin("s" + i, "S", "minecraft:cat", "", 1));
        List<PetChoice> active = new ArrayList<>();
        for (int i = 0; i < 30; i++) active.add(new PetChoice("s1", "y".repeat(90)));
        PetCatalogPayload p = PetService.buildCatalog(PetSkins.parse(list), id -> true, active, 30);
        assertDoesNotThrow(() -> PetCatalogPayload.CODEC.encode(buf(), p));
    }

    @Test
    void oversizedParticlePresetsStillEncode() {
        Map<String, String> names = new HashMap<>();
        names.put("a", "n".repeat(300));
        names.put("i".repeat(200), "x");
        for (int i = 0; i < 600; i++) names.put("p" + i, "P");
        CatalogPayload p = CatalogService.build(names, id -> true, "a");
        assertDoesNotThrow(() -> CatalogPayload.CODEC.encode(buf(), p));
    }

    @Test
    void bossesStayBlockedWithoutNamespace() {
        var skins = PetSkins.parse(List.of(new PetSkin("w", "W", "wither", "", 1), new PetSkin("c", "C", "cat", "", 1)));
        assertEquals(List.of("c"), List.copyOf(skins.keySet()));
        assertEquals("minecraft:cat", skins.get("c").entity());
    }

    @Test
    void emojiNameIsNotCutInHalf() {
        String name = PetLogic.sanitizeName("a" + "🐱".repeat(20));
        assertFalse(Character.isHighSurrogate(name.charAt(name.length() - 1)));
    }

    /** A null entry made PetStore.get (called every tick) throw. */
    @Test
    void handEditedSelectionsWithNullEntries(@TempDir Path dir) throws IOException {
        UUID id = UUID.randomUUID();
        Path f = dir.resolve("pet-selection.json");
        Files.writeString(f, "{\"" + id + "\":[{\"skin\":\"cat\"},null]}");
        PetStore s = new PetStore(f);
        s.load();
        assertEquals(List.of(new PetChoice("cat", "")), s.get(id));
    }

    @Test
    void brokenSelectionFileIsBackedUpBeforeItGetsOverwritten(@TempDir Path dir) throws IOException {
        Path f = dir.resolve("pet-selection.json");
        Files.writeString(f, "{broken");
        PetStore s = new PetStore(f);
        s.load();
        s.set(UUID.randomUUID(), List.of());
        assertEquals("{broken", Files.readString(dir.resolve("pet-selection.json.broken")));
    }

    @Test
    void brokenClientConfigIsNotOverwritten(@TempDir Path dir) throws IOException {
        Path f = dir.resolve("client.json");
        Files.writeString(f, "{\"toasts\": false,,");
        ClientConfig.load(f);
        assertEquals("{\"toasts\": false,,", Files.readString(f));
    }

    @Test
    void unknownListAnchorFallsBack() {
        ClientConfig c = new ClientConfig();
        c.listAnchor = "CENTRE";
        c.bubbleScale = Double.NaN;
        c.clamp();
        assertEquals("TOP_RIGHT", c.listAnchor);
        assertEquals(1.0, c.bubbleScale);
    }

    @Test
    void serverConfigIsClamped() {
        LumenCosmeticsConfig c = new LumenCosmeticsConfig();
        c.maxPetsPerPlayer = 5000;
        c.petFollowDistance = Double.NaN;
        c.hatBlockedItems = null;
        c.sanitize();
        assertEquals(PetCatalogPayload.MAX_ACTIVE, c.maxPetsPerPlayer);
        assertEquals(2.0, c.petFollowDistance);
        assertNotNull(c.hatBlockedItems);
    }

    @Test
    void blockedHatItemsWorkWithoutNamespace() {
        assertTrue(HatLogic.isBlocked(List.of("tnt"), "minecraft:tnt"));
        assertTrue(HatLogic.isBlocked(List.of("minecraft:tnt"), "minecraft:tnt"));
        assertFalse(HatLogic.isBlocked(List.of("tnt"), "minecraft:stone"));
    }

    @Test
    void newChoiceDoesNotWaitForTheRetryPause() {
        assertTrue(PetLogic.mayRespawn(true, 10, 100));
        assertFalse(PetLogic.mayRespawn(false, 10, 100));
        assertTrue(PetLogic.mayRespawn(false, 100, 100));
    }

    @Test
    void revokedPermissionStopsTheTrail() {
        assertTrue(CatalogService.mayShow("heart", node -> true));
        assertFalse(CatalogService.mayShow("heart", node -> !node.equals("cosmetics.particles.preset.heart")));
        assertFalse(CatalogService.mayShow("heart", node -> !node.equals("cosmetics.particles")));
    }

    @Test
    void disablingByCommandIsRemembered() {
        assertEquals("heart", PresetList.remember("heart", "", ""), "first catalog keeps it, to re-apply");
        assertEquals("", PresetList.remember("heart", "heart", ""), "/particles disable forgets it");
        assertEquals("soul", PresetList.remember("heart", "heart", "soul"));
    }

    @Test
    void teammatesNeverGetTheTypingMark() {
        assertEquals("ct", TypingService.markTeam(null, List.of(), "a", m -> true, "ct"));
        assertEquals("red", TypingService.markTeam("red", List.of("a", "offline"), "a", m -> !m.equals("offline"), "ct"));
        assertNull(TypingService.markTeam("red", List.of("a", "b"), "a", m -> true, "ct"));
    }

    @Test
    void tabNameKeepsTeamFormatting() {
        PlayerTeam team = new Scoreboard().addPlayerTeam("red");
        team.setPlayerPrefix(Component.literal("[R] "));
        assertEquals("[R] Bob ✎", TypingService.tabName(null, team, Component.literal("Bob")).getString());
        assertEquals("Bob ✎", TypingService.tabName(null, null, Component.literal("Bob")).getString());
        assertEquals("Nick ✎", TypingService.tabName(Component.literal("Nick"), team, Component.literal("Bob")).getString());
    }

    /** en_us and es_ar have the same keys, and every key the code names exists. */
    @Test
    void translationsAreComplete() throws IOException {
        Path lang = Path.of("src/main/resources/assets/lumencosmetics/lang");
        var gson = new com.google.gson.Gson();
        var en = gson.fromJson(Files.readString(lang.resolve("en_us.json")), com.google.gson.JsonObject.class).keySet();
        var es = gson.fromJson(Files.readString(lang.resolve("es_ar.json")), com.google.gson.JsonObject.class).keySet();
        assertEquals(en, es);
        Pattern literal = Pattern.compile("\"((?:key\\.)?lumencosmetics\\.(?:ui|hat|particles|pet|options|screen|button|screen_button|need_lumenui)[a-z0-9_.]*[a-z0-9_])\"");
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = literal.matcher(Files.readString(f));
                while (m.find()) assertTrue(en.contains(m.group(1)), f.getFileName() + " uses missing key " + m.group(1));
            }
        }
    }
}
