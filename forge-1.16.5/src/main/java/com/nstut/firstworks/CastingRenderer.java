package com.nstut.firstworks;

import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.model.ItemCameraTransforms;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

public final class CastingRenderer extends TileEntityRenderer<CastingEntity> {
    CastingRenderer(TileEntityRendererDispatcher renderer) { super(renderer); }
    @Override public void render(CastingEntity entity, float partial, MatrixStack matrices,
                                 IRenderTypeBuffer buffers, int light, int overlay) {
        Minecraft client = Minecraft.getInstance();
        net.minecraft.block.BlockState state = entity.getBlockState();
        int kind = CastingBlock.kind(state);
        if (kind < 0) return;
        Foundry.Tank tank = entity.contents;
        if (tank.amount == 0 || kind == Foundry.MOLD && state.getValue(CastingBlock.STAGE) == Foundry.READY) {
            if (tank.item.isEmpty()) return;
            matrices.pushPose();
            matrices.translate(.5, kind == Foundry.MOLD ? .29 : .65, .5);
            matrices.mulPose(Vector3f.XP.rotationDegrees(90));
            matrices.scale(.65F, .55F, .5F);
            client.getItemRenderer().renderStatic(CastingBlock.item(tank.item), ItemCameraTransforms.TransformType.FIXED, light, overlay, matrices, buffers);
            matrices.popPose();
            return;
        }
        if (!CastingBlock.validFluid(tank.fluid)) return;
        net.minecraft.fluid.Fluid fluid = BarrelFluids.resolve(tank.fluid);
        net.minecraftforge.fluids.FluidStack stack = new net.minecraftforge.fluids.FluidStack(fluid, tank.amount);
        net.minecraft.client.renderer.texture.TextureAtlasSprite sprite = client.getTextureAtlas(net.minecraft.inventory.container.PlayerContainer.BLOCK_ATLAS)
                .apply(fluid.getAttributes().getStillTexture(stack));
        int tint = fluid == net.minecraft.fluid.Fluids.WATER
                ? net.minecraft.world.biome.BiomeColors.getAverageWaterColor(entity.getLevel(), entity.getBlockPos())
                : fluid.getAttributes().getColor(stack);
        com.mojang.blaze3d.vertex.IVertexBuilder out = buffers.getBuffer(net.minecraft.client.renderer.Atlases.translucentCullBlockSheet());
        int brightness = !tank.frozen && tank.glow ? 15728880 : light;
        int alpha = tint >>> 24 == 0 ? 255 : tint >>> 24;
        Foundry.draw(kind, tank.amount, tank.visibleLinks(kind, CastingBlock.links(state)), (x, y, z, u, v) ->
                out.vertex(matrices.last().pose(), x, y, z).color(tint >> 16 & 255, tint >> 8 & 255, tint & 255, alpha)
                        .uv(sprite.getU(u * 16), sprite.getV(v * 16)).overlayCoords(overlay).uv2(brightness)
                        .normal(matrices.last().normal(), 0, 1, 0).endVertex());
    }
}
