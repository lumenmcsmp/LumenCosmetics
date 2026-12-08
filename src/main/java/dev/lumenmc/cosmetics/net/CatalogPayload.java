package dev.lumenmc.cosmetics.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

/** S2C: the particle presets this player may use and the one currently active ("" = none). */
public record CatalogPayload(int protocol, List<Entry> presets, String selected) implements CustomPacketPayload {
    public static final int PROTOCOL = 1;
    public static final int MAX_PRESETS = 512;
    public static final int MAX_STRING = 128;
    public static final Type<CatalogPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("lumencosmetics", "catalog_v2"));

    public record Entry(String id, String name) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Entry> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(MAX_STRING), Entry::id,
                ByteBufCodecs.stringUtf8(MAX_STRING), Entry::name,
                Entry::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, CatalogPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CatalogPayload::protocol,
            Entry.CODEC.apply(ByteBufCodecs.list(MAX_PRESETS)), CatalogPayload::presets,
            ByteBufCodecs.stringUtf8(MAX_STRING), CatalogPayload::selected,
            CatalogPayload::new);

    @Override
    public Type<CatalogPayload> type() {
        return TYPE;
    }
}
