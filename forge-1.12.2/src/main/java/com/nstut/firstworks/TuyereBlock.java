package com.nstut.firstworks;

import java.util.List;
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
        List<AxisAlignedBB> parts = new java.util.ArrayList<>();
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

    public static List<BlockPos> outlets(World level, BlockPos nozzle) {
        return Airflow.outlets(nozzle, (pos, index) -> pos.offset(SIDES[index]), pos -> {
            if (!level.isBlockLoaded(pos)) return Airflow.CLOSED;
            IBlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof TuyereBlock) return Airflow.PIPE;
            if (!furnace(state)) return Airflow.CLOSED;
            Object entity = level.getTileEntity(pos);
            if (!(entity instanceof HeatStationEntity)) return Airflow.CLOSED;
            HeatInventory<?> slots = ((HeatStationEntity) entity).slots;
            return slots.burn > 0 ? slots.boost : Integer.MAX_VALUE;
        });
    }
}
