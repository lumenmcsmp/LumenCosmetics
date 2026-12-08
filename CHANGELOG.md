# Changelog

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
