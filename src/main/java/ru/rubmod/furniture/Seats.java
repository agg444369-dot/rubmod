package ru.rubmod.furniture;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;

/** Посадка игрока: невидимая «подставка», на которой он едет, пока не встанет (Shift). */
public final class Seats {
    private static final String TAG = "rubfurn_seat";
    private static final List<ArmorStandEntity> SEATS = new ArrayList<>();

    private Seats() {}

    public static void init() {
        // Убираем подставку, когда игрок слез
        ServerTickEvents.END_SERVER_TICK.register(server -> SEATS.removeIf(s -> {
            if (s.isRemoved()) return true;
            if (s.getPassengerList().isEmpty()) {
                s.discard();
                return true;
            }
            return false;
        }));
        // Чистим забытые подставки (если игрок вышел из игры, сидя)
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof ArmorStandEntity stand
                    && stand.getCommandTags().contains(TAG)
                    && !SEATS.contains(stand)) {
                world.getServer().execute(stand::discard);
            }
        });
    }

    public static void sit(ServerPlayerEntity player, BlockPos pos, Direction facing, double seatY) {
        if (player.hasVehicle()) return;
        ServerWorld world = player.getServerWorld();
        double x = pos.getX() + 0.5;
        double y = pos.getY() + seatY;
        double z = pos.getZ() + 0.5;

        // Место занято?
        for (ArmorStandEntity s : SEATS) {
            if (!s.isRemoved() && s.squaredDistanceTo(x, y, z) < 0.5) return;
        }

        ArmorStandEntity stand = EntityType.ARMOR_STAND.create(world);
        if (stand == null) return;
        stand.refreshPositionAndAngles(x, y, z, facing.asRotation(), 0);
        stand.setNoGravity(true);
        stand.setInvisible(true);
        stand.addCommandTag(TAG);
        NbtCompound tag = new NbtCompound();
        stand.writeNbt(tag);
        tag.putBoolean("Marker", true);
        stand.readNbt(tag);

        world.spawnEntity(stand);
        SEATS.add(stand);
        player.startRiding(stand, true);
    }
}
