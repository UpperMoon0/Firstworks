package com.nstut.firstworks;

import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;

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
    static final PropertyBool POWERED = PropertyBool.create("powered");

    private WorkshopBarrel(String name) {
        this(new ResourceLocation("firstworks", name));
    }

    WorkshopBarrel(ResourceLocation key) {
        super(Material.WOOD);
        setHardness(2.5F);
        setSoundType(SoundType.WOOD);
        setRegistryName(key);
        setTranslationKey(key.getNamespace() + "." + key.getPath());
        setDefaultState(blockState.getBaseState().withProperty(SEALED, false).withProperty(POWERED, false));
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

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, SEALED, POWERED); }
    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(SEALED, (meta & 1) != 0).withProperty(POWERED, (meta & 2) != 0); }
    @Override public int getMetaFromState(IBlockState state) { return (state.getValue(SEALED) ? 1 : 0) | (state.getValue(POWERED) ? 2 : 0); }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.MODEL; }
    @Override public TileEntity createNewTileEntity(World world, int meta) { return new WorkshopBarrelEntity(); }

    @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing face, float hitX, float hitY, float hitZ) {
        if (!(world.getTileEntity(pos) instanceof WorkshopBarrelEntity)) return false;
        if (!state.getValue(SEALED) && hand == EnumHand.MAIN_HAND && player.getHeldItemMainhand().isEmpty()
                && WorkshopBarrelEntity.container(player.getHeldItemOffhand())) return false;
        if (!world.isRemote) {
            WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) world.getTileEntity(pos);
            barrel.interact(player, player.getHeldItem(hand), state.getValue(SEALED),
                    sealed -> {
                        barrel.slots.lidChanged();
                        world.setBlockState(pos, state.withProperty(SEALED, sealed), 3);
                    });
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

    private static final AxisAlignedBB[] OPEN = boxes(BarrelShape.OPEN);
    private static final AxisAlignedBB[] LID = boxes(BarrelShape.LID);

    private static AxisAlignedBB[] boxes(int[][] parts) {
        AxisAlignedBB[] boxes = new AxisAlignedBB[parts.length];
        for (int i = 0; i < boxes.length; i++) {
            int[] b = parts[i];
            boxes[i] = new AxisAlignedBB(b[0] / 16D, b[1] / 16D, b[2] / 16D, b[3] / 16D, b[4] / 16D, b[5] / 16D);
        }
        return boxes;
    }

    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return new AxisAlignedBB(1 / 16D, 0, 1 / 16D, 15 / 16D, state.getValue(SEALED) ? 18 / 16D : 14 / 16D, 15 / 16D);
    }

    @Override public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos,
            AxisAlignedBB mask, java.util.List<AxisAlignedBB> result, net.minecraft.entity.Entity entity, boolean actual) {
        for (AxisAlignedBB box : OPEN) addCollisionBoxToList(pos, mask, result, box);
        if (state.getValue(SEALED)) for (AxisAlignedBB box : LID) addCollisionBoxToList(pos, mask, result, box);
    }

    @Override public RayTraceResult collisionRayTrace(IBlockState state, World world, BlockPos pos,
            net.minecraft.util.math.Vec3d start, net.minecraft.util.math.Vec3d end) {
        RayTraceResult closest = null;
        int size = OPEN.length + (state.getValue(SEALED) ? LID.length : 0);
        for (int i = 0; i < size; i++) {
            RayTraceResult hit = rayTrace(pos, start, end, i < OPEN.length ? OPEN[i] : LID[i - OPEN.length]);
            if (hit != null && (closest == null || hit.hitVec.squareDistanceTo(start) < closest.hitVec.squareDistanceTo(start)))
                closest = hit;
        }
        return closest;
    }

    @Override public void onBlockAdded(World level, BlockPos pos, IBlockState state) {
        checkPulse(state, level, pos);
    }

    @Override public void neighborChanged(IBlockState state, World level, BlockPos pos, Block block, BlockPos from) {
        checkPulse(state, level, pos);
    }

    private static void checkPulse(IBlockState state, World level, BlockPos pos) {
        if (level.isRemote) return;
        boolean powered = level.isBlockPowered(pos);
        if (powered == state.getValue(POWERED)) return;
        IBlockState updated = state.withProperty(POWERED, powered);
        if (!powered) {
            level.setBlockState(pos, updated, 3);
            return;
        }
        boolean sealed = !state.getValue(SEALED);
        level.setBlockState(pos, updated.withProperty(SEALED, sealed), 3);
        if (level.getTileEntity(pos) instanceof WorkshopBarrelEntity) {
            WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getTileEntity(pos);
            barrel.slots.lidChanged();
            barrel.inventoryChanged();
        }
        level.playSound(null, pos, sealed ? net.minecraft.init.SoundEvents.BLOCK_WOODEN_TRAPDOOR_CLOSE
                : net.minecraft.init.SoundEvents.BLOCK_WOODEN_TRAPDOOR_OPEN, net.minecraft.util.SoundCategory.BLOCKS, 0.8F, 0.9F);
    }

    // Legacy script-generated variants are keyed by the entire state string.
    @Mod.EventBusSubscriber(modid = "firstworks", value = net.minecraftforge.fml.relauncher.Side.CLIENT)
    public static final class Client {
        @SubscribeEvent public static void models(net.minecraftforge.client.event.ModelRegistryEvent event) {
            for (ResourceLocation id : ScriptWood.blocks.keySet()) {
                Block block = ForgeRegistries.BLOCKS.getValue(id);
                if (block instanceof WorkshopBarrel)
                    net.minecraftforge.client.model.ModelLoader.setCustomStateMapper(block,
                            new net.minecraft.client.renderer.block.statemap.StateMap.Builder().ignore(POWERED).build());
            }
        }
    }
}
