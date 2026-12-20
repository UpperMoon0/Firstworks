package com.nstut.firstworks;

import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.*;

public class LegacyHarvestTest {
    @BeforeClass public static void bootstrap() {
        Bootstrap.register();
    }

    @Test public void onlyGrassAndFernProduceFibre() {
        for (BlockTallGrass.EnumType type : BlockTallGrass.EnumType.values()) {
            IBlockState state = Blocks.TALLGRASS.getDefaultState().withProperty(BlockTallGrass.TYPE, type);
            assertEquals(type == BlockTallGrass.EnumType.DEAD_BUSH ? 0 : 1,
                    Firstworks.fibreCount(state, mock(IBlockAccess.class), BlockPos.ORIGIN));
        }
        assertEquals(0, Firstworks.fibreCount(Blocks.DIRT.getDefaultState(), mock(IBlockAccess.class), BlockPos.ORIGIN));
    }

    @Test public void upperHalfUsesLowerVariantAndExcludesFlowers() {
        for (BlockDoublePlant.EnumPlantType type : BlockDoublePlant.EnumPlantType.values()) {
            IBlockAccess world = mock(IBlockAccess.class);
            IBlockState lower = Blocks.DOUBLE_PLANT.getDefaultState().withProperty(BlockDoublePlant.VARIANT, type);
            when(world.getBlockState(BlockPos.ORIGIN)).thenReturn(lower);
            IBlockState upper = Blocks.DOUBLE_PLANT.getDefaultState()
                    .withProperty(BlockDoublePlant.HALF, BlockDoublePlant.EnumBlockHalf.UPPER);
            int expected = type == BlockDoublePlant.EnumPlantType.GRASS || type == BlockDoublePlant.EnumPlantType.FERN ? 2 : 0;
            assertEquals(expected, Firstworks.fibreCount(lower, world, BlockPos.ORIGIN));
            assertEquals(expected, Firstworks.fibreCount(upper, world, BlockPos.ORIGIN.up()));
        }
    }

    @Test public void ochreUsesOnlyCorrectMetadata() {
        assertTrue(Ochre.source(Blocks.CLAY.getDefaultState()));
        assertTrue(Ochre.source(Blocks.HARDENED_CLAY.getDefaultState()));
        assertTrue(Ochre.source(Blocks.DIRT.getStateFromMeta(1)));
        assertTrue(Ochre.source(Blocks.SAND.getStateFromMeta(1)));
        assertFalse(Ochre.source(Blocks.DIRT.getDefaultState()));
        assertFalse(Ochre.source(Blocks.SAND.getDefaultState()));
        assertFalse(Ochre.source(Blocks.DIRT.getStateFromMeta(2)));
    }
}
