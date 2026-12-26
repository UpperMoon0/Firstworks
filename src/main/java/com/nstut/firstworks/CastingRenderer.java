package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.math.Axis;

public final class CastingRenderer implements BlockEntityRenderer<CastingEntity> {
    public CastingRenderer(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context context) {}
    @Override public void render(CastingEntity entity, float partial, PoseStack matrices,
                                 MultiBufferSource buffers, int light, int overlay) {
        Minecraft client = Minecraft.getInstance();
        net.minecraft.world.level.block.state.BlockState state = entity.getBlockState();
        int kind = CastingBlock.kind(state);
        if (kind < 0) return;
        Foundry.Tank tank = entity.contents;
        if (tank.amount == 0 || kind == Foundry.MOLD && state.getValue(CastingBlock.STAGE) == Foundry.READY) {
            if (tank.item.isEmpty()) return;
            matrices.pushPose();
            matrices.translate(.5, kind == Foundry.MOLD ? .29 : .65, .5);
            matrices.mulPose(Axis.XP.rotationDegrees(90));
            matrices.scale(.65F, .55F, .5F);
            client.getItemRenderer().renderStatic(CastingBlock.item(tank.item), net.minecraft.world.item.ItemDisplayContext.FIXED,
                    light, overlay, matrices, buffers, entity.getLevel(), 0);
            matrices.popPose();
            return;
        }
        if (!CastingBlock.validFluid(tank.fluid)) return;
        var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.get(net.minecraft.resources.ResourceLocation.parse(tank.fluid));
        net.neoforged.neoforge.fluids.FluidStack stack = new net.neoforged.neoforge.fluids.FluidStack(fluid, tank.amount);
        var properties = net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions.of(fluid);
        var sprite = net.neoforged.neoforge.client.textures.FluidSpriteCache.getSprite(properties.getStillTexture(stack));
        int tint = fluid == net.minecraft.world.level.material.Fluids.WATER
                ? net.minecraft.client.renderer.BiomeColors.getAverageWaterColor(entity.getLevel(), entity.getBlockPos())
                : properties.getTintColor(stack);
        var out = buffers.getBuffer(net.minecraft.client.renderer.Sheets.translucentItemSheet());
        int brightness = !tank.frozen && tank.glow ? 15728880 : light;
        int alpha = tint >>> 24 == 0 ? 255 : tint >>> 24;
        Foundry.draw(kind, tank.amount, tank.visibleLinks(kind, CastingBlock.links(state)), (x, y, z, u, v) ->
                out.addVertex(matrices.last().pose(), x, y, z).setColor(tint >> 16 & 255, tint >> 8 & 255, tint & 255, alpha)
                        .setUv(sprite.getU(u), sprite.getV(v)).setOverlay(overlay).setLight(brightness)
                        .setNormal(matrices.last(), 0, 1, 0));
    }
}
