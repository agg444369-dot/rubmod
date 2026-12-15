package ru.rubmod;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Сервер -> клиент: данные для банковского приложения. */
public record BankSyncPayload(long minDue, int daysLeft, int overdueDays, long limit)
        implements CustomPayload {

    public static final CustomPayload.Id<BankSyncPayload> ID =
            new CustomPayload.Id<>(Identifier.of("rubmod", "bank_sync"));

    public static final PacketCodec<RegistryByteBuf, BankSyncPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_LONG, BankSyncPayload::minDue,
            PacketCodecs.VAR_INT, BankSyncPayload::daysLeft,
            PacketCodecs.VAR_INT, BankSyncPayload::overdueDays,
            PacketCodecs.VAR_LONG, BankSyncPayload::limit,
            BankSyncPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
