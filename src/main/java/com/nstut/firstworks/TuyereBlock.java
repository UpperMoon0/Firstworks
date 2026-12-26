package com.nstut.firstworks;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.LevelAccessor;
import com.mojang.serialization.MapCodec;
import com.nstut.firstworks.content.BellowsBlock;
import com.nstut.firstworks.content.workshop.WorkshopBlock;
import com.nstut.firstworks.content.workshop.WorkshopBlockEntity;
import com.nstut.firstworks.content.workshop.WorkshopRecipe;

public final class TuyereBlock extends Block {
    private static final Direction[] SIDES = Direction.values();
    private static final BooleanProperty[] LINKS = new BooleanProperty[6];
    static {
        for (Direction side : SIDES) LINKS[side.ordinal()] = BooleanProperty.create(side.getSerializedName());
    }

    public TuyereBlock(Properties properties) {
        super(properties.strength(.8F).sound(SoundBank.MASONRY).noOcclusion());
        BlockState state = stateDefinition.any();
        for (BooleanProperty link : LINKS) state = state.setValue(link, false);
        registerDefaultState(state);
    }

    private static final MapCodec<TuyereBlock> CODEC = simpleCodec(TuyereBlock::new);
    @Override protected MapCodec<? extends Block> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LINKS);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction side : SIDES) {
            BlockState neighbor = context.getLevel().getBlockState(context.getClickedPos().relative(side));
            state = state.setValue(LINKS[side.ordinal()], connects(neighbor, side));
        }
        return state;
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos other) {
        return state.setValue(LINKS[side.ordinal()], connects(neighbor, side));
    }

    private static final VoxelShape[] SHAPES = new VoxelShape[64];
    static {
        VoxelShape[] arms = {
            box(5, 0, 5, 11, 2, 11), box(5, 8, 5, 11, 16, 11),
            box(5, 2, 0, 11, 8, 5), box(5, 2, 11, 11, 8, 16),
            box(0, 2, 5, 5, 8, 11), box(11, 2, 5, 16, 8, 11)
        };
        SHAPES[0] = box(5, 0, 5, 11, 8, 11);
        for (int mask = 1; mask < 64; mask++) {
            int bit = Integer.lowestOneBit(mask);
            SHAPES[mask] = Shapes.or(SHAPES[mask ^ bit], arms[Integer.numberOfTrailingZeros(bit)]);
        }
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (Direction side : SIDES) if (state.getValue(LINKS[side.ordinal()])) mask |= 1 << side.ordinal();
        return SHAPES[mask];
    }

    private static boolean furnace(BlockState state) {
        return state.getBlock() instanceof WorkshopBlock
                && WorkshopRecipe.CRUCIBLE_FURNACE.equals(((WorkshopBlock) state.getBlock()).station());
    }

    private static boolean connects(BlockState state, Direction side) {
        return state.getBlock() instanceof TuyereBlock || furnace(state)
                || state.getBlock() instanceof BellowsBlock
                && state.getValue(BellowsBlock.FACING) == side.getOpposite();
    }

    public static List<BlockPos> outlets(Level level, BlockPos nozzle) {
        return Airflow.outlets(nozzle, (pos, index) -> pos.relative(SIDES[index]), pos -> {
            if (!level.hasChunkAt(pos)) return Airflow.CLOSED;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof TuyereBlock) return Airflow.PIPE;
            if (!furnace(state)) return Airflow.CLOSED;
            Object entity = level.getBlockEntity(pos);
            if (!(entity instanceof WorkshopBlockEntity)) return Airflow.CLOSED;
            WorkshopBlockEntity furnace = (WorkshopBlockEntity) entity;
            return furnace.isHot() ? furnace.getStokeTicks() : Integer.MAX_VALUE;
        });
    }
}
