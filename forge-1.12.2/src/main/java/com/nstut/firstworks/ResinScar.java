package com.nstut.firstworks;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockHorizontal;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = "firstworks")
public final class ResinScar extends Block {
    static final PropertyDirection FACING = BlockHorizontal.FACING;
    static final PropertyInteger AGE = PropertyInteger.create("age", 0, ResinCycle.SCAR_STAGES);
    static final Item TAP = new Item().setMaxStackSize(16);

    ResinScar() {
        super(Material.CIRCUITS);
        setRegistryName("firstworks", "resin_scar");
        setTranslationKey("firstworks.resin_scar");
        setHardness(0);
        setSoundType(SoundBank.STICKY);
        setTickRandomly(true);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(AGE, 0));
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, AGE); }
    @Override public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex() | state.getValue(AGE) << 2;
    }
    @Override public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3)).withProperty(AGE, meta >> 2 & 3);
    }

    static boolean tree(IBlockState state) {
        if (state.getBlock() == Blocks.LOG) {
            BlockPlanks.EnumType wood = state.getValue(BlockOldLog.VARIANT);
            return wood == BlockPlanks.EnumType.SPRUCE || wood == BlockPlanks.EnumType.JUNGLE;
        }
        if (!(state.getBlock() instanceof BarkHarvest)) return false;
        String path = state.getBlock().getRegistryName().getPath();
        return path.equals("stripped_jungle_log") || path.equals("stripped_spruce_log");
    }

    static boolean living(World world, BlockPos origin) {
        return ResinSupport.living(origin, EnumFacing.values(), BlockPos::offset,
                pos -> world.isBlockLoaded(pos) && tree(world.getBlockState(pos)), pos -> {
                    if (!world.isBlockLoaded(pos)) return false;
                    IBlockState leaf = world.getBlockState(pos);
                    return leaf.getBlock() instanceof BlockLeaves && leaf.getValue(BlockLeaves.DECAYABLE);
                });
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void tapTree(PlayerInteractEvent.RightClickBlock event) {
        if (event.getUseBlock() == Event.Result.DENY || event.getUseItem() == Event.Result.DENY) return;
        if (ResinTap.interact(event) || !PortSettings.active.enableResinScarring) return;
        ItemStack held = event.getItemStack();
        if (!WorkshopItems.tagged(held, "resin_tapping_tools") && !WorkshopItems.INSTANCE.knife(held)) return;
        EnumFacing face = event.getFace();
        World world = event.getWorld();
        if (face == null || face.getAxis() == EnumFacing.Axis.Y || !living(world, event.getPos())) return;
        BlockPos pos = event.getPos().offset(face);
        EntityPlayer player = event.getEntityPlayer();
        if (!world.getBlockState(pos).getBlock().isReplaceable(world, pos)
                || !world.isBlockModifiable(player, pos) || !player.canPlayerEdit(pos, face, held)) return;
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.SUCCESS);
        if (!world.isRemote && world.setBlockState(pos, Firstworks.SCAR.getDefaultState()
                .withProperty(FACING, face.getOpposite()), 2)) {
            // This version predates the axe-strip and honey-block sound events.
            world.playSound(null, pos, SoundBank.BARK,
                    net.minecraft.util.SoundCategory.BLOCKS, .55F, 1.25F);
            held.damageItem(1, player);
        }
    }

    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public BlockRenderLayer getRenderLayer() { return BlockRenderLayer.CUTOUT; }
    @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return NULL_AABB; }
    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        switch (state.getValue(FACING)) {
            case EAST: return new AxisAlignedBB(.90625, .1875, .25, 1, .8125, .75);
            case SOUTH: return new AxisAlignedBB(.25, .1875, .90625, .75, .8125, 1);
            case WEST: return new AxisAlignedBB(0, .1875, .25, .09375, .8125, .75);
            default: return new AxisAlignedBB(.25, .1875, 0, .75, .8125, .09375);
        }
    }

    @Override public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        if (!world.isRemote && !tree(world.getBlockState(pos.offset(state.getValue(FACING))))) world.setBlockToAir(pos);
    }

    @Override public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (!living(world, pos.offset(state.getValue(FACING)))) world.setBlockToAir(pos);
        else if (state.getValue(AGE) < ResinCycle.SCAR_STAGES && random.nextInt(ResinCycle.GROWTH_DENOMINATOR) == 0)
            world.setBlockState(pos, state.withProperty(AGE, state.getValue(AGE) + 1), 2);
    }

    @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing side, float x, float y, float z) {
        if (state.getValue(AGE) < ResinCycle.SCAR_STAGES || hand != EnumHand.MAIN_HAND) return false;
        if (!world.isRemote) {
            if (!living(world, pos.offset(state.getValue(FACING)))) world.setBlockToAir(pos);
            else {
                spawnAsEntity(world, pos, WorkshopItems.INSTANCE.create("firstworks:resin"));
                world.setBlockState(pos, state.withProperty(AGE, 0), 2);
                world.playSound(null, pos, SoundBank.RESIN,
                        net.minecraft.util.SoundCategory.BLOCKS, .55F, 1.2F);
            }
        }
        return true;
    }
}
