package dev.lumenmc.cosmetics.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

/** S2C (v2): like the v1 pet catalog, plus the variants each skin has and the variant of each pet that is out. */
public record PetCatalogV2Payload(int protocol, int max, List<Skin> skins, List<Active> active) implements CustomPacketPayload {
    public static final int PROTOCOL = 2;
    public static final int MAX_VARIANTS = 16;
    public static final Type<PetCatalogV2Payload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("lumencosmetics", "pet_catalog_v2"));

    public record Skin(String id, String name, String entity, List<String> variants) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Skin> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(PetCatalogPayload.MAX_STRING), Skin::id,
                ByteBufCodecs.stringUtf8(PetCatalogPayload.MAX_STRING), Skin::name,
                ByteBufCodecs.stringUtf8(PetCatalogPayload.MAX_STRING), Skin::entity,
                ByteBufCodecs.stringUtf8(PetCatalogPayload.MAX_STRING).apply(ByteBufCodecs.list(MAX_VARIANTS)), Skin::variants,
                Skin::new);
    }

    public record Active(String skin, String name, String variant) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Active> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(PetCatalogPayload.MAX_STRING), Active::skin,
                ByteBufCodecs.stringUtf8(PetCatalogPayload.MAX_STRING), Active::name,
                ByteBufCodecs.stringUtf8(PetCatalogPayload.MAX_STRING), Active::variant,
                Active::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, PetCatalogV2Payload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PetCatalogV2Payload::protocol,
            ByteBufCodecs.VAR_INT, PetCatalogV2Payload::max,
            Skin.CODEC.apply(ByteBufCodecs.list(PetCatalogPayload.MAX_SKINS)), PetCatalogV2Payload::skins,
            Active.CODEC.apply(ByteBufCodecs.list(PetCatalogPayload.MAX_ACTIVE)), PetCatalogV2Payload::active,
            PetCatalogV2Payload::new);

    @Override
    public Type<PetCatalogV2Payload> type() {
        return TYPE;
    }
}
