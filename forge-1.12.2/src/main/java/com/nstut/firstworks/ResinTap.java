package com.nstut.firstworks;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import static com.nstut.firstworks.ResinScar.FACING;

public final class ResinTap extends Block {
    private static final PropertyInteger FILL = PropertyInteger.create("fill", 0, ResinCycle.DRY);

    // Four directions and ten cup states exceed the four bits of legacy block metadata.
    public static final class Cup extends TileEntity {
        int fill;

        void set(int value) {
            fill = value;
            markDirty();
            IBlockState state = world.getBlockState(pos);
            world.notifyBlockUpdate(pos, state, state, 2);
        }

        @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
            super.writeToNBT(tag);
            tag.setInteger("Fill", fill);
            return tag;
        }
        @Override public void readFromNBT(NBTTagCompound tag) {
            super.readFromNBT(tag);
            fill = Math.max(0, Math.min(ResinCycle.DRY, tag.getInteger("Fill")));
        }
        @Override public NBTTagCompound getUpdateTag() { return writeToNBT(new NBTTagCompound()); }
        @Override public SPacketUpdateTileEntity getUpdatePacket() {
            return new SPacketUpdateTileEntity(pos, 0, getUpdateTag());
        }
        @Override public void onDataPacket(NetworkManager manager, SPacketUpdateTileEntity packet) {
            readFromNBT(packet.getNbtCompound());
            world.markBlockRangeForRenderUpdate(pos, pos);
        }
    }

    ResinTap() {
        super(Material.CIRCUITS);
        setRegistryName("firstworks", "resin_tap");
        setTranslationKey("firstworks.resin_tap");
        setHardness(.5F);
        setSoundType(SoundBank.STICKY);
        setTickRandomly(true);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH).withProperty(FILL, 0));
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, FILL); }
    @Override public boolean hasTileEntity(IBlockState state) { return true; }
    @Override public TileEntity createTileEntity(World world, IBlockState state) { return new Cup(); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(FACING).getHorizontalIndex(); }
    @Override public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3));
    }
    @Override public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof Cup ? state.withProperty(FILL, ((Cup) tile).fill) : state;
    }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public BlockRenderLayer getRenderLayer() { return BlockRenderLayer.CUTOUT; }
    @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return NULL_AABB; }
    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        switch (state.getValue(FACING)) {
            case EAST: return new AxisAlignedBB(.375, .0625, .1875, 1, .9375, .8125);
            case SOUTH: return new AxisAlignedBB(.1875, .0625, .375, .8125, .9375, 1);
            case WEST: return new AxisAlignedBB(0, .0625, .1875, .625, .9375, .8125);
            default: return new AxisAlignedBB(.1875, .0625, 0, .8125, .9375, .625);
        }
    }

    @Override public ItemStack getItem(World world, BlockPos pos, IBlockState state) { return new ItemStack(ResinScar.TAP); }
    @Override public Item getItemDropped(IBlockState state, Random random, int fortune) { return ResinScar.TAP; }
    @Override public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity tile = world.getTileEntity(pos);
        if (!world.isRemote && tile instanceof Cup) {
            int amount = ResinCycle.amount(((Cup) tile).fill);
            if (amount > 0) spawnAsEntity(world, pos, resin(amount));
        }
        super.breakBlock(world, pos, state);
    }
    @Override public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        if (!world.isRemote && !ResinScar.tree(world.getBlockState(pos.offset(state.getValue(FACING)))))
            world.destroyBlock(pos, true);
    }
    @Override public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (!ResinScar.living(world, pos.offset(state.getValue(FACING)))) {
            world.destroyBlock(pos, true);
            return;
        }
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof Cup && ((Cup) tile).fill < ResinCycle.CAPACITY && random.nextInt(ResinCycle.GROWTH_DENOMINATOR) == 0) {
            Cup cup = (Cup) tile;
            cup.set(cup.fill + 1);
            world.playSound(null, pos, SoundBank.RESIN_DRIP, SoundCategory.BLOCKS, .38F, .9F + random.nextFloat() * .2F);
        }
    }

    private static ItemStack resin(int amount) {
        ItemStack stack = WorkshopItems.INSTANCE.create("firstworks:resin");
        stack.setCount(amount);
        return stack;
    }

    static boolean interact(PlayerInteractEvent.RightClickBlock event) {
        World world = event.getWorld();
        EntityPlayer player = event.getEntityPlayer();
        BlockPos pos = event.getPos();
        IBlockState state = world.getBlockState(pos);
        ItemStack held = event.getItemStack();
        boolean tap = held.getItem() == ResinScar.TAP;
        boolean installed = state.getBlock() instanceof ResinTap;
        boolean mount = tap && state.getBlock() instanceof ResinScar;
        if (!installed && !mount && !(tap && ResinScar.tree(state))) return false;
        if (player.isSpectator() || !world.isBlockModifiable(player, pos) || event.getFace() == null
                || !player.canPlayerEdit(pos, event.getFace(), held)) return true;
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.SUCCESS);
        if (world.isRemote) return true;
        if (!installed && !mount) {
            player.sendStatusMessage(new TextComponentTranslation("hint.firstworks.resin.cut"), true);
            return true;
        }
        BlockPos log = pos.offset(state.getValue(FACING));
        if (mount) {
            if (ResinScar.living(world, log) && world.setBlockState(pos, Firstworks.COLLECTOR.getDefaultState()
                    .withProperty(FACING, state.getValue(FACING)), 3)) {
                if (!player.isCreative()) held.shrink(1);
                if (state.getValue(ResinScar.AGE) == ResinCycle.SCAR_STAGES) ((Cup) world.getTileEntity(pos)).set(1);
                world.playSound(null, pos, SoundBank.TAP_MOUNT, SoundCategory.BLOCKS, .8F, 1F);
            }
        } else if (player.isSneaking()) {
            world.destroyBlock(pos, true);
        } else if (world.getTileEntity(pos) instanceof Cup) {
            Cup cup = (Cup) world.getTileEntity(pos);
            if (cup.fill == ResinCycle.DRY) {
                if (!tap && (WorkshopItems.INSTANCE.knife(held) || WorkshopItems.tagged(held, "resin_tapping_tools"))
                        && ResinScar.living(world, log)) {
                    cup.set(0);
                    if (!player.isCreative()) held.damageItem(1, player);
                    world.playSound(null, pos, SoundBank.BARK, SoundCategory.BLOCKS, .6F, 1F);
                } else player.sendStatusMessage(new TextComponentTranslation("hint.firstworks.resin.refresh"), true);
            } else if (cup.fill > 0) {
                ItemStack stack = resin(cup.fill);
                cup.set(ResinCycle.afterHarvest(cup.fill, world.rand.nextInt(ResinCycle.CAPACITY)));
                // Creative insertion discards overflow when no slots are free.
                if (!(player.isCreative() && player.inventory.getFirstEmptyStack() < 0)) player.inventory.addItemStackToInventory(stack);
                if (!stack.isEmpty()) player.dropItem(stack, false);
                world.playSound(null, pos, SoundBank.RESIN, SoundCategory.BLOCKS, .6F, 1F);
            }
        }
        return true;
    }
}
