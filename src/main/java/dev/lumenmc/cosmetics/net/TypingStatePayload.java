package dev.lumenmc.cosmetics.net;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

/** S2C: this player started or stopped typing. Only sent to clients that have the mod. */
public record TypingStatePayload(UUID player, boolean typing) implements CustomPacketPayload {
    public static final Type<TypingStatePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("lumencosmetics", "typing_state_v2"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TypingStatePayload> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, TypingStatePayload::player,
            ByteBufCodecs.BOOL, TypingStatePayload::typing,
            TypingStatePayload::new);

    @Override
    public Type<TypingStatePayload> type() {
        return TYPE;
    }
}
