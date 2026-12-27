package com.nstut.firstworks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

public final class AirPipeEntity extends BlockEntity {
    public final Airflow.Tank air = new Airflow.Tank();
    { air.changed = this::setChanged; }
    public AirPipeEntity(BlockPos pos, BlockState state) { super(com.nstut.firstworks.registry.ModBlockEntities.AIR_PIPE.get(), pos, state); }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Air", air.amount);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        air.restore(tag.getInt("Air"), 0, FirstworksConfig.AIR_PIPE_CAPACITY.get());
    }
}
