package ru.rubmod.property;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.rubmod.Money;
import ru.rubmod.MoneyState;
import ru.rubmod.RubMod;

import java.util.UUID;

/** Суд: штрафы за нарушения. Что не хватило на балансе, уходит в долг. Позже сюда добавятся розыск и тюрьма. */
public final class Court {
    private Court() {}

    public static void fine(ServerPlayerEntity player, long amount, String reason) {
        MinecraftServer server = player.getServer();
        if (server == null || amount <= 0) return;
        MoneyState s = MoneyState.get(server);
        UUID id = player.getUuid();

        long pay = Math.min(s.getBalance(id), amount);
        if (pay > 0) s.addBalance(id, -pay);
        long rest = amount - pay;
        if (rest > 0) s.addDebt(id, rest);

        String tail = rest > 0 ? " (не хватило денег, в долг ушло " + Money.fmt(rest) + ")" : "";
        player.sendMessage(Text.literal("СУД: " + reason + ". Штраф " + Money.fmt(amount) + tail)
                .formatted(Formatting.RED), false);
        RubMod.sync(player);
    }
}
