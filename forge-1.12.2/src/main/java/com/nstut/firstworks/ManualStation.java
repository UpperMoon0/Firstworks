package com.nstut.firstworks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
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
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.common.registry.GameRegistry;

@Mod.EventBusSubscriber(modid = "firstworks")
public final class ManualStation extends BlockContainer {
    static final PropertyDirection FACING = BlockHorizontal.FACING;

    private ManualStation(String name) {
        super(name.equals("brick_mold") ? Material.WOOD : Material.ROCK);
        boolean wooden = name.equals("brick_mold");
        setHardness(wooden ? 2F : 1.5F);
        setResistance(wooden ? 5F : 10F);
        if (!wooden) setHarvestLevel("pickaxe", 0);
        setSoundType(wooden ? SoundType.WOOD : SoundType.STONE);
        setRegistryName("firstworks", name);
        setTranslationKey("firstworks." + name);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Block> event) {
        for (String id : ManualData.BLOCKS) event.getRegistry().register(new ManualStation(id));
        GameRegistry.registerTileEntity(ManualStationEntity.class, new ResourceLocation("firstworks", "manual_station"));
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<net.minecraft.item.Item> event) {
        for (String id : ManualData.BLOCKS) {
            ResourceLocation key = new ResourceLocation("firstworks", id);
            event.getRegistry().register((id.equals("mortar_and_pestle") ? new HandheldMortar(ForgeRegistries.BLOCKS.getValue(key)) : new ItemBlock(ForgeRegistries.BLOCKS.getValue(key))).setRegistryName(key));
        }
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING); }
    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3)); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(FACING).getHorizontalIndex(); }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.MODEL; }
    @Override public TileEntity createNewTileEntity(World world, int meta) { return new ManualStationEntity(); }

    @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing face, float hitX, float hitY, float hitZ) {
        if (!(world.getTileEntity(pos) instanceof ManualStationEntity)) return false;
        if (!world.isRemote) {
            ManualStationEntity station = (ManualStationEntity) world.getTileEntity(pos);
            station.interact(player, player.getHeldItem(hand), name(),
                    ManualInventory.action(name(), face == EnumFacing.UP, hitX, hitZ), world.getTotalWorldTime());
        }
        return true;
    }

    @Override public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state,
            net.minecraft.entity.EntityLivingBase placer, net.minecraft.item.ItemStack stack) {
        super.onBlockPlacedBy(world, pos, state, placer, stack);
        TileEntity tile = world.getTileEntity(pos);
        if (stack.getItem() instanceof HandheldMortar && tile != null) {
            tile.getTileData().setInteger("FirstworksWear", stack.getItemDamage());
            tile.markDirty();
        }
    }

    @Override public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean harvest) {
        return harvest && name().equals("mortar_and_pestle") || super.removedByPlayer(state, world, pos, player, harvest);
    }

    @Override public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state,
            TileEntity tile, net.minecraft.item.ItemStack tool) {
        super.harvestBlock(world, player, pos, state, tile, tool);
        if (name().equals("mortar_and_pestle")) world.setBlockToAir(pos);
    }

    @Override public void getDrops(net.minecraft.util.NonNullList<net.minecraft.item.ItemStack> drops,
            net.minecraft.world.IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        super.getDrops(drops, world, pos, state, fortune);
        TileEntity tile = world.getTileEntity(pos);
        if (tile != null && name().equals("mortar_and_pestle")) {
            for (net.minecraft.item.ItemStack drop : drops) if (drop.getItem() instanceof HandheldMortar)
                drop.setItemDamage(tile.getTileData().getInteger("FirstworksWear"));
        }
    }

    @Override public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote && world.getTileEntity(pos) instanceof ManualStationEntity) {
            ManualStationEntity station = (ManualStationEntity) world.getTileEntity(pos);
            spawnAsEntity(world, pos, station.automation.drop(station.slots.input, name()));
            spawnAsEntity(world, pos, station.automation.drop(station.slots.catalyst, name()));
            spawnAsEntity(world, pos, station.automation.drop(station.slots.output, name()));
        }
        super.breakBlock(world, pos, state);
    }

    String name() { return getRegistryName().getPath(); }

    @Override public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side,
            float x, float y, float z, int meta, EntityLivingBase placer) {
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
    }

    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        switch (name()) {
            case "brick_mold": return state.getValue(FACING).getAxis() == EnumFacing.Axis.X
                    ? new AxisAlignedBB(.25, 0, .125, .75, .25, .875)
                    : new AxisAlignedBB(.125, 0, .25, .875, .25, .75);
            case "mortar_and_pestle": return new AxisAlignedBB(.1875, 0, .1875, .8125, .375, .8125);
            case "pottery_wheel": return new AxisAlignedBB(.125, 0, .125, .875, .571875, .875);
            default: return new AxisAlignedBB(.0625, 0, .0625, .9375, .75, .9375);
        }
    }
}
