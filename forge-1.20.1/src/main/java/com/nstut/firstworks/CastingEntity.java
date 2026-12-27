package com.nstut.firstworks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;

public final class CastingEntity extends BlockEntity {
    public Foundry.Tank contents = new Foundry.Tank();
    static java.util.function.Supplier<BlockEntityType<CastingEntity>> TYPE;
    public CastingEntity(BlockPos pos, BlockState state) {
        super(TYPE.get(), pos, state);
    }

    @Override public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide())
            CastingBlock.refreshSockets(level, worldPosition, getBlockState());
    }

    public void sync() {
        setChanged();
        if (level == null) return;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString("Foundry", contents.save());
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag);
        contents = Foundry.Tank.read(tag.getString("Foundry"));
    }
    @Override public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Foundry", contents.save());
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
