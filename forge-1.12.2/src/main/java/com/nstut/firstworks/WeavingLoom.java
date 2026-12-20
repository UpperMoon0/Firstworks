package com.nstut.firstworks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.common.registry.GameRegistry;

@Mod.EventBusSubscriber(modid = "firstworks")
public final class WeavingLoom extends BlockContainer {
    static final PropertyDirection FACING = BlockHorizontal.FACING;
    static final PropertyInteger SHUTTLE = PropertyInteger.create("shuttle", 0, 3);

    private WeavingLoom(String name) {
        this(new ResourceLocation("firstworks", name));
    }

    WeavingLoom(ResourceLocation key) {
        super(Material.WOOD);
        setHardness(2.5F);
        setSoundType(SoundType.WOOD);
        setRegistryName(key);
        setTranslationKey(key.getNamespace() + "." + key.getPath());
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(SHUTTLE, 0));
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Block> event) {
        for (String id : LoomData.BLOCKS) event.getRegistry().register(new WeavingLoom(id));
        GameRegistry.registerTileEntity(WeavingLoomEntity.class, new ResourceLocation("firstworks", "loom"));
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<net.minecraft.item.Item> event) {
        for (String id : LoomData.BLOCKS) {
            ResourceLocation key = new ResourceLocation("firstworks", id);
            event.getRegistry().register(new ItemBlock(ForgeRegistries.BLOCKS.getValue(key)).setRegistryName(key));
        }
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, SHUTTLE); }
    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3)).withProperty(SHUTTLE, meta >> 2 & 3); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(FACING).getHorizontalIndex() | (state.getValue(SHUTTLE) << 2); }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.MODEL; }
    @Override public TileEntity createNewTileEntity(World world, int meta) { return new WeavingLoomEntity(); }

    @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing face, float hitX, float hitY, float hitZ) {
        if (!(world.getTileEntity(pos) instanceof WeavingLoomEntity)) return false;
        if (!world.isRemote) {
            WeavingLoomEntity loom = (WeavingLoomEntity) world.getTileEntity(pos);
            loom.transfer(player, player.getHeldItem(hand));
            updateShuttle(world, pos, state, loom);
        }
        return true;
    }

    @Override public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote && world.getTileEntity(pos) instanceof WeavingLoomEntity) {
            WeavingLoomEntity loom = (WeavingLoomEntity) world.getTileEntity(pos);
            spawnAsEntity(world, pos, loom.slots.input);
            spawnAsEntity(world, pos, loom.slots.output);
        }
        super.breakBlock(world, pos, state);
    }

    @Override public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side,
            float x, float y, float z, int meta, EntityLivingBase placer) {
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
    }

    private static final AxisAlignedBB[][] FRAMES = new AxisAlignedBB[4][];
    static {
        for (int t = 0; t < 4; t++) {
            double[][] boxes = LoomShape.frame(t);
            FRAMES[t] = new AxisAlignedBB[boxes.length];
            for (int i = 0; i < boxes.length; i++) FRAMES[t][i] = bounds(boxes[i]);
        }
    }

    private static AxisAlignedBB bounds(double[] b) {
        return new AxisAlignedBB(b[0] / 16, b[1] / 16, b[2] / 16, b[3] / 16, b[4] / 16, b[5] / 16);
    }

    private int turns(IBlockState state) {
        switch (state.getValue(FACING)) {
            case EAST: return 1;
            case SOUTH: return 2;
            case WEST: return 3;
            default: return 0;
        }
    }

    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return bounds((turns(state) & 1) == 0 ? new double[]{.5, 0, 2, 15.5, 16, 14}
                : new double[]{2, 0, .5, 14, 16, 15.5});
    }

    @Override public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos,
            AxisAlignedBB mask, java.util.List<AxisAlignedBB> result, net.minecraft.entity.Entity entity, boolean actual) {
        for (AxisAlignedBB box : FRAMES[turns(state)]) addCollisionBoxToList(pos, mask, result, box);
    }

    @Override public RayTraceResult collisionRayTrace(IBlockState state, World world, BlockPos pos,
            net.minecraft.util.math.Vec3d start, net.minecraft.util.math.Vec3d end) {
        int turns = turns(state);
        RayTraceResult closest = null;
        TileEntity entity = world.getTileEntity(pos);
        if (entity instanceof WeavingLoomEntity) {
            WeavingLoomEntity loom = (WeavingLoomEntity) entity;
            double[] grip = LoomShape.grip(turns, loom.slots, loom.display);
            if (grip != null) closest = rayTrace(pos, start, end, bounds(grip));
        }
        for (AxisAlignedBB box : FRAMES[turns]) {
            RayTraceResult hit = rayTrace(pos, start, end, box);
            if (hit != null && (closest == null || hit.hitVec.squareDistanceTo(start) < closest.hitVec.squareDistanceTo(start)))
                closest = hit;
        }
        return closest;
    }

    static LoomAim track(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        net.minecraft.util.math.Vec3d eye = player.getPositionEyes(1);
        net.minecraft.util.math.Vec3d look = player.getLookVec();
        LoomAim aim = LoomAim.intersect(state.getValue(FACING).toString(), eye.x - pos.getX(),
                eye.y - pos.getY(), eye.z - pos.getZ(), look.x, look.y, look.z, player.getEntityAttribute(EntityPlayer.REACH_DISTANCE).getAttributeValue());
        if (aim == null) return null;
        RayTraceResult ray = player.rayTrace(aim.distance, 1);
        if (ray != null && ray.typeOfHit == RayTraceResult.Type.BLOCK && !pos.equals(ray.getBlockPos())) return null;
        return aim;
    }

    static void sample(World world, BlockPos pos, IBlockState state, EntityPlayer player, WeavingLoomEntity loom, boolean assisted) {
        LoomAim aim = track(world, pos, state, player);
        if (aim == null) {
            loom.slots.release(player.getUniqueID());
            return;
        }
        if (loom.slots.gripping(player.getUniqueID())) {
            // Retain an existing grip through the open frame. A new grip still needs a shuttle hit.
            loom.guide(player, world.getTotalWorldTime(), Math.max(0, Math.min(1, aim.across)),
                    Math.min(1, aim.height), LoomAim.DEPTH, assisted);
            updateShuttle(world, pos, state, loom);
            return;
        }
        RayTraceResult ray = player.rayTrace(player.getEntityAttribute(EntityPlayer.REACH_DISTANCE).getAttributeValue(), 1);
        if (ray == null || ray.typeOfHit != RayTraceResult.Type.BLOCK || !pos.equals(ray.getBlockPos())) return;
        double x = ray.hitVec.x - pos.getX();
        double y = ray.hitVec.y - pos.getY();
        double z = ray.hitVec.z - pos.getZ();
        EnumFacing facing = state.getValue(FACING);
        double across = facing == EnumFacing.EAST ? z : facing == EnumFacing.WEST ? 1 - z
                : facing == EnumFacing.SOUTH ? 1 - x : x;
        double depth = facing == EnumFacing.EAST ? 1 - x : facing == EnumFacing.WEST ? x
                : facing == EnumFacing.SOUTH ? 1 - z : z;
        loom.guide(player, world.getTotalWorldTime(), across, y, depth, assisted);
        updateShuttle(world, pos, state, loom);
    }

    private static void updateShuttle(World world, BlockPos pos, IBlockState state, WeavingLoomEntity loom) {
        int step = Math.round(loom.slots.shuttle * 3);
        if (step != state.getValue(SHUTTLE)) world.setBlockState(pos, state.withProperty(SHUTTLE, step), 3);
    }
}
