package com.nstut.firstworks;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

final class CharcoalPile extends Block {
    static final PropertyInteger AMOUNT = PropertyInteger.create("amount", 1, 4);

    CharcoalPile() {
        super(Material.ROCK);
        setSoundType(SoundBank.COAL);
        setRegistryName("firstworks", "charcoal_pile");
        setTranslationKey("firstworks.charcoal_pile");
        setHardness(0.5F);
        setDefaultState(blockState.getBaseState().withProperty(AMOUNT, 1));
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, AMOUNT); }
    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(AMOUNT, (meta & 3) + 1); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(AMOUNT) - 1; }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return new AxisAlignedBB(0, 0, 0, 1, state.getValue(AMOUNT) * 0.25, 1);
    }

    @Override public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return world.isSideSolid(pos.down(), EnumFacing.UP) && super.canPlaceBlockAt(world, pos);
    }

    @Override public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        if (!world.isRemote && !world.isSideSolid(pos.down(), EnumFacing.UP)) world.destroyBlock(pos, true);
    }

    @Override public void getDrops(net.minecraft.util.NonNullList<ItemStack> drops, IBlockAccess level,
            BlockPos pos, IBlockState state, int fortune) {
        drops.add(new ItemStack(Items.COAL, state.getValue(AMOUNT), 1));
    }

    @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing side, float x, float y, float z) {
        int n = state.getValue(AMOUNT);
        ItemStack stack = player.getHeldItem(hand);
        if (n == 4 || !(stack.getItem() == Items.COAL && stack.getMetadata() == 1
                || stack.getItem() == Item.getItemFromBlock(this) && !player.isSneaking())) return false;
        if (!world.isRemote && world.setBlockState(pos, state.withProperty(AMOUNT, n + 1), 3)) {
            if (!player.isCreative()) stack.shrink(1);
            world.playSound(null, pos, SoundBank.CHARCOAL,
                    net.minecraft.util.SoundCategory.BLOCKS, .8F, .8F);
        }
        return true;
    }
}
