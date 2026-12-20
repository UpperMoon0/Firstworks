package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import java.util.ArrayList;
import java.util.List;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "firstworks", value = net.minecraftforge.fml.relauncher.Side.CLIENT)
public final class HotModel extends BakedModelWrapper<IBakedModel> {
    private final int color;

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
                if (base == null || !supported(base) || !HotItems.hasHeat(stack)) return base;
                net.minecraft.world.World clock = world != null ? world : Minecraft.getMinecraft().world;
                if (clock == null) return base;
                int tint = HeatColor.color(HotItems.heat(stack, clock.getTotalWorldTime()), HotItems.maximum(stack));
                return tint == 0 ? base : new HotModel(base, tint);
            }
        };
    }

    @Override public org.apache.commons.lang3.tuple.Pair<? extends IBakedModel, javax.vecmath.Matrix4f>
            handlePerspective(ItemCameraTransforms.TransformType type) {
        return org.apache.commons.lang3.tuple.Pair.of(this, originalModel.handlePerspective(type).getRight());
    }

    @Override public List<BakedQuad> getQuads(net.minecraft.block.state.IBlockState state, net.minecraft.util.EnumFacing side, long seed) {
        List<BakedQuad> base = originalModel.getQuads(state, side, seed);
        if (color == 0 || base.isEmpty()) return base;
        List<BakedQuad> result = new ArrayList<>(base.size());
        for (BakedQuad quad : base) {
            if (!quad.getFormat().hasColor()) {
                result.add(quad);
                continue;
            }
            int[] data = quad.getVertexData().clone();
            int stride = quad.getFormat().getIntegerSize();
            int colorOffset = quad.getFormat().getColorOffset() / 4;
            for (int i = 0; i < 4; i++) {
                int offset = i * stride + colorOffset;
                data[offset] = HeatColor.blend(data[offset], color);
            }
            result.add(new BakedQuad(data, quad.getTintIndex(), quad.getFace(), quad.getSprite(), false, quad.getFormat()));
        }
        return result;
    }
}
