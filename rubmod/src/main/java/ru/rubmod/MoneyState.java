package ru.rubmod;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateManager;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Хранит рубли и долг каждого игрока в мире (сохраняется между запусками). */
public class MoneyState extends PersistentState {
    private final Map<UUID, Long> balance = new HashMap<>();
    private final Map<UUID, Long> debt = new HashMap<>();

    private static final PersistentState.Type<MoneyState> TYPE =
            new PersistentState.Type<>(MoneyState::new, MoneyState::fromNbt, null);

    public static MoneyState get(MinecraftServer server) {
        PersistentStateManager manager = server.getOverworld().getPersistentStateManager();
        return manager.getOrCreate(TYPE, RubMod.MOD_ID + "_money");
    }

    public long getBalance(UUID id) {
        return balance.getOrDefault(id, 0L);
    }

    public long getDebt(UUID id) {
        return debt.getOrDefault(id, 0L);
    }

    public void addBalance(UUID id, long amount) {
        balance.put(id, Math.max(0, getBalance(id) + amount));
        markDirty();
    }

    public void addDebt(UUID id, long amount) {
        debt.put(id, Math.max(0, getDebt(id) + amount));
        markDirty();
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        NbtCompound b = new NbtCompound();
        balance.forEach((k, v) -> b.putLong(k.toString(), v));
        NbtCompound d = new NbtCompound();
        debt.forEach((k, v) -> d.putLong(k.toString(), v));
        nbt.put("balance", b);
        nbt.put("debt", d);
        return nbt;
    }

    public static MoneyState fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        MoneyState s = new MoneyState();
        NbtCompound b = nbt.getCompound("balance");
        for (String k : b.getKeys()) s.balance.put(UUID.fromString(k), b.getLong(k));
        NbtCompound d = nbt.getCompound("debt");
        for (String k : d.getKeys()) s.debt.put(UUID.fromString(k), d.getLong(k));
        return s;
    }
}
