package ru.rubmod.property;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;

import java.util.UUID;

/** Дом или квартира: прямоугольная область мира с ценой и владельцем. */
public final class Property {
    public final String id;
    public String name;
    public final int x1, y1, z1, x2, y2, z2; // от минимума до максимума включительно
    public long price;
    public UUID owner;      // null = свободна
    public boolean locked;  // закрыта на замок

    public Property(String id, String name, int x1, int y1, int z1, int x2, int y2, int z2, long price) {
        this.id = id;
        this.name = name;
        this.x1 = x1;
        this.y1 = y1;
        this.z1 = z1;
        this.x2 = x2;
        this.y2 = y2;
        this.z2 = z2;
        this.price = price;
    }

    public static Property of(String name, long price, BlockPos a, BlockPos b) {
        return new Property(UUID.randomUUID().toString(), name,
                Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()),
                price);
    }

    public boolean contains(BlockPos p) {
        return p.getX() >= x1 && p.getX() <= x2
                && p.getY() >= y1 && p.getY() <= y2
                && p.getZ() >= z1 && p.getZ() <= z2;
    }

    /** Попадает ли точка в область, расширенную на m блоков во все стороны. */
    public boolean containsExpanded(BlockPos p, int m) {
        return p.getX() >= x1 - m && p.getX() <= x2 + m
                && p.getY() >= y1 - m && p.getY() <= y2 + m
                && p.getZ() >= z1 - m && p.getZ() <= z2 + m;
    }

    public boolean isOwnedBy(UUID id) {
        return owner != null && owner.equals(id);
    }

    public NbtCompound toNbt() {
        NbtCompound n = new NbtCompound();
        n.putString("id", id);
        n.putString("name", name);
        n.putInt("x1", x1);
        n.putInt("y1", y1);
        n.putInt("z1", z1);
        n.putInt("x2", x2);
        n.putInt("y2", y2);
        n.putInt("z2", z2);
        n.putLong("price", price);
        if (owner != null) n.putString("owner", owner.toString());
        n.putBoolean("locked", locked);
        return n;
    }

    public static Property fromNbt(NbtCompound n) {
        Property p = new Property(n.getString("id"), n.getString("name"),
                n.getInt("x1"), n.getInt("y1"), n.getInt("z1"),
                n.getInt("x2"), n.getInt("y2"), n.getInt("z2"),
                n.getLong("price"));
        if (n.contains("owner")) p.owner = UUID.fromString(n.getString("owner"));
        p.locked = n.getBoolean("locked");
        return p;
    }
}
