package com.nstut.firstworks;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.tags.FluidTags;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

final class DroppedHeat {
    static void tick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof ItemEntity item && !item.level().isClientSide()) observe(item);
    }

    static boolean observe(ItemEntity item) {
        Level level = item.level();
        long now = level.getGameTime();
        if (!HotItems.hasHeat(item.getItem())) return false;
        if (HotItems.heatedAt(item.getItem()) == now) return true;
        double previous = HotItems.heat(item.getItem(), now - 1);
        BlockPos pos = item.blockPosition();
        if (!level.hasChunkAt(pos)) return true;
        double multiplier = Exposure.multiplier(quenched(item, level, pos), level.getBiome(pos).value().getBaseTemperature());
        double value = Exposure.cool(previous, multiplier);
        net.minecraft.world.item.ItemStack updated = item.getItem().copy();
        if (value <= 20) HotItems.clear(updated);
        else HotItems.heat(updated, value, now);
        item.setItem(updated);
        return value > 20;
    }

    private static boolean quenched(ItemEntity item, Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        double y = item.getY() - pos.getY();
        if (state.getFluidState().typeHolder().is(FluidTags.WATER)
                && y < state.getFluidState().getHeight(level, pos)) return true;
        if (block == Blocks.WATER_CAULDRON || block == Blocks.POWDER_SNOW_CAULDRON) {
            return Exposure.submerged(item.getX() - pos.getX(), y, item.getZ() - pos.getZ(),
                    item.getBoundingBox().maxY - pos.getY(), state.getValue(LayeredCauldronBlock.LEVEL));
        }
        if (block == Blocks.SNOW && y <= state.getValue(SnowLayerBlock.LAYERS) / 8.0) return true;
        if (block == Blocks.POWDER_SNOW) return true;
        if (y >= .0001) return false;
        Block support = level.getBlockState(pos.below()).getBlock();
        return support == Blocks.ICE || support == Blocks.PACKED_ICE || support == Blocks.FROSTED_ICE
                || support == Blocks.SNOW_BLOCK || support == Blocks.SNOW || support == Blocks.BLUE_ICE || support == Blocks.POWDER_SNOW;
    }
}
