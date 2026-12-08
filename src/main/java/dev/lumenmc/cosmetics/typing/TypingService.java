package dev.lumenmc.cosmetics.typing;

import dev.lumenmc.cosmetics.config.LumenCosmeticsConfig;
import dev.lumenmc.cosmetics.net.TypingStatePayload;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;

import java.util.EnumSet;
import java.util.UUID;

/**
 * Shows a "typing" marker next to a player's name in the tab list and above their head, for every client
 * (vanilla included). Only players with the client jar can trigger it: vanilla never reports chat typing.
 * The nametag is changed with per-client team packets; the real server scoreboard is never touched.
 */
public final class TypingService {
    public static final Component MARK = Component.literal(" ✎");
    private static final TypingTimeouts STATE = new TypingTimeouts(6000);
    private static final java.util.Map<UUID, Long> LAST_START = new java.util.HashMap<>();

    private TypingService() {
    }

    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(TypingPayload.TYPE, TypingPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TypingPayload.TYPE, (payload, ctx) -> ctx.server().execute(() -> {
            ServerPlayer p = ctx.player();
            if (!LumenCosmeticsConfig.get().typing || !Permissions.check(p, "cosmetics.typing.show", true)) return;
            long now = System.currentTimeMillis();
            // a modded client can spam true/false to flood every player with packets: throttle starts
            Long last = LAST_START.get(p.getUUID());
            if (payload.typing() && !STATE.isTyping(p.getUUID()) && last != null && now - last < 500) return;
            if (payload.typing()) LAST_START.put(p.getUUID(), now);
            if (STATE.set(p.getUUID(), payload.typing(), now)) refresh(p);
        }));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            // the joiner missed the team packets of everyone who is already typing
            for (ServerPlayer other : server.getPlayerList().getPlayers()) {
                if (other == handler.getPlayer() || !STATE.isTyping(other.getUUID())) continue;
                sendNametag(handler.getPlayer(), other, true);
                if (ServerPlayNetworking.canSend(handler.getPlayer(), TypingStatePayload.TYPE)) {
                    ServerPlayNetworking.send(handler.getPlayer(), new TypingStatePayload(other.getUUID(), true));
                }
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer p = handler.getPlayer();
            LAST_START.remove(p.getUUID());
            // clear the mark on every client, or it would still be there when this player rejoins
            if (STATE.set(p.getUUID(), false, 0)) refresh(p);
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (UUID id : STATE.expire(System.currentTimeMillis())) {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                if (p != null) refresh(p);
            }
        });
    }

    public static boolean isTyping(UUID id) {
        return STATE.isTyping(id);
    }

    private static void refresh(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        boolean typing = STATE.isTyping(p.getUUID());
        server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(
                EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME), java.util.List.of(p)));
        TypingStatePayload state = new TypingStatePayload(p.getUUID(), typing);
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
            sendNametag(viewer, p, typing);
            if (ServerPlayNetworking.canSend(viewer, TypingStatePayload.TYPE)) ServerPlayNetworking.send(viewer, state);
        }
    }

    /** Nametag marker via team packets to one viewer; the real scoreboard is never modified. */
    private static void sendNametag(ServerPlayer viewer, ServerPlayer p, boolean typing) {
        MinecraftServer server = p.level().getServer();
        PlayerTeam real = p.getTeam() instanceof PlayerTeam t ? t : null;
        String entry = p.getScoreboardName();
        var conn = viewer.connection;
        if (typing) {
            PlayerTeam shown = new PlayerTeam(server.getScoreboard(), real != null ? real.getName() : tempName(p));
            if (real != null) copy(real, shown);
            shown.setPlayerSuffix(real != null ? real.getPlayerSuffix().copy().append(MARK) : MARK);
            conn.send(ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(shown, real == null));
            if (real == null) {
                conn.send(ClientboundSetPlayerTeamPacket.createPlayerPacket(shown, entry, ClientboundSetPlayerTeamPacket.Action.ADD));
            }
        } else if (real != null) {
            conn.send(ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(real, false));
        } else {
            conn.send(ClientboundSetPlayerTeamPacket.createRemovePacket(new PlayerTeam(server.getScoreboard(), tempName(p))));
        }
    }

    private static String tempName(ServerPlayer p) {
        return "ct_" + p.getUUID().toString().substring(0, 8);
    }

    private static void copy(PlayerTeam from, PlayerTeam to) {
        to.setDisplayName(from.getDisplayName());
        to.setPlayerPrefix(from.getPlayerPrefix());
        to.setColor(from.getColor());
        to.setAllowFriendlyFire(from.isAllowFriendlyFire());
        to.setSeeFriendlyInvisibles(from.canSeeFriendlyInvisibles());
        to.setNameTagVisibility(from.getNameTagVisibility());
        to.setDeathMessageVisibility(from.getDeathMessageVisibility());
        to.setCollisionRule(from.getCollisionRule());
    }
}
