package ru.rubmod;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;
import java.util.UUID;

/** Правила банка и ежедневная обработка кредитов. Все числа можно менять здесь. */
public final class Bank {
    private Bank() {}

    /** Процент по кредиту в игровые сутки. */
    public static final int CREDIT_DAILY_PERCENT = 1;
    /** Длина платёжного периода в игровых сутках. */
    public static final int CYCLE_DAYS = 7;
    /** Минимальный платёж за период, % от кредита. */
    public static final int MIN_PAYMENT_PERCENT = 10;
    /** Штраф за просроченную часть, %. */
    public static final int PENALTY_PERCENT = 5;
    /** Процент по долгу (просрочке) в игровые сутки. */
    public static final int DEBT_DAILY_PERCENT = 3;

    public static final int ACTION_TAKE = 0;
    public static final int ACTION_REPAY_CREDIT = 1;
    public static final int ACTION_REPAY_DEBT = 2;

    /** p процентов от v, округление вверх, минимум 1 (для v > 0). */
    public static long percent(long v, int p) {
        if (v <= 0) return 0L;
        return Math.max(1L, (long) Math.ceil((double) v * p / 100.0));
    }

    public static long minPayment(long credit) {
        return percent(credit, MIN_PAYMENT_PERCENT);
    }

    /** Раз в секунду смотрим, не наступили ли новые игровые сутки. */
    public static void onTick(MinecraftServer server) {
        if (server.getTicks() % 20 != 0) return;
        MoneyState s = MoneyState.get(server);
        long day = MoneyState.currentDay(server);
        long last = s.getBankDay();
        if (last < 0 || day < last) {
            s.setBankDay(day);
            return;
        }
        if (day == last) return;

        long from = Math.max(last + 1, day - 30); // не больше 30 суток за раз
        for (long d = from; d <= day; d++) {
            for (UUID id : s.knownPlayers()) {
                List<Text> messages = s.dailyStep(id, d);
                ServerPlayerEntity p = server.getPlayerManager().getPlayer(id);
                if (p != null) {
                    for (Text t : messages) {
                        p.sendMessage(t, false);
                    }
                }
            }
        }
        s.setBankDay(day);
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            RubMod.sync(p);
        }
    }

    /** Действие из банковского приложения телефона. */
    public static void handle(ServerPlayerEntity player, int action, long amount) {
        MinecraftServer server = player.getServer();
        if (server == null || amount <= 0) return;
        amount = Math.min(amount, 1_000_000_000_000L);

        MoneyState s = MoneyState.get(server);
        UUID id = player.getUuid();
        Text message;
        switch (action) {
            case ACTION_TAKE -> {
                long got = s.takeCredit(id, amount, RubMod.CREDIT_LIMIT, MoneyState.currentDay(server));
                message = got > 0
                        ? Text.literal("Кредит выдан: " + Money.fmt(got)).formatted(Formatting.GREEN)
                        : Text.literal("Лимит кредита исчерпан").formatted(Formatting.GRAY);
            }
            case ACTION_REPAY_CREDIT -> {
                long paid = s.repayCredit(id, amount);
                message = paid > 0
                        ? Text.literal("Платёж по кредиту: " + Money.fmt(paid)).formatted(Formatting.GREEN)
                        : Text.literal("Нет кредита или не хватает денег").formatted(Formatting.GRAY);
            }
            case ACTION_REPAY_DEBT -> {
                long paid = s.repayDebt(id, amount);
                message = paid > 0
                        ? Text.literal("Погашено по долгу: " + Money.fmt(paid)).formatted(Formatting.GREEN)
                        : Text.literal("Нет долга или не хватает денег").formatted(Formatting.GRAY);
            }
            default -> {
                return;
            }
        }
        player.sendMessage(message, true);
        RubMod.sync(player);
    }
}
