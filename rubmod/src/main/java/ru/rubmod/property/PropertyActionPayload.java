package ru.rubmod.property;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Клиент -> сервер: кнопка в меню дома (купить, закрыть, открыть, продать, удалить). */
public record PropertyActionPayload(int action, String propertyId) implements CustomPayload {

    public static final CustomPayload.Id<PropertyActionPayload> ID =
            new CustomPayload.Id<>(Identifier.of("rubmod", "property_action"));

    public static final PacketCodec<RegistryByteBuf, PropertyActionPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, PropertyActionPayload::action,
            PacketCodecs.STRING, PropertyActionPayload::propertyId,
            PropertyActionPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
