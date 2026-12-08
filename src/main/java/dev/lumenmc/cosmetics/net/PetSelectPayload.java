package dev.lumenmc.cosmetics.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** C2S: summon a pet with this skin and name, or dismiss all pets. The server validates everything. */
public record PetSelectPayload(int protocol, Action action, String skin, String name) implements CustomPacketPayload {
    public static final int PROTOCOL = 1;
    public static final Type<PetSelectPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("lumencosmetics", "pet_select_v1"));

    public enum Action { SUMMON, DISMISS }

    public static final StreamCodec<RegistryFriendlyByteBuf, PetSelectPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PetSelectPayload::protocol,
            ByteBufCodecs.idMapper(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal), PetSelectPayload::action,
            ByteBufCodecs.stringUtf8(64), PetSelectPayload::skin,
            ByteBufCodecs.stringUtf8(128), PetSelectPayload::name,
            PetSelectPayload::new);

    @Override
    public Type<PetSelectPayload> type() {
        return TYPE;
    }
}
