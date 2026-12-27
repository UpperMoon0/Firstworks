package com.nstut.firstworks;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.network.NetworkManager;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;


public final class CastingEntity extends TileEntity {
    public Foundry.Tank contents = new Foundry.Tank();

    @Override public boolean shouldRefresh(World world, BlockPos pos, IBlockState oldState, IBlockState newState) {
        // Forge 1.12 otherwise discards the tank on every casting stage change.
        return oldState.getBlock() != newState.getBlock();
    }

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
