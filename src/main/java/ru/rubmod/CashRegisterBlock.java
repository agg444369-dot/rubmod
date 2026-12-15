package ru.rubmod;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

public class CashRegisterBlock extends HorizontalFacingBlock {
    public static final MapCodec<CashRegisterBlock> CODEC = createCodec(CashRegisterBlock::new);

    // Формы для NORTH, EAST, SOUTH, WEST (модель смотрит лицом на север)
    private static final VoxelShape[] SHAPES = new VoxelShape[4];

    static {
        for (int k = 0; k < 4; k++) {
            SHAPES[k] = VoxelShapes.union(
                    box(1, 0, 2, 15, 7, 14, k),
                    box(2, 7, 9, 14, 16, 13, k));
        }
    }

    /** Поворот коробки на k * 90 градусов по часовой стрелке (вид сверху). */
    private static VoxelShape box(double x1, double y1, double z1, double x2, double y2, double z2, int k) {
        for (int i = 0; i < k; i++) {
            double nx1 = 16 - z2;
            double nx2 = 16 - z1;
            double nz1 = x1;
            double nz2 = x2;
            x1 = nx1;
            x2 = nx2;
            z1 = nz1;
            z2 = nz2;
        }
        return Block.createCuboidShape(x1, y1, z1, x2, y2, z2);
    }

    public CashRegisterBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalFacingBlock> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        switch (state.get(FACING)) {
            case EAST:
                return SHAPES[1];
            case SOUTH:
                return SHAPES[2];
            case WEST:
                return SHAPES[3];
            default:
                return SHAPES[0];
        }
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) {
            return ActionResult.SUCCESS;
        }
        ItemStack stack = player.getMainHandStack();
        Integer price = RubMod.PRICES.get(stack.getItem());
        if (price == null) {
            player.sendMessage(Text.translatable("message.rubmod.no_price").formatted(Formatting.GRAY), true);
            return ActionResult.SUCCESS;
        }
        int count = stack.getCount();
        long total = (long) price * (long) count;
        stack.decrement(count);
        MoneyState.get(world.getServer()).recordEarning(
                player.getUuid(), total, MoneyState.currentDay(world.getServer()));
        RubMod.sync((ServerPlayerEntity) player);
        player.sendMessage(Text.literal("+" + Money.fmt(total)).formatted(Formatting.GREEN), true);
        return ActionResult.SUCCESS;
    }
}
