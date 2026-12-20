package com.nstut.firstworks;

import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBlock;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.common.registry.GameRegistry;

@Mod.EventBusSubscriber(modid = "firstworks")
public final class WorkshopBarrel extends BlockContainer {
    static final PropertyBool SEALED = PropertyBool.create("sealed");

    private WorkshopBarrel(String name) {
        this(new ResourceLocation("firstworks", name));
    }

    WorkshopBarrel(ResourceLocation key) {
        super(Material.WOOD);
        setHardness(2.5F);
        setSoundType(SoundType.WOOD);
        setRegistryName(key);
        setTranslationKey(key.getNamespace() + "." + key.getPath());
        setDefaultState(blockState.getBaseState().withProperty(SEALED, false));
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Block> event) {
        for (String id : BarrelData.BLOCKS) event.getRegistry().register(new WorkshopBarrel(id));
        GameRegistry.registerTileEntity(WorkshopBarrelEntity.class, new ResourceLocation("firstworks", "barrel"));
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<net.minecraft.item.Item> event) {
        for (String id : BarrelData.BLOCKS) {
            ResourceLocation key = new ResourceLocation("firstworks", id);
            event.getRegistry().register(new ItemBlock(ForgeRegistries.BLOCKS.getValue(key)).setRegistryName(key));
        }
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, SEALED); }
    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(SEALED, (meta & 1) != 0); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(SEALED) ? 1 : 0; }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.MODEL; }
    @Override public TileEntity createNewTileEntity(World world, int meta) { return new WorkshopBarrelEntity(); }

    @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing face, float hitX, float hitY, float hitZ) {
        if (!(world.getTileEntity(pos) instanceof WorkshopBarrelEntity)) return false;
        if (!state.getValue(SEALED) && hand == EnumHand.MAIN_HAND && player.getHeldItemMainhand().isEmpty()
                && (player.getHeldItemOffhand().getItem() == Items.WATER_BUCKET
                || player.getHeldItemOffhand().getItem() == Items.BUCKET
                || Tannin.isBucket(player.getHeldItemOffhand())
                || WorkshopItems.INSTANCE.waterBottle(player.getHeldItemOffhand())
                || player.getHeldItemOffhand().getItem() instanceof ClayBucket)) return false;
        if (!world.isRemote) {
            WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) world.getTileEntity(pos);
            barrel.interact(player, player.getHeldItem(hand), state.getValue(SEALED),
                    sealed -> world.setBlockState(pos, state.withProperty(SEALED, sealed), 3));
        }
        return true;
    }

    @Override public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote && world.getTileEntity(pos) instanceof WorkshopBarrelEntity) {
            WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) world.getTileEntity(pos);
            spawnAsEntity(world, pos, barrel.slots.input);
            spawnAsEntity(world, pos, barrel.slots.output);
        }
        super.breakBlock(world, pos, state);
    }

    @Override public void fillWithRain(World world, BlockPos pos) {
        if (!world.isRemote && !world.getBlockState(pos).getValue(SEALED)
                && world.getTileEntity(pos) instanceof WorkshopBarrelEntity) {
            WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) world.getTileEntity(pos);
            if (barrel.slots.process.rain()) barrel.inventoryChanged();
        }
    }
}
