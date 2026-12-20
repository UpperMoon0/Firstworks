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

    @SubscribeEvent public static void tooltip(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        if (event.getItemStack().getItem() instanceof HandSpindle)
            event.getToolTip().add(net.minecraft.network.chat.Component.translatable(SpindleWork.TIP).withStyle(net.minecraft.ChatFormatting.GRAY));
        if (event.getEntity() == null) return;
        net.minecraft.world.item.ItemStack stack = event.getItemStack();
        net.minecraft.world.level.Level level = event.getEntity().level();
        if (stack.isEmpty() || level == null) return;
        String id = WorkshopItems.INSTANCE.id(stack);
        ManualRecipe forge = null;
        boolean heatable = stack.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                net.minecraft.resources.Identifier.parse("firstworks:heatable_items")));
        for (Object entry : ClientProcesses.recipes) {
            if (!(entry instanceof ProcessRecipe)) continue;
            ProcessRecipe recipe = (ProcessRecipe) entry;
            ManualRecipe candidate = recipe.spec.manual;
            if (candidate == null || candidate.heatTicks <= 0 || !recipe.accepts(id, stack)) continue;
            heatable = true;
            if (candidate.preferredTo(forge)) forge = candidate;
        }
        if (Treatments.locked(stack)) event.getToolTip().add(net.minecraft.network.chat.Component.translatable("heat.firstworks.locked"));
        if (!heatable && !HotItems.hasHeat(stack)) return;
        double degrees = HotItems.heat(stack, level.getGameTime());
        HeatReadout reading = HotItems.readout(stack, forge, degrees);
        String text = net.minecraft.client.resources.language.I18n.get("heat.firstworks.tooltip", PortSettings.active.heatTemperatureUnit.format(degrees),
                net.minecraft.client.resources.language.I18n.get("heat.firstworks.status." + reading.state));
        if (reading.seconds >= 0) text += net.minecraft.client.resources.language.I18n.get("heat.firstworks.window", reading.seconds);
        net.minecraft.ChatFormatting color = "workable".equals(reading.state) ? net.minecraft.ChatFormatting.GOLD
                : degrees > 20 ? net.minecraft.ChatFormatting.RED : net.minecraft.ChatFormatting.GRAY;
        event.getToolTip().add(net.minecraft.network.chat.Component.literal(text).withStyle(color));
    }

    private static boolean shuttleHit(VisibleStation station, LoomView loom) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !(client.hitResult instanceof BlockHitResult)) return false;
        BlockHitResult hit = (BlockHitResult) client.hitResult;
        BlockPos pos = station.getBlockPos();
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK || !pos.equals(hit.getBlockPos())) return false;
        return loom.targets(station.facing(),
                hit.getLocation().x - pos.getX(), hit.getLocation().y - pos.getY(), hit.getLocation().z - pos.getZ());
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
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !(client.hitResult instanceof BlockHitResult)) return StationView.NONE;
        BlockHitResult hit = (BlockHitResult) client.hitResult;
        BlockPos pos = station.getBlockPos();
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK || !pos.equals(hit.getBlockPos())
                || hit.getDirection() != net.minecraft.core.Direction.UP) return StationView.NONE;
        net.minecraft.world.level.block.state.BlockState state = station.getBlockState();
        if (!(state.getBlock() instanceof HeatStation) || HeatStation.kind(state) != HeatInventory.Station.STONE_ANVIL
                || !(WorkshopItems.tagged(client.player.getMainHandItem(), "hammers")
                || WorkshopItems.tagged(client.player.getOffhandItem(), "hammers"))) return StationView.NONE;
        String action = HeatInventory.action(state.getValue(HeatStation.FACING).toString(),
                hit.getLocation().x - pos.getX(), hit.getLocation().y - pos.getY(), hit.getLocation().z - pos.getZ());
        if ("none".equals(action)) return StationView.NONE;
        return new StationView.Part[] {new StationView.Part("anvil_" + action, .5F, .5F, .5F, station.facing(), 0, true)};
    }
}
