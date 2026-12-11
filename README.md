# Lumen Cosmetics

![Lumen Cosmetics](docs/thumbnail.png)

**Report issues to:** https://github.com/lumenmcsmp/LumenCosmetics/issues

Formerly *Cosmetics* (renamed in 0.3.0). Server-side cosmetics for Fabric 26.3 (Java 25): particle trails, `/lumenhat`, decorative pets and a chat typing indicator. Players need no mod, except to *trigger* the typing indicator and to choose a pet.

| Module | What | Config toggle |
|---|---|---|
| `particles` | `/lumenparticles [list\|set <id>\|disable\|reload]` (alias `/mp`). JSON presets in `config/lumencosmetics/particles/` | `particles` |
| `hat` | `/lumenhat` wears the held item, `/lumenhat remove` takes it off (alias `/head`). Respects Curse of Binding | `hat` |
| `pets` | A decorative pet (vanilla mob or display entity, no AI/damage/collision) that follows you like a vanilla pet. Pick the look in the client screen (Pets tab) | `pets` |
| `typing` | Shows ✎ next to a player's name in the tab list and above their head while they type in chat | `typing` |

Settings: `config/lumencosmetics.json`. Permissions use fabric-permissions-api (LuckPerms etc.):
`cosmetics.hat`, `cosmetics.hat.bypassbinding`, `cosmetics.hat.prevent.bypass`, `cosmetics.particles`,
`cosmetics.particles.preset.<id>`, `cosmetics.particles.reload` (op), `cosmetics.typing.show`.

**Typing indicator:** a vanilla client sends nothing while you type, so the same jar must be installed on the client of whoever types. Everyone else sees the marker without installing anything. If the typist shares a scoreboard team with other online players, the head mark is skipped (a team suffix would mark all of them); the tab list mark still shows.

## Pets (0.4.0)
Each pet is a plain vanilla entity tagged `lumencosmetics_pet`, driven only by the server, so vanilla clients see it without errors. It is removed on disconnect/stop (and hidden while you are dead or spectating), and any leftover found on load after a crash is refused.

- `config/lumencosmetics/pets.json`: list of looks `{ "id", "name", "entity", "nbt", "scale" }`. `entity` must be a Mob, display entity or armor stand (bosses are blocked); `nbt` is optional SNBT (e.g. `{Variant:2}` for a parrot, an `item` for `minecraft:item_display`); `scale` resizes living mobs (max 4).
- `lumencosmetics.json`: `pets`, `maxPetsPerPlayer` (1), `defaultPetSkin` (for players who never chose, e.g. without the client mod), `petFollowDistance` (2.0, where a pet stops; it starts walking one block further).
- Per-player choice (skin, name, variant): `config/lumencosmetics/pet-selection.json`.
- Commands (`/lumenpet`, alias `/lumenpet`; they act on the pet you summoned last): `/lumenpet nombre <texto>` names it (letters, numbers, spaces and `- _ . ' ! ? ,`, max 32; no text removes the name), `/lumenpet lista` lists your pets, `/lumenpet invocar <mascota> [nombre]` summons one and `/lumenpet quitar` dismisses them (no screen needed; `/lumencosmetics` opens the screen without a key), `/lumenpet skin` opens a chest menu with the real vanilla variants of that animal (cat coats, fox, parrot, rabbit, axolotl, wolf, chicken/pig/cow/frog climates). Works without the mod. Name and variant are saved and re-applied on every respawn.
- Permissions: `cosmetics.pet`, `cosmetics.pet.skin.<id>` (both default allowed).
- Client screen (0.6.0, needs a 0.6.0 server): in the Pets tab each pet that has variants shows a variant selector (◀ ▶, the current look in the subtitle) and one name field (red when invalid) applies to the pet you summon with *Summon / Save*. The server sends the available variants per type (`pet_catalog_v2`) and receives name + variant (`pet_choose_v2`); it validates every packet with the same rules as the commands and accepts one pet request per player per half second. Older clients keep working over the `_v1` channels, plus `/lumenpet nombre`, `/lumenpet skin` and the chest menu.
- Limitation: mobs keep their vanilla hitbox (it can block clicks on the pet's tile); use the `item_display` look for something with no hitbox.

## Name colours (0.7.0)
`/lumennamecolor <color>` colours your name in the tab list, above your head, in chat and in death messages. It never touches the server's scoreboard teams. `/lumennamecolor migrate-teams [remove]` (op) turns the colour of old teams into name colours.

## Client (optional, 0.2.0+)
The same jar has a client side. Install it (plus [LumenUI](https://github.com/lumenmcsmp/LumenUI) 0.3.0 or newer for the screens; Mod Menu optional) to get:
- **Lumen Cosmetics screen** (key unbound by default; assign it in Controls): tabs Particles, Hat, Pets and Chat. The particle picker has search, favorites (★), and shows only the presets the server lets you use. It needs a server running Lumen Cosmetics 0.4.0+.
- **Hat**: a key (wear the held item; unbound by default, assign it in Controls) and a button next to the inventory. The server still decides what is allowed.
- **Typing**: tells the server when you type (empty text and /commands are ignored), shows a "who is typing" list in a screen corner and a ✎ bubble above players who are typing.
- **Options** in Mod Menu (or the screen's Options button): typing, particles, hat and interface settings. Saved in `config/lumencosmetics-client.json`.

Without LumenUI the mod still works; only the screens are missing. To build from source put `lumenui-0.3.0+26.3.jar` in `libs/`.

## Credits
The particle module is ported from [MagicParticles](https://github.com/DrexHD/MagicParticles) by DrexHD (MIT); presets and preset format are compatible. `/lumenhat` and the typing indicator are clean-room implementations (inspired by EssentialsX and WATUT, no code used).
