package dev.lumenmc.cosmetics.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

/** S2C: the pet skins this player may use, the pets currently out and the per-player limit. */
public record PetCatalogPayload(int protocol, int max, List<Skin> skins, List<Active> active) implements CustomPacketPayload {
    public static final int PROTOCOL = 1;
    public static final int MAX_SKINS = 256;
    public static final int MAX_ACTIVE = 16;
    public static final int MAX_STRING = 64;
    public static final Type<PetCatalogPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("lumencosmetics", "pet_catalog_v1"));

    public record Skin(String id, String name, String entity) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Skin> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(MAX_STRING), Skin::id,
                ByteBufCodecs.stringUtf8(MAX_STRING), Skin::name,
                ByteBufCodecs.stringUtf8(MAX_STRING), Skin::entity,
                Skin::new);
    }

    public record Active(String skin, String name) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Active> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(MAX_STRING), Active::skin,
                ByteBufCodecs.stringUtf8(MAX_STRING), Active::name,
                Active::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, PetCatalogPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PetCatalogPayload::protocol,
            ByteBufCodecs.VAR_INT, PetCatalogPayload::max,
            Skin.CODEC.apply(ByteBufCodecs.list(MAX_SKINS)), PetCatalogPayload::skins,
            Active.CODEC.apply(ByteBufCodecs.list(MAX_ACTIVE)), PetCatalogPayload::active,
            PetCatalogPayload::new);

    @Override
    public Type<PetCatalogPayload> type() {
        return TYPE;
    }
}
