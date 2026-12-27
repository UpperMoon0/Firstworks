package com.nstut.firstworks;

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
    @Override public boolean hasTileEntity(BlockState state) { return true; }
    @Override public AirPipeEntity createTileEntity(BlockState state, IBlockReader world) { return new AirPipeEntity(); }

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

    private static final class Access implements Airflow.Access<BlockPos> {
        final World level;
        Access(World level) { this.level = level; }
        public BlockPos next(BlockPos pos, int side) { return pos.relative(SIDES[side]); }
        public Airflow.Tank pipe(BlockPos pos) {
            if (!level.hasChunkAt(pos) || !(level.getBlockState(pos).getBlock() instanceof TuyereBlock)) return null;
            Object pipe = level.getBlockEntity(pos);
            return pipe instanceof AirPipeEntity ? ((AirPipeEntity) pipe).air : null;
        }
        public Airflow.Tank source(BlockPos pos, BlockPos nozzle) {
            if (!level.hasChunkAt(pos)) return null;
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof HeatStation && HeatStation.kind(state) == null) || !pos.relative(state.getValue(HeatStation.FACING)).equals(nozzle)) return null;
            Object source = level.getBlockEntity(pos);
            return source instanceof HeatStationEntity ? ((HeatStationEntity) source).slots.air : null;
        }
        public Airflow.Tank sink(BlockPos pos) {
            if (!level.hasChunkAt(pos) || !furnace(level.getBlockState(pos))) return null;
            Object entity = level.getBlockEntity(pos);
            if (!(entity instanceof HeatStationEntity)) return null;
            HeatStationEntity smelter = (HeatStationEntity) entity;
            return smelter.slots.burn > 0 ? smelter.slots.air : null;
        }
        public int demand(BlockPos pos) { return ((HeatStationEntity) level.getBlockEntity(pos)).slots.airDemand(); }
    }

    public static Airflow.Grid network(World level, BlockPos start) {
        return Airflow.scan(new Access(level), start);
    }

    // A single sweep services every loaded consumer on the line. No ticking pipe entities.
    public static void supply(World level, BlockPos pos, Airflow.Tank sink) {
        long now = level.getGameTime();
        if (now % 10 != 0 || sink.amount >= PortSettings.active.smelterAirCapacity) return;
        Access access = new Access(level);
        for (Direction side : SIDES) {
            BlockPos neighbor = pos.relative(side);
            Airflow.Tank pipe = access.pipe(neighbor);
            if (pipe != null) {
                if (pipe.swept != now) Airflow.scan(access, neighbor).distribute(now, PortSettings.active.airPipeCapacity, PortSettings.active.smelterAirCapacity);
            } else {
                Airflow.Tank source = access.source(neighbor, pos);
                if (source != null && source.amount > 0) {
                    Airflow.Grid direct = new Airflow.Grid();
                    direct.sources.add(source);
                    direct.sinks.add(sink);
                    direct.distribute(now, PortSettings.active.airPipeCapacity, PortSettings.active.smelterAirCapacity);
                }
            }
        }
    }
}
