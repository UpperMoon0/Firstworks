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

    @SubscribeEvent public static void tooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent event) {
        if (event.getItemStack().getItem() instanceof HandSpindle)
            event.getToolTip().add(new net.minecraft.util.text.TranslationTextComponent(SpindleWork.TIP).withStyle(net.minecraft.util.text.TextFormatting.GRAY));
        if (event.getPlayer() == null) return;
        net.minecraft.item.ItemStack stack = event.getItemStack();
        net.minecraft.world.World level = event.getPlayer().level;
        if (stack.isEmpty() || level == null) return;
        String id = WorkshopItems.INSTANCE.id(stack);
        ManualRecipe forge = null;
        net.minecraft.tags.ITag<net.minecraft.item.Item> tag = net.minecraft.tags.ItemTags.getAllTags()
                .getTag(new net.minecraft.util.ResourceLocation("firstworks:heatable_items"));
        boolean heatable = tag != null && tag.contains(stack.getItem());
        for (Object entry : level.getRecipeManager().getRecipes()) {
            if (!(entry instanceof ProcessRecipe)) continue;
            ProcessRecipe recipe = (ProcessRecipe) entry;
            ManualRecipe candidate = recipe.spec.manual;
            if (candidate == null || candidate.heatTicks <= 0 || !recipe.accepts(id, stack)) continue;
            heatable = true;
            if (candidate.preferredTo(forge)) forge = candidate;
        }
        if (Treatments.locked(stack)) event.getToolTip().add(new net.minecraft.util.text.StringTextComponent(net.minecraft.client.resources.I18n.get("heat.firstworks.locked")));
        if (!heatable && !HotItems.hasHeat(stack)) return;
        double degrees = HotItems.heat(stack, level.getGameTime());
        HeatReadout reading = HotItems.readout(stack, forge, degrees);
        String text = net.minecraft.client.resources.I18n.get("heat.firstworks.tooltip", PortSettings.active.heatTemperatureUnit.format(degrees),
                net.minecraft.client.resources.I18n.get("heat.firstworks.status." + reading.state));
        if (reading.seconds >= 0) text += net.minecraft.client.resources.I18n.get("heat.firstworks.window", reading.seconds);
        net.minecraft.util.text.TextFormatting color = "workable".equals(reading.state) ? net.minecraft.util.text.TextFormatting.GOLD
                : degrees > 20 ? net.minecraft.util.text.TextFormatting.RED : net.minecraft.util.text.TextFormatting.GRAY;
        event.getToolTip().add(new net.minecraft.util.text.StringTextComponent(text).withStyle(color));
    }

    private static boolean shuttleHit(VisibleStation station, LoomView loom) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !(client.hitResult instanceof BlockRayTraceResult)) return false;
        BlockRayTraceResult hit = (BlockRayTraceResult) client.hitResult;
        BlockPos pos = station.getBlockPos();
        if (hit.getType() != net.minecraft.util.math.RayTraceResult.Type.BLOCK || !pos.equals(hit.getBlockPos())) return false;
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
        if (client.player == null || !(client.hitResult instanceof BlockRayTraceResult)) return StationView.NONE;
        BlockRayTraceResult hit = (BlockRayTraceResult) client.hitResult;
        BlockPos pos = station.getBlockPos();
        if (hit.getType() != net.minecraft.util.math.RayTraceResult.Type.BLOCK || !pos.equals(hit.getBlockPos())
                || hit.getDirection() != net.minecraft.util.Direction.UP) return StationView.NONE;
        net.minecraft.block.BlockState state = station.getBlockState();
        if (!(state.getBlock() instanceof HeatStation) || HeatStation.kind(state) != HeatInventory.Station.STONE_ANVIL
                || !(WorkshopItems.tagged(client.player.getMainHandItem(), "hammers")
                || WorkshopItems.tagged(client.player.getOffhandItem(), "hammers"))) return StationView.NONE;
        String action = HeatInventory.action(state.getValue(HeatStation.FACING).toString(),
                hit.getLocation().x - pos.getX(), hit.getLocation().y - pos.getY(), hit.getLocation().z - pos.getZ());
        if ("none".equals(action)) return StationView.NONE;
        return new StationView.Part[] {new StationView.Part("anvil_" + action, .5F, .5F, .5F, station.facing(), 0, true)};
    }
}
