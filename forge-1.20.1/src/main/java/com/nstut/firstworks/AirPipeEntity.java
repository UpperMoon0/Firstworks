package com.nstut.firstworks;

import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;

public final class AirPipeEntity extends BlockEntity {
    public final Airflow.Tank air = new Airflow.Tank();
    { air.changed = this::setChanged; }
    static java.util.function.Supplier<BlockEntityType<AirPipeEntity>> TYPE;
    public AirPipeEntity(BlockPos pos, BlockState state) { super(TYPE.get(), pos, state); }
    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Air", air.amount);
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag);
        air.restore(tag.getInt("Air"), 0, PortSettings.active.airPipeCapacity);
    }
    AirPort port(net.minecraft.core.Direction side) {
        if (!PortSettings.active.enableAirAutomation) return null;
        return new AirPort(new Airflow.Port(PortSettings.active.airPipeCapacity,
                () -> !isRemoved() && level != null ? TuyereBlock.network(level, worldPosition) : new Airflow.Grid()));
    }
    private LazyOptional<AirPort> airHandler = LazyOptional.empty();
    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (cap == net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER && !isRemoved()) {
            AirPort handler = port(side);
            if (handler == null) return LazyOptional.empty();
            if (!airHandler.isPresent()) airHandler = LazyOptional.of(() -> handler);
            return airHandler.cast();
        }
        return super.getCapability(cap, side);
    }
    @Override public void invalidateCaps() {
        super.invalidateCaps();
        airHandler.invalidate();
        airHandler = LazyOptional.empty();
    }
}
