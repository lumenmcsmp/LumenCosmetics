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

    /** typer -> team whose copy on the clients carries the mark, so exactly that one is restored. */
    private static final java.util.Map<UUID, String> MARKED = new java.util.HashMap<>();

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
                String team = MARKED.get(other.getUUID());
                if (team != null) showMark(handler.getPlayer(), other, team);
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

    /**
     * Team to put the nametag mark on: a temporary one for players without team, their own team when nobody else visible is
     * in it, or null (no head mark) because a team suffix would also mark every teammate.
     */
    public static String markTeam(String realTeam, java.util.Collection<String> members, String self,
                                  java.util.function.Predicate<String> visible, String temp) {
        if (realTeam == null) return temp;
        for (String m : members) if (!m.equals(self) && visible.test(m)) return null;
        return realTeam;
    }

    /** Tab list entry while typing. Without a custom name the client formats with the team, so do the same here. */
    public static Component tabName(Component custom, net.minecraft.world.scores.Team team, Component name) {
        Component base = custom != null ? custom : PlayerTeam.formatNameForTeam(team, name);
        return base.copy().append(MARK);
    }

    /** A player's name colour was set, changed or cleared: the tab list, the nametag and the typing mark all follow it. */
    public static void nameColorChanged(ServerPlayer p) {
        refresh(p);
    }

    private static void refresh(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        boolean typing = STATE.isTyping(p.getUUID());
        server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(
                EnumSet.of(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME), java.util.List.of(p)));
        String target = null;
        // a coloured player's typing mark rides on their private colour team (NameTags), never on a real or temporary team of this class
        if (typing && !dev.lumenmc.cosmetics.namecolor.NameColors.has(p.getUUID())) {
            PlayerTeam real = p.getTeam();
            target = markTeam(real == null ? null : real.getName(), real == null ? java.util.List.of() : real.getPlayers(),
                    p.getScoreboardName(), m -> server.getPlayerList().getPlayerByName(m) != null, tempName(p));
        }
        String previous = target == null ? MARKED.remove(p.getUUID()) : MARKED.put(p.getUUID(), target);
        TypingStatePayload state = new TypingStatePayload(p.getUUID(), typing);
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
            if (previous != null && !previous.equals(target)) hideMark(viewer, p, previous);
            if (target != null) showMark(viewer, p, target);
            if (ServerPlayNetworking.canSend(viewer, TypingStatePayload.TYPE)) ServerPlayNetworking.send(viewer, state);
        }
        dev.lumenmc.cosmetics.namecolor.NameTags.reconcile(p);
    }

    /** Nametag marker via team packets to one viewer; the real scoreboard is never modified. */
    private static void showMark(ServerPlayer viewer, ServerPlayer p, String teamName) {
        MinecraftServer server = p.level().getServer();
        boolean temp = teamName.equals(tempName(p));
        PlayerTeam real = temp ? null : server.getScoreboard().getPlayerTeam(teamName);
        if (!temp && real == null) return;
        PlayerTeam shown = new PlayerTeam(server.getScoreboard(), teamName);
        if (real != null) copy(real, shown);
        shown.setPlayerSuffix(real != null ? real.getPlayerSuffix().copy().append(MARK) : MARK);
        viewer.connection.send(ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(shown, temp));
        if (temp) {
            viewer.connection.send(ClientboundSetPlayerTeamPacket.createPlayerPacket(shown, p.getScoreboardName(),
                    ClientboundSetPlayerTeamPacket.Action.ADD));
        }
    }

    private static void hideMark(ServerPlayer viewer, ServerPlayer p, String teamName) {
        MinecraftServer server = p.level().getServer();
        if (teamName.equals(tempName(p))) {
            viewer.connection.send(ClientboundSetPlayerTeamPacket.createRemovePacket(new PlayerTeam(server.getScoreboard(), teamName)));
            return;
        }
        PlayerTeam real = server.getScoreboard().getPlayerTeam(teamName);
        // a deleted team was already removed on the clients by the server itself
        if (real != null) viewer.connection.send(ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(real, false));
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
