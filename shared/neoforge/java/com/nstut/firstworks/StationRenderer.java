package com.nstut.firstworks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT)
public final class StationRenderer implements BlockEntityRenderer<VisibleStation, StationRenderer.State> {
    private final ItemModelResolver resolver;
    private final java.util.Map<String, net.minecraft.world.item.ItemStack> models = new java.util.HashMap<>();

    private StationRenderer(BlockEntityRendererProvider.Context context) {
        resolver = context.itemModelResolver();
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ManualStation.TYPE.get(), StationRenderer::new);
        event.registerBlockEntityRenderer(WeavingLoom.TYPE.get(), StationRenderer::new);
        event.registerBlockEntityRenderer(WorkshopBarrel.TYPE.get(), StationRenderer::new);
        event.registerBlockEntityRenderer(HeatStation.TYPE.get(), StationRenderer::new);
    }

    static final class State extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        StationView.Pose pose, secondaryPose;
        StationView.Part[] parts;
        final ItemStackRenderState secondary = new ItemStackRenderState();
        final ItemStackRenderState[] models = {
            new ItemStackRenderState(), new ItemStackRenderState(), new ItemStackRenderState()
        };
        float facing;
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(VisibleStation station, State state, float partial,
                                              Vec3 camera, CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(station, state, partial, camera, overlay);
        resolver.updateForTopItem(state.item, station.visible, ItemDisplayContext.FIXED,
                station.getLevel(), null, station.getBlockPos().hashCode());
        resolver.updateForTopItem(state.secondary, station.secondary, ItemDisplayContext.FIXED,
                station.getLevel(), null, station.getBlockPos().hashCode());
        state.parts = HeldWorkClient.parts(station, partial);
        for (int i = 0; i < state.parts.length; i++) {
            var model = models.computeIfAbsent(state.parts[i].model, name -> {
                var stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK);
                stack.set(net.minecraft.core.component.DataComponents.ITEM_MODEL,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("firstworks", name));
                return stack;
            });
            resolver.updateForTopItem(state.models[i], model, ItemDisplayContext.NONE, station.getLevel(), null, 0);
        }
        state.pose = station.pose(partial);
        state.secondaryPose = station.display.secondaryPose();
        state.facing = station.facing();
        state.lightCoords = Math.max(state.lightCoords & 0xffff, station.display.glow << 4) | (state.lightCoords & 0xffff0000);
    }

    @Override public void submit(State state, PoseStack matrices, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int i = 0; i < state.parts.length; i++) {
            StationView.Part part = state.parts[i];
            matrices.pushPose();
            matrices.translate(part.x, part.y, part.z);
            matrices.mulPose(Axis.YP.rotationDegrees(part.rotation));
            matrices.mulPose(Axis.ZP.rotationDegrees(part.tilt));
            matrices.translate(part.offsetX, 0F, 0F);
            matrices.scale(part.scaleX, part.scaleY, 1F);
            state.models[i].submit(matrices, collector, part.emissive ? net.minecraft.util.LightCoordsUtil.FULL_BRIGHT
                    : state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            matrices.popPose();
        }
        submitItem(state, matrices, collector, state.secondary, state.secondaryPose);
        submitItem(state, matrices, collector, state.item, state.pose);
    }

    private static void submitItem(State state, PoseStack matrices, SubmitNodeCollector collector,
                                   ItemStackRenderState stack, StationView.Pose pose) {
        if (stack.isEmpty()) return;
        float facing = state.facing;
        matrices.pushPose();
        matrices.translate(pose.x, pose.y, .5F);
        matrices.mulPose(Axis.YP.rotationDegrees(facing));
        matrices.translate(0F, 0F, pose.z - .5F);
        matrices.mulPose(Axis.YP.rotationDegrees(pose.rotation));
        if (pose.flat) matrices.mulPose(Axis.XP.rotationDegrees(90F));
        matrices.scale(pose.width, pose.height, pose.depth);
        stack.submit(matrices, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        matrices.popPose();
    }
}
