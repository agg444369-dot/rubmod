package ru.rubmod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.PersistentState;

/**
 * Деньги игроков: баланс, долг (просроченная часть), кредит (взят в банке),
 * заработок за день и платёжный цикл кредита.
 */
public class MoneyState extends PersistentState {
    private final Map<UUID, Long> balance = new HashMap<>();
    private final Map<UUID, Long> debt = new HashMap<>();
    private final Map<UUID, Long> credit = new HashMap<>();
    private final Map<UUID, Long> today = new HashMap<>();
    private final Map<UUID, Long> yesterday = new HashMap<>();
    private final Map<UUID, Long> lastDay = new HashMap<>();

    // платёжный цикл кредита
    private final Map<UUID, Long> cycleStart = new HashMap<>();
    private final Map<UUID, Long> cycleMin = new HashMap<>();
    private final Map<UUID, Long> cyclePaid = new HashMap<>();
    private final Map<UUID, Long> overdue = new HashMap<>();
    private long bankDay = -1L;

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

    public long getBankDay() { return bankDay; }

    public void setBankDay(long day) {
        bankDay = day;
        markDirty();
    }

    /** Сколько ещё нужно внести до конца платёжного периода, чтобы не было просрочки. */
    public long getMinDue(UUID id) {
        if (getCredit(id) <= 0) return 0L;
        return Math.max(0L, cycleMin.getOrDefault(id, 0L) - cyclePaid.getOrDefault(id, 0L));
    }

    public int getDaysLeft(UUID id, long day) {
        if (getCredit(id) <= 0) return 0;
        long start = cycleStart.getOrDefault(id, day);
        return (int) Math.max(0L, Bank.CYCLE_DAYS - (day - start));
    }

    public int getOverdueDays(UUID id) {
        return (int) Math.min(Integer.MAX_VALUE, overdue.getOrDefault(id, 0L));
    }

    public List<UUID> knownPlayers() {
        Set<UUID> all = new HashSet<>(credit.keySet());
        all.addAll(debt.keySet());
        return new ArrayList<>(all);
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
    public long takeCredit(UUID id, long amount, long limit, long day) {
        long before = getCredit(id);
        long grant = Math.min(amount, Math.max(0L, limit - before));
        if (grant > 0) {
            credit.put(id, before + grant);
            addBalance(id, grant);
            if (before == 0L || !cycleStart.containsKey(id)) {
                cycleStart.put(id, day);
                cyclePaid.put(id, 0L);
                cycleMin.put(id, Bank.minPayment(before + grant));
            } else {
                cycleMin.put(id, cycleMin.getOrDefault(id, 0L) + Bank.minPayment(grant));
            }
            markDirty();
        }
        return grant;
    }

    /** Погасить кредит с баланса. Возвращает погашенную сумму. */
    public long repayCredit(UUID id, long amount) {
        long pay = Math.min(amount, Math.min(getBalance(id), getCredit(id)));
        if (pay > 0) {
            credit.put(id, getCredit(id) - pay);
            addBalance(id, -pay);
            cyclePaid.merge(id, pay, Long::sum);
            if (getCredit(id) == 0L) {
                cycleStart.remove(id);
                cycleMin.remove(id);
                cyclePaid.remove(id);
            }
            markDirty();
        }
        return pay;
    }

    /** Погасить долг с баланса. Возвращает погашенную сумму. */
    public long repayDebt(UUID id, long amount) {
        long pay = Math.min(amount, Math.min(getBalance(id), getDebt(id)));
        if (pay > 0) {
            addDebt(id, -pay);
            addBalance(id, -pay);
            if (getDebt(id) == 0L) {
                overdue.put(id, 0L);
            }
            markDirty();
        }
        return pay;
    }

    /**
     * Один игровой день: проценты, конец платёжного периода, просрочка, коллекторы.
     * Возвращает сообщения для игрока.
     */
    public List<Text> dailyStep(UUID id, long day) {
        List<Text> out = new ArrayList<>();

        long cr = getCredit(id);
        if (cr > 0) {
            if (!cycleStart.containsKey(id)) {
                cycleStart.put(id, day);
                cycleMin.put(id, Bank.minPayment(cr));
                cyclePaid.put(id, 0L);
            }
            credit.put(id, cr + Bank.percent(cr, Bank.CREDIT_DAILY_PERCENT));

            long dueIn = Bank.CYCLE_DAYS - (day - cycleStart.get(id));
            long min = cycleMin.getOrDefault(id, 0L);
            long paid = cyclePaid.getOrDefault(id, 0L);

            if (dueIn <= 0) {
                long unpaid = Math.max(0L, min - paid);
                if (unpaid > 0) {
                    long moved = Math.min(unpaid, getCredit(id));
                    credit.put(id, getCredit(id) - moved);
                    long penalty = Bank.percent(moved, Bank.PENALTY_PERCENT);
                    debt.put(id, getDebt(id) + moved + penalty);
                    out.add(Text.literal("Платёж по кредиту просрочен: " + Money.fmt(moved)
                            + " перешло в долг, штраф " + Money.fmt(penalty)).formatted(Formatting.RED));
                } else if (min > 0) {
                    out.add(Text.literal("Платёж по кредиту за период внесён.").formatted(Formatting.GREEN));
                }
                cycleStart.put(id, day);
                cyclePaid.put(id, 0L);
                long left = getCredit(id);
                cycleMin.put(id, left > 0 ? Bank.minPayment(left) : 0L);
            } else if ((dueIn == 2 || dueIn == 1) && min > paid) {
                out.add(Text.literal("Через " + dueIn + " дн. минимальный платёж по кредиту: "
                        + Money.fmt(min - paid)).formatted(Formatting.YELLOW));
            }
        }

        long db = getDebt(id);
        if (db > 0) {
            db += Bank.percent(db, Bank.DEBT_DAILY_PERCENT);
            debt.put(id, db);
            long od = overdue.getOrDefault(id, 0L) + 1L;
            overdue.put(id, od);

            if (od == 3) {
                out.add(Text.literal("Банк напоминает о долге: " + Money.fmt(db)).formatted(Formatting.GOLD));
            } else if (od == 5) {
                out.add(Text.literal("Звонок из банка: погасите долг, иначе придут коллекторы.")
                        .formatted(Formatting.RED));
            } else if (od == 7) {
                out.add(Text.literal("Дело передано коллекторам!").formatted(Formatting.DARK_RED));
            }
            if (od >= 7) {
                long bal = getBalance(id);
                if (bal > 0) {
                    long seize = Math.min(bal, Math.max(1L, bal / 20L)); // 5% баланса
                    addBalance(id, -seize);
                    out.add(Text.literal("Коллекторы забрали " + Money.fmt(seize)).formatted(Formatting.RED));
                } else {
                    out.add(Text.literal("Коллекторы приходили, но брать нечего.").formatted(Formatting.GRAY));
                }
            }
        } else {
            overdue.put(id, 0L);
        }

        markDirty();
        return out;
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
        write(nbt, "cycle_start", cycleStart);
        write(nbt, "cycle_min", cycleMin);
        write(nbt, "cycle_paid", cyclePaid);
        write(nbt, "overdue", overdue);
        nbt.putLong("bank_day", bankDay);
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
        read(nbt, "cycle_start", s.cycleStart);
        read(nbt, "cycle_min", s.cycleMin);
        read(nbt, "cycle_paid", s.cyclePaid);
        read(nbt, "overdue", s.overdue);
        s.bankDay = nbt.contains("bank_day") ? nbt.getLong("bank_day") : -1L;
        return s;
    }
}
