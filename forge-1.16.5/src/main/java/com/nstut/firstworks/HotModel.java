package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.model.*;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import java.util.ArrayList;
import java.util.List;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "firstworks", value = net.minecraftforge.api.distmarker.Dist.CLIENT,
        bus = net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus.MOD)
public final class HotModel extends BakedModelWrapper<IBakedModel> {
    private final int color;

    private HotModel(IBakedModel model, int color) {
        super(model);
        this.color = color;
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent public static void bake(ModelBakeEvent event) {
        BarkPixels.clear();
        event.getModelRegistry().replaceAll((id, base) -> id instanceof ModelResourceLocation
                && "inventory".equals(((ModelResourceLocation) id).getVariant()) && base.getClass() == SimpleBakedModel.class
                ? new HotModel(base, 0) : base);
    }

    @Override public ItemOverrideList getOverrides() {
        return new ItemOverrideList() {
            @Override public IBakedModel resolve(IBakedModel ignored, ItemStack stack,
                    net.minecraft.client.world.ClientWorld world, net.minecraft.entity.LivingEntity entity) {
                IBakedModel base = originalModel.getOverrides().resolve(originalModel, stack, world, entity);
                if (base == null || base.getClass() != SimpleBakedModel.class || !HotItems.hasHeat(stack)) return base;
                net.minecraft.client.world.ClientWorld clock = world != null ? world : Minecraft.getInstance().level;
                if (clock == null) return base;
                int tint = HeatColor.color(HotItems.heat(stack, clock.getGameTime()), HotItems.maximum(stack));
                return tint == 0 ? base : new HotModel(base, tint);
            }
        };
    }

    @Override public IBakedModel handlePerspective(ItemCameraTransforms.TransformType type,
                                                    com.mojang.blaze3d.matrix.MatrixStack matrices) {
        originalModel.handlePerspective(type, matrices);
        return this;
    }

    @Override public List<BakedQuad> getQuads(net.minecraft.block.BlockState state, net.minecraft.util.Direction side, java.util.Random seed) {
        List<BakedQuad> base = originalModel.getQuads(state, side, seed);
        if (color == 0 || base.isEmpty()) return base;
        List<BakedQuad> result = new ArrayList<>(base.size());
        for (BakedQuad quad : base) {
            int[] data = quad.getVertices().clone();
            int stride = data.length / 4;
            int colorOffset = 3;
            for (int i = 0; i < 4; i++) {
                int offset = i * stride + colorOffset;
                data[offset] = HeatColor.blend(data[offset], color);
                data[i * stride + 6] = 0x00f000f0;
            }
            result.add(new BakedQuad(data, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), false));
        }
        return result;
    }
}
