package com.nstut.firstworks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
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

    static boolean hasStage(String name) {
        var models = net.minecraft.client.Minecraft.getInstance().getModelManager();
        return models.getItemModel(net.minecraft.resources.Identifier.parse(name))
                != models.getItemModel(net.minecraft.resources.Identifier.parse("firstworks:absent_model"));
    }

    private StationRenderer(BlockEntityRendererProvider.Context context) {
        resolver = context.itemModelResolver();
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ManualStation.TYPE.get(), StationRenderer::new);
        event.registerBlockEntityRenderer(WeavingLoom.TYPE.get(), StationRenderer::new);
        event.registerBlockEntityRenderer(WorkshopBarrel.TYPE.get(), StationRenderer::new);
        event.registerBlockEntityRenderer(CastingEntity.TYPE.get(), CastingRenderer::new);
        event.registerBlockEntityRenderer(HeatStation.TYPE.get(), StationRenderer::new);
    }

    static final class State extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        StationView.Pose pose, secondaryPose;
        StationView.Part[] parts;
        final ItemStackRenderState secondary = new ItemStackRenderState();
        final ItemStackRenderState[] models = {
            new ItemStackRenderState(), new ItemStackRenderState(), new ItemStackRenderState(),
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
        boolean loom = station.display instanceof LoomView && !station.secondary.isEmpty();
        HotModel.LayerCapture fabric = loom ? new HotModel.LayerCapture(state.secondary) : null;
        if (loom) state.secondary.clear();
        resolver.updateForTopItem(loom ? fabric : state.secondary, station.secondary, ItemDisplayContext.FIXED,
                station.getLevel(), null, station.getBlockPos().hashCode());
        state.parts = HeldWorkClient.parts(station, partial);
        for (int i = 0; i < state.parts.length; i++) {
            var model = models.computeIfAbsent(state.parts[i].model, name -> {
                var stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK);
                stack.set(net.minecraft.core.component.DataComponents.ITEM_MODEL,
                        name.contains(":") ? net.minecraft.resources.Identifier.parse(name)
                                : net.minecraft.resources.Identifier.fromNamespaceAndPath("firstworks", name));
                return stack;
            });
            var part = state.models[i];
            if (station.display instanceof BarrelView view && !view.fluid.isEmpty()) {
                part.clear();
                var capture = new HotModel.LayerCapture(part);
                resolver.updateForTopItem(capture, model, ItemDisplayContext.NONE, station.getLevel(), null, 0);
                var fluid = BarrelFluids.resolve(view.fluid);
                if (fluid != null && capture.layer != null && !capture.layer.prepareQuadList().isEmpty()) {
                    var surface = net.minecraft.client.Minecraft.getInstance().getModelManager()
                            .getFluidStateModelSet().get(fluid.defaultFluidState());
                    var source = surface.fluidTintSource();
                    var resource = view.surfaceData instanceof net.minecraft.core.component.DataComponentPatch patch
                            ? net.neoforged.neoforge.transfer.fluid.FluidResource.of(fluid, patch)
                            : net.neoforged.neoforge.transfer.fluid.FluidResource.of(fluid);
                    int color = source == null ? -1 : source.colorAsStack(resource.toStack(view.surfaceAmount));
                    retexture(capture.layer, capture.layer.prepareQuadList().getFirst().materialInfo(), surface.stillMaterial().sprite(), color);
                }
            } else if (LoomView.usesWood(state.parts[i], station.secondary.isEmpty())) {
                part.clear();
                var capture = new HotModel.LayerCapture(part);
                resolver.updateForTopItem(capture, model, ItemDisplayContext.NONE, station.getLevel(), null, 0);
                if (capture.layer != null && !capture.layer.prepareQuadList().isEmpty()) {
                    var client = net.minecraft.client.Minecraft.getInstance();
                    var wood = client.getModelManager().getBlockStateModelSet()
                            .getParticleMaterial(station.getBlockState(), client.level, station.getBlockPos());
                    retexture(capture.layer, capture.layer.prepareQuadList().getFirst().materialInfo(), wood.sprite(),
                            state.parts[i].highlighted ? LoomView.GOLD : -1);
                }
            } else if (loom && fabric.layer != null && !fabric.layer.prepareQuadList().isEmpty()) {
                part.clear();
                var capture = new HotModel.LayerCapture(part);
                resolver.updateForTopItem(capture, model, ItemDisplayContext.NONE, station.getLevel(), null, 0);
                if (capture.layer != null) weave(capture.layer, fabric.layer, state.parts[i]);
            } else resolver.updateForTopItem(part, model, ItemDisplayContext.NONE, station.getLevel(), null, 0);
        }
        if (loom) state.secondary.clear();
        if (state.parts.length > 0 && state.parts[0].model.contains(":")) state.item.clear();
        state.pose = station.pose(partial);
        state.secondaryPose = station.display.secondaryPose();
        state.facing = station.facing();
        state.lightCoords = Math.max(state.lightCoords & 0xffff, station.display.glow << 4) | (state.lightCoords & 0xffff0000);
    }

    static void weave(ItemStackRenderState.LayerRenderState part, ItemStackRenderState.LayerRenderState fabric) {
        weave(part, fabric, null);
    }

    private static void weave(ItemStackRenderState.LayerRenderState part, ItemStackRenderState.LayerRenderState fabric,
                              StationView.Part geometry) {
        var source = fabric.prepareQuadList().getFirst().materialInfo();
        int color = fabric.tintLayers().isEmpty() ? -1 : fabric.tintLayers().getInt(0) | 0xff000000;
        retexture(part, source, source.sprite(), geometry != null && geometry.highlighted ? LoomView.GOLD : color, geometry);
    }

    private static void retexture(ItemStackRenderState.LayerRenderState part, BakedQuad.MaterialInfo source,
                                  TextureAtlasSprite sprite, int color) {
        retexture(part, source, sprite, color, null);
    }

    private static void retexture(ItemStackRenderState.LayerRenderState part, BakedQuad.MaterialInfo source,
                                  TextureAtlasSprite sprite, int color, StationView.Part geometry) {
        int tint = part.tintLayers().size();
        part.tintLayers().add(color);
        var material = new BakedQuad.MaterialInfo(sprite, source.layer(), source.itemRenderType(),
                tint, true, 0, false);
        part.prepareQuadList().replaceAll(q -> new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(),
                uv(q, 0, sprite, geometry), uv(q, 1, sprite, geometry), uv(q, 2, sprite, geometry), uv(q, 3, sprite, geometry), q.direction(),
                material, q.bakedNormals(), q.bakedColors()));
    }

    private static long uv(BakedQuad quad, int i, TextureAtlasSprite sprite, StationView.Part geometry) {
        var base = quad.materialInfo().sprite();
        float u = (UVPair.unpackU(quad.packedUV(i)) - base.getU0()) / (base.getU1() - base.getU0());
        float v = (UVPair.unpackV(quad.packedUV(i)) - base.getV0()) / (base.getV1() - base.getV0());
        u = LoomView.textureU(geometry, u, quad.direction().getAxis() == net.minecraft.core.Direction.Axis.X);
        return UVPair.pack(sprite.getU(u), sprite.getV(LoomView.textureV(geometry, v)));
    }

    @Override public void submit(State state, PoseStack matrices, SubmitNodeCollector collector, CameraRenderState camera) {
        for (int i = 0; i < state.parts.length; i++) {
            StationView.Part part = state.parts[i];
            matrices.pushPose();
            matrices.translate(part.x, part.y, part.z);
            matrices.mulPose(Axis.YP.rotationDegrees(part.rotation));
            matrices.mulPose(Axis.ZP.rotationDegrees(part.tilt));
            matrices.translate(part.offsetX, 0F, 0F);
            matrices.scale(part.scaleX, part.scaleY, part.scaleZ);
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
