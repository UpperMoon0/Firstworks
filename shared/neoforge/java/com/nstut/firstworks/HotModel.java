package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import org.joml.Vector3f;
import org.joml.Vector3fc;

@EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT)
public final class HotModel implements ItemModel {
    private final ItemModel base;

    private HotModel(ItemModel base) { this.base = base; }

    @SubscribeEvent public static void bake(ModelEvent.ModifyBakingResult event) {
        BarkPixels.clear();
        event.getBakingResult().itemStackModels().replaceAll((id, model) ->
                model.getClass() == CuboidItemModelWrapper.class ? new HotModel(model) : model);
    }

    @Override public void update(ItemStackRenderState output, ItemStack stack, ItemModelResolver resolver,
                                 ItemDisplayContext context, ClientLevel level, ItemOwner owner, int seed) {
        ClientLevel clock = level != null ? level : Minecraft.getInstance().level;
        int color = clock == null || !HotItems.hasHeat(stack) ? 0
                : HeatColor.color(HotItems.heat(stack, clock.getGameTime()), HotItems.maximum(stack));
        if (color == 0) {
            base.update(output, stack, resolver, context, level, owner, seed);
            return;
        }
        LayerCapture capture = new LayerCapture(output);
        base.update(capture, stack, resolver, context, level, owner, seed);
        var layer = capture.layer;
        var quads = layer.prepareQuadList();
        int tint = layer.tintLayers().size();
        layer.tintLayers().add(color);
        output.setAnimated();
        output.appendModelIdentityElement(color);
        for (int i = 0, size = quads.size(); i < size; i++) {
            var q = quads.get(i);
            var sprite = q.materialInfo().sprite();
            var sheet = sprite.atlasLocation().equals(TextureAtlas.LOCATION_BLOCKS)
                    ? Sheets.translucentBlockItemSheet() : Sheets.translucentItemSheet();
            var material = new BakedQuad.MaterialInfo(sprite, ChunkSectionLayer.TRANSLUCENT,
                    sheet, tint, false, 15, false);
            quads.add(new BakedQuad(offset(q, 0), offset(q, 1), offset(q, 2), offset(q, 3),
                    q.packedUV0(), q.packedUV1(), q.packedUV2(), q.packedUV3(), q.direction(),
                    material, q.bakedNormals(), q.bakedColors()));
        }
    }

    private static Vector3fc offset(BakedQuad quad, int index) {
        var d = quad.direction();
        return new Vector3f(quad.position(index)).add(d.getStepX() * .0005F, d.getStepY() * .0005F, d.getStepZ() * .0005F);
    }

    // Vanilla cuboid models emit one layer. Keep its transforms, tint indices and foil on the real output.
    static final class LayerCapture extends ItemStackRenderState {
        private final ItemStackRenderState output;
        LayerRenderState layer;
        LayerCapture(ItemStackRenderState output) { this.output = output; }
        @Override public LayerRenderState newLayer() { return layer = output.newLayer(); }
        @Override public void setAnimated() { output.setAnimated(); }
        @Override public void appendModelIdentityElement(Object element) { output.appendModelIdentityElement(element); }
    }
}
