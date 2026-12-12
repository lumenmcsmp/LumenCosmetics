# Changelog

## 0.8.0
- Commands: everything the mod offers now hangs from the single `/lumen` root (see the table in LumenMC `docs/COMANDOS.md`). The old `/lumen*` roots are gone, with no aliases. Pets: `/lumen pet list|summon|dismiss|name|skin` (were `lista|invocar|quitar|nombre|skin|variante`; `variante` is gone). The Cosmetics screen opens with `/lumenui cosmetics`.

## 0.7.2
- Fixed: the particles tab of the Cosmetics screen sent the old `/particles` command ("unknown command"); it now sends `/lumenparticles`.

## 0.7.1
- Use everything without a key or a screen: client command `/lumencosmetics` opens the Cosmetics screen (`/lumencosmetics hat` wears the held item). Pets: `/lumenpet lista`, `/lumenpet invocar <mascota> [nombre]` and `/lumenpet quitar` (same server checks as the screen).

## 0.7.0
- Colour picker tab "Name" in the client screen (sends /lumennamecolor).
- Commands renamed: /lumenhat, /lumenpet, /lumenparticles, /lumennamecolor (old names, aliases /head /mp /pet /mascota /colornombre removed).
- 22 new pets (33 in total): wolf puppy, piglet, calf, mooshroom, lamb, frog, llama, pony, panda, tiny villager, turtle, goat, polar cub, armadillo, snowman, glow squid, bat, tiny magma cube, vex, and floating heart, totem and flame. Inspired by the roster of SimplePets, vanilla looks only, no extra mods.
- New variants: sheep (16 colours), llama (4), horse (7), mooshroom (red, brown), panda (7 genes), villager (7 biomes). Some variants set several NBT keys.
- Existing servers: `pets.json` gets the new skins added once (a marker file `pets.defaults-version` remembers it); edited or removed skins are never overwritten.
- Name colours: `/namecolor <color>` (alias `/colornombre`), `reset`, `list`. The 16 vanilla colours (also Spanish names). Shown in the tab list, above the head, in chat and in death messages with per-client team packets and display names: the server's scoreboard teams are never created or edited. Works together with the typing mark. Operators: `/namecolor set <player> <color|reset>` and `/namecolor migrate-teams [remove]`, which copies the colour of the old scoreboard teams to their members (and with `remove` deletes those teams). Saved in `config/lumencosmetics/name-colors.json`. Config `nameColors`, permissions `cosmetics.namecolor`, `.others`, `.migrate`.

## 0.6.0
- Pets tab: every pet that has variants gets a variant selector (◀ ▶, current look shown) and the tab has a name field that turns red when the name is not allowed. Summon / Save sends name and variant together.
- New versioned channels `pet_choose_v2` (client to server, with `canSend`) and `pet_catalog_v2` (server to client, now lists the variants of each skin and the variant of each active pet). The `_v1` channels still work for older clients, which keep `/mascota nombre`, `/mascota skin` and the chest menu.
- The server validates every v2 packet with the same rules as the commands (name charset and length, variant must belong to that pet type, types without variants refuse one) and never trusts the client. Requests are limited to one per player per half second, checked on the network thread so a flood is dropped before it reaches the server thread; entity changes still happen on the server thread.
- New message when a look is not valid for the pet. Translations es_ar + en_us.
- Tests: forged packets (bad variant, injection, bad or long name, type without variants, unknown skin, wrong protocol), rate limit, persistence, v1 packet still working, v2 catalog contents.

## 0.5.0
- Pets can be named: `/mascota nombre <texto>` (alias `/pet nombre`). Letters, numbers, spaces and `- _ . ' ! ? ,` only, up to 32 characters; formatting codes, emoji, brackets and control characters are refused with a message, so a name can never break chat. `/mascota nombre` without text removes the name.
- Pets can change variant: `/mascota skin` opens a vanilla chest menu (no mod needed) with the real variants of the pet: cat coats (11), fox (red, snow), parrot (5), rabbit (7), axolotl (5), wolf (9), and temperate/cold/warm for chicken, pig, cow and frog. Pets without variants (ocelot, bee, slime, allay, displays) say so. Both commands act on the pet you summoned last.
- Name and variant are saved with the pet in `pet-selection.json` (new `variant` field; old files load fine) and applied every time the pet is spawned again: relog, restart, dimension change.
- Fix: the pet command replies and the existing pet messages have an English fallback for clients without the resource pack.
- Translations es_ar + en_us. Tests: name rules, variant ids and NBT, store round trip and legacy files, and a headless server test that spawns every variant, runs the commands, clicks the menu and reloads the store.

## 0.4.4
- Fix: a pet owner disconnecting removed the pets from the network thread (C2ME logged an "Async entity unload" error and the pets could stay behind). They are now removed on the server thread.

## 0.4.3
- Pets behave like vanilla pets: they stand still while you are 2-3 blocks away, walk toward you at a capped speed, face where they go and look at you at rest. Turning the camera no longer makes them orbit. Walkers stay on the ground (one block step-up, falling); parrot, bee, allay and the star float. They teleport to a safe spot when more than 12 blocks away or stuck for 3 s, and travel beside you while you fly or glide. Still no AI, damage or pushing.
- `petFollowDistance` is now the distance at which a pet stops.

## 0.4.2
Bug fix pass.
- Pets: the pet chicken no longer lays eggs; boats and minecarts no longer pick pets up; arrows pass through them and they no longer hold pressure plates or tripwires; hidden while you are dead or spectating; a new choice or dimension applies at once instead of after up to 5 s; leftovers from a crash are removed even with pets turned off; boss entities stay blocked without the `minecraft:` prefix.
- `/hat`: taking a hat off with a full inventory in creative no longer deletes it. `hatBlockedItems` entries work without namespace.
- Typing: the head mark no longer shows on every member of the typer's team (shared teams only get the tab list mark), and the tab list keeps team colors and prefixes while typing.
- Particles: losing the permission turns the trail off; the client no longer re-applies a particle you turned off with `/particles disable`; presets with invalid `steps`/`count` are rejected instead of hanging the server.
- Robustness: over-long names or too many presets/skins in config no longer disconnect modded clients; broken selection files are copied to `*.broken` before being rewritten; a broken client config is no longer overwritten; invalid values are clamped.
- Server messages are translatable (English fallback for clients without the mod).

## 0.4.1
- Keybinds are now unbound by default; assign them in Controls.

## 0.4.0
- New: decorative pets. One vanilla entity (cat, fox, parrot, slime, allay, an item display, ...) floats about 2 blocks behind you, smoothed, and teleports with you across distance and dimensions. No AI, no damage, no collision pushing, invulnerable, silent, never saved to the world; removed when you disconnect. Players without the mod see a normal vanilla mob.
- New "Pets" tab in the Cosmetics screen (key J): pick a look, optional name, Summon / Save or Dismiss. The choice is stored per player in `config/lumencosmetics/pet-selection.json`.
- Looks come from `config/lumencosmetics/pets.json` (entity id, optional SNBT, scale, display name); written with defaults on first run.
- Config (`lumencosmetics.json`): `pets` (module toggle), `maxPetsPerPlayer` (default 1; summoning another replaces the oldest), `defaultPetSkin` (given to players who never chose, e.g. without the client mod; "" = none), `petFollowDistance`.
- Permissions: `cosmetics.pet` (default allowed) and `cosmetics.pet.skin.<id>`.
- New channels `pet_catalog_v1` (S2C) and `pet_select_v1` (C2S); client and server should both be 0.4.0.
- Fix: the 0.3.0 jar pointed `fabric.mod.json` at a main class that does not exist (`dev.lumenmc.cosmetics.Cosmetics`); it is now `LumenCosmetics`.
- Tests: unit tests for the pet rules/store/catalog and a headless `runServerTest` that spawns every default look.

## 0.3.0
- Renamed from Cosmetics to Lumen Cosmetics: mod id `lumencosmetics`, package `dev.lumenmc.cosmetics`, jar `lumencosmetics-<ver>+26.3.jar`. Now needs LumenUI 0.3.0+ (optional, client only).
- Config migrates automatically: `config/cosmetics.json`, `config/cosmetics-client.json` and the `config/cosmetics/` folder (presets and per-player particle selections) are copied once to the `lumencosmetics*` names. Old files are kept.
- Permission nodes are unchanged (`cosmetics.hat`, `cosmetics.particles`, ...).
- Network channels moved to the `lumencosmetics` namespace: client and server must both be 0.3.0; older clients stay inactive.
- Saved positions of the inventory hat button (LumenUI screen buttons) reset once.

## 0.2.2
- Network channel ids now end in `_v2`. Clients on an older jar no longer share a channel with the server, so the mod stays inactive for them instead of causing a decode error. Client and server must both be 0.2.2.

## 0.2.0
- Client side: Cosmetics screen (Particles / Hat / Chat tabs) with a searchable particle picker and favorites, built with LeivurUI.
- Hat key (`H`) and inventory hat button; confirmation before replacing a hat.
- "Who is typing" list and typing bubbles for players with the client mod; options screen and Mod Menu support.
- New optional server-to-client packets: allowed particle list + current selection, and typing state. Vanilla and 0.1.x clients are unaffected.
- Client remembers your last particle and re-applies it on join.

## 0.1.1
- Fix: `/head` ignored the `cosmetics.hat` permission (alias redirect skipped the check).
- Fix: `/mp` with no arguments did nothing; it now lists particles.
- Fix: typing mark stayed on a player's nametag after they disconnected while typing.
- Fix: players joining while others were typing did not see their nametag mark.
- Typing client now follows the chat text (ignores empty text and /commands, no flicker on Esc/Enter) and resets on disconnect.
- Server throttles typing start packets (anti-spam).
- Particles initialize only when a server starts (the client jar no longer copies presets), and the preset folder is recreated if missing.
- Invisible players show their particle trail again (matches MagicParticles).

## 0.1.0
- Initial release: particle trails (port of MagicParticles), /hat, chat typing indicator.
