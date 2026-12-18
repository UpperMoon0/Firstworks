package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod.EventBusSubscriber(modid = "firstworks", value = Side.CLIENT)
public final class HeldWorkClient {
    private static BlockPos previous;
    private static java.lang.ref.WeakReference<Object> connection = new java.lang.ref.WeakReference<>(null);

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.getConnection() != connection.get()) {
            connection = new java.lang.ref.WeakReference<>(mc.getConnection());
            previous = null;
        }
        if (mc.getConnection() == null) return;
        BlockPos current = null;
        if (mc.player != null && mc.world != null && mc.currentScreen == null && !mc.isGamePaused() && mc.gameSettings.keyBindUseItem.isKeyDown()
                && mc.player.getHeldItemMainhand().isEmpty() && !mc.player.isSneaking()) {
            if (previous != null && mc.world.getTileEntity(previous) instanceof WeavingLoomEntity
                    && WeavingLoom.track(mc.world, previous, mc.world.getBlockState(previous), mc.player) != null) {
                current = previous;
            } else if (mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == RayTraceResult.Type.BLOCK) {
                BlockPos pos = mc.objectMouseOver.getBlockPos();
                Object target = mc.world.getTileEntity(pos);
                if (target instanceof WeavingLoomEntity || target instanceof ManualStationEntity
                        && ((ManualStation) mc.world.getBlockState(pos).getBlock()).name().equals("mortar_and_pestle"))
                    current = pos;
            }
        }
        if (previous != null && !previous.equals(current)) HeldWork.CHANNEL.sendToServer(new HeldWork(previous, false));
        if (current != null) HeldWork.CHANNEL.sendToServer(new HeldWork(current, true, PortSettings.active.loomInputAssistance));
        previous = current;
    }
}
