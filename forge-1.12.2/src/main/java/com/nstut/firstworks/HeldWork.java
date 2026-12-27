package com.nstut.firstworks;

import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import io.netty.buffer.ByteBuf;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import net.minecraftforge.fml.relauncher.Side;

public final class HeldWork implements IMessage {
    static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel("firstworks_work");
    private BlockPos pos;
    private boolean held, assisted;

    public HeldWork() {}
    HeldWork(BlockPos pos, boolean held) { this(pos, held, false); }
    private int preference = -1;
    HeldWork(BlockPos pos, boolean held, boolean assisted) { this(pos, held, assisted, -1); }
    HeldWork(BlockPos pos, boolean held, boolean assisted, int preference) {
        this.preference = preference;
        this.pos = pos;
        this.held = held;
        this.assisted = assisted;
    }

    // Entity.rayTrace is stripped from the dedicated server in 1.12.
    static RayTraceResult trace(EntityPlayer player, double reach) {
        Vec3d eye = player.getPositionEyes(1);
        return player.world.rayTraceBlocks(eye, eye.add(player.getLookVec().scale(reach)), false, false, true);
    }

    static void register() {
        WorkPacket.register();
        CHANNEL.registerMessage(Handler.class, HeldWork.class, 0, Side.SERVER);
    }

    @Override public void toBytes(ByteBuf buf) { buf.writeLong(pos.toLong()); buf.writeBoolean(held); buf.writeBoolean(assisted); buf.writeByte(preference); }
    @Override public void fromBytes(ByteBuf buf) { pos = BlockPos.fromLong(buf.readLong()); held = buf.readBoolean(); assisted = buf.isReadable() && buf.readBoolean(); preference = buf.isReadable() ? buf.readByte() : -1; }

    public static final class Handler implements IMessageHandler<HeldWork, IMessage> {
        @Override public IMessage onMessage(HeldWork sample, MessageContext context) {
            net.minecraft.entity.player.EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> sample.apply(player));
            return null;
        }
    }

    // The client supplies the target, button state and assistance preference. Recompute aim and reach on the server.
    void apply(EntityPlayer player) {
        if (player != null && preference >= 0) {
            Handwork.prefer(player, preference);
            return;
        }
        if (player == null || !player.isEntityAlive() || player.isSpectator()) return;
        World level = player.world;
        if (!level.isBlockLoaded(pos)) return;
        if (held && !level.isBlockModifiable(player, pos)) return;
        Object station = level.getTileEntity(pos);
        if (station instanceof WeavingLoomEntity && !held) {
            ((WeavingLoomEntity) station).slots.release(player.getUniqueID());
            return;
        }
        if (!held || !player.isAllowEdit() || player.isSneaking() || !player.getHeldItemMainhand().isEmpty()) return;
        if (station instanceof WeavingLoomEntity) {
            WeavingLoom.sample(level, pos, level.getBlockState(pos), player, (WeavingLoomEntity) station, assisted);
        } else if (station instanceof ManualStationEntity) {
            ManualStationEntity mortar = (ManualStationEntity) station;
            if (mortar.slots.input.isEmpty() || !mortar.slots.output.isEmpty()
                    || !((ManualStation) level.getBlockState(pos).getBlock()).name().equals("mortar_and_pestle")) return;
            RayTraceResult ray = HeldWork.trace(player, player.getEntityAttribute(EntityPlayer.REACH_DISTANCE).getAttributeValue());
            if (ray == null || ray.typeOfHit != RayTraceResult.Type.BLOCK || !pos.equals(ray.getBlockPos())) return;
            double x = ray.hitVec.x - pos.getX();
            double z = ray.hitVec.z - pos.getZ();
            if (ManualInventory.action(ray.sideHit == net.minecraft.util.EnumFacing.UP, x, z) == ManualInventory.Action.GRIND)
                mortar.interact(player, player.getHeldItemMainhand(), "mortar_and_pestle", ManualInventory.Action.GRIND, level.getTotalWorldTime());
        }
    }
}
