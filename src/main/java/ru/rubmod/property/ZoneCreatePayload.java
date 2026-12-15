package ru.rubmod.property;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Клиент -> сервер: создать дом с названием и ценой из окна жезла. */
public record ZoneCreatePayload(String name, long price) implements CustomPayload {

    public static final CustomPayload.Id<ZoneCreatePayload> ID =
            new CustomPayload.Id<>(Identifier.of("rubmod", "zone_create"));

    public static final PacketCodec<RegistryByteBuf, ZoneCreatePayload> CODEC = PacketCodec.tuple(
            PacketCodecs.STRING, ZoneCreatePayload::name,
            PacketCodecs.VAR_LONG, ZoneCreatePayload::price,
            ZoneCreatePayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
