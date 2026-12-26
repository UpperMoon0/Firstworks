package com.nstut.firstworks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockHorizontal;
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
public final class HeatStation extends BlockContainer {
    @Override public void randomDisplayTick(IBlockState state, World level, BlockPos pos, java.util.Random random) {
        Object entity = level.getTileEntity(pos);
        if (!(entity instanceof HeatStationEntity)) return;
        StationCue.ambient(((HeatStationEntity) entity).display, random::nextInt, random::nextDouble,
                (type, height, vx, vy, vz) -> level.spawnParticle(
                        type == StationCue.Particle.SMOKE ? net.minecraft.util.EnumParticleTypes.SMOKE_NORMAL
                                : type == StationCue.Particle.FLAME ? net.minecraft.util.EnumParticleTypes.FLAME
                                : net.minecraft.util.EnumParticleTypes.LAVA,
                        pos.getX() + .5, pos.getY() + height, pos.getZ() + .5, vx, vy, vz));
    }

    static final String[] NAMES = {"kiln", "crucible_furnace", "stone_anvil", "bellows"};
    private final HeatInventory.Station station;

    static HeatInventory.Station kind(IBlockState state) {
        return ((HeatStation) state.getBlock()).station;
    }

    private static HeatInventory.Station station(String name) {
        return name.equals("bellows") ? null : HeatInventory.Station.valueOf(name.toUpperCase(java.util.Locale.ROOT));
    }

    static final PropertyDirection FACING = BlockHorizontal.FACING;
    static final PropertyInteger LIGHT = PropertyInteger.create("heat_light", 0, 3);

    private HeatStation(String name) {
        super(name.equals("bellows") ? Material.WOOD : Material.ROCK);
        station = station(name);
        setHardness(station == HeatInventory.Station.STONE_ANVIL ? 1.5F : 2);
        setSoundType(station == null ? SoundBank.TIMBER : SoundBank.MASONRY);
        setRegistryName("firstworks", name);
        setTranslationKey("firstworks." + name);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(LIGHT, 0));
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Block> event) {
        for (String id : NAMES) event.getRegistry().register(new HeatStation(id));
        GameRegistry.registerTileEntity(CastingEntity.class, new ResourceLocation("firstworks", "casting"));
        GameRegistry.registerTileEntity(HeatStationEntity.class, new ResourceLocation("firstworks", "thermal_station"));
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<net.minecraft.item.Item> event) {
        for (String id : NAMES) {
            ResourceLocation key = new ResourceLocation("firstworks", id);
            event.getRegistry().register(new ItemBlock(ForgeRegistries.BLOCKS.getValue(key)).setRegistryName(key));
        }
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, LIGHT); }
    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3)).withProperty(LIGHT, meta >> 2 & 3); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(FACING).getHorizontalIndex() | (state.getValue(LIGHT) << 2); }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.MODEL; }
    @Override public TileEntity createNewTileEntity(World world, int meta) { return new HeatStationEntity(); }

    @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing face, float hitX, float hitY, float hitZ) {
        if (station == HeatInventory.Station.CRUCIBLE_FURNACE && CastingBlock.placing(player.getHeldItemMainhand())) return false;
        if (!(world.getTileEntity(pos) instanceof HeatStationEntity)) return false;
        if (!world.isRemote) {
            if (hand != EnumHand.MAIN_HAND || player.isSpectator()) return true;
            if (station == null) {
                BlockPos target = pos.offset(state.getValue(FACING));
                for (BlockPos outlet : TuyereBlock.outlets(world, target)) {
                    if (((HeatStationEntity) world.getTileEntity(outlet)).blow(player)) {
                        ((HeatStationEntity) world.getTileEntity(pos)).press();
                        break;
                    }
                }
            } else {
                String action = face == EnumFacing.UP
                        ? HeatInventory.action(state.getValue(FACING).toString(), hitX, hitY, hitZ) : "none";
                ((HeatStationEntity) world.getTileEntity(pos)).interact(player, station, action);
            }
        }
        return true;
    }

    @Override public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote && world.getTileEntity(pos) instanceof HeatStationEntity) {
            HeatStationEntity stationEntity = (HeatStationEntity) world.getTileEntity(pos);
            spawnAsEntity(world, pos, stationEntity.automation.drop(stationEntity.slots.input, station));
            spawnAsEntity(world, pos, stationEntity.automation.drop(stationEntity.slots.output, station));
            spawnAsEntity(world, pos, stationEntity.automation.drop(stationEntity.slots.mold, station));
            spawnAsEntity(world, pos, stationEntity.automation.drop(stationEntity.slots.fuel, station));
        }
        super.breakBlock(world, pos, state);
    }

    @Override public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side,
            float x, float y, float z, int meta, EntityLivingBase placer) {
        return getDefaultState().withProperty(FACING, station == null ? placer.getHorizontalFacing() : placer.getHorizontalFacing().getOpposite());
    }

    @Override public int getLightValue(IBlockState state, IBlockAccess level, BlockPos pos) {
        return state.getValue(LIGHT) * 4;
    }

    private AxisAlignedBB[] boxes(IBlockState state) {
        if (station == HeatInventory.Station.CRUCIBLE_FURNACE) return new AxisAlignedBB[]{new AxisAlignedBB(.0625, 0, .0625, .9375, 1, .9375)};
        return PARTS[station == null ? 3 : station.ordinal()][turns(state)];
    }

    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        AxisAlignedBB[] boxes = boxes(state);
        AxisAlignedBB bounds = boxes[0];
        for (AxisAlignedBB box : boxes) bounds = bounds.union(box);
        return bounds;
    }

    @Override public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos,
            AxisAlignedBB mask, java.util.List<AxisAlignedBB> result, net.minecraft.entity.Entity entity, boolean actual) {
        for (AxisAlignedBB box : boxes(state)) addCollisionBoxToList(pos, mask, result, box);
    }

    @Override public RayTraceResult collisionRayTrace(IBlockState state, World world, BlockPos pos,
            net.minecraft.util.math.Vec3d start, net.minecraft.util.math.Vec3d end) {
        RayTraceResult closest = null;
        for (AxisAlignedBB box : boxes(state)) {
            RayTraceResult hit = rayTrace(pos, start, end, box);
            if (hit != null && (closest == null || hit.hitVec.squareDistanceTo(start) < closest.hitVec.squareDistanceTo(start)))
                closest = hit;
        }
        return closest;
    }

    private static final AxisAlignedBB[][][] PARTS = new AxisAlignedBB[4][4][];
    static {
        for (int i = 0; i < 4; i++) {
            PARTS[0][i] = new AxisAlignedBB[] {
                    rotate(i, 1.0, 0.0, 1.0, 15.0, 2.0, 15.0),
                    rotate(i, 1.0, 2.0, 1.0, 4.0, 11.0, 15.0),
                    rotate(i, 12.0, 2.0, 1.0, 15.0, 11.0, 15.0),
                    rotate(i, 4.0, 2.0, 12.0, 12.0, 11.0, 15.0),
                    rotate(i, 4.0, 2.0, 1.0, 12.0, 3.0, 12.0),
                    rotate(i, 1.0, 11.0, 1.0, 6.0, 13.0, 15.0),
                    rotate(i, 10.0, 11.0, 1.0, 15.0, 13.0, 15.0),
                    rotate(i, 6.0, 11.0, 1.0, 10.0, 13.0, 6.0),
                    rotate(i, 6.0, 11.0, 10.0, 10.0, 13.0, 15.0),
                    rotate(i, 5.0, 13.0, 5.0, 6.0, 15.0, 11.0),
                    rotate(i, 10.0, 13.0, 5.0, 11.0, 15.0, 11.0),
                    rotate(i, 6.0, 13.0, 5.0, 10.0, 15.0, 6.0),
                    rotate(i, 6.0, 13.0, 10.0, 10.0, 15.0, 11.0),
                    rotate(i, 4.75, 15.0, 4.75, 6.0, 16.0, 11.25),
                    rotate(i, 10.0, 15.0, 4.75, 11.25, 16.0, 11.25),
                    rotate(i, 6.0, 15.0, 4.75, 10.0, 16.0, 6.0),
                    rotate(i, 6.0, 15.0, 10.0, 10.0, 16.0, 11.25),
                    rotate(i, 4.0, 3.0, 3.0, 4.5, 10.9, 12.0),
                    rotate(i, 11.5, 3.0, 3.0, 12.0, 10.9, 12.0),
                    rotate(i, 4.5, 3.0, 11.5, 11.5, 10.9, 12.0),
                    rotate(i, 4.5, 3.0, 3.0, 11.5, 3.3, 11.5),
                    rotate(i, 4.5, 4.4, 2.0, 11.5, 5.0, 10.5),
                    rotate(i, 4.0, 3.0, 1.0, 4.5, 11.0, 3.0),
                    rotate(i, 11.5, 3.0, 1.0, 12.0, 11.0, 3.0),
                    rotate(i, 4.5, 10.4, 1.4, 11.5, 11.0, 3.0)};
            PARTS[1][i] = new AxisAlignedBB[] {
                    rotate(i, 1.0, 0.0, 1.0, 15.0, 2.0, 15.0),
                    rotate(i, 1.0, 2.0, 1.0, 4.2, 11.5, 15.0),
                    rotate(i, 11.8, 2.0, 1.0, 15.0, 11.5, 15.0),
                    rotate(i, 4.2, 2.0, 11.5, 11.8, 11.5, 15.0),
                    rotate(i, 4.2, 2.0, 1.0, 11.8, 5.2, 4.2),
                    rotate(i, 4.5, 8.5, 3.5, 11.5, 9.5, 10.5),
                    rotate(i, 4.5, 9.5, 3.5, 5.5, 12.5, 10.5),
                    rotate(i, 10.5, 9.5, 3.5, 11.5, 12.5, 10.5),
                    rotate(i, 5.5, 9.5, 3.5, 10.5, 12.5, 4.5),
                    rotate(i, 5.5, 9.5, 9.5, 10.5, 12.5, 10.5),
                    rotate(i, 6.0, 2.8, -0.3, 10.0, 5.7, 1.0)};
            PARTS[2][i] = new AxisAlignedBB[] {
                    rotate(i, 2, 0, 2, 14, 2.5, 14),
                    rotate(i, 3, 2.5, 3, 13, 4.2, 13),
                    rotate(i, 5, 4.2, 5, 11, 7.2, 11),
                    rotate(i, 3, 7.2, 3, 13, 9.4, 13),
                    rotate(i, 2, 9.4, 3, 14, 10.6, 13),
                    rotate(i, 5, 8, 1.5, 11, 9.7, 4),
                    rotate(i, 6, 8.3, 0.5, 10, 9.7, 1.5),
                    rotate(i, 6, 3.4, 1.7, 10, 5.2, 4.7)};
            PARTS[3][i] = new AxisAlignedBB[] {
                    rotate(i, 1.5, 0.0, 2.5, 14.5, 3.45, 14.0),
                    rotate(i, 2.3, 3.0, 3.6, 13.7, 6.9, 12.4),
                    rotate(i, 2.0, 6.5, 3.0, 14.0, 9.7, 14.6),
                    rotate(i, 7.0, 1.35, 0.0, 9.0, 3.2, 4.2)};
        }
    }

    private static AxisAlignedBB rotate(int turns, double x, double y, double z, double x2, double y2, double z2) {
        if (turns == 0) return new AxisAlignedBB(x / 16, y / 16, z / 16, x2 / 16, y2 / 16, z2 / 16);
        return rotate(turns - 1, 16 - z2, y, x, 16 - z, y2, x2);
    }

    private int turns(IBlockState state) {
        switch (state.getValue(FACING)) {
            case EAST: return 1;
            case SOUTH: return 2;
            case WEST: return 3;
            default: return 0;
        }
    }
}
