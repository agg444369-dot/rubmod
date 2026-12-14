package ru.rubmod;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record SyncPayload(long balance, long debt, long credit, long earnedToday, long earnedYesterday)
        implements CustomPayload {

    public static final CustomPayload.Id<SyncPayload> ID =
            new CustomPayload.Id<>(Identifier.of("rubmod", "sync"));

    public static final PacketCodec<RegistryByteBuf, SyncPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_LONG, SyncPayload::balance,
            PacketCodecs.VAR_LONG, SyncPayload::debt,
            PacketCodecs.VAR_LONG, SyncPayload::credit,
            PacketCodecs.VAR_LONG, SyncPayload::earnedToday,
            PacketCodecs.VAR_LONG, SyncPayload::earnedYesterday,
            SyncPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
