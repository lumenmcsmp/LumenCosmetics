package dev.lumenmc.cosmetics.gametest;

import dev.lumenmc.cosmetics.pets.PetService;
import dev.lumenmc.cosmetics.pets.PetSkin;
import dev.lumenmc.cosmetics.pets.PetSkins;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.Optional;

/** Headless server test (gradle runServerTest): every default pet skin spawns as a vanilla, inert, tagged entity; strays are purged. */
public class ServerTest implements ModInitializer {
    private int ticks;
    private boolean failed;
    private Entity stray;
    private ServerLevel level0;

    @Override
    public void onInitialize() {
        if (!Boolean.getBoolean("lumencosmetics.servertest")) return;
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
    }

    private void check(boolean ok, String what) {
        System.out.println("[ServerTest] " + (ok ? "PASS " : "FAIL ") + what);
        if (!ok) failed = true;
    }

    private void tick(MinecraftServer server) {
        if (++ticks < 40) return;
        try {
            if (ticks == 40) {
                run(server.overworld());
                if (!failed) return;
            } else if (ticks < 50) {
                return;
            } else {
                check(stray.isRemoved() || level0.getEntity(stray.getId()) == null, "stray tagged entity never loaded");
            }
        } catch (Throwable t) {
            t.printStackTrace();
            failed = true;
        }
        System.out.println("[ServerTest] " + (failed ? "FAILED" : "ALL OK"));
        server.halt(false);
        Runtime.getRuntime().halt(failed ? 1 : 0);
    }

    private void run(ServerLevel level) {
        check(PetSkins.all().size() == PetSkins.defaults().size(), "default pets.json loaded (" + PetSkins.all().size() + " skins)");
        for (PetSkin skin : PetSkins.all().values()) {
            Optional<Entity> made = PetService.spawn(level, skin, "Boo");
            check(made.isPresent(), "spawn " + skin.id() + " (" + skin.entity() + ")");
            if (made.isEmpty()) continue;
            Entity e = made.get();
            check(e.entityTags().contains(PetService.TAG) && e.isInvulnerable() && e.noPhysics && e.isNoGravity() && e.isSilent(),
                    skin.id() + " tagged, invulnerable, no physics/gravity, silent");
            if (e instanceof Mob m) check(m.isNoAi(), skin.id() + " has no AI");
            if (e instanceof LivingEntity le && skin.scale() != 1.0)
                check(Math.abs(le.getAttributeValue(Attributes.SCALE) - skin.scale()) < 1e-6, skin.id() + " scaled to " + skin.scale());
            check(e.hasCustomName(), skin.id() + " custom name applied");
        }
        check(PetService.spawn(level, new PetSkin("x", "x", "minecraft:nope", "", 1), "").isEmpty(), "unknown entity refused");
        check(PetService.spawn(level, new PetSkin("x", "x", "minecraft:pig", "{bad", 1), "").isEmpty(), "broken SNBT refused");
        check(PetService.spawn(level, new PetSkin("x", "x", "minecraft:tnt", "", 1), "").isEmpty(), "non-mob entity refused");
        // a tagged entity nobody tracks (left over from a crash) is removed when it loads
        level0 = level;
        stray = PetService.spawn(level, PetSkins.get("cat"), "").orElseThrow();
        stray.snapTo(0, 80, 0);
        check(!level.addFreshEntity(stray), "stray tagged entity refused by the load filter");
    }
}
