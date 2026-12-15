package ru.rubmod;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** Телефон: правый клик открывает экран (экран регистрируется на клиенте). */
public class PhoneItem extends Item {
    /** Устанавливается клиентом в RubModClient. На сервере остаётся null. */
    public static Runnable CLIENT_OPEN = null;

    public PhoneItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient && CLIENT_OPEN != null) {
            CLIENT_OPEN.run();
        }
        return TypedActionResult.success(stack);
    }
}
