package com.nstut.firstworks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import com.nstut.firstworks.registry.ModBlockEntities;
import net.minecraft.core.HolderLookup;

public final class CastingEntity extends BlockEntity {
    public Foundry.Tank contents = new Foundry.Tank();
    public CastingEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CASTING.get(), pos, state);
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

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putString("Foundry", contents.save());
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        contents = Foundry.Tank.read(tag.getString("Foundry"));
    }
    @Override public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider regs) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Foundry", contents.save());
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
