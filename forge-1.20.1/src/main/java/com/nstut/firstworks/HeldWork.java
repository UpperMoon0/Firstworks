package com.nstut.firstworks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.Level;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

final class HeldWork {
    static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("firstworks", "held_work"), () -> "4", "4"::equals, "4"::equals);
    private final BlockPos pos;
    private final boolean held, assisted;

    HeldWork(BlockPos pos, boolean held) { this(pos, held, false); }
    private int preference = -1;
    HeldWork(BlockPos pos, boolean held, boolean assisted) { this(pos, held, assisted, -1); }
    HeldWork(BlockPos pos, boolean held, boolean assisted, int preference) {
        this.preference = preference;
        this.pos = pos;
        this.held = held;
        this.assisted = assisted;
    }

    static void register() {
        WorkPacket.register();
        MoundInfo.register();
        CHANNEL.registerMessage(0, HeldWork.class,
                (sample, buf) -> { buf.writeBlockPos(sample.pos); buf.writeBoolean(sample.held); buf.writeBoolean(sample.assisted); buf.writeByte(sample.preference); },
                buf -> new HeldWork(buf.readBlockPos(), buf.readBoolean(), buf.readBoolean(), buf.readByte()), (sample, supplier) -> {
                    net.minecraftforge.network.NetworkEvent.Context context = supplier.get();
                    context.enqueueWork(() -> sample.apply(context.getSender()));
                    context.setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    // The client supplies the target, button state and assistance preference. Recompute aim and reach on the server.
    void apply(Player player) {
        if (player != null && preference >= 0) {
            Handwork.prefer(player, preference);
            return;
        }
        if (player == null || !player.isAlive() || player.isSpectator()) return;
        Level level = player.level();
        if (!level.hasChunkAt(pos)) return;
        if (held && !level.mayInteract(player, pos)) return;
        Object station = level.getBlockEntity(pos);
        if (station instanceof WeavingLoomEntity && !held) {
            ((WeavingLoomEntity) station).slots.release(player.getUUID());
            return;
        }
        if (!held || !player.mayBuild() || player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) return;
        if (station instanceof WeavingLoomEntity) {
            WeavingLoom.sample(level, pos, level.getBlockState(pos), player, (WeavingLoomEntity) station, assisted);
        } else if (station instanceof ManualStationEntity) {
            ManualStationEntity mortar = (ManualStationEntity) station;
            if (mortar.slots.input.isEmpty() || !mortar.slots.output.isEmpty()
                    || !((ManualStation) level.getBlockState(pos).getBlock()).name().equals("mortar_and_pestle")) return;
            HitResult ray = player.pick(player.getBlockReach(), 1, false);
            if (ray.getType() != HitResult.Type.BLOCK || !pos.equals(((BlockHitResult) ray).getBlockPos()))
                return;
            double x = ray.getLocation().x - pos.getX();
            double z = ray.getLocation().z - pos.getZ();
            if (ManualInventory.action(((BlockHitResult) ray).getDirection() == net.minecraft.core.Direction.UP, x, z) == ManualInventory.Action.GRIND)
                mortar.interact(player, player.getMainHandItem(), "mortar_and_pestle", ManualInventory.Action.GRIND, level.getGameTime());
        }
    }
}
