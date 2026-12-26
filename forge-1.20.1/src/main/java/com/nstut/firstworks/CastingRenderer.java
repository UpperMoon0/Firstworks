package com.nstut.firstworks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public final class CastingRenderer implements BlockEntityRenderer<CastingEntity> {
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
        var fluid = BarrelFluids.resolve(tank.fluid);
        net.minecraftforge.fluids.FluidStack stack = new net.minecraftforge.fluids.FluidStack(fluid, tank.amount);
        var properties = net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions.of(fluid);
        var sprite = client.getTextureAtlas(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS).apply(properties.getStillTexture(stack));
        int tint = fluid == net.minecraft.world.level.material.Fluids.WATER
                ? net.minecraft.client.renderer.BiomeColors.getAverageWaterColor(entity.getLevel(), entity.getBlockPos())
                : properties.getTintColor(stack);
        var out = buffers.getBuffer(net.minecraft.client.renderer.Sheets.translucentCullBlockSheet());
        int brightness = !tank.frozen && tank.glow ? 15728880 : light;
        int alpha = tint >>> 24 == 0 ? 255 : tint >>> 24;
        Foundry.draw(kind, tank.amount, tank.visibleLinks(kind, CastingBlock.links(state)), (x, y, z, u, v) ->
                out.vertex(matrices.last().pose(), x, y, z).color(tint >> 16 & 255, tint >> 8 & 255, tint & 255, alpha)
                        .uv(sprite.getU(u * 16), sprite.getV(v * 16)).overlayCoords(overlay).uv2(brightness)
                        .normal(matrices.last().normal(), 0, 1, 0).endVertex());
    }
}
