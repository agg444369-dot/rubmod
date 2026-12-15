package ru.rubmod.property;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Все дома и квартиры мира, а также сообщения, которые игрок увидит при входе (например, об ограблении). */
public class PropertyState extends PersistentState {
    private final List<Property> list = new ArrayList<>();
    private final Map<UUID, List<String>> notices = new HashMap<>();
    private long lastBurglaryDay = -1L;

    private static final PersistentState.Type<PropertyState> TYPE =
            new PersistentState.Type<>(PropertyState::new, PropertyState::fromNbt, null);

    public static PropertyState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "rubmod_property");
    }

    public List<Property> all() {
        return new ArrayList<>(list);
    }

    public void add(Property p) {
        list.add(p);
        markDirty();
    }

    public void remove(Property p) {
        list.remove(p);
        markDirty();
    }

    public Property findById(String id) {
        for (Property p : list) {
            if (p.id.equals(id)) return p;
        }
        return null;
    }

    /** Область, в которой находится блок, или null. */
    public Property findAt(BlockPos pos) {
        for (Property p : list) {
            if (p.contains(pos)) return p;
        }
        return null;
    }

    /** Ближайшая область в пределах m блоков от точки (для таблички у входа). */
    public Property findNear(BlockPos pos, int m) {
        Property inside = findAt(pos);
        if (inside != null) return inside;
        for (Property p : list) {
            if (p.containsExpanded(pos, m)) return p;
        }
        return null;
    }

    public void setOwner(Property p, UUID owner) {
        p.owner = owner;
        markDirty();
    }

    public void setLocked(Property p, boolean locked) {
        p.locked = locked;
        markDirty();
    }

    public long getLastBurglaryDay() {
        return lastBurglaryDay;
    }

    public void setLastBurglaryDay(long day) {
        lastBurglaryDay = day;
        markDirty();
    }

    public void addNotice(UUID id, String text) {
        notices.computeIfAbsent(id, k -> new ArrayList<>()).add(text);
        markDirty();
    }

    public List<String> takeNotices(UUID id) {
        List<String> out = notices.remove(id);
        if (out != null) markDirty();
        return out == null ? new ArrayList<>() : out;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        NbtList props = new NbtList();
        for (Property p : list) {
            props.add(p.toNbt());
        }
        nbt.put("props", props);

        NbtCompound n = new NbtCompound();
        for (Map.Entry<UUID, List<String>> e : notices.entrySet()) {
            NbtList l = new NbtList();
            for (String s : e.getValue()) {
                l.add(NbtString.of(s));
            }
            n.put(e.getKey().toString(), l);
        }
        nbt.put("notices", n);
        nbt.putLong("burglary_day", lastBurglaryDay);
        return nbt;
    }

    public static PropertyState fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        PropertyState s = new PropertyState();
        NbtList props = nbt.getList("props", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < props.size(); i++) {
            s.list.add(Property.fromNbt(props.getCompound(i)));
        }
        NbtCompound n = nbt.getCompound("notices");
        for (String k : n.getKeys()) {
            NbtList l = n.getList(k, NbtElement.STRING_TYPE);
            List<String> out = new ArrayList<>();
            for (int i = 0; i < l.size(); i++) {
                out.add(l.getString(i));
            }
            s.notices.put(UUID.fromString(k), out);
        }
        s.lastBurglaryDay = nbt.contains("burglary_day") ? nbt.getLong("burglary_day") : -1L;
        return s;
    }
}
