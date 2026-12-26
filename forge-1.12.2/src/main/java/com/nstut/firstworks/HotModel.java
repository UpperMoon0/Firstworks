package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import java.util.ArrayList;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraftforge.client.model.pipeline.LightUtil;
import org.lwjgl.opengl.GL11;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "firstworks", value = net.minecraftforge.fml.relauncher.Side.CLIENT)
public final class HotModel extends BakedModelWrapper<IBakedModel> {
    private final int color;
    private ItemStack workpiece = ItemStack.EMPTY;

    private HotModel(IBakedModel model, int color) {
        super(model);
        this.color = color;
    }

    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent public static void bake(ModelBakeEvent event) {
        BarkPixels.clear();
        for (ModelResourceLocation id : new ArrayList<>(event.getModelRegistry().getKeys())) {
            IBakedModel base = event.getModelRegistry().getObject(id);
            if ("inventory".equals(id.getVariant()) && base != null && supported(base))
                event.getModelRegistry().putObject(id, new HotModel(base, 0));
        }
    }

    private static boolean supported(IBakedModel base) {
        return base.getClass() == SimpleBakedModel.class
                || base.getClass() == net.minecraftforge.client.model.BakedItemModel.class;
    }

    @Override public ItemOverrideList getOverrides() {
        return new ItemOverrideList(java.util.Collections.emptyList()) {
            @Override public IBakedModel handleItemState(IBakedModel ignored, ItemStack stack,
                    net.minecraft.world.World world, net.minecraft.entity.EntityLivingBase entity) {
                IBakedModel base = originalModel.getOverrides().handleItemState(originalModel, stack, world, entity);
                if (base == null || !supported(base)) return base;
                ItemStack item = HotItems.payload(stack);
                if (HotItems.tongs(item)) return base;
                if (item.isEmpty() && !HotItems.hasHeat(stack)) return base;
                net.minecraft.world.World clock = world != null ? world : Minecraft.getMinecraft().world;
                if (clock == null) return base;
                int tint = HeatColor.color(HotItems.heat(stack, clock.getTotalWorldTime()), HotItems.maximum(stack));
                if (item.isEmpty() && tint == 0) return base;
                // 1.12 has one batch per baked model. Only wrap the default renderer.
                TileEntityItemStackRenderer renderer = stack.getItem().getTileEntityItemStackRenderer();
                if (renderer == TileEntityItemStackRenderer.instance)
                    stack.getItem().setTileEntityItemStackRenderer(Emission.INSTANCE);
                else if (renderer != Emission.INSTANCE) return base;
                HotModel result = new HotModel(base, tint);
                result.workpiece = item;
                return result;
            }
        };
    }

    @Override public org.apache.commons.lang3.tuple.Pair<? extends IBakedModel, javax.vecmath.Matrix4f>
            handlePerspective(ItemCameraTransforms.TransformType type) {
        return org.apache.commons.lang3.tuple.Pair.of(this, originalModel.handlePerspective(type).getRight());
    }

    @Override public boolean isBuiltInRenderer() { return !workpiece.isEmpty() || color != 0; }

    private static final class Emission extends TileEntityItemStackRenderer {
        static final Emission INSTANCE = new Emission();

        @Override public void renderByItem(ItemStack stack) {
            Minecraft client = Minecraft.getMinecraft();
            IBakedModel model = client.getRenderItem().getItemModelWithOverrides(stack, client.world, null);
            if (!(model instanceof HotModel) || !model.isBuiltInRenderer()) {
                TileEntityItemStackRenderer.instance.renderByItem(stack);
                return;
            }
            HotModel hot = (HotModel) model;
            // RenderItem has already applied the -0.5 model translation before calling us.
            GL11.glPushMatrix();
            try {
                GL11.glTranslatef(.5F, .5F, .5F);
                client.getRenderItem().renderItem(stack, hot.originalModel);
                if (!hot.workpiece.isEmpty()) {
                    GL11.glTranslatef(0, .39F, 0);
                    GL11.glScalef(.32F, .32F, .32F);
                    client.getRenderItem().renderItem(hot.workpiece,
                            client.getRenderItem().getItemModelWithOverrides(hot.workpiece, client.world, null));
                }
            } finally {
                GL11.glPopMatrix();
            }
            if (hot.color != 0) hot.emit();
        }
    }

    private void emit() {
        float x = OpenGlHelper.lastBrightnessX, y = OpenGlHelper.lastBrightnessY;
        // Scope raw fixed-function state so the Minecraft state cache stays valid.
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDepthMask(false);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuffer();
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.ITEM);
            for (net.minecraft.util.EnumFacing side : net.minecraft.util.EnumFacing.values()) draw(buffer, side);
            draw(buffer, null);
            tessellator.draw();
        } finally {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, x, y);
            GL11.glPopAttrib();
        }
    }

    private void draw(BufferBuilder buffer, net.minecraft.util.EnumFacing side) {
        for (BakedQuad quad : originalModel.getQuads(null, side, 0L)) LightUtil.renderQuadColor(buffer, quad, color);
    }
}
