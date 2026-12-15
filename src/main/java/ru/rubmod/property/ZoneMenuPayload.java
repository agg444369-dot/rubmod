package ru.rubmod.property;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Сервер -> клиент: открыть окно создания дома (размер выбранной зоны). */
public record ZoneMenuPayload(int sizeX, int sizeY, int sizeZ) implements CustomPayload {

    public static final CustomPayload.Id<ZoneMenuPayload> ID =
            new CustomPayload.Id<>(Identifier.of("rubmod", "zone_menu"));

    public static final PacketCodec<RegistryByteBuf, ZoneMenuPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, ZoneMenuPayload::sizeX,
            PacketCodecs.VAR_INT, ZoneMenuPayload::sizeY,
            PacketCodecs.VAR_INT, ZoneMenuPayload::sizeZ,
            ZoneMenuPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
