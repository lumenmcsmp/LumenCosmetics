package dev.lumenmc.cosmetics.pets;

import dev.lumenmc.cosmetics.LumenCosmetics;
import dev.lumenmc.cosmetics.config.LumenCosmeticsConfig;
import dev.lumenmc.cosmetics.net.PetCatalogPayload;
import dev.lumenmc.cosmetics.net.PetCatalogV2Payload;
import dev.lumenmc.cosmetics.net.PetChoosePayload;
import dev.lumenmc.cosmetics.net.PetSelectPayload;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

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
    private static final PetRateLimit LIMIT = new PetRateLimit(COMMAND_COOLDOWN_MS);
    private static long tickCount;
    /** The pet being added right now: it must pass the load filter. */
    private static Entity spawning;

    private PetService() {
    }

    private static final class Live {
        final List<Entity> entities = new ArrayList<>();
        final Map<Entity, Motion> motion = new java.util.IdentityHashMap<>();
        List<PetChoice> spawnedFor = List.of();
        List<PetChoice> attempted;
        ServerLevel level;
        long retryAt;
    }

    public static void init() {
        PetSkins.load();
        // the rate limit is checked here, on the network thread, so a flood of packets never reaches the server thread
        ServerPlayNetworking.registerGlobalReceiver(PetSelectPayload.TYPE, (payload, ctx) -> {
            if (admit(ctx.player())) ctx.server().execute(() -> handle(ctx.player(), payload));
        });
        ServerPlayNetworking.registerGlobalReceiver(PetChoosePayload.TYPE, (payload, ctx) -> {
            if (admit(ctx.player())) ctx.server().execute(() -> handleChoose(ctx.player(), payload));
        });
        ServerTickEvents.END_SERVER_TICK.register(PetService::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sendCatalog(handler.getPlayer()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            // the disconnect event runs on the network thread; entities may only be removed on the server thread
            UUID owner = handler.getPlayer().getUUID();
            server.execute(() -> clear(owner));
            LIMIT.forget(owner);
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

    /** True when this player may summon that skin. */
    public static boolean canUse(ServerPlayer p, String skin) {
        return allowed(p, skin);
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

    /** One pet request per player per half second; the rest is dropped. Safe to call from the network thread. */
    public static boolean admit(ServerPlayer p) {
        return LIMIT.allow(p.getUUID(), System.currentTimeMillis());
    }

    /** v2: summon with name and variant, or dismiss. Server thread. Never trusts the client: the same checks as the commands. */
    public static void handleChoose(ServerPlayer p, PetChoosePayload payload) {
        if (!LumenCosmeticsConfig.get().pets || payload.protocol() != PetChoosePayload.PROTOCOL) return;
        if (payload.action() == PetChoosePayload.Action.DISMISS) {
            PetStore.get().set(p.getUUID(), List.of());
            p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet.dismissed", "Pet dismissed."));
            sendCatalog(p);
            return;
        }
        if (!Permissions.check(p, "cosmetics.pet", true)) {
            p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet.denied", "You can't have a pet."));
            return;
        }
        if (!allowed(p, payload.skin())) {
            p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet.unknown", "That pet skin is not available."));
            return;
        }
        PetSkin skin = PetSkins.get(payload.skin());
        PetLogic.ChoiceCheck check = PetLogic.checkChoice(skin.entity(), payload.name(), payload.variant());
        switch (check.status()) {
            case NAME_TOO_LONG -> {
                p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet.name.too_long", "That name is too long (max %s characters).", PetLogic.MAX_NAME));
                return;
            }
            case NAME_BAD_CHARS -> {
                p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet.name.bad_chars", "Names can only use letters, numbers, spaces and - _ . ' ! ? ,"));
                return;
            }
            case NO_VARIANTS -> {
                p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet.variant.none", "This pet has no other looks."));
                return;
            }
            case BAD_VARIANT -> {
                p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet.variant.bad", "That look is not available for this pet."));
                return;
            }
            default -> {
            }
        }
        List<PetChoice> current = PetStore.get().get(p.getUUID());
        if (current == null) current = desired(p);
        PetStore.get().set(p.getUUID(), PetLogic.add(current, new PetChoice(payload.skin(), check.name(), check.variant()),
                LumenCosmeticsConfig.get().maxPetsPerPlayer));
        p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet.summoned", "%s is now following you.", skin.name()));
        sendCatalog(p);
    }

    /** v1 (old clients): summon with a name only. Server thread. */
    public static void handle(ServerPlayer p, PetSelectPayload payload) {
        if (!LumenCosmeticsConfig.get().pets || payload.protocol() != PetSelectPayload.PROTOCOL) return;
        if (payload.action() == PetSelectPayload.Action.DISMISS) {
            PetStore.get().set(p.getUUID(), List.of());
            p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet.dismissed", "Pet dismissed."));
        } else {
            if (!Permissions.check(p, "cosmetics.pet", true)) {
                p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet.denied", "You can't have a pet."));
                return;
            }
            if (!allowed(p, payload.skin())) {
                p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet.unknown", "That pet skin is not available."));
                return;
            }
            List<PetChoice> current = PetStore.get().get(p.getUUID());
            if (current == null) current = desired(p);
            List<PetChoice> updated = PetLogic.add(current, new PetChoice(payload.skin(), PetLogic.sanitizeName(payload.name())),
                    LumenCosmeticsConfig.get().maxPetsPerPlayer);
            PetStore.get().set(p.getUUID(), updated);
            p.sendSystemMessage(Component.translatableWithFallback("lumencosmetics.pet.summoned", "%s is now following you.", PetSkins.get(payload.skin()).name()));
        }
        sendCatalog(p);
    }

    // ---- name and variant (command and menu; always on the server thread) ----------------------------------------------------

    public enum Edit { OK, NO_PET, NO_VARIANTS, BAD_VARIANT }

    /** The saved list the commands edit: what the player chose, else what the config gave them. The last pet is the target. */
    private static List<PetChoice> editable(ServerPlayer p) {
        List<PetChoice> saved = PetStore.get().get(p.getUUID());
        return saved != null ? new ArrayList<>(saved) : new ArrayList<>(desired(p));
    }

    /** The pet the commands act on (the one summoned last), or null when the player has none. */
    public static PetChoice target(ServerPlayer p) {
        List<PetChoice> l = editable(p);
        return l.isEmpty() ? null : l.get(l.size() - 1);
    }

    /** Names the target pet; the name is already validated by {@link PetLogic#checkName}. "" removes the name. */
    public static Edit rename(ServerPlayer p, String cleanName) {
        List<PetChoice> l = editable(p);
        if (l.isEmpty()) return Edit.NO_PET;
        int last = l.size() - 1;
        l.set(last, l.get(last).withName(PetLogic.sanitizeName(cleanName)));
        PetStore.get().set(p.getUUID(), l);
        sendCatalog(p);
        return Edit.OK;
    }

    /** Sets the variant of the pet that is {@code expected} right now (a stale menu changes nothing). "" = skin default. */
    public static Edit setVariant(ServerPlayer p, PetChoice expected, String variant) {
        List<PetChoice> l = editable(p);
        int at = l.indexOf(expected);
        if (at < 0) return Edit.NO_PET;
        PetSkin skin = PetSkins.get(expected.skin());
        if (skin == null || PetVariants.of(skin.entity()).isEmpty()) return Edit.NO_VARIANTS;
        if (!variant.isEmpty() && !PetVariants.valid(skin.entity(), variant)) return Edit.BAD_VARIANT;
        l.set(at, expected.withVariant(variant));
        PetStore.get().set(p.getUUID(), l);
        sendCatalog(p);
        return Edit.OK;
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

    /** Pure: the v2 catalog, with the real variants of each skin's entity and the variant of each active pet. */
    public static PetCatalogV2Payload buildCatalogV2(Map<String, PetSkin> skins, java.util.function.Predicate<String> allowed,
                                                     List<PetChoice> active, int max) {
        List<PetCatalogV2Payload.Skin> out = new ArrayList<>();
        skins.values().stream().filter(s -> allowed.test(s.id())).limit(PetCatalogPayload.MAX_SKINS).forEach(s -> out.add(
                new PetCatalogV2Payload.Skin(s.id(), s.name(), s.entity(),
                        PetVariants.of(s.entity()).stream().map(PetVariants.Variant::id).limit(PetCatalogV2Payload.MAX_VARIANTS).toList())));
        List<PetCatalogV2Payload.Active> act = new ArrayList<>();
        for (PetChoice c : PetLogic.clamp(active, PetCatalogPayload.MAX_ACTIVE))
            act.add(new PetCatalogV2Payload.Active(c.skin(), PetLogic.sanitizeName(c.name()), c.variant()));
        return new PetCatalogV2Payload(PetCatalogV2Payload.PROTOCOL, Math.max(1, max), out, act);
    }

    public static void sendCatalog(ServerPlayer p) {
        if (!LumenCosmeticsConfig.get().pets) return;
        if (ServerPlayNetworking.canSend(p, PetCatalogV2Payload.TYPE)) {
            ServerPlayNetworking.send(p, buildCatalogV2(PetSkins.all(), id -> allowed(p, id), desired(p), LumenCosmeticsConfig.get().maxPetsPerPlayer));
            return;
        }
        if (!ServerPlayNetworking.canSend(p, PetCatalogPayload.TYPE)) return;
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
            Optional<Entity> e = spawn(level, PetSkins.get(c.skin()), c.name(), c.variant());
            if (e.isEmpty()) {
                live.spawnedFor = List.of();   // incomplete: try again later
                continue;
            }
            Entity pet = e.get();
            // first placement: a safe spot behind the owner
            double back = Math.toRadians(p.getYRot() + 180 + i * 45);
            Vec3 at = safeSpot(level, pet, p.position(), -Math.sin(back), Math.cos(back),
                    PetLogic.stopDistance(LumenCosmeticsConfig.get().petFollowDistance, i), flies(pet));
            pet.snapTo(at.x, at.y, at.z, p.getYRot(), 0);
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
        return spawn(level, skin, name, "");
    }

    /** As above, with a variant id from {@link PetVariants} ("" or one the entity does not have = the skin's own look). */
    public static Optional<Entity> spawn(ServerLevel level, PetSkin skin, String name, String variant) {
        if (skin == null) return Optional.empty();
        try {
            Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(skin.entity()));
            if (type.isEmpty()) return Optional.empty();
            CompoundTag tag = skin.nbt().isBlank() ? new CompoundTag() : TagParser.parseCompoundFully(skin.nbt());
            String variantNbt = PetVariants.nbt(skin.entity(), variant == null ? "" : variant);
            if (variantNbt != null) tag.merge(TagParser.parseCompoundFully(variantNbt));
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

    /** What a pet remembers between ticks. */
    public static final class Motion {
        boolean following;
        int blockedTicks;
        double fall;
        boolean grounded = true;
    }

    private static void follow(ServerPlayer p, Live live, double dist) {
        boolean airborne = p.getAbilities().flying || p.isFallFlying();
        for (int i = 0; i < live.entities.size(); i++) {
            Entity pet = live.entities.get(i);
            if (pet.isRemoved() || pet.level() != p.level()) continue;
            step(p.level(), pet, live.motion.computeIfAbsent(pet, k -> new Motion()), p.position(), p.getEyeY(), airborne,
                    PetLogic.stopDistance(dist, i));
        }
    }

    private static boolean flies(Entity pet) {
        return PetLogic.flies(BuiltInRegistries.ENTITY_TYPE.getKey(pet.getType()).toString());
    }

    /**
     * Moves one pet one tick. The server does all of it (no vanilla AI, no entity physics): block collision only, one block of
     * step-up, gravity for walkers, hovering for flyers. The owner's look direction plays no part.
     */
    public static void step(ServerLevel level, Entity pet, Motion m, Vec3 owner, double ownerEyeY, boolean ownerAirborne, double stop) {
        boolean flyer = flies(pet);
        Vec3 from = pet.position();
        double dx = owner.x - from.x, dz = owner.z - from.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double ux = horizontal < 1e-4 ? 1 : dx / horizontal, uz = horizontal < 1e-4 ? 0 : dz / horizontal;
        PetLogic.Move move = PetLogic.decide(m.following, horizontal, from.distanceTo(owner), m.blockedTicks, ownerAirborne, stop);
        m.following = move == PetLogic.Move.FOLLOW;

        if (move == PetLogic.Move.TELEPORT) {
            Vec3 to = safeSpot(level, pet, owner, -ux, -uz, stop, flyer);
            m.blockedTicks = 0;
            m.fall = 0;
            place(pet, to, PetLogic.yawTo(owner.x - to.x, owner.z - to.z), 0, !flyer);
            return;
        }
        if (move == PetLogic.Move.CARRY) {
            Vec3 target = new Vec3(owner.x - ux * stop, owner.y + (flyer ? PetLogic.HOVER : 0), owner.z - uz * stop);
            Vec3 d = target.subtract(from);
            double len = d.length();
            Vec3 to = len > PetLogic.TELEPORT_DISTANCE || len < 0.5 ? target : from.add(d.scale(0.5));
            m.blockedTicks = 0;
            m.fall = 0;
            m.grounded = false;
            float yaw = len < 0.2 ? PetLogic.yawTo(dx, dz) : PetLogic.yawTo(d.x, d.z);
            place(pet, to, PetLogic.lerpAngle(pet.getYRot(), yaw, 0.35f), 0, false);
            return;
        }

        AABB box = pet.getBoundingBox();
        double sx = 0, sz = 0, sy = 0;
        if (m.following) {
            double speed = PetLogic.speed(horizontal, stop);
            sx = ux * speed;
            sz = uz * speed;
        }
        boolean blocked = false;
        if ((sx != 0 || sz != 0) && !free(level, pet, box.move(sx, 0, sz))) {
            double up = 0;
            if (!flyer && m.grounded) {
                for (int k = 1; k <= 16 && up == 0; k++) {
                    double h = k / 16.0;
                    if (free(level, pet, box.move(0, h, 0)) && free(level, pet, box.move(sx, h, sz))) up = h;
                }
            }
            if (up > 0) {
                sy = up;
            } else {
                blocked = true;
                if (free(level, pet, box.move(sx, 0, 0))) sz = 0;
                else if (free(level, pet, box.move(0, 0, sz))) sx = 0;
                else {
                    sx = 0;
                    sz = 0;
                }
            }
        }
        AABB moved = box.move(sx, sy, sz);
        if (flyer) {
            double want = owner.y + PetLogic.HOVER - from.y;
            double vertical = blocked ? 0.2 : Math.abs(want) < 0.3 ? 0 : Math.max(-0.2, Math.min(0.2, want));
            if (vertical != 0 && free(level, pet, moved.move(0, vertical, 0))) sy += vertical;
            m.grounded = false;
        } else if (level.getFluidState(BlockPos.containing(from.x + sx, from.y + 0.2, from.z + sz)).is(FluidTags.WATER)) {
            // walkers paddle up to the surface instead of sinking
            if (sy == 0 && free(level, pet, moved.move(0, 0.1, 0))) sy = 0.1;
            m.fall = 0;
            m.grounded = true;
        } else if (sy == 0) {
            m.fall = Math.max(-0.6, m.fall - 0.08);
            double drop = m.fall;
            while (drop < 0 && !free(level, pet, moved.move(0, drop, 0))) drop += 1 / 16.0;
            drop = Math.min(0, drop);
            m.grounded = drop != m.fall;
            if (m.grounded) m.fall = 0;
            sy = drop;
        }
        m.blockedTicks = blocked ? m.blockedTicks + 1 : 0;

        float yaw = pet.getYRot();
        float pitch = 0;
        if (sx * sx + sz * sz > 1e-4) {
            yaw = PetLogic.lerpAngle(yaw, PetLogic.yawTo(sx, sz), 0.4f);
        } else {
            yaw = PetLogic.lerpAngle(yaw, PetLogic.yawTo(dx, dz), 0.2f);
            double eyes = ownerEyeY - (from.y + pet.getEyeHeight());
            pitch = (float) Math.max(-35, Math.min(35, -Math.toDegrees(Math.atan2(eyes, Math.max(0.5, horizontal)))));
        }
        place(pet, new Vec3(from.x + sx, from.y + sy, from.z + sz), yaw, pitch, !flyer && m.grounded);
    }

    private static void place(Entity pet, Vec3 at, float yaw, float pitch, boolean onGround) {
        pet.snapTo(at.x, at.y, at.z, yaw, pitch);
        pet.setYHeadRot(yaw);
        pet.setYBodyRot(yaw);
        pet.setOnGround(onGround);
    }

    private static boolean free(ServerLevel level, Entity pet, AABB box) {
        return !level.getBlockCollisions(pet, box).iterator().hasNext();
    }

    /**
     * A free spot next to the owner, trying the (ux, uz) side first: on solid ground and out of lava for walkers, in open air for
     * flyers. Falls back to the owner's own position.
     */
    private static Vec3 safeSpot(ServerLevel level, Entity pet, Vec3 owner, double ux, double uz, double dist, boolean flyer) {
        double base = Math.atan2(uz, ux);
        AABB box = pet.getBoundingBox().move(pet.position().scale(-1));
        double[] heights = flyer ? new double[]{PetLogic.HOVER, 0.2} : new double[]{0, 1, -1, -2};
        for (int turn : new int[]{0, 1, -1, 2, -2, 3, -3, 4}) {
            double a = base + turn * Math.PI / 4;
            double x = owner.x + Math.cos(a) * dist, z = owner.z + Math.sin(a) * dist;
            for (double h : heights) {
                Vec3 at = new Vec3(x, flyer ? owner.y + h : Math.floor(owner.y + 0.01) + h, z);
                AABB there = box.move(at);
                if (!free(level, pet, there) || level.getFluidState(BlockPos.containing(at)).is(FluidTags.LAVA)) continue;
                if (flyer || !free(level, pet, there.move(0, -0.1, 0))) return at;
            }
        }
        return flyer ? owner.add(0, PetLogic.HOVER, 0) : owner;
    }

    private static void discardAll(Live live) {
        for (Entity e : live.entities) if (!e.isRemoved()) e.discard();
        live.entities.clear();
        live.motion.clear();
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
