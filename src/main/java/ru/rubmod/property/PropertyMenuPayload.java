package ru.rubmod.property;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Сервер -> клиент: открыть меню дома. */
public record PropertyMenuPayload(String propertyId, String name, long price, int status, boolean admin)
        implements CustomPayload {

    public static final CustomPayload.Id<PropertyMenuPayload> ID =
            new CustomPayload.Id<>(Identifier.of("rubmod", "property_menu"));

    public static final PacketCodec<RegistryByteBuf, PropertyMenuPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.STRING, PropertyMenuPayload::propertyId,
            PacketCodecs.STRING, PropertyMenuPayload::name,
            PacketCodecs.VAR_LONG, PropertyMenuPayload::price,
            PacketCodecs.VAR_INT, PropertyMenuPayload::status,
            PacketCodecs.BOOL, PropertyMenuPayload::admin,
            PropertyMenuPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
