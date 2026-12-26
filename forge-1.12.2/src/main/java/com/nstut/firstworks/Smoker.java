package com.nstut.firstworks;

import java.util.Random;
import net.minecraft.block.BlockFurnace;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

final class Smoker extends BlockFurnace {
    static final PropertyBool LIT = PropertyBool.create("lit");

    Smoker() {
        super(false);
        setSoundType(SoundBank.MASONRY);
        setRegistryName("firstworks", "smoker");
        setTranslationKey("firstworks.smoker");
        setCreativeTab(CreativeTabs.DECORATIONS);
        setHardness(3.5F);
        setHarvestLevel("pickaxe", 0);
        setDefaultState(getDefaultState().withProperty(LIT, false));
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING, LIT); }
    @Override public TileEntity createNewTileEntity(World world, int meta) { return new SmokerEntity(); }
    @Override public int getMetaFromState(IBlockState state) { return super.getMetaFromState(state) | (state.getValue(LIT) ? 8 : 0); }
    @Override public IBlockState getStateFromMeta(int meta) { return super.getStateFromMeta(meta & 7).withProperty(LIT, (meta & 8) != 0); }
    @Override public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) { return state.getValue(LIT) ? 13 : 0; }
    @Override public Item getItemDropped(IBlockState state, Random random, int fortune) { return Item.getItemFromBlock(this); }
    @Override public ItemStack getItem(World world, BlockPos pos, IBlockState state) { return new ItemStack(this); }
}
