package ru.rubmod.property;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** Табличка недвижимости у входа: правый клик открывает меню дома с ценой и кнопками. */
public class RealtySignBlock extends HorizontalFacingBlock {
    public static final MapCodec<RealtySignBlock> CODEC = createCodec(RealtySignBlock::new);
    private static final VoxelShape SHAPE = Block.createCuboidShape(1, 0, 6, 15, 16, 10);
    /** Насколько далеко от таблички (в блоках) ищем дом, к которому она относится. */
    private static final int SEARCH_RADIUS = 6;

    public RealtySignBlock(Settings settings) {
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
        return SHAPE;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        ServerPlayerEntity sp = (ServerPlayerEntity) player;
        MinecraftServer server = world.getServer();
        if (server == null) return ActionResult.SUCCESS;

        Property prop = PropertyState.get(server).findNear(pos, SEARCH_RADIUS);
        if (prop == null) {
            sp.sendMessage(Text.literal("К этой табличке не привязан дом.").formatted(Formatting.GRAY), true);
            return ActionResult.SUCCESS;
        }
        PropertyManager.openMenu(sp, prop);
        return ActionResult.SUCCESS;
    }
}
