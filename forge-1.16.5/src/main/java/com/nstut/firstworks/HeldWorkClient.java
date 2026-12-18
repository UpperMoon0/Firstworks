package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;

@Mod.EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT)
public final class HeldWorkClient {
    private static BlockPos previous;
    private static java.lang.ref.WeakReference<Object> connection = new java.lang.ref.WeakReference<>(null);

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != connection.get()) {
            connection = new java.lang.ref.WeakReference<>(mc.getConnection());
            previous = null;
        }
        if (mc.getConnection() == null) return;
        BlockPos current = null;
        if (mc.player != null && mc.level != null && mc.screen == null && !mc.isPaused() && mc.options.keyUse.isDown()
                && mc.player.getMainHandItem().isEmpty() && !mc.player.isShiftKeyDown()) {
            if (previous != null && mc.level.getBlockEntity(previous) instanceof WeavingLoomEntity
                    && WeavingLoom.track(mc.level, previous, mc.level.getBlockState(previous), mc.player) != null) {
                current = previous;
            } else if (mc.hitResult instanceof BlockRayTraceResult) {
                BlockPos pos = ((BlockRayTraceResult) mc.hitResult).getBlockPos();
                Object target = mc.level.getBlockEntity(pos);
                if (target instanceof WeavingLoomEntity || target instanceof ManualStationEntity
                        && ((ManualStation) mc.level.getBlockState(pos).getBlock()).name().equals("mortar_and_pestle"))
                    current = pos;
            }
        }
        if (previous != null && !previous.equals(current)) HeldWork.CHANNEL.sendToServer(new HeldWork(previous, false));
        if (current != null) HeldWork.CHANNEL.sendToServer(new HeldWork(current, true, PortSettings.active.loomInputAssistance));
        previous = current;
    }
}
