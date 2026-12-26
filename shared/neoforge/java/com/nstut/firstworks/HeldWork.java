package com.nstut.firstworks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.Level;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

record HeldWork(BlockPos pos, boolean held, boolean assisted, int preference) implements CustomPacketPayload {
    HeldWork(BlockPos pos, boolean held, boolean assisted) { this(pos, held, assisted, -1); }
    HeldWork(BlockPos pos, boolean held) { this(pos, held, false); }
    static final Type<HeldWork> TYPE = new Type<>(Identifier.parse("firstworks:held_work"));
    static final StreamCodec<RegistryFriendlyByteBuf, HeldWork> CODEC = StreamCodec.of(
            (buf, sample) -> { buf.writeBlockPos(sample.pos); buf.writeBoolean(sample.held); buf.writeBoolean(sample.assisted); buf.writeByte(sample.preference); },
            buf -> new HeldWork(buf.readBlockPos(), buf.readBoolean(), buf.readBoolean(), buf.readByte()));

    @Override public Type<HeldWork> type() { return TYPE; }

    static void register(RegisterPayloadHandlersEvent event) {
        WorkPacket.register(event);
        event.registrar("3").playToServer(TYPE, CODEC, (sample, context) -> sample.apply(context.player()));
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
            HitResult ray = player.pick(player.blockInteractionRange(), 1, false);
            if (ray.getType() != HitResult.Type.BLOCK || !pos.equals(((BlockHitResult) ray).getBlockPos()))
                return;
            double x = ray.getLocation().x - pos.getX();
            double z = ray.getLocation().z - pos.getZ();
            if (ManualInventory.action(((BlockHitResult) ray).getDirection() == net.minecraft.core.Direction.UP, x, z) == ManualInventory.Action.GRIND)
                mortar.interact(player, player.getMainHandItem(), "mortar_and_pestle", ManualInventory.Action.GRIND, level.getGameTime());
        }
    }
}
