package com.nstut.firstworks;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.tags.FluidTags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

final class DroppedHeat {
    // These Forge versions have no per-entity post tick event. Keep only hot drops.
    private static final Set<ItemEntity> TRACKED = Collections.newSetFromMap(new WeakHashMap<>());

    public static void join(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof ItemEntity)) return;
        ItemEntity item = (ItemEntity) event.getEntity();
        Level level = item.level();
        if (!level.isClientSide() && HotItems.heat(item.getItem(), level.getGameTime()) > 20) TRACKED.add(item);
    }

    public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Level level = event.level;
        if (level.isClientSide()) return;
        TRACKED.removeIf(item -> !item.isAlive() || (item.level() == level && !observe(item)));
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
        if (state.getFluidState().is(FluidTags.WATER)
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
