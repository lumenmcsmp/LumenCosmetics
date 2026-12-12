# Trinkets / Accessories evaluation (2026-12-08)

Question: does a Trinkets-style slot API exist for Minecraft 26.3, and should Lumen Cosmetics use it for hats, wings, etc. instead of `/lumen hat`?

## What exists for 26.3 (checked on Modrinth)
- **Trinkets Updated** (`trinkets-updated`, the maintained fork of TheIllusiveC4's Trinkets): version `4.2.1+26.3` (2026-09-26) and `4.2.0+26.3`; project updated 2026-12-06; about 460k downloads. Fabric. No required dependencies listed. Many addons already target it (Fancy Trinkets, Polymer Patch for Trinkets Updated, Elytra/Totem/Lantern support).
- **Accessories** (wisp forest): the Modrinth project lists Fabric/Forge/NeoForge but its newest game versions are 1.21.x; no 26.3 build found. Not an option now.

## Does it fit Lumen Cosmetics?
Trinkets adds equipment slots (head, face, back, ...) with their own inventory UI and client-side renderers. Everything is a real item the player owns.

- Hats: `/lumen hat` already puts any held item on the head slot, server-only, and vanilla clients render it. Trinkets would add a second head slot, but it needs the mod on **both** sides and clients without it would not see worn trinkets (the renderer is client-side). That breaks the "players need no mod" rule of this mod.
- Wings/backpacks/capes: need a client renderer and models, i.e. a resource pack plus a client mod. Trinkets only supplies the slot, not the visuals.
- Cost: new hard dependency on a third-party mod across server and every client, more breakage risk each Minecraft update, and it overlaps with Lumen's own item/inventory mods (backpack compat, TidyUp, StashRange).

## Conclusion
Exists (Trinkets Updated 4.2.1+26.3), but **not worth it now**. Keep `/lumen hat` (zero client requirement). If we later want real wings/back items, do it as a separate optional module or mod that depends on Trinkets Updated, with its own models; or use vanilla entities/item displays driven by the server (as the pets do) for visuals that vanilla clients can see. Revisit if Lei wants slot-based cosmetics with a custom resource pack.
