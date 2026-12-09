package dev.lumenmc.cosmetics.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * C2S (v2): summon a pet with this skin, name and variant, or dismiss all pets. The server validates everything with the same rules
 * as the commands and never trusts the client; an empty variant means the skin's own look, an empty name no name.
 */
public record PetChoosePayload(int protocol, Action action, String skin, String name, String variant) implements CustomPacketPayload {
    public static final int PROTOCOL = 2;
    public static final Type<PetChoosePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("lumencosmetics", "pet_choose_v2"));

    public enum Action { SUMMON, DISMISS }

    public static final StreamCodec<RegistryFriendlyByteBuf, PetChoosePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PetChoosePayload::protocol,
            ByteBufCodecs.idMapper(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal), PetChoosePayload::action,
            ByteBufCodecs.stringUtf8(64), PetChoosePayload::skin,
            ByteBufCodecs.stringUtf8(128), PetChoosePayload::name,
            ByteBufCodecs.stringUtf8(64), PetChoosePayload::variant,
            PetChoosePayload::new);

    @Override
    public Type<PetChoosePayload> type() {
        return TYPE;
    }
}
