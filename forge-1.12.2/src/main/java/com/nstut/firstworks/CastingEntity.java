package com.nstut.firstworks;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.network.NetworkManager;
import net.minecraft.item.ItemStack;


public final class CastingEntity extends TileEntity {
    public Foundry.Tank contents = new Foundry.Tank();

    public void sync() {
        markDirty();
        if (world == null) return;
        net.minecraft.block.state.IBlockState s = world.getBlockState(pos);
        world.notifyBlockUpdate(pos, s, s, 2);
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setString("Foundry", contents.save());
        return tag;
    }
    @Override public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        contents = Foundry.Tank.read(tag.getString("Foundry"));
    }
    @Override public NBTTagCompound getUpdateTag() { return writeToNBT(new NBTTagCompound()); }
    @Override public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 0, getUpdateTag());
    }
    @Override public void onDataPacket(NetworkManager manager, SPacketUpdateTileEntity packet) {
        contents = Foundry.Tank.read(packet.getNbtCompound().getString("Foundry"));
    }
}
