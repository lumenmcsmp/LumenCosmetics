package dev.lumenmc.cosmetics.particles;

import dev.lumenmc.cosmetics.net.CatalogPayload;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Sends each modded client the presets it may use plus its current selection. */
public final class CatalogService {
    private CatalogService() {
    }

    /** Pure: presets (id to display name, any order) filtered by permission, sorted by id. */
    public static CatalogPayload build(Map<String, String> names, Predicate<String> allowed, String selected) {
        List<CatalogPayload.Entry> out = new ArrayList<>();
        // never exceed the codec limits: an oversized payload would disconnect the player
        names.keySet().stream().sorted().filter(id -> id.length() <= CatalogPayload.MAX_STRING).filter(allowed)
                .limit(CatalogPayload.MAX_PRESETS).forEach(id -> {
                    String name = names.get(id);
                    out.add(new CatalogPayload.Entry(id, dev.lumenmc.cosmetics.pets.PetLogic.truncate(name, CatalogPayload.MAX_STRING)));
                });
        boolean selectedOk = selected != null && out.stream().anyMatch(e -> e.id().equals(selected));
        return new CatalogPayload(CatalogPayload.PROTOCOL, out, selectedOk ? selected : "");
    }

    /** Checked while playing too: losing the permission turns the saved trail off. */
    public static boolean mayShow(String id, Predicate<String> hasNode) {
        return hasNode.test("cosmetics.particles") && hasNode.test("cosmetics.particles.preset." + id);
    }

    public static void send(ServerPlayer p) {
        if (!ServerPlayNetworking.canSend(p, CatalogPayload.TYPE)) return;
        Map<String, String> names = new java.util.HashMap<>();
        ParticleManager.particles().forEach((id, mp) -> names.put(id, mp.name()));
        ServerPlayNetworking.send(p, build(names, id -> Permissions.check(p, "cosmetics.particles.preset." + id, true),
                ParticleStore.get(p.getUUID())));
    }

    public static void sendAll(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) send(p);
    }
}
