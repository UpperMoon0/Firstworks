package com.nstut.firstworks;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

final class StandingTorch extends Block {
    private static final AxisAlignedBB OUTLINE = new AxisAlignedBB(.375, 0, .375, .625, 1.625, .625);
    private static final AxisAlignedBB BASE = new AxisAlignedBB(.375, 0, .375, .625, 1, .625);

    StandingTorch() {
        super(Material.CIRCUITS);
        setRegistryName("firstworks", "standing_torch");
        setTranslationKey("firstworks.standing_torch");
        setLightLevel(14F / 15F);
        setHardness(0);
        setSoundType(SoundType.WOOD);
    }

    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public BlockRenderLayer getRenderLayer() { return BlockRenderLayer.CUTOUT; }
    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return OUTLINE; }
    @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) { return BASE; }

    @Override public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return world.getBlockState(pos.down()).getBlock().canPlaceTorchOnTop(world.getBlockState(pos.down()), world, pos.down());
    }

    @Override public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        if (!world.isRemote && !canPlaceBlockAt(world, pos)) world.destroyBlock(pos, true);
    }

    @Override public void randomDisplayTick(IBlockState state, World level, BlockPos pos, Random random) {
        double x = pos.getX() + .5, y = pos.getY() + 1.625, z = pos.getZ() + .5;
        level.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z, 0, 0, 0);
        level.spawnParticle(EnumParticleTypes.FLAME, x, y, z, 0, 0, 0);
    }
}
