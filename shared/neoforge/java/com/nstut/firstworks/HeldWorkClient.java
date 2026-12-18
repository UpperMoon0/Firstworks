package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT)
public final class HeldWorkClient {
    private static BlockPos previous;
    private static java.lang.ref.WeakReference<Object> connection = new java.lang.ref.WeakReference<>(null);

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != connection.get()) {
            connection = new java.lang.ref.WeakReference<>(mc.getConnection());
            previous = null;
        }
        if (mc.getConnection() == null) return;
        BlockPos current = null;
        if (mc.player != null && mc.level != null && mc.mouseHandler.isMouseGrabbed() && !mc.isPaused() && mc.options.keyUse.isDown()
                && mc.player.getMainHandItem().isEmpty() && !mc.player.isShiftKeyDown()) {
            if (previous != null && mc.level.getBlockEntity(previous) instanceof WeavingLoomEntity
                    && WeavingLoom.track(mc.level, previous, mc.level.getBlockState(previous), mc.player) != null) {
                current = previous;
            } else if (mc.hitResult instanceof BlockHitResult) {
                BlockPos pos = ((BlockHitResult) mc.hitResult).getBlockPos();
                Object target = mc.level.getBlockEntity(pos);
                if (target instanceof WeavingLoomEntity || target instanceof ManualStationEntity
                        && ((ManualStation) mc.level.getBlockState(pos).getBlock()).name().equals("mortar_and_pestle"))
                    current = pos;
            }
        }
        if (previous != null && !previous.equals(current)) ClientPacketDistributor.sendToServer(new HeldWork(previous, false));
        if (current != null) ClientPacketDistributor.sendToServer(new HeldWork(current, true, PortSettings.active.loomInputAssistance));
        previous = current;
    }
}
