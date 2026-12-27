package com.nstut.firstworks;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

public final class TuyereBlock extends Block {
    @Override public boolean hasTileEntity(IBlockState state) { return true; }
    @Override public AirPipeEntity createTileEntity(World world, IBlockState state) { return new AirPipeEntity(); }

    private static final EnumFacing[] SIDES = EnumFacing.values();
    private static final PropertyBool[] LINKS = new PropertyBool[6];
    static {
        for (EnumFacing side : SIDES) LINKS[side.ordinal()] = PropertyBool.create(side.getName());
    }

    TuyereBlock() {
        super(Material.ROCK);
        setSoundType(SoundBank.MASONRY);
        setHardness(.8F);
        setHarvestLevel("pickaxe", 0);
        setRegistryName("firstworks", "tuyere");
        setTranslationKey("firstworks.tuyere");
        IBlockState state = blockState.getBaseState();
        for (PropertyBool link : LINKS) state = state.withProperty(link, false);
        setDefaultState(state);
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, LINKS); }
    @Override public int getMetaFromState(IBlockState state) { return 0; }
    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState(); }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }

    @Override public IBlockState getActualState(IBlockState state, IBlockAccess level, BlockPos pos) {
        for (EnumFacing side : SIDES) {
            state = state.withProperty(LINKS[side.ordinal()], connects(level.getBlockState(pos.offset(side)), side));
        }
        return state;
    }

    private static final AxisAlignedBB CORE = new AxisAlignedBB(.3125, 0, .3125, .6875, .5, .6875);
    private static final AxisAlignedBB[] ARMS = {
        CORE, new AxisAlignedBB(.3125, .5, .3125, .6875, 1, .6875),
        new AxisAlignedBB(.3125, .125, 0, .6875, .5, .3125),
        new AxisAlignedBB(.3125, .125, .6875, .6875, .5, 1),
        new AxisAlignedBB(0, .125, .3125, .3125, .5, .6875),
        new AxisAlignedBB(.6875, .125, .3125, 1, .5, .6875)
    };

    private static AxisAlignedBB[] boxes(IBlockState state) {
        java.util.List<AxisAlignedBB> parts = new java.util.ArrayList<>();
        parts.add(CORE);
        for (int i = 1; i < 6; i++) if (state.getValue(LINKS[i])) parts.add(ARMS[i]);
        return parts.toArray(new AxisAlignedBB[0]);
    }

    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        AxisAlignedBB[] boxes = boxes(getActualState(state, world, pos));
        AxisAlignedBB bounds = boxes[0];
        for (AxisAlignedBB box : boxes) bounds = bounds.union(box);
        return bounds;
    }

    @Override public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos,
            AxisAlignedBB mask, java.util.List<AxisAlignedBB> result, net.minecraft.entity.Entity entity, boolean actual) {
        for (AxisAlignedBB box : boxes(getActualState(state, world, pos))) addCollisionBoxToList(pos, mask, result, box);
    }

    @Override public RayTraceResult collisionRayTrace(IBlockState state, World world, BlockPos pos,
            net.minecraft.util.math.Vec3d start, net.minecraft.util.math.Vec3d end) {
        RayTraceResult closest = null;
        for (AxisAlignedBB box : boxes(getActualState(state, world, pos))) {
            RayTraceResult hit = rayTrace(pos, start, end, box);
            if (hit != null && (closest == null || hit.hitVec.squareDistanceTo(start) < closest.hitVec.squareDistanceTo(start)))
                closest = hit;
        }
        return closest;
    }

    private static boolean furnace(IBlockState state) {
        return state.getBlock() instanceof HeatStation
                && HeatStation.kind(state) == HeatInventory.Station.CRUCIBLE_FURNACE;
    }

    private static boolean connects(IBlockState state, EnumFacing side) {
        return state.getBlock() instanceof TuyereBlock || furnace(state)
                || state.getBlock() instanceof HeatStation && HeatStation.kind(state) == null
                && state.getValue(HeatStation.FACING) == side.getOpposite();
    }

    private static final class Access implements Airflow.Access<BlockPos> {
        final World level;
        Access(World level) { this.level = level; }
        public BlockPos next(BlockPos pos, int side) { return pos.offset(SIDES[side]); }
        public Airflow.Tank pipe(BlockPos pos) {
            if (!level.isBlockLoaded(pos) || !(level.getBlockState(pos).getBlock() instanceof TuyereBlock)) return null;
            Object pipe = level.getTileEntity(pos);
            return pipe instanceof AirPipeEntity ? ((AirPipeEntity) pipe).air : null;
        }
        public Airflow.Tank source(BlockPos pos, BlockPos nozzle) {
            if (!level.isBlockLoaded(pos)) return null;
            IBlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof HeatStation && HeatStation.kind(state) == null) || !pos.offset(state.getValue(HeatStation.FACING)).equals(nozzle)) return null;
            Object source = level.getTileEntity(pos);
            return source instanceof HeatStationEntity ? ((HeatStationEntity) source).slots.air : null;
        }
        public Airflow.Tank sink(BlockPos pos) {
            if (!level.isBlockLoaded(pos) || !furnace(level.getBlockState(pos))) return null;
            Object entity = level.getTileEntity(pos);
            if (!(entity instanceof HeatStationEntity)) return null;
            HeatStationEntity smelter = (HeatStationEntity) entity;
            return smelter.slots.burn > 0 ? smelter.slots.air : null;
        }
        public int demand(BlockPos pos) { return ((HeatStationEntity) level.getTileEntity(pos)).slots.airDemand(); }
    }

    public static Airflow.Grid network(World level, BlockPos start) {
        return Airflow.scan(new Access(level), start);
    }

    // A single sweep services every loaded consumer on the line. No ticking pipe entities.
    public static void supply(World level, BlockPos pos, Airflow.Tank sink) {
        long now = level.getTotalWorldTime();
        if (now % 10 != 0 || sink.amount >= PortSettings.active.smelterAirCapacity) return;
        Access access = new Access(level);
        for (EnumFacing side : SIDES) {
            BlockPos neighbor = pos.offset(side);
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
