package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraftforge.fml.client.registry.ClientRegistry;

public final class CastingRenderer extends TileEntitySpecialRenderer<CastingEntity> {
    @Override public void render(CastingEntity entity, double x, double y, double z, float partial, int destroyStage, float alpha) {
        Minecraft client = Minecraft.getMinecraft();
        net.minecraft.block.state.IBlockState state = entity.getWorld().getBlockState(entity.getPos());
        state = state.getActualState(entity.getWorld(), entity.getPos());
        int kind = CastingBlock.kind(state);
        if (kind < 0) return;
        Foundry.Tank tank = entity.contents;
        if (tank.amount == 0 || kind == Foundry.MOLD && state.getValue(CastingBlock.STAGE) == Foundry.READY) {
            if (tank.item.isEmpty()) return;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + .5, y + (kind == Foundry.MOLD ? .29 : .65), z + .5);
            GlStateManager.rotate(90, 1, 0, 0);
            GlStateManager.scale(.65, .55, .5);
            client.getRenderItem().renderItem(CastingBlock.item(tank.item), ItemCameraTransforms.TransformType.FIXED);
            GlStateManager.popMatrix();
            return;
        }
        if (!CastingBlock.validFluid(tank.fluid)) return;
        net.minecraftforge.fluids.Fluid fluid = BarrelFluids.resolve(tank.fluid);
        net.minecraftforge.fluids.FluidStack stack = new net.minecraftforge.fluids.FluidStack(fluid, tank.amount);
        net.minecraft.client.renderer.texture.TextureAtlasSprite sprite = client.getTextureMapBlocks().getAtlasSprite(fluid.getStill(stack).toString());
        int tint = fluid == net.minecraftforge.fluids.FluidRegistry.WATER
                ? net.minecraft.world.biome.BiomeColorHelper.getWaterColorAtPos(entity.getWorld(), entity.getPos()) : fluid.getColor(stack);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        float oldX = OpenGlHelper.lastBrightnessX, oldY = OpenGlHelper.lastBrightnessY;
        try {
            if (!tank.frozen && tank.glow)
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            bindTexture(net.minecraft.client.renderer.texture.TextureMap.LOCATION_BLOCKS_TEXTURE);
            net.minecraft.client.renderer.Tessellator tess = net.minecraft.client.renderer.Tessellator.getInstance();
            net.minecraft.client.renderer.BufferBuilder out = tess.getBuffer();
            out.begin(7, net.minecraft.client.renderer.vertex.DefaultVertexFormats.POSITION_TEX_COLOR);
            final int color = tint;
            Foundry.draw(kind, tank.amount, tank.visibleLinks(kind, CastingBlock.links(state)), (a, b, c, u, v) ->
                    out.pos(a, b, c).tex(sprite.getInterpolatedU(u * 16), sprite.getInterpolatedV(v * 16))
                            .color(color >> 16 & 255, color >> 8 & 255, color & 255, 255).endVertex());
            tess.draw();
        } finally {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, oldX, oldY);
            GlStateManager.popMatrix();
        }
    }
}
