package com.nstut.firstworks;

import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.state.BooleanProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.IWorld;
import net.minecraft.world.World;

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

    @Override protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(LINKS);
    }

    @Override public BlockState getStateForPlacement(BlockItemUseContext context) {
        BlockState state = defaultBlockState();
        for (Direction side : SIDES) {
            BlockState neighbor = context.getLevel().getBlockState(context.getClickedPos().relative(side));
            state = state.setValue(LINKS[side.ordinal()], connects(neighbor, side));
        }
        return state;
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            IWorld level, BlockPos pos, BlockPos other) {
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
            SHAPES[mask] = VoxelShapes.or(SHAPES[mask ^ bit], arms[Integer.numberOfTrailingZeros(bit)]);
        }
    }

    @Override public VoxelShape getShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
        int mask = 0;
        for (Direction side : SIDES) if (state.getValue(LINKS[side.ordinal()])) mask |= 1 << side.ordinal();
        return SHAPES[mask];
    }

    private static boolean furnace(BlockState state) {
        return state.getBlock() instanceof HeatStation
                && HeatStation.kind(state) == HeatInventory.Station.CRUCIBLE_FURNACE;
    }

    private static boolean connects(BlockState state, Direction side) {
        return state.getBlock() instanceof TuyereBlock || furnace(state)
                || state.getBlock() instanceof HeatStation && HeatStation.kind(state) == null
                && state.getValue(HeatStation.FACING) == side.getOpposite();
    }

    public static List<BlockPos> outlets(World level, BlockPos nozzle) {
        return Airflow.outlets(nozzle, (pos, index) -> pos.relative(SIDES[index]), pos -> {
            if (!level.hasChunkAt(pos)) return Airflow.CLOSED;
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof TuyereBlock) return Airflow.PIPE;
            if (!furnace(state)) return Airflow.CLOSED;
            Object entity = level.getBlockEntity(pos);
            if (!(entity instanceof HeatStationEntity)) return Airflow.CLOSED;
            HeatInventory<?> slots = ((HeatStationEntity) entity).slots;
            return slots.burn > 0 ? slots.boost : Integer.MAX_VALUE;
        });
    }
}
