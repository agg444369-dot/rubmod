package ru.rubmod.property;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Жезл зон (для оператора). Клик по блоку: точка 1, Shift+клик: точка 2.
 * Клик в воздух: окно, где вводятся название и цена дома.
 */
public class PropertyWandItem extends Item {
    public PropertyWandItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext context) {
        World world = context.getWorld();
        if (world.isClient) return ActionResult.SUCCESS;
        PlayerEntity player = context.getPlayer();
        if (player == null) return ActionResult.PASS;

        BlockPos pos = context.getBlockPos();
        String where = pos.getX() + " " + pos.getY() + " " + pos.getZ();
        if (player.isSneaking()) {
            PropertyManager.POS2.put(player.getUuid(), pos);
            player.sendMessage(Text.literal("Точка 2: " + where).formatted(Formatting.AQUA), true);
        } else {
            PropertyManager.POS1.put(player.getUuid(), pos);
            player.sendMessage(Text.literal("Точка 1: " + where).formatted(Formatting.GREEN), true);
        }
        return ActionResult.SUCCESS;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient) return TypedActionResult.success(stack);
        if (!(user instanceof ServerPlayerEntity sp)) return TypedActionResult.pass(stack);

        if (!sp.hasPermissionLevel(2)) {
            sp.sendMessage(Text.literal("Жезл зон только для оператора.").formatted(Formatting.RED), true);
            return TypedActionResult.success(stack);
        }
        BlockPos a = PropertyManager.POS1.get(sp.getUuid());
        BlockPos b = PropertyManager.POS2.get(sp.getUuid());
        if (a == null || b == null) {
            sp.sendMessage(Text.literal("Сначала выберите две точки: клик по блоку и Shift+клик по другому.")
                    .formatted(Formatting.YELLOW), true);
            return TypedActionResult.success(stack);
        }
        ServerPlayNetworking.send(sp, new ZoneMenuPayload(
                Math.abs(a.getX() - b.getX()) + 1,
                Math.abs(a.getY() - b.getY()) + 1,
                Math.abs(a.getZ() - b.getZ()) + 1));
        return TypedActionResult.success(stack);
    }
}
