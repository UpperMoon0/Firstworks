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
    private static final LoomGrip<BlockPos> GRIP = new LoomGrip<>();

    // Forge 1.12 fires input events after updating keybindings but before processKeyBinds.
    // Temporarily consume only the use binding and restore its physical state at tick end.
    private static boolean suppressed;

    @SubscribeEvent public static void input(net.minecraftforge.fml.common.gameevent.InputEvent event) {
        suppressUse(Minecraft.getMinecraft());
    }

    private static void suppressUse(Minecraft mc) {
        net.minecraft.client.settings.KeyBinding use = mc.gameSettings.keyBindUseItem;
        if (!use.isKeyDown() || update(mc, false) == null) return;
        while (use.isPressed()) { /* drain queued vanilla uses */ }
        net.minecraft.client.settings.KeyBinding.setKeyBindState(use.getKeyCode(), false);
        suppressed = true;
    }

    private static java.lang.ref.WeakReference<Object> lastPlayer = new java.lang.ref.WeakReference<>(null);
    private static int lastPreference = -1;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player != null && mc.getConnection() != null) {
            int preference = PortSettings.active.mortarTapPreference;
            if (lastPlayer.get() != mc.player || lastPreference != preference) {
                HeldWork.CHANNEL.sendToServer(new HeldWork(new BlockPos(0, 0, 0), false, false, preference));
                lastPlayer = new java.lang.ref.WeakReference<>(mc.player);
                lastPreference = preference;
            }
        }
        if (event.phase == TickEvent.Phase.START) {
            suppressUse(mc);
            return;
        }
        if (suppressed) {
            suppressed = false;
            net.minecraft.client.settings.KeyBinding use = mc.gameSettings.keyBindUseItem;
            if (mc.inGameHasFocus && use.isActiveAndMatches(use.getKeyCode())
                    && net.minecraft.client.settings.GameSettings.isKeyDown(use))
                net.minecraft.client.settings.KeyBinding.setKeyBindState(use.getKeyCode(), true);
        }
        update(mc, true);
    }

    private static BlockPos update(Minecraft mc, boolean sample) {
        boolean using = mc.getConnection() != null && mc.player != null
                && mc.world != null && mc.currentScreen == null && !mc.isGamePaused() && mc.gameSettings.keyBindUseItem.isKeyDown()
                && mc.player.getHeldItemMainhand().isEmpty() && !mc.player.isSneaking();
        BlockPos target = using && mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == RayTraceResult.Type.BLOCK ? mc.objectMouseOver.getBlockPos() : null;
        BlockPos held = GRIP.update(mc.world, using, target,
                pos -> mc.world.getTileEntity(pos) instanceof WeavingLoomEntity
                        && WeavingLoom.track(mc.world, pos, mc.world.getBlockState(pos), mc.player) != null,
                pos -> {
                    Object blockEntity = mc.world.getTileEntity(pos);
                    if (!(blockEntity instanceof WeavingLoomEntity)) return false;
                    WeavingLoomEntity loom = (WeavingLoomEntity) blockEntity;
                    if (!(loom.display instanceof LoomView)) return false;
                    LoomView view = (LoomView) loom.display;
                    return view.canGrab() && shuttleHit(loom, view);
                },
                pos -> {
                    if (mc.getConnection() != null) HeldWork.CHANNEL.sendToServer(new HeldWork(pos, false));
                });
        if (sample) {
            BlockPos current = held;
            if (current == null && target != null && mc.world.getTileEntity(target) instanceof ManualStationEntity
                    && ((ManualStation) mc.world.getBlockState(target).getBlock()).name().equals("mortar_and_pestle"))
                current = target;
            if (current != null) HeldWork.CHANNEL.sendToServer(new HeldWork(current, true, PortSettings.active.loomInputAssistance));
        }
        return held;
    }

    @SubscribeEvent public static void tooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent event) {
        if (event.getItemStack().getItem() instanceof net.minecraft.item.ItemBlock) {
            Object block = ((net.minecraft.item.ItemBlock) event.getItemStack().getItem()).getBlock();
            if (block instanceof WeavingLoom) {
                event.getToolTip().add(net.minecraft.client.resources.I18n.format("hint.firstworks.loom.controls"));
                event.getToolTip().add(net.minecraft.client.resources.I18n.format("hint.firstworks.loom.retrieve"));
            } else if (block instanceof ManualStation && "mortar_and_pestle".equals(((ManualStation) block).name())) {
                event.getToolTip().add(net.minecraft.client.resources.I18n.format("hint.firstworks.handheld_mortar.controls"));
            } else if (block instanceof HeatStation) {
                HeatInventory.Station kind = HeatStation.kind(((HeatStation) block).getDefaultState());
                if (kind == HeatInventory.Station.KILN || kind == HeatInventory.Station.CRUCIBLE_FURNACE)
                    event.getToolTip().add(net.minecraft.client.resources.I18n.format("hint.firstworks.workshop.ignite"));
            }
        }
        if (event.getItemStack().getItem() instanceof HandSpindle)
            event.getToolTip().add(net.minecraft.util.text.TextFormatting.GRAY + net.minecraft.client.resources.I18n.format(SpindleWork.TIP));
        String itemId = WorkshopItems.INSTANCE.id(event.getItemStack());
        if (WorkshopCraft.RAW.equals(itemId) || WorkshopCraft.CLEAN.equals(itemId)) {
            int dye = WorkshopItems.INSTANCE.color(event.getItemStack());
            event.getToolTip().add(net.minecraft.util.text.TextFormatting.GRAY + net.minecraft.client.resources.I18n.format("color.firstworks." + dye));
        }
        String materialTip = MaterialTips.key(itemId);
        if (materialTip != null)
            event.getToolTip().add(net.minecraft.util.text.TextFormatting.GRAY + net.minecraft.client.resources.I18n.format(materialTip));
        if (event.getEntityPlayer() == null) return;
        net.minecraft.item.ItemStack stack = event.getItemStack();
        net.minecraft.item.ItemStack contents = HotItems.payload(stack);
        if (!contents.isEmpty()) { event.getToolTip().add(net.minecraft.client.resources.I18n.format("tooltip.firstworks.tongs_payload", contents.getDisplayName())); stack = contents; }
        net.minecraft.world.World level = event.getEntityPlayer().world;
        if (stack.isEmpty() || level == null) return;
        ManualRecipe forge = LegacyProcesses.active.previewForge(stack);
        boolean heatable = LegacyProcesses.active.capacity(stack) > 0;
        if (Treatments.locked(stack)) event.getToolTip().add(net.minecraft.client.resources.I18n.format("heat.firstworks.locked"));
        if (!heatable && !HotItems.hasHeat(stack)) return;
        if (!contents.isEmpty() && PortSettings.active.requireHeatProtection && PortSettings.active.burnDamageMultiplier > 0
                && HotItems.heat(contents, level.getTotalWorldTime()) >= PortSettings.active.hotHandlingThresholdCelsius)
            event.getToolTip().add(net.minecraft.client.resources.I18n.format("hint.firstworks.tongs.hot"));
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
