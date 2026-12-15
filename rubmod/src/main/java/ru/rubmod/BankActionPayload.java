package ru.rubmod;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Клиент -> сервер: действие в банке (взять кредит, внести платёж, погасить долг). */
public record BankActionPayload(int action, long amount) implements CustomPayload {

    public static final CustomPayload.Id<BankActionPayload> ID =
            new CustomPayload.Id<>(Identifier.of("rubmod", "bank_action"));

    public static final PacketCodec<RegistryByteBuf, BankActionPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.VAR_INT, BankActionPayload::action,
            PacketCodecs.VAR_LONG, BankActionPayload::amount,
            BankActionPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
