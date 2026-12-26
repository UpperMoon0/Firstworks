package com.nstut.firstworks;

import net.minecraft.item.ItemStack;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraftforge.fml.network.NetworkDirection;
import net.minecraftforge.fml.network.PacketDistributor;

final class WorkPacket {
    final WorkHud<ItemStack> view;
    WorkPacket(WorkHud<ItemStack> view) { this.view = view; }

    static void register() {
        HeldWork.CHANNEL.registerMessage(2, WorkPacket.class, (packet, buf) -> {
            WorkHud<ItemStack> v = packet.view;
            buf.writeItem(v.input);
            buf.writeItem(v.output);
            buf.writeUtf(v.action);
            buf.writeVarInt(v.progress);
            buf.writeVarInt(v.total);
            buf.writeVarInt(v.stage);
            buf.writeVarInt(v.stages);
        }, buf -> new WorkPacket(new WorkHud<>(buf.readItem(), buf.readItem(), buf.readUtf(32),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt())), (packet, supplier) -> {
            supplier.get().enqueueWork(() -> receive(packet.view));
            supplier.get().setPacketHandled(true);
        }, java.util.Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    static void send(ServerPlayerEntity player, WorkHud<ItemStack> view) {
        HeldWork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new WorkPacket(view));
    }

    private static final WorkHud.Inbox<ItemStack> inbox = new WorkHud.Inbox<>();
    static void receive(WorkHud<ItemStack> view) { inbox.receive(view, System.nanoTime()); }
    static WorkHud<ItemStack> current() { return inbox.current(System.nanoTime()); }
    static void dismissHeat() { inbox.dismiss(); }
}
