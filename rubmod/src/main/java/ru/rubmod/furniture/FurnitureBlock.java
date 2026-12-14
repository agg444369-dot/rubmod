package ru.rubmod.furniture;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** Предмет мебели: смотрит в сторону игрока, а если seatY > 0, на нём можно сидеть. */
public class FurnitureBlock extends HorizontalFacingBlock {
    public static final MapCodec<FurnitureBlock> CODEC =
            createCodec(s -> new FurnitureBlock(s, VoxelShapes.fullCube(), 0));

    private final VoxelShape shape;
    /** Высота сиденья над низом блока (в блоках). 0 = сидеть нельзя. */
    private final double seatY;

    public FurnitureBlock(Settings settings, VoxelShape shape, double seatY) {
        super(settings);
        this.shape = shape;
        this.seatY = seatY;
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
        return shape;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (seatY <= 0) return ActionResult.PASS;
        if (world.isClient) return ActionResult.SUCCESS;
        Seats.sit((ServerPlayerEntity) player, pos, state.get(FACING), seatY);
        return ActionResult.SUCCESS;
    }
}
