package dev.lumenmc.cosmetics.namecolor;

import dev.lumenmc.cosmetics.typing.TypingService;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.world.scores.TeamColor;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.PlayerTeam;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Puts a coloured name on every client with team packets only: each coloured player gets a private team "nc_xxxxxxxx" on the clients that
 * is NEVER created on the server's scoreboard, so the server's real teams and objectives stay exactly as they are. The same team carries the
 * typing mark when that player is typing ({@link TypingService}), so the two features never fight over a player's team.
 */
public final class NameTags {
    /** coloured player -> viewers whose client already has the team (to send ADD once and MODIFY afterwards). */
    private static final Map<UUID, Set<UUID>> APPLIED = new HashMap<>();

    private NameTags() {
    }

    public static String teamName(UUID id) {
        return "nc_" + id.toString().substring(0, 8);
    }

    public static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer joined = handler.getPlayer();
            // the joiner missed everyone's team packets, and everyone misses the joiner's
            for (ServerPlayer other : server.getPlayerList().getPlayers()) {
                if (NameColors.has(other.getUUID())) sync(other, joined);
            }
            if (NameColors.has(joined.getUUID())) reconcile(joined);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer gone = handler.getPlayer();
            Set<UUID> viewers = APPLIED.remove(gone.getUUID());
            if (viewers != null) {
                for (ServerPlayer v : server.getPlayerList().getPlayers()) {
                    if (v != gone && viewers.contains(v.getUUID())) v.connection.send(ClientboundSetPlayerTeamPacket.createRemovePacket(shown(gone, TeamColor.WHITE, false)));
                }
            }
            for (Set<UUID> s : APPLIED.values()) s.remove(gone.getUUID());
        });
    }

    /** Brings every client in line with this player's colour (and typing state). Call after the colour or the typing state changes. */
    public static void reconcile(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) sync(p, viewer);
    }

    private static void sync(ServerPlayer p, ServerPlayer viewer) {
        TeamColor color = NameColors.get(p.getUUID());
        Set<UUID> applied = APPLIED.computeIfAbsent(p.getUUID(), k -> new HashSet<>());
        if (color != null) {
            PlayerTeam team = shown(p, color, TypingService.isTyping(p.getUUID()));
            boolean first = applied.add(viewer.getUUID());
            viewer.connection.send(ClientboundSetPlayerTeamPacket.createAddOrModifyPacket(team, first));
            if (first) viewer.connection.send(ClientboundSetPlayerTeamPacket.createPlayerPacket(team, p.getScoreboardName(), ClientboundSetPlayerTeamPacket.Action.ADD));
        } else if (applied.remove(viewer.getUUID())) {
            viewer.connection.send(ClientboundSetPlayerTeamPacket.createRemovePacket(shown(p, TeamColor.WHITE, false)));
            // the client forgot the player's real team when the private one went away: put it back
            PlayerTeam real = p.getTeam() instanceof PlayerTeam t ? t : null;
            if (real != null) viewer.connection.send(ClientboundSetPlayerTeamPacket.createPlayerPacket(real, p.getScoreboardName(), ClientboundSetPlayerTeamPacket.Action.ADD));
        }
    }

    /** The team as a client should see it: the real team's look (when there is one), the colour, and the typing mark as a suffix. */
    private static PlayerTeam shown(ServerPlayer p, TeamColor color, boolean typing) {
        MinecraftServer server = p.level().getServer();
        PlayerTeam team = new PlayerTeam(server.getScoreboard(), teamName(p.getUUID()));
        if (p.getTeam() instanceof PlayerTeam real) {
            team.setDisplayName(real.getDisplayName());
            team.setPlayerPrefix(real.getPlayerPrefix());
            team.setPlayerSuffix(real.getPlayerSuffix());
            team.setAllowFriendlyFire(real.isAllowFriendlyFire());
            team.setSeeFriendlyInvisibles(real.canSeeFriendlyInvisibles());
            team.setNameTagVisibility(real.getNameTagVisibility());
            team.setDeathMessageVisibility(real.getDeathMessageVisibility());
            team.setCollisionRule(real.getCollisionRule());
        }
        team.setColor(java.util.Optional.of(color));
        if (typing) team.setPlayerSuffix(team.getPlayerSuffix().copy().append(TypingService.MARK));
        return team;
    }
}
