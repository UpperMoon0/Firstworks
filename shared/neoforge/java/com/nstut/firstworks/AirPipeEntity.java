package com.nstut.firstworks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class AirPipeEntity extends BlockEntity {
    public final Airflow.Tank air = new Airflow.Tank();
    { air.changed = this::setChanged; }
    static java.util.function.Supplier<BlockEntityType<AirPipeEntity>> TYPE;
    public AirPipeEntity(BlockPos pos, BlockState state) { super(TYPE.get(), pos, state); }
    @Override protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        tag.putInt("Air", air.amount);
    }
    @Override protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        air.restore(tag.getIntOr("Air", 0), 0, PortSettings.active.airPipeCapacity);
    }
    AirPort port(net.minecraft.core.Direction side) {
        if (!PortSettings.active.enableAirAutomation) return null;
        return new AirPort(new Airflow.Port(PortSettings.active.airPipeCapacity,
                () -> !isRemoved() && level != null ? TuyereBlock.network(level, worldPosition) : new Airflow.Grid()));
    }
}
