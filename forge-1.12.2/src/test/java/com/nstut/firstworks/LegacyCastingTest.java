package com.nstut.firstworks;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.math.BlockPos;
import org.junit.BeforeClass;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class LegacyCastingTest {
    @BeforeClass public static void bootstrap() {
        Bootstrap.register();
    }

    @Test public void stageChangesKeepTheTankAndBlockReplacementDiscardsIt() {
        CastingEntity entity = new CastingEntity();
        IBlockState crucible = Firstworks.CRUCIBLE.getDefaultState();
        IBlockState charged = crucible.withProperty(CastingBlock.STAGE, 3);
        IBlockState mold = Firstworks.CASTING_MOLD.getDefaultState();
        IBlockState cooling = mold.withProperty(CastingBlock.STAGE, 1);
        IBlockState ready = mold.withProperty(CastingBlock.STAGE, Foundry.READY);

        assertFalse(entity.shouldRefresh(null, BlockPos.ORIGIN, crucible, charged));
        assertFalse(entity.shouldRefresh(null, BlockPos.ORIGIN, mold, cooling));
        assertFalse(entity.shouldRefresh(null, BlockPos.ORIGIN, cooling, ready));
        assertTrue(entity.shouldRefresh(null, BlockPos.ORIGIN, charged, mold));
        assertTrue(entity.shouldRefresh(null, BlockPos.ORIGIN, ready, Blocks.AIR.getDefaultState()));
    }
}
