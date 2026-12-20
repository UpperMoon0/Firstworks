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

    @SubscribeEvent public static void tooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent event) {
        if (event.getItemStack().getItem() instanceof HandSpindle)
            event.getToolTip().add(net.minecraft.util.text.TextFormatting.GRAY + net.minecraft.client.resources.I18n.format(SpindleWork.TIP));
        if (event.getEntityPlayer() == null) return;
        net.minecraft.item.ItemStack stack = event.getItemStack();
        net.minecraft.world.World level = event.getEntityPlayer().world;
        if (stack.isEmpty() || level == null) return;
        String id = WorkshopItems.INSTANCE.id(stack);
        ManualRecipe forge = LegacyProcesses.active.select("stone_anvil", id, stack.getCount(), null, 0, stack, null);
        boolean heatable = LegacyProcesses.active.capacity(stack) > 0;
        if (Treatments.locked(stack)) event.getToolTip().add(net.minecraft.client.resources.I18n.format("heat.firstworks.locked"));
        if (!heatable && !HotItems.hasHeat(stack)) return;
        double degrees = HotItems.heat(stack, level.getTotalWorldTime());
        HeatReadout reading = HotItems.readout(stack, forge, degrees);
        String text = net.minecraft.client.resources.I18n.format("heat.firstworks.tooltip", PortSettings.active.heatTemperatureUnit.format(degrees),
                net.minecraft.client.resources.I18n.format("heat.firstworks.status." + reading.state));
        if (reading.seconds >= 0) text += net.minecraft.client.resources.I18n.format("heat.firstworks.window", reading.seconds);
        net.minecraft.util.text.TextFormatting color = "workable".equals(reading.state) ? net.minecraft.util.text.TextFormatting.GOLD
                : degrees > 20 ? net.minecraft.util.text.TextFormatting.RED : net.minecraft.util.text.TextFormatting.GRAY;
        event.getToolTip().add(color + text);
    }

    private static boolean shuttleHit(VisibleStation station, LoomView loom) {
        Minecraft client = Minecraft.getMinecraft();
        if (client.player == null || client.world == null || client.objectMouseOver == null) return false;
        RayTraceResult hit = client.objectMouseOver;
        BlockPos pos = station.getPos();
        if (hit.typeOfHit != RayTraceResult.Type.BLOCK || !pos.equals(hit.getBlockPos())) return false;
        return loom.targets(station.facing(),
                hit.hitVec.x - pos.getX(), hit.hitVec.y - pos.getY(), hit.hitVec.z - pos.getZ());
    }

    static StationView.Part[] parts(VisibleStation station, float partial) {
        if (station.display instanceof LoomView) {
            LoomView loom = (LoomView) station.display;
            return loom.render(station.facing(), station.age(partial), shuttleHit(station, loom));
        }
        if (!(station instanceof HeatStationEntity)) return station.parts(partial);
        StationView.Part[] hint = anvilHint(station);
        if (station.display instanceof ForgeStage) {
            ForgeStage stage = (ForgeStage) station.display;
            if (StationRenderer.hasStage(stage.model))
                return StationView.withHint(new StationView.Part[] {new StationView.Part(stage.model,
                        .5F, .5F, .5F, station.facing(), 0, stage.glow > 0)}, hint);
        }
        return StationView.withHint(station.parts(partial), hint);
    }

    private static StationView.Part[] anvilHint(VisibleStation station) {
        Minecraft client = Minecraft.getMinecraft();
        if (client.player == null || client.world == null || client.objectMouseOver == null) return StationView.NONE;
        RayTraceResult hit = client.objectMouseOver;
        BlockPos pos = station.getPos();
        if (hit.typeOfHit != RayTraceResult.Type.BLOCK || !pos.equals(hit.getBlockPos())
                || hit.sideHit != net.minecraft.util.EnumFacing.UP) return StationView.NONE;
        net.minecraft.block.state.IBlockState state = client.world.getBlockState(pos);
        if (!(state.getBlock() instanceof HeatStation) || HeatStation.kind(state) != HeatInventory.Station.STONE_ANVIL
                || !(WorkshopItems.tagged(client.player.getHeldItemMainhand(), "hammers")
                || WorkshopItems.tagged(client.player.getHeldItemOffhand(), "hammers"))) return StationView.NONE;
        String action = HeatInventory.action(state.getValue(HeatStation.FACING).toString(),
                hit.hitVec.x - pos.getX(), hit.hitVec.y - pos.getY(), hit.hitVec.z - pos.getZ());
        if ("none".equals(action)) return StationView.NONE;
        return new StationView.Part[] {new StationView.Part("anvil_" + action, .5F, .5F, .5F, station.facing(), 0, true)};
    }
}
