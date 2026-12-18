package com.nstut.firstworks;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

final class Campfire extends BlockContainer {
    static final PropertyBool LIT = PropertyBool.create("lit");
    private static final AxisAlignedBB SHAPE = new AxisAlignedBB(0, 0, 0, 1, 7.0 / 16, 1);

    Campfire() {
        super(Material.WOOD);
        setRegistryName("firstworks", "campfire");
        setTranslationKey("firstworks.campfire");
        setHardness(2);
        setSoundType(net.minecraft.block.SoundType.WOOD);
        setDefaultState(blockState.getBaseState().withProperty(LIT, true));
    }

    @Override public TileEntity createNewTileEntity(World world, int meta) { return new CampfireEntity(); }
    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, LIT); }
    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(LIT, meta == 0); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(LIT) ? 0 : 1; }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.MODEL; }
    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return SHAPE; }
    @Override public int getLightValue(IBlockState state, IBlockAccess level, BlockPos pos) { return state.getValue(LIT) ? 15 : 0; }
    @Override public Item getItemDropped(IBlockState state, Random random, int fortune) { return Items.COAL; }
    @Override public int damageDropped(IBlockState state) { return 1; }
    @Override public int quantityDropped(Random random) { return 2; }

    @Override public void onEntityCollision(World world, BlockPos pos, IBlockState state, Entity entity) {
        if (state.getValue(LIT) && entity instanceof EntityLivingBase) entity.attackEntityFrom(DamageSource.IN_FIRE, 1);
    }

    @Override public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
        if (!state.getValue(LIT)) return;
        for (EnumParticleTypes particle : new EnumParticleTypes[]{EnumParticleTypes.FLAME, EnumParticleTypes.SMOKE_LARGE})
            world.spawnParticle(particle, pos.getX() + 0.25 + random.nextDouble() / 2, pos.getY() + 0.45,
                    pos.getZ() + 0.25 + random.nextDouble() / 2, 0, 0.05, 0);
    }

    @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing side, float x, float y, float z) {
        ItemStack held = player.getHeldItem(hand);
        if (held.isEmpty() || !(world.getTileEntity(pos) instanceof CampfireEntity)) return false;
        boolean lit = state.getValue(LIT);
        boolean light = held.getItem() instanceof net.minecraft.item.ItemFlintAndSteel || held.getItem() == Items.FIRE_CHARGE;
        if (!lit && light || lit && held.getItem() instanceof net.minecraft.item.ItemSpade) {
            if (!world.isRemote && world.setBlockState(pos, state.withProperty(LIT, !lit), 3) && !player.isCreative()) {
                if (held.getItem() == Items.FIRE_CHARGE) held.shrink(1);
                else held.damageItem(1, player);
            }
            return true;
        }
        if (CampfireData.duration(WorkshopItems.INSTANCE.id(held)) <= 0) return false;
        return world.isRemote || ((CampfireEntity) world.getTileEntity(pos)).insert(held, player.isCreative());
    }

    @Override public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote && world.getTileEntity(pos) instanceof CampfireEntity) {
            for (ItemStack stack : ((CampfireEntity) world.getTileEntity(pos)).slots) spawnAsEntity(world, pos, stack);
        }
        super.breakBlock(world, pos, state);
    }
}
