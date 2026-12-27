package com.nstut.firstworks;

import java.util.Random;
import net.minecraft.block.BlockOre;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.feature.WorldGenMinable;
import net.minecraftforge.fml.common.IWorldGenerator;

final class CopperOre extends BlockOre {
    CopperOre() {
        setSoundType(SoundBank.MASONRY);
        setRegistryName("firstworks", "copper_ore");
        setTranslationKey("firstworks.copper_ore");
        setHarvestLevel("pickaxe", 1);
        setHardness(3);
        setResistance(5);
    }

    @Override public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return Firstworks.RAW_COPPER;
    }

    @Override public int quantityDropped(Random random) { return 2 + random.nextInt(4); }

    static final class Generator implements IWorldGenerator {
        private final WorldGenMinable vein = new WorldGenMinable(Firstworks.COPPER_ORE.getDefaultState(), 10);

        @Override public void generate(Random random, int chunkX, int chunkZ, World world,
                IChunkGenerator generator, IChunkProvider provider) {
            if (world.provider.getDimension() != 0) return;
            for (int i = 0; i < 16; i++) {
                int y = random.nextInt(65) + random.nextInt(65) - 16;
                if (y >= 0) vein.generate(world, random, new BlockPos(
                        chunkX * 16 + random.nextInt(16), y, chunkZ * 16 + random.nextInt(16)));
            }
        }
    }
}
