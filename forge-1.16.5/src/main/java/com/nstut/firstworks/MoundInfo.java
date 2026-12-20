package com.nstut.firstworks;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.world.World;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.NetworkEvent;
import net.minecraftforge.fml.network.PacketDistributor;

/** Jade on this loader can request data only from block entities. Logs and sealants have none. */
final class MoundInfo {
    private static MoundInfo latest;
    private final ResourceLocation dimension;
    private final BlockPos pos;
    private final long time;
    private final boolean sealed;
    private final int logs, expected;
    private final long remaining;

    MoundInfo(ResourceLocation dimension, BlockPos pos, long time, boolean sealed, int logs, int expected, long remaining) {
        this.dimension = dimension;
        this.pos = pos;
        this.time = time;
        this.sealed = sealed;
        this.logs = logs;
        this.expected = expected;
        this.remaining = remaining;
    }

    static void register() {
        HeldWork.CHANNEL.registerMessage(1, MoundInfo.class, (info, buf) -> {
            buf.writeResourceLocation(info.dimension);
            buf.writeBlockPos(info.pos);
            buf.writeLong(info.time);
            buf.writeBoolean(info.sealed);
            buf.writeInt(info.logs);
            buf.writeInt(info.expected);
            buf.writeLong(info.remaining);
        }, buf -> new MoundInfo(buf.readResourceLocation(), buf.readBlockPos(), buf.readLong(),
                buf.readBoolean(), buf.readInt(), buf.readInt(), buf.readLong()), (info, supplier) -> {
            NetworkEvent.Context context = supplier.get();
            context.enqueueWork(() -> latest = info);
            context.setPacketHandled(true);
        }, java.util.Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    static void inspect(ServerWorld level, CharcoalMounds mounds) {
        for (ServerPlayerEntity player : level.players()) {
            double reach = Math.min(16, player.getAttributeValue(net.minecraftforge.common.ForgeMod.REACH_DISTANCE.get()));
            if (!(reach > 0)) continue;
            int radius = (int) Math.ceil(reach) + 1;
            BlockPos center = player.blockPosition();
            if (!level.hasChunksAt(center.offset(-radius, 0, -radius), center.offset(radius, 0, radius))) continue;
            RayTraceResult ray = player.pick(reach, 1, false);
            if (ray.getType() != RayTraceResult.Type.BLOCK) continue;
            BlockPos pos = ((BlockRayTraceResult) ray).getBlockPos();
            long now = level.getGameTime();
            CharcoalMounds.Status status = mounds.status(new CharcoalMounds.Pos(pos.getX(), pos.getY(), pos.getZ()), now);
            if (status != null) HeldWork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                    new MoundInfo(level.dimension().location(), pos, now, status.sealed,
                            status.count, status.expected, status.remaining));
        }
    }

    static StationReadout current(World level, BlockPos pos) {
        MoundInfo info = latest;
        if (info == null || !info.dimension.equals(level.dimension().location()) || !info.pos.equals(pos)) return null;
        long elapsed = level.getGameTime() - info.time;
        if (elapsed < -20 || elapsed > 20) return null;
        StationReadout view = new StationReadout();
        view.mound(info.sealed, info.logs, Math.max(0, info.remaining - Math.max(0, elapsed)), info.expected);
        return view;
    }
}
