package com.nstut.firstworks;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.play.server.SUpdateTileEntityPacket;
import net.minecraft.network.NetworkManager;
import net.minecraft.item.ItemStack;

import net.minecraft.tileentity.TileEntityType;

public final class CastingEntity extends TileEntity {
    public Foundry.Tank contents = new Foundry.Tank();
    static java.util.function.Supplier<TileEntityType<CastingEntity>> TYPE;
    public CastingEntity() { super(TYPE.get()); }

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

    @Override public CompoundNBT save(CompoundNBT tag) {
        super.save(tag);
        tag.putString("Foundry", contents.save());
        return tag;
    }
    @Override public void load(net.minecraft.block.BlockState state, CompoundNBT tag) {
        super.load(state, tag);
        contents = Foundry.Tank.read(tag.getString("Foundry"));
    }
    @Override public CompoundNBT getUpdateTag() { return save(new CompoundNBT()); }
    @Override public SUpdateTileEntityPacket getUpdatePacket() {
        return new SUpdateTileEntityPacket(worldPosition, 0, getUpdateTag());
    }
    @Override public void onDataPacket(NetworkManager manager, SUpdateTileEntityPacket packet) {
        contents = Foundry.Tank.read(packet.getTag().getString("Foundry"));
    }
}
