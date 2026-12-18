package com.nstut.firstworks;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.SoundType;
import net.minecraft.block.TorchBlock;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;

final class StandingTorch extends TorchBlock {
    private static final VoxelShape OUTLINE = Block.box(6, 0, 6, 10, 26, 10);
    private static final VoxelShape COLLISION = Block.box(6, 0, 6, 10, 16, 10);

    StandingTorch(Properties props) {
        super(props.instabreak().lightLevel(state -> 14).sound(SoundType.WOOD), ParticleTypes.FLAME);
    }

    @Override public VoxelShape getShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
        return OUTLINE;
    }

    @Override public VoxelShape getCollisionShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
        return COLLISION;
    }

    @Override public void animateTick(BlockState state, World level, BlockPos pos, Random random) {
        double x = pos.getX() + .5, y = pos.getY() + 1.625, z = pos.getZ() + .5;
        level.addParticle(ParticleTypes.SMOKE, x, y, z, 0, 0, 0);
        level.addParticle(ParticleTypes.FLAME, x, y, z, 0, 0, 0);
    }
}
