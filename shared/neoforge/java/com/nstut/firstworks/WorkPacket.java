package com.nstut.firstworks;

import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record WorkPacket(WorkHud<ItemStack> view) implements CustomPacketPayload {
    static final Type<WorkPacket> ID = new Type<>(net.minecraft.resources.Identifier.parse("firstworks:work_hud"));
    @Override public Type<WorkPacket> type() { return ID; }
    public static void register(RegisterPayloadHandlersEvent event) {
        StreamCodec<RegistryFriendlyByteBuf, WorkPacket> codec = StreamCodec.of((buf, packet) -> {
            var v = packet.view;
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, v.input);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, v.output);
            buf.writeUtf(v.action);
            buf.writeVarInt(v.progress);
            buf.writeVarInt(v.total);
            buf.writeVarInt(v.stage);
            buf.writeVarInt(v.stages);
        }, buf -> new WorkPacket(new WorkHud<>(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readUtf(32),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt())));
        event.registrar("1").playToClient(ID, codec, (packet, context) -> receive(packet.view));
    }

    static void send(ServerPlayer player, WorkHud<ItemStack> view) {
        PacketDistributor.sendToPlayer(player, new WorkPacket(view));
    }

    private static volatile WorkHud<ItemStack> latest;
    private static volatile long received;
    static void receive(WorkHud<ItemStack> view) {
        received = System.nanoTime();
        latest = view;
    }
    static WorkHud<ItemStack> current() {
        return System.nanoTime() - received < 1200000000L ? latest : null;
    }
}
