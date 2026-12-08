# Lumen Cosmetics

![Lumen Cosmetics](docs/thumbnail.png)

**Report issues to:** https://github.com/lumenmcsmp/LumenCosmetics/issues

Formerly *Cosmetics* (renamed in 0.3.0). Server-side cosmetics for Fabric 26.3 (Java 25): particle trails, `/hat`, and a chat typing indicator. Players need no mod, except to *trigger* the typing indicator.

| Module | What | Config toggle |
|---|---|---|
| `particles` | `/particles [list\|set <id>\|disable\|reload]` (alias `/mp`). JSON presets in `config/lumencosmetics/particles/` | `particles` |
| `hat` | `/hat` wears the held item, `/hat remove` takes it off (alias `/head`). Respects Curse of Binding | `hat` |
| `typing` | Shows ✎ next to a player's name in the tab list and above their head while they type in chat | `typing` |

Settings: `config/cosmetics.json`. Permissions use fabric-permissions-api (LuckPerms etc.):
`cosmetics.hat`, `cosmetics.hat.bypassbinding`, `cosmetics.hat.prevent.bypass`, `cosmetics.particles`,
`cosmetics.particles.preset.<id>`, `cosmetics.particles.reload` (op), `cosmetics.typing.show`.

**Typing indicator:** a vanilla client sends nothing while you type, so the same jar must be installed on the client of whoever types. Everyone else sees the marker without installing anything.

## Client (optional, 0.2.0+)
The same jar has a client side. Install it (plus [LumenUI](https://github.com/lumenmcsmp/LumenUI) 0.3.0 or newer for the screens; Mod Menu optional) to get:
- **Lumen Cosmetics screen** (`J`): tabs Particles, Hat and Chat. The particle picker has search, favorites (★), and shows only the presets the server lets you use. It needs a server running Lumen Cosmetics 0.3.0+.
- **Hat**: key `H` (wear the held item) and a button next to the inventory. The server still decides what is allowed.
- **Typing**: tells the server when you type (empty text and /commands are ignored), shows a "who is typing" list in a screen corner and a ✎ bubble above players who are typing.
- **Options** in Mod Menu (or the screen's Options button): typing, particles, hat and interface settings. Saved in `config/lumencosmetics-client.json`.

Without LumenUI the mod still works; only the screens are missing. To build from source put `lumenui-0.3.0+26.3.jar` in `libs/`.

## Credits
The particle module is ported from [MagicParticles](https://github.com/DrexHD/MagicParticles) by DrexHD (MIT); presets and preset format are compatible. `/hat` and the typing indicator are clean-room implementations (inspired by EssentialsX and WATUT, no code used).
