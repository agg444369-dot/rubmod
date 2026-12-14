package ru.rubmod;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Касса: ПКМ с товаром в руке продаёт всю стопку по прайсу. */
public class CashRegisterBlock extends Block {
    public CashRegisterBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;

        ItemStack stack = player.getMainHandStack();
        Integer price = RubMod.PRICES.get(stack.getItem());
        if (price == null) {
            player.sendMessage(Text.translatable("message.rubmod.no_price").formatted(Formatting.GRAY), true);
            return ActionResult.SUCCESS;
        }

        int count = stack.getCount();
        long total = (long) price * count;
        stack.decrement(count);

        MoneyState.get(world.getServer()).addBalance(player.getUuid(), total);
        RubMod.sync((ServerPlayerEntity) player);
        player.sendMessage(Text.literal("+" + total + " ₽").formatted(Formatting.GREEN), true);
        return ActionResult.SUCCESS;
    }
}
