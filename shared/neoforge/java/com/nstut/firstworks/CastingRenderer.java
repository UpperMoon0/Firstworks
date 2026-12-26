package com.nstut.firstworks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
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

public final class CastingRenderer implements BlockEntityRenderer<CastingEntity, CastingRenderer.State> {
    private final ItemModelResolver resolver;

    CastingRenderer(BlockEntityRendererProvider.Context context) {
        resolver = context.itemModelResolver();
    }

    static final class State extends BlockEntityRenderState {
        final ItemStackRenderState model = new ItemStackRenderState();
        TextureAtlasSprite sprite;
        int kind, amount, links, color;
        boolean glow;
        float height;
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(CastingEntity entity, State state, float partial,
                                              Vec3 camera, CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partial, camera, overlay);
        state.model.clear();
        state.sprite = null;
        var block = entity.getBlockState();
        int kind = CastingBlock.kind(block);
        if (kind < 0) return;
        var tank = entity.contents;
        if (tank.amount == 0 || kind == Foundry.MOLD && block.getValue(CastingBlock.STAGE) == Foundry.READY) {
            state.height = kind == Foundry.MOLD ? .29F : .65F;
            resolver.updateForTopItem(state.model, CastingBlock.item(tank.item), ItemDisplayContext.FIXED, entity.getLevel(), null, 0);
            return;
        }
        var fluid = BarrelFluids.resolve(tank.fluid);
        if (fluid == null) return;
        var surface = net.minecraft.client.Minecraft.getInstance().getModelManager()
                .getFluidStateModelSet().get(fluid.defaultFluidState());
        var source = surface.fluidTintSource();
        var resource = net.neoforged.neoforge.transfer.fluid.FluidResource.of(fluid);
        int color = source == null ? -1 : source.colorAsStack(resource.toStack(tank.amount));
        if (fluid == net.minecraft.world.level.material.Fluids.WATER)
            color = net.minecraft.client.renderer.BiomeColors.getAverageWaterColor((net.minecraft.client.multiplayer.ClientLevel) entity.getLevel(), entity.getBlockPos());
        state.sprite = surface.stillMaterial().sprite();
        state.color = color >>> 24 == 0 ? color | 0xff000000 : color;
        state.kind = kind;
        state.amount = tank.amount;
        state.links = tank.visibleLinks(kind, CastingBlock.links(block));
        state.glow = tank.glow && !tank.frozen;
    }

    @Override public void submit(State state, PoseStack matrices, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.sprite == null) {
            if (state.model.isEmpty()) return;
            matrices.pushPose();
            matrices.translate(.5F, state.height, .5F);
            matrices.mulPose(Axis.XP.rotationDegrees(90));
            matrices.scale(.65F, .55F, .5F);
            state.model.submit(matrices, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            matrices.popPose();
            return;
        }
        int light = state.glow ? net.minecraft.util.LightCoordsUtil.FULL_BRIGHT : state.lightCoords;
        collector.submitCustomGeometry(matrices, net.minecraft.client.renderer.Sheets.translucentItemSheet(),
                (pose, buffer) -> Foundry.draw(state.kind, state.amount, state.links, (x, y, z, u, v) ->
                        buffer.addVertex(pose, x, y, z).setColor(state.color)
                                .setUv(state.sprite.getU(u), state.sprite.getV(v))
                                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0)));
    }
}
