package com.nstut.firstworks;

import net.minecraft.item.ItemStack;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import net.minecraftforge.fml.relauncher.Side;
import io.netty.buffer.ByteBuf;

public final class WorkPacket implements IMessage {
    private WorkHud<ItemStack> view;
    public WorkPacket() {}
    static void register() { HeldWork.CHANNEL.registerMessage(Handler.class, WorkPacket.class, 2, Side.CLIENT); }
    public static final class Handler implements IMessageHandler<WorkPacket, IMessage> {
        @Override public IMessage onMessage(WorkPacket packet, MessageContext context) {
            receive(packet.view);
            return null;
        }
    }
    @Override public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeItemStack(buf, view.input);
        ByteBufUtils.writeItemStack(buf, view.output);
        ByteBufUtils.writeUTF8String(buf, view.action);
        buf.writeInt(view.progress).writeInt(view.total).writeInt(view.stage).writeInt(view.stages);
    }
    @Override public void fromBytes(ByteBuf buf) {
        view = new WorkHud<>(ByteBufUtils.readItemStack(buf), ByteBufUtils.readItemStack(buf),
                ByteBufUtils.readUTF8String(buf), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt());
    }
    static void send(EntityPlayerMP player, WorkHud<ItemStack> view) {
        WorkPacket packet = new WorkPacket();
        packet.view = view;
        HeldWork.CHANNEL.sendTo(packet, player);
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
