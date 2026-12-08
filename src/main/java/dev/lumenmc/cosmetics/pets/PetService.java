package dev.lumenmc.cosmetics.pets;

import dev.lumenmc.cosmetics.LumenCosmetics;
import dev.lumenmc.cosmetics.config.LumenCosmeticsConfig;
import dev.lumenmc.cosmetics.net.PetCatalogPayload;
import dev.lumenmc.cosmetics.net.PetSelectPayload;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Decorative pets: plain vanilla entities (so clients without the mod see them) with no AI, no physics, invulnerable, tagged and
 * moved 100% by the server. Never saved: they are discarded on disconnect/stop, and any tagged leftover found on load is removed.
 */
public final class PetService {
    public static final String TAG = "lumencosmetics_pet";
    private static final int RETRY_TICKS = 100;
    private static final int COMMAND_COOLDOWN_MS = 500;

    private static final Map<UUID, Live> LIVE = new HashMap<>();
    private static final Map<UUID, Long> LAST_REQUEST = new HashMap<>();
    private static long tickCount;
    /** The pet being added right now: it must pass the load filter. */
    private static Entity spawning;

    private PetService() {
    }

    private static final class Live {
        final List<Entity> entities = new ArrayList<>();
        List<PetChoice> spawnedFor = List.of();
        List<PetChoice> attempted;
        ServerLevel level;
        long retryAt;
    }

    public static void init() {
        PetSkins.load();
        ServerPlayNetworking.registerGlobalReceiver(PetSelectPayload.TYPE, (payload, ctx) ->
                ctx.server().execute(() -> handle(ctx.player(), payload)));
        ServerTickEvents.END_SERVER_TICK.register(PetService::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sendCatalog(handler.getPlayer()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            clear(handler.getPlayer().getUUID());
            LAST_REQUEST.remove(handler.getPlayer().getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> clearAll());
    }

    /** Always registered, even with pets turned off, so a leftover from a crash can never stay in the world. */
    public static void guard() {
        // leftovers from a crash (saved with the chunk) or a stolen copy never load
        ServerEntityEvents.ALLOW_LOAD.register((entity, level, reason, isNew) -> !(entity.entityTags().contains(TAG) && !isTracked(entity)));
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity.entityTags().contains(TAG) && !isTracked(entity)) entity.discard();
        });
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                entity.entityTags().contains(TAG) ? InteractionResult.FAIL : InteractionResult.PASS);
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                entity.entityTags().contains(TAG) ? InteractionResult.FAIL : InteractionResult.PASS);
    }

    private static boolean isTracked(Entity e) {
        if (e == spawning) return true;
        for (Live l : LIVE.values()) if (l.entities.contains(e)) return true;
        return false;
    }

    // ---- choices -------------------------------------------------------------------------------------------------------------

    private static boolean allowed(ServerPlayer p, String skin) {
        return Permissions.check(p, "cosmetics.pet", true) && PetSkins.get(skin) != null
                && Permissions.check(p, "cosmetics.pet.skin." + skin, true);
    }

    /** What this player should have out right now: saved pets, else the config default, minus anything no longer allowed. */
    static List<PetChoice> desired(ServerPlayer p) {
        LumenCosmeticsConfig cfg = LumenCosmeticsConfig.get();
        if (!cfg.pets || !Permissions.check(p, "cosmetics.pet", true)) return List.of();
        List<PetChoice> saved = PetStore.get().get(p.getUUID());
        if (saved == null) {
            saved = cfg.defaultPetSkin == null || cfg.defaultPetSkin.isEmpty() ? List.of() : List.of(new PetChoice(cfg.defaultPetSkin, ""));
        }
        List<PetChoice> ok = new ArrayList<>();
        for (PetChoice c : saved) if (allowed(p, c.skin())) ok.add(c);
        return PetLogic.clamp(ok, cfg.maxPetsPerPlayer);
    }

    /** The pets that should be in the world right now: none for dead or spectating owners (the choice is kept). */
    public static List<PetChoice> outNow(ServerPlayer p) {
        return p.isSpectator() || !p.isAlive() ? List.of() : desired(p);
    }

    private static void handle(ServerPlayer p, PetSelectPayload payload) {
        if (!LumenCosmeticsConfig.get().pets || payload.protocol() != PetSelectPayload.PROTOCOL) return;
        long now = System.currentTimeMillis();
        Long last = LAST_REQUEST.put(p.getUUID(), now);
        if (last != null && now - last < COMMAND_COOLDOWN_MS) return;
        if (payload.action() == PetSelectPayload.Action.DISMISS) {
            PetStore.get().set(p.getUUID(), List.of());
            p.sendSystemMessage(Component.translatable("lumencosmetics.pet.dismissed"));
        } else {
            if (!Permissions.check(p, "cosmetics.pet", true)) {
                p.sendSystemMessage(Component.translatable("lumencosmetics.pet.denied"));
                return;
            }
            if (!allowed(p, payload.skin())) {
                p.sendSystemMessage(Component.translatable("lumencosmetics.pet.unknown"));
                return;
            }
            List<PetChoice> current = PetStore.get().get(p.getUUID());
            if (current == null) current = desired(p);
            List<PetChoice> updated = PetLogic.add(current, new PetChoice(payload.skin(), PetLogic.sanitizeName(payload.name())),
                    LumenCosmeticsConfig.get().maxPetsPerPlayer);
            PetStore.get().set(p.getUUID(), updated);
            p.sendSystemMessage(Component.translatable("lumencosmetics.pet.summoned", PetSkins.get(payload.skin()).name()));
        }
        sendCatalog(p);
    }

    /** Pure: catalog from skins, a permission filter and the active pets. */
    public static PetCatalogPayload buildCatalog(Map<String, PetSkin> skins, java.util.function.Predicate<String> allowed,
                                                 List<PetChoice> active, int max) {
        List<PetCatalogPayload.Skin> out = new ArrayList<>();
        // never exceed the codec limits: an oversized payload would disconnect the player
        skins.values().stream().filter(s -> allowed.test(s.id())).limit(PetCatalogPayload.MAX_SKINS).forEach(s -> out.add(new PetCatalogPayload.Skin(s.id(), s.name(), s.entity())));
        List<PetCatalogPayload.Active> act = new ArrayList<>();
        for (PetChoice c : PetLogic.clamp(active, PetCatalogPayload.MAX_ACTIVE)) act.add(new PetCatalogPayload.Active(c.skin(), PetLogic.sanitizeName(c.name())));
        return new PetCatalogPayload(PetCatalogPayload.PROTOCOL, Math.max(1, max), out, act);
    }

    public static void sendCatalog(ServerPlayer p) {
        if (!LumenCosmeticsConfig.get().pets || !ServerPlayNetworking.canSend(p, PetCatalogPayload.TYPE)) return;
        ServerPlayNetworking.send(p, buildCatalog(PetSkins.all(), id -> allowed(p, id), desired(p), LumenCosmeticsConfig.get().maxPetsPerPlayer));
    }

    // ---- lifecycle -----------------------------------------------------------------------------------------------------------

    private static void tick(MinecraftServer server) {
        tickCount++;
        if (!LumenCosmeticsConfig.get().pets) {
            if (!LIVE.isEmpty()) clearAll();
            return;
        }
        double dist = Math.max(0.5, LumenCosmeticsConfig.get().petFollowDistance);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            List<PetChoice> want = outNow(p);
            Live live = LIVE.get(p.getUUID());
            if (want.isEmpty()) {
                if (live != null) clear(p.getUUID());
                continue;
            }
            if (live == null) {
                live = new Live();
                LIVE.put(p.getUUID(), live);
            }
            boolean sameLevel = live.entities.stream().allMatch(e -> !e.isRemoved() && e.level() == p.level());
            boolean complete = live.entities.size() == want.size() && want.equals(live.spawnedFor);
            boolean changed = !want.equals(live.attempted) || live.level != p.level();
            if (!(sameLevel && complete) && PetLogic.mayRespawn(changed, tickCount, live.retryAt)) {
                respawn(p, live, want);
                live.attempted = want;
                live.level = p.level();
                live.retryAt = tickCount + RETRY_TICKS;
            }
            follow(p, live, dist);
        }
    }

    private static void respawn(ServerPlayer p, Live live, List<PetChoice> want) {
        discardAll(live);
        live.spawnedFor = want;
        ServerLevel level = p.level();
        for (int i = 0; i < want.size(); i++) {
            PetChoice c = want.get(i);
            Optional<Entity> e = spawn(level, PetSkins.get(c.skin()), c.name());
            if (e.isEmpty()) {
                live.spawnedFor = List.of();   // incomplete: try again later
                continue;
            }
            Entity pet = e.get();
            double[] o = PetLogic.offset(p.getYRot(), LumenCosmeticsConfig.get().petFollowDistance, i, want.size());
            pet.snapTo(p.getX() + o[0], p.getY(), p.getZ() + o[1], p.getYRot(), 0);
            spawning = pet;
            try {
                if (level.addFreshEntity(pet)) live.entities.add(pet);
                else live.spawnedFor = List.of();
            } finally {
                spawning = null;
            }
        }
    }

    /** Builds (does not add) a pet entity; empty when the skin is invalid. */
    public static Optional<Entity> spawn(ServerLevel level, PetSkin skin, String name) {
        if (skin == null) return Optional.empty();
        try {
            Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(skin.entity()));
            if (type.isEmpty()) return Optional.empty();
            CompoundTag tag = skin.nbt().isBlank() ? new CompoundTag() : TagParser.parseCompoundFully(skin.nbt());
            tag.putString("id", skin.entity());
            Optional<Entity> made = EntityType.create(type.get(), TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag),
                    level, EntitySpawnReason.LOAD);
            if (made.isEmpty()) return Optional.empty();
            Entity e = made.get();
            if (!(e instanceof Mob || e instanceof Display || e instanceof ArmorStand)) return Optional.empty();
            e.addTag(TAG);
            e.setPermanentlyInvulnerable(true);
            e.setSilent(true);
            e.setNoGravity(true);
            e.noPhysics = true;
            if (e instanceof Mob m) {
                m.setNoAi(true);
                m.setPersistenceRequired();
            }
            // egg laying is not AI: a pet chicken would be an item farm
            if (e instanceof Chicken c) c.eggTime = Integer.MAX_VALUE;
            if (e instanceof LivingEntity le && skin.scale() != 1.0 && le.getAttribute(Attributes.SCALE) != null) {
                le.getAttribute(Attributes.SCALE).setBaseValue(skin.scale());
            }
            if (!name.isEmpty()) {
                e.setCustomName(Component.literal(name));
                e.setCustomNameVisible(true);
            }
            return Optional.of(e);
        } catch (Exception ex) {
            LumenCosmetics.LOGGER.warn("Could not spawn pet skin '{}': {}", skin.id(), ex.toString());
            return Optional.empty();
        }
    }

    private static void follow(ServerPlayer p, Live live, double dist) {
        int n = live.entities.size();
        for (int i = 0; i < n; i++) {
            Entity pet = live.entities.get(i);
            if (pet.isRemoved() || pet.level() != p.level()) continue;
            double[] o = PetLogic.offset(p.getYRot(), dist, i, n);
            double tx = p.getX() + o[0], ty = p.getY() + 0.1, tz = p.getZ() + o[1];
            double dx = tx - pet.getX(), dy = ty - pet.getY(), dz = tz - pet.getZ();
            if (PetLogic.shouldTeleport(dx, dy, dz, 14)) {
                pet.snapTo(tx, ty, tz, p.getYRot(), 0);
                continue;
            }
            // closer than ~0.3 blocks: stay put (no jitter)
            if (dx * dx + dy * dy + dz * dz < 0.09) continue;
            float yaw = PetLogic.lerpAngle(pet.getYRot(), p.getYRot(), 0.2f);
            pet.snapTo(PetLogic.lerp(pet.getX(), tx, 0.18), PetLogic.lerp(pet.getY(), ty, 0.18), PetLogic.lerp(pet.getZ(), tz, 0.18), yaw, 0);
            pet.setYHeadRot(yaw);
        }
    }

    private static void discardAll(Live live) {
        for (Entity e : live.entities) if (!e.isRemoved()) e.discard();
        live.entities.clear();
    }

    private static void clear(UUID owner) {
        Live l = LIVE.remove(owner);
        if (l != null) discardAll(l);
    }

    private static void clearAll() {
        for (Live l : LIVE.values()) discardAll(l);
        LIVE.clear();
    }
}
