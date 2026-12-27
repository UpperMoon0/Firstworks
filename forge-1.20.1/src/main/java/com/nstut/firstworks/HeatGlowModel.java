package com.nstut.firstworks;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.IQuadTransformer;
import net.minecraftforge.client.model.QuadTransformers;
import java.util.ArrayList;
import java.util.List;

/** Derives an emissive overlay from the item's own quads, preserving its texture and silhouette. */
@Mod.EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class HeatGlowModel extends BakedModelWrapper<BakedModel> {
    private final int heat;
    private final boolean gui;
    private final BakedModel workpiece;
    public HeatGlowModel(BakedModel original) { this(original, 0); }
    private HeatGlowModel(BakedModel original, int heat) { this(original, heat, false); }
    private HeatGlowModel(BakedModel original, int heat, boolean gui) { this(original, heat, gui, null); }
    private HeatGlowModel(BakedModel original, int heat, boolean gui, BakedModel workpiece) {
        super(original);
        this.heat = heat;
        this.gui = gui;
        this.workpiece = workpiece;
    }

    @SubscribeEvent public static void bake(ModelEvent.ModifyBakingResult event) {
        BarkPixels.clear();
        event.getModels().replaceAll((id, model) -> id instanceof ModelResourceLocation key
                && key.getVariant().equals("inventory") && model.getClass() == SimpleBakedModel.class
                ? new HeatGlowModel(model) : model);
    }

    private static final class Workpiece extends BakedModelWrapper<BakedModel> {
        Workpiece(BakedModel source) { super(source); }

        @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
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
                pieces.add(new BakedQuad(data, -1, q.getDirection(), q.getSprite(), false, false));
            }
            return pieces;
        }
    }

    @Override public ItemOverrides getOverrides() {
        return new ItemOverrides() {
            @Override public BakedModel resolve(BakedModel model, ItemStack stack, ClientLevel level, LivingEntity entity, int seed) {
                BakedModel resolved = originalModel.getOverrides().resolve(originalModel, stack, level, entity, seed);
                if (resolved == null) return null;
                if (HotItems.tongs(stack)) {
                    ItemStack item = HotItems.payload(stack);
                    if (!item.isEmpty() && !HotItems.tongs(item)) {
                        BakedModel source = Minecraft.getInstance().getItemRenderer().getModel(item, level, entity, seed);
                        if (!source.isCustomRenderer()) {
                            if (source instanceof HeatGlowModel glow)
                                return new HeatGlowModel(resolved, glow.heat, false, new Workpiece(glow.originalModel));
                            return new HeatGlowModel(resolved, 0, false, new Workpiece(source));
                        }
                    }
                }
                ClientLevel clock = level != null ? level : Minecraft.getInstance().level;
                int color = clock == null || !HotItems.hasHeat(stack) ? 0
                        : HeatColor.color(HotItems.heat(stack, clock.getGameTime()), HotItems.maximum(stack));
                return color != 0 && !resolved.isCustomRenderer() ? new HeatGlowModel(resolved, color) : resolved;
            }
        };
    }
    @Override public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean left) {
        return new HeatGlowModel(originalModel.applyTransform(context, pose, left), heat, context == ItemDisplayContext.GUI, workpiece);
    }
    @Override public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
        if (workpiece != null) {
            var layers = new ArrayList<>(originalModel.getRenderPasses(stack, fabulous));
            layers.add(workpiece);
            if (heat != 0) layers.add(new Overlay(workpiece, heat, gui));
            return layers;
        }
        var passes = originalModel.getRenderPasses(stack, fabulous);
        if (heat == 0) return passes;
        var result = new ArrayList<BakedModel>(passes);
        for (BakedModel pass : passes) result.add(new Overlay(pass, heat, gui));
        return result;
    }
    private static final class Overlay extends BakedModelWrapper<BakedModel> {
        private final int heat;
        private final boolean gui;
        Overlay(BakedModel original, int heat, boolean gui) {
            super(original);
            this.heat = heat;
            this.gui = gui;
        }
        @Override public List<RenderType> getRenderTypes(ItemStack stack, boolean fabulous) {
            return List.of(gui ? HeatRenderType.GUI_GLOW : HeatRenderType.GLOW);
        }
        @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
            return originalModel.getQuads(state, side, random).stream().map(q -> {
                var quad = new BakedQuad(q.getVertices().clone(), -1, q.getDirection(), q.getSprite(), false, false);
                var vertices = quad.getVertices();
                var normal = q.getDirection();
                for (int v = 0; v < 4; v++) {
                    int p = v * IQuadTransformer.STRIDE + IQuadTransformer.POSITION;
                    vertices[p] = Float.floatToRawIntBits(Float.intBitsToFloat(vertices[p]) + normal.getStepX() * 0.0005F);
                    vertices[p + 1] = Float.floatToRawIntBits(Float.intBitsToFloat(vertices[p + 1]) + normal.getStepY() * 0.0005F);
                    vertices[p + 2] = Float.floatToRawIntBits(Float.intBitsToFloat(vertices[p + 2]) + normal.getStepZ() * 0.0005F);
                }
                QuadTransformers.applyingColor(heat).processInPlace(quad);
                QuadTransformers.settingMaxEmissivity().processInPlace(quad);
                return quad;
            }).toList();
        }
    }
}
