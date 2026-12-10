package dev.lumenmc.cosmetics.gametest;

import dev.lumenmc.cosmetics.pets.PetService;
import dev.lumenmc.cosmetics.pets.PetVariants;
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
import java.util.List;
import dev.lumenmc.cosmetics.config.LumenCosmeticsConfig;
import dev.lumenmc.cosmetics.pets.PetChoice;
import dev.lumenmc.cosmetics.pets.PetStore;
import net.minecraft.world.level.GameType;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.lumenmc.cosmetics.particles.MagicParticle;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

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
            // gradle runServerTest -PpetsOff: leftovers must be refused even with the pets module disabled
            if (!LumenCosmeticsConfig.get().pets) {
                Entity left = EntityTypes.CAT.create(server.overworld(), EntitySpawnReason.COMMAND);
                left.addTag(PetService.TAG);
                left.snapTo(0, -60, 0);
                check(!server.overworld().addFreshEntity(left), "pets off: leftover pet refused");
                finish(server);
                return;
            }
            if (ticks == 40) {
                server.overworld().setChunkForced(0, 0, true);
                return;
            } else if (ticks < 80) {
                return;
            } else if (ticks == 80) {
                run(server.overworld());
                behaviourSetup(server.overworld());
                return;
            } else if (ticks < 140) {
                return;
            } else {
                check(stray.isRemoved() || level0.getEntity(stray.getId()) == null, "stray tagged entity never loaded");
                behaviourCheck(server.overworld());
                follow(server.overworld());
                hat(server);
                presets();
                owners(server);
                variants(server);
                nameColor(server);
            chooseV2(server);
            }
        } catch (Throwable t) {
            t.printStackTrace();
            failed = true;
        }
        finish(server);
    }

    private void finish(MinecraftServer server) {
        System.out.println("[ServerTest] " + (failed ? "FAILED" : "ALL OK"));
        server.halt(false);
        Runtime.getRuntime().halt(failed ? 1 : 0);
    }

    private void run(ServerLevel level) {
        check(PetSkins.all().size() == PetSkins.allDefaults().size(), "default pets.json loaded (" + PetSkins.all().size() + " skins)");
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

    private Fox fox;
    private ItemEntity bait;
    private Chicken chick;
    private Entity rider;
    private Boat boat;

    /** Adds a pet to the world the way PetService does for a tracked one (untagged while loading, so the stray filter lets it in). */
    private <T extends Entity> T place(ServerLevel level, String skin, double x, double z) {
        @SuppressWarnings("unchecked")
        T e = (T) PetService.spawn(level, PetSkins.get(skin), "").orElseThrow();
        e.removeTag(PetService.TAG);
        e.snapTo(x, -60, z, 0, 0);
        check(level.addFreshEntity(e), skin + " test pet added");
        e.addTag(PetService.TAG);
        return e;
    }

    private void behaviourSetup(ServerLevel level) {
        fox = place(level, "fox", 2.5, 2.5);
        bait = new ItemEntity(level, 2.5, -60, 2.5, new ItemStack(Items.SWEET_BERRIES, 3), 0, 0, 0);
        bait.setNoPickUpDelay();
        level.addFreshEntity(bait);
        chick = place(level, "chick", 6.5, 2.5);
        boat = EntityTypes.OAK_BOAT.create(level, EntitySpawnReason.COMMAND);
        boat.snapTo(10.5, -60, 10.5, 0, 0);
        level.addFreshEntity(boat);
        rider = place(level, "cat", 10.5, 10.5);
    }

    private void behaviourCheck(ServerLevel level) {
        check(bait.isAlive() && bait.getItem().getCount() == 3 && fox.getMainHandItem().isEmpty(), "pet fox does not pick up items");
        var eggs = level.getEntitiesOfClass(ItemEntity.class, new AABB(4, -62, 0, 9, -57, 5));
        check(eggs.isEmpty() && chick.eggTime > 20 * 60 * 60 * 24 * 365, "pet chicken lays no eggs (eggTime " + chick.eggTime + ")");
        check(rider.getVehicle() == null && boat.getPassengers().isEmpty(), "boat does not grab a pet");
        check(!rider.canBeHitByProjectile(), "projectiles go through pets");
        check(rider.isIgnoringBlockTriggers(), "pets do not hold pressure plates or tripwires");
    }

    /** Drives PetService.step by hand on a flat strip at z=12 (floor top y=-60). */
    private void follow(ServerLevel level) {
        Entity cat = PetService.spawn(level, PetSkins.get("cat"), "").orElseThrow();
        Vec3 owner = new Vec3(12.5, -60, 12.5);

        cat.snapTo(10.0, -60, 12.5, 90, 0);
        run(level, cat, owner, false, 40);
        check(cat.position().distanceTo(new Vec3(10.0, -60, 12.5)) < 1e-6, "idle pet 2.5 blocks away stays put");
        check(Math.abs(cat.getYRot() + 90) < 3, "idle pet looks at the owner (yaw " + cat.getYRot() + ")");

        cat.snapTo(3.5, -60, 12.5, 90, 0);
        run(level, cat, owner, false, 1);
        check(cat.getX() - 3.5 > 0.1 && cat.getX() - 3.5 <= 0.35 + 1e-6, "walks at a capped speed");
        run(level, cat, owner, false, 100);
        double d = cat.position().distanceTo(owner);
        check(d >= 1.9 && d <= 3.0 && Math.abs(cat.getY() + 60) < 0.07, "walks up and stops 2-3 blocks away on the ground (" + d + ")");

        level.setBlockAndUpdate(new BlockPos(7, -60, 12), Blocks.STONE.defaultBlockState());
        cat.snapTo(3.5, -60, 12.5, 0, 0);
        PetService.Motion m = new PetService.Motion();
        double highest = -60;
        for (int i = 0; i < 100; i++) {
            PetService.step(level, cat, m, owner, owner.y + 1.62, false, 2);
            highest = Math.max(highest, cat.getY());
        }
        check(highest > -59.1 && cat.getX() > 9 && Math.abs(cat.getY() + 60) < 0.07, "climbs one block and falls back down (peak " + highest + ")");

        for (int z = 9; z <= 15; z++) for (int y = -60; y <= -58; y++) level.setBlockAndUpdate(new BlockPos(7, y, z), Blocks.STONE.defaultBlockState());
        cat.snapTo(3.5, -60, 12.5, 0, 0);
        m = new PetService.Motion();
        for (int i = 0; i < 30; i++) PetService.step(level, cat, m, owner, owner.y + 1.62, false, 2);
        check(cat.getX() < 7, "does not walk through a wall");
        for (int i = 0; i < 120; i++) PetService.step(level, cat, m, owner, owner.y + 1.62, false, 2);
        check(cat.getX() > 8 && cat.position().distanceTo(owner) <= 3.1, "stuck pet teleports to the owner");
        for (int z = 9; z <= 15; z++) for (int y = -60; y <= -58; y++) level.setBlockAndUpdate(new BlockPos(7, y, z), Blocks.AIR.defaultBlockState());

        Vec3 sky = new Vec3(8.5, -30, 8.5);
        run(level, cat, sky, true, 40);
        check(cat.position().distanceTo(sky) < 3, "travels beside a flying owner");

        Entity bee = PetService.spawn(level, PetSkins.get("bee"), "").orElseThrow();
        bee.snapTo(3.5, -60, 8.5, 0, 0);
        run(level, bee, new Vec3(12.5, -60, 8.5), false, 100);
        check(bee.getY() > -59.4 && bee.getX() > 9, "flying pet hovers while following (y " + bee.getY() + ")");
    }

    private static void run(ServerLevel level, Entity pet, Vec3 owner, boolean airborne, int ticks) {
        PetService.Motion m = new PetService.Motion();
        for (int i = 0; i < ticks; i++) PetService.step(level, pet, m, owner, owner.y + 1.62, airborne, 2);
    }

    /** /hat never loses items, even with a full inventory in creative (where Inventory.add silently voids the rest). */
    private void hat(MinecraftServer server) {
        ServerPlayer p = FakePlayer.get(server.overworld());
        p.snapTo(20.5, -60, 2.5, 0, 0);
        for (boolean creative : new boolean[]{false, true}) {
            p.getAbilities().instabuild = creative;
            p.getInventory().clearContent();
            for (int i = 0; i < 36; i++) p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            var before = server.overworld().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(16));
            before.forEach(Entity::discard);
            server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), "lumenhat remove");
            long dropped = server.overworld().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(16),
                    i -> i.getItem().is(Items.DIAMOND_HELMET)).size();
            check(p.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && dropped == 1, "hat remove, full inventory, creative=" + creative + " drops the helmet");
        }
    }

    /** Pets are only out while the owner is alive and not spectating. */
    private void owners(MinecraftServer server) {
        ServerPlayer p = FakePlayer.get(server.overworld());
        PetStore.get().set(p.getUUID(), List.of(new PetChoice("cat", "")));
        p.setHealth(20);
        check(PetService.outNow(p).size() == 1, "living owner has the pet out");
        p.setHealth(0);
        check(PetService.outNow(p).isEmpty(), "dead owner has no pet out");
        p.setHealth(20);
        p.setGameMode(GameType.SPECTATOR);
        check(p.isSpectator() && PetService.outNow(p).isEmpty(), "spectating owner has no pet out");
    }

    /** Broken presets must be rejected when loading, not hang or crash the tick loop. */
    private void presets() {
        String bezier = "{\"name\":\"x\",\"particles\":[{\"type\":\"bezier\",\"steps\":%d,\"curves\":[[[0,0,0],[1,1,1]]],\"particle_type\":{\"type\":\"minecraft:flame\"}}]}";
        check(parses(bezier.formatted(10)), "valid bezier preset loads");
        check(!parses(bezier.formatted(-1)), "bezier steps -1 rejected (would loop forever)");
        check(!parses(bezier.formatted(2000000000)), "huge bezier steps rejected");
    }

    private static boolean parses(String json) {
        return MagicParticle.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result().isPresent();
    }

    private static String saved(Entity e, String key) {
        net.minecraft.world.level.storage.TagValueOutput out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
                net.minecraft.util.ProblemReporter.DISCARDING, e.level().registryAccess());
        e.saveWithoutId(out);
        return out.buildResult().toString();
    }

    /** Names and variants: every variant spawns and sticks, commands validate, menu clicks apply, choices survive a store reload. */
    private void nameColor(MinecraftServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer p = FakePlayer.get(level);
        var cmd = server.getCommands();
        int teamsBefore = server.getScoreboard().getPlayerTeams().size();
        cmd.performPrefixedCommand(p.createCommandSourceStack(), "lumennamecolor celeste");
        check(dev.lumenmc.cosmetics.namecolor.NameColors.get(p.getUUID()) == net.minecraft.world.scores.TeamColor.DARK_AQUA, "namecolor celeste -> dark_aqua");
        var shown = p.getDisplayName().getStyle().getColor();
        check(shown != null && shown.getValue() == net.minecraft.world.scores.TeamColor.DARK_AQUA.rgb(), "display name carries the colour");
        cmd.performPrefixedCommand(p.createCommandSourceStack(), "lumennamecolor nonsense");
        check(dev.lumenmc.cosmetics.namecolor.NameColors.get(p.getUUID()) == net.minecraft.world.scores.TeamColor.DARK_AQUA, "bad colour changes nothing");
        check(server.getScoreboard().getPlayerTeams().size() == teamsBefore, "server scoreboard teams untouched");
        cmd.performPrefixedCommand(p.createCommandSourceStack(), "lumennamecolor reset");
        check(!dev.lumenmc.cosmetics.namecolor.NameColors.has(p.getUUID()), "namecolor reset clears it");
    }

    private void variants(MinecraftServer server) throws Exception {
        ServerLevel level = server.overworld();
        for (String skinId : new String[]{"cat", "fox", "parrot", "bunny", "axolotl", "chick", "wolf", "pig", "cow", "frog", "mooshroom", "sheep", "llama", "horse", "panda", "villager"}) {
            PetSkin skin = PetSkins.get(skinId);
            var list = dev.lumenmc.cosmetics.pets.PetVariants.of(skin.entity());
            check(!list.isEmpty(), skinId + " has variants");
            for (var v : list) {
                Entity e = PetService.spawn(level, skin, "Pip", v.id()).orElse(null);
                check(e != null && e.hasCustomName() && e.entityTags().contains(PetService.TAG), skinId + "/" + v.id() + " spawns named and tagged");
                if (e == null) continue;
                String nbt = saved(e, v.id());
                // multi-key variants (panda genes, villager type) are saved in another order and nesting: look for their distinctive part
                String wanted = skinId.equals("panda") ? "MainGene:\"" + v.id() + "\"" : skinId.equals("villager") ? "minecraft:" + v.id()
                        : PetVariants.nbt(skin.entity(), v.id()).replaceAll("[{}]", "");
                check(nbt.contains(wanted), skinId + "/" + v.id() + " variant applied");
            }
        }
        Entity black = PetService.spawn(level, PetSkins.get("cat"), "", "black").orElseThrow();
        Entity red = PetService.spawn(level, PetSkins.get("cat"), "", "red").orElseThrow();
        check(!saved(black, "").equals(saved(red, "")), "different cat variants differ");
        check(PetService.spawn(level, PetSkins.get("cat"), "", "snow").isPresent(), "a variant of another kind is ignored, pet still spawns");
        check(PetService.spawn(level, PetSkins.get("star"), "", "tabby").isPresent(), "display with a bogus variant still spawns");

        ServerPlayer p = FakePlayer.get(level);
        var cmd = server.getCommands();
        PetStore.get().set(p.getUUID(), List.of());
        cmd.performPrefixedCommand(p.createCommandSourceStack(), "lumenpet nombre Rex");
        check(PetStore.get().get(p.getUUID()).isEmpty(), "naming with no pet changes nothing");
        PetStore.get().set(p.getUUID(), List.of(new PetChoice("cat", "")));
        cmd.performPrefixedCommand(p.createCommandSourceStack(), "lumenpet nombre   Doña   Rex ");
        check(PetStore.get().get(p.getUUID()).get(0).name().equals("Doña Rex"), "name set and cleaned: " + PetStore.get().get(p.getUUID()));
        for (String bad : new String[]{"§4Rex", "Re&x{", "x".repeat(40), "\uD83D\uDC31"}) {
            cmd.performPrefixedCommand(p.createCommandSourceStack(), "lumenpet nombre " + bad);
            check(PetStore.get().get(p.getUUID()).get(0).name().equals("Doña Rex"), "bad name rejected: " + bad.length() + " chars");
        }
        cmd.performPrefixedCommand(p.createCommandSourceStack(), "lumenpet nombre");
        check(PetStore.get().get(p.getUUID()).get(0).name().isEmpty(), "/pet nombre without text removes the name");

        PetChoice cat = PetStore.get().get(p.getUUID()).get(0);
        var menu = dev.lumenmc.cosmetics.pets.PetVariantMenu.create(1, p.getInventory(), p, cat, PetSkins.get("cat"));
        ItemStack first = menu.getSlot(1).getItem();
        check(!first.isEmpty() && first.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA) != null, "menu entries are vanilla items with custom_data");
        menu.clicked(3, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, p);   // slot 0 = default, 1 = tabby, 2 = black, 3 = red
        check(PetStore.get().get(p.getUUID()).get(0).variant().equals("red"), "menu click saves the variant: " + PetStore.get().get(p.getUUID()));
        check(menu.getCarried().isEmpty() && menu.getSlot(3).getItem().get(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE) != null, "menu item not taken, selected marked");
        menu.clicked(5, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, p);
        menu.clicked(30, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
        check(PetStore.get().get(p.getUUID()).get(0).variant().equals("red"), "shift-click and clicks outside entries do nothing");
        menu.clicked(0, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
        check(PetStore.get().get(p.getUUID()).get(0).variant().isEmpty(), "default entry clears the variant");
        // a stale menu (pet changed meanwhile) must not overwrite the newer choice
        PetStore.get().set(p.getUUID(), List.of(new PetChoice("fox", "")));
        menu.clicked(2, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, p);
        check(PetStore.get().get(p.getUUID()).get(0).equals(new PetChoice("fox", "")), "stale menu changes nothing");

        // persistence: written to disk and read back by a fresh store
        PetStore.get().set(p.getUUID(), List.of(new PetChoice("parrot", "Lora", "green")));
        PetStore fresh = new PetStore(dev.lumenmc.cosmetics.config.LumenCosmeticsConfig.dir().resolve("pet-selection.json"));
        fresh.load();
        check(fresh.get(p.getUUID()).equals(List.of(new PetChoice("parrot", "Lora", "green"))), "pet, name and variant survive a reload");
        PetStore.get().set(p.getUUID(), List.of());
    }

    private static dev.lumenmc.cosmetics.net.PetChoosePayload choose(String skin, String name, String variant) {
        return new dev.lumenmc.cosmetics.net.PetChoosePayload(dev.lumenmc.cosmetics.net.PetChoosePayload.PROTOCOL,
                dev.lumenmc.cosmetics.net.PetChoosePayload.Action.SUMMON, skin, name, variant);
    }

    /** v2 packet from the client screen: forged packets are validated like commands, rate limited, persisted; v1 still works. */
    private void chooseV2(MinecraftServer server) {
        ServerPlayer p = FakePlayer.get(server.overworld());
        PetStore.get().set(p.getUUID(), List.of());
        PetService.handleChoose(p, choose("cat", "Mimi", "siamese"));
        check(PetStore.get().get(p.getUUID()).equals(List.of(new PetChoice("cat", "Mimi", "siamese"))), "v2 choice saved: " + PetStore.get().get(p.getUUID()));
        PetService.handleChoose(p, choose("cat", "  Doña   Rex ", ""));
        check(PetStore.get().get(p.getUUID()).get(0).equals(new PetChoice("cat", "Doña Rex", "")), "v2 name cleaned, default look");
        PetChoice good = PetStore.get().get(p.getUUID()).get(0);

        String[][] forged = {
                {"cat", "Mimi", "snow"},               // variant of another kind
                {"cat", "Mimi", "tabby\"}"},           // injection
                {"cat", "Mimi", "x".repeat(60)},
                {"star", "Mimi", "red"},               // type without variants
                {"cat", "\u00a74Mimi", "tabby"},        // formatting code
                {"cat", "x".repeat(33), "tabby"},      // too long
                {"cat", "<b>", ""},
                {"nope", "Mimi", "tabby"},             // unknown skin
                {"", "", ""},
        };
        for (String[] f : forged) {
            PetService.handleChoose(p, choose(f[0], f[1], f[2]));
            check(PetStore.get().get(p.getUUID()).equals(List.of(good)), "forged packet changes nothing: " + String.join("|", f).length() + " chars " + f[0] + "/" + f[2].length());
        }
        PetService.handleChoose(p, new dev.lumenmc.cosmetics.net.PetChoosePayload(99, dev.lumenmc.cosmetics.net.PetChoosePayload.Action.SUMMON, "fox", "", ""));
        check(PetStore.get().get(p.getUUID()).equals(List.of(good)), "wrong protocol version ignored");
        PetService.handleChoose(p, choose("fox", "", "snow"));
        check(PetStore.get().get(p.getUUID()).equals(List.of(new PetChoice("fox", "", "snow"))), "fox variant accepted (max 1 pet replaces the cat)");

        // persistence: a fresh store reads it back
        PetStore fresh = new PetStore(dev.lumenmc.cosmetics.config.LumenCosmeticsConfig.dir().resolve("pet-selection.json"));
        fresh.load();
        check(fresh.get(p.getUUID()).equals(List.of(new PetChoice("fox", "", "snow"))), "v2 choice survives a reload");

        // the pet that spawns carries the chosen variant
        Entity fox = PetService.spawn(server.overworld(), PetSkins.get("fox"), "", "snow").orElseThrow();
        check(saved(fox, "").contains("snow"), "chosen variant reaches the entity");

        // rate limit on the entry point used by the network receiver
        ServerPlayer q = FakePlayer.get(server.overworld());
        boolean first = PetService.admit(q);
        int accepted = 0;
        for (int i = 0; i < 50; i++) if (PetService.admit(q)) accepted++;
        check(first || accepted == 0, "burst of 50 packets: at most one accepted per cooldown (accepted " + accepted + ")");
        check(accepted <= 1, "rate limit drops the flood (accepted " + accepted + ")");

        PetService.handle(p, new dev.lumenmc.cosmetics.net.PetSelectPayload(1, dev.lumenmc.cosmetics.net.PetSelectPayload.Action.SUMMON, "cat", "Old"));
        check(PetStore.get().get(p.getUUID()).equals(List.of(new PetChoice("cat", "Old", ""))), "v1 packet (old client) still summons: " + PetStore.get().get(p.getUUID()));
        // dismiss through v2, and the v1 packet path keeps working for old clients
        PetService.handleChoose(p, new dev.lumenmc.cosmetics.net.PetChoosePayload(2, dev.lumenmc.cosmetics.net.PetChoosePayload.Action.DISMISS, "", "", ""));
        check(PetStore.get().get(p.getUUID()).isEmpty(), "v2 dismiss");
        PetStore.get().set(p.getUUID(), List.of());
    }
}
