package ru.rubmod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

/**
 * Деньги игроков. Баланс, долг (просроченная часть) и кредит (взят в банке)
 * плюс заработок за текущий и прошлый игровой день для телефона.
 */
public class MoneyState extends PersistentState {
    private final Map<UUID, Long> balance = new HashMap<>();
    private final Map<UUID, Long> debt = new HashMap<>();
    private final Map<UUID, Long> credit = new HashMap<>();
    private final Map<UUID, Long> today = new HashMap<>();
    private final Map<UUID, Long> yesterday = new HashMap<>();
    private final Map<UUID, Long> lastDay = new HashMap<>();

    private static final PersistentState.Type<MoneyState> TYPE =
            new PersistentState.Type<>(MoneyState::new, MoneyState::fromNbt, null);

    public static MoneyState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "rubmod_money");
    }

    public static long currentDay(MinecraftServer server) {
        return server.getOverworld().getTimeOfDay() / 24000L;
    }

    public long getBalance(UUID id) { return balance.getOrDefault(id, 0L); }
    public long getDebt(UUID id) { return debt.getOrDefault(id, 0L); }
    public long getCredit(UUID id) { return credit.getOrDefault(id, 0L); }

    public long getEarnedToday(UUID id, long day) {
        roll(id, day);
        return today.getOrDefault(id, 0L);
    }

    public long getEarnedYesterday(UUID id, long day) {
        roll(id, day);
        return yesterday.getOrDefault(id, 0L);
    }

    public void addBalance(UUID id, long amount) {
        balance.put(id, Math.max(0L, getBalance(id) + amount));
        markDirty();
    }

    public void addDebt(UUID id, long amount) {
        debt.put(id, Math.max(0L, getDebt(id) + amount));
        markDirty();
    }

    /** Продажа предмета кассе: деньги на баланс и в статистику дня. */
    public void recordEarning(UUID id, long amount, long day) {
        roll(id, day);
        today.merge(id, amount, Long::sum);
        addBalance(id, amount);
    }

    /** Взять кредит: деньги приходят на баланс. Возвращает выданную сумму. */
    public long takeCredit(UUID id, long amount, long limit) {
        long grant = Math.min(amount, Math.max(0L, limit - getCredit(id)));
        if (grant > 0) {
            credit.put(id, getCredit(id) + grant);
            addBalance(id, grant);
        }
        return grant;
    }

    /** Погасить кредит с баланса. Возвращает погашенную сумму. */
    public long repayCredit(UUID id, long amount) {
        long pay = Math.min(amount, Math.min(getBalance(id), getCredit(id)));
        if (pay > 0) {
            credit.put(id, getCredit(id) - pay);
            addBalance(id, -pay);
        }
        return pay;
    }

    /** Погасить долг с баланса. Возвращает погашенную сумму. */
    public long repayDebt(UUID id, long amount) {
        long pay = Math.min(amount, Math.min(getBalance(id), getDebt(id)));
        if (pay > 0) {
            addDebt(id, -pay);
            addBalance(id, -pay);
        }
        return pay;
    }

    private void roll(UUID id, long day) {
        Long last = lastDay.get(id);
        if (last == null) {
            lastDay.put(id, day);
            return;
        }
        if (last.longValue() != day) {
            long gap = day - last.longValue();
            yesterday.put(id, gap == 1L ? today.getOrDefault(id, 0L) : 0L);
            today.put(id, 0L);
            lastDay.put(id, day);
            markDirty();
        }
    }

    private static void write(NbtCompound nbt, String key, Map<UUID, Long> map) {
        NbtCompound c = new NbtCompound();
        map.forEach((k, v) -> c.putLong(k.toString(), v));
        nbt.put(key, c);
    }

    private static void read(NbtCompound nbt, String key, Map<UUID, Long> map) {
        NbtCompound c = nbt.getCompound(key);
        for (String k : c.getKeys()) {
            map.put(UUID.fromString(k), c.getLong(k));
        }
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        write(nbt, "balance", balance);
        write(nbt, "debt", debt);
        write(nbt, "credit", credit);
        write(nbt, "today", today);
        write(nbt, "yesterday", yesterday);
        write(nbt, "last_day", lastDay);
        return nbt;
    }

    public static MoneyState fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        MoneyState s = new MoneyState();
        read(nbt, "balance", s.balance);
        read(nbt, "debt", s.debt);
        read(nbt, "credit", s.credit);
        read(nbt, "today", s.today);
        read(nbt, "yesterday", s.yesterday);
        read(nbt, "last_day", s.lastDay);
        return s;
    }
}
