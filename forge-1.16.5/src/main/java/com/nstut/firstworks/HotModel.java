package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import com.mojang.datafixers.util.Pair;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.RenderTypeLookup;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.model.*;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import java.util.ArrayList;
import java.util.List;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "firstworks", value = net.minecraftforge.api.distmarker.Dist.CLIENT,
        bus = net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus.MOD)
public final class HotModel extends BakedModelWrapper<IBakedModel> {
    private IBakedModel workpiece;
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

    private static final class Workpiece extends BakedModelWrapper<IBakedModel> {
        Workpiece(IBakedModel source) { super(source); }

        @Override public List<BakedQuad> getQuads(net.minecraft.block.BlockState state, net.minecraft.util.Direction side, java.util.Random random) {
            List<BakedQuad> pieces = new ArrayList<>();
            for (BakedQuad q : originalModel.getQuads(state, side, random)) {
                int[] data = q.getVertices().clone();
                for (int v = 0; v < 4; v++) {
                    int start = v * (data.length / 4);
                    for (int axis = 0; axis < 3; axis++) {
                        float value = Float.intBitsToFloat(data[start + axis]);
                        float center = axis == 1 ? .89F : .5F;
                        data[start + axis] = Float.floatToRawIntBits(center + (value - .5F) * .32F);
                    }
                }
                pieces.add(new BakedQuad(data, -1, q.getDirection(), q.getSprite(), false));
            }
            return pieces;
        }
    }

    @Override public ItemOverrideList getOverrides() {
        return new ItemOverrideList() {
            @Override public IBakedModel resolve(IBakedModel ignored, ItemStack stack,
                    net.minecraft.client.world.ClientWorld world, net.minecraft.entity.LivingEntity entity) {
                IBakedModel base = originalModel.getOverrides().resolve(originalModel, stack, world, entity);
                if (base != null && HotItems.tongs(stack)) {
                    ItemStack item = HotItems.payload(stack);
                    if (!item.isEmpty() && !HotItems.tongs(item)) {
                        IBakedModel source = Minecraft.getInstance().getItemRenderer().getModel(item, world, entity);
                        net.minecraft.client.world.ClientWorld level = world == null ? Minecraft.getInstance().level : world;
                        int heat = level == null || !HotItems.hasHeat(item) ? 0
                                : HeatColor.color(HotItems.heat(item, level.getGameTime()), HotItems.maximum(item));
                        HotModel loaded = new HotModel(base, heat);
                        loaded.workpiece = new Workpiece(source instanceof HotModel ? ((HotModel) source).originalModel : source);
                        return loaded;
                    }
                }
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

    private static final class HeatLayer extends RenderType {
        static final RenderType GLOW = create("firstworks_heat", DefaultVertexFormats.NEW_ENTITY, 7, 1536,
                false, true, State.builder().setTextureState(BLOCK_SHEET)
                        .setTransparencyState(LIGHTNING_TRANSPARENCY).setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE).createCompositeState(false));

        private HeatLayer() {
            super("firstworks_heat", DefaultVertexFormats.NEW_ENTITY, 7, 1536, false, true, () -> {}, () -> {});
        }
    }

    @Override public boolean isLayered() { return workpiece != null || color != 0; }

    @Override public List<Pair<IBakedModel, RenderType>> getLayerModels(ItemStack stack, boolean direct) {
        if (workpiece != null) {
            List<Pair<IBakedModel, RenderType>> layers = new ArrayList<>();
            layers.add(Pair.of(originalModel, RenderTypeLookup.getRenderType(stack, direct)));
            layers.add(Pair.of(workpiece, RenderTypeLookup.getRenderType(stack, direct)));
            if (color != 0) layers.add(Pair.of(new HotModel(workpiece, color), HeatLayer.GLOW));
            return layers;
        }
        return java.util.Arrays.asList(Pair.of(originalModel, RenderTypeLookup.getRenderType(stack, direct)),
                Pair.of(this, HeatLayer.GLOW));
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
                data[offset] = HeatColor.rgba(color);
                data[i * stride + 6] = 0x00f000f0;
            }
            result.add(new BakedQuad(data, -1, quad.getDirection(), quad.getSprite(), false));
        }
        return result;
    }
}
