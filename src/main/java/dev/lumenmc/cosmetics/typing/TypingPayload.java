package dev.lumenmc.cosmetics.typing;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** C2S: the sender's chat box is open and being typed in ({@code typing}) or was closed ({@code !typing}). */
public record TypingPayload(boolean typing) implements CustomPacketPayload {
    public static final Type<TypingPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("lumencosmetics", "typing_v2"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TypingPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, TypingPayload::typing, TypingPayload::new);

    @Override
    public Type<TypingPayload> type() {
        return TYPE;
    }
}
