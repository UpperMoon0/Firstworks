package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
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
    // Reuse vanilla's emissive depth state, including reversed depth in 26.2.
    private static final RenderPipeline GLOW = HeatBindings.bind(RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withLocation(Identifier.parse("firstworks:pipeline/heat"))
            .withVertexShader("core/entity").withFragmentShader("core/entity")
            .withShaderDefine("EMISSIVE").withShaderDefine("NO_OVERLAY").withShaderDefine("NO_CARDINAL_LIGHTING")
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(RenderPipelines.EYES.getDepthStencilState()).withCull(false)).build();
    private static final RenderType BLOCKS = sheet(TextureAtlas.LOCATION_BLOCKS);
    private static final RenderType ITEMS = sheet(TextureAtlas.LOCATION_ITEMS);

    @SubscribeEvent public static void pipelines(net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent event) {
        event.registerPipeline(GLOW);
    }

    private static RenderType sheet(Identifier atlas) {
        return RenderType.create("firstworks_heat", RenderSetup.builder(GLOW)
                .withTexture("Sampler0", atlas).sortOnUpload().createRenderSetup());
    }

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
        if (HotItems.tongs(stack)) {
            ItemStack item = HotItems.payload(stack);
            var id = item.get(net.minecraft.core.component.DataComponents.ITEM_MODEL);
            if (!item.isEmpty() && !HotItems.tongs(item) && id != null) {
                var source = Minecraft.getInstance().getModelManager().getItemModel(id);
                if (source instanceof HotModel hot && hot != this) {
                    LayerCapture tool = new LayerCapture(output);
                    base.update(tool, stack, resolver, context, level, owner, seed);
                    LayerCapture piece = new LayerCapture(new ItemStackRenderState());
                    hot.update(piece, item, resolver, ItemDisplayContext.NONE, level, owner, seed);
                    var target = tool.layer;
                    int offset = target.tintLayers().size();
                    target.tintLayers().addAll(piece.layer.tintLayers());
                    for (var q : piece.layer.prepareQuadList()) {
                        var m = q.materialInfo();
                        int tint = m.tintIndex() < 0 ? -1 : offset + m.tintIndex();
                        var material = new BakedQuad.MaterialInfo(m.sprite(), m.layer(), m.itemRenderType(), tint,
                                m.shade(), m.lightEmission(), m.ambientOcclusion());
                        target.prepareQuadList().add(new BakedQuad(jaw(q, 0), jaw(q, 1), jaw(q, 2), jaw(q, 3),
                                q.packedUV0(), q.packedUV1(), q.packedUV2(), q.packedUV3(), q.direction(),
                                material, q.bakedNormals(), q.bakedColors()));
                    }
                    output.setAnimated();
                    output.appendModelIdentityElement(id);
                    output.appendModelIdentityElement(piece.layer.tintLayers().hashCode());
                    return;
                }
            }
        }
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
                    ? BLOCKS : ITEMS;
            var material = new BakedQuad.MaterialInfo(sprite, ChunkSectionLayer.TRANSLUCENT,
                    sheet, tint, false, 15, false);
            quads.add(new BakedQuad(offset(q, 0), offset(q, 1), offset(q, 2), offset(q, 3),
                    q.packedUV0(), q.packedUV1(), q.packedUV2(), q.packedUV3(), q.direction(),
                    material, q.bakedNormals(), q.bakedColors()));
        }
    }

    private static Vector3fc jaw(BakedQuad q, int index) {
        return new Vector3f(q.position(index)).sub(.5F, .5F, .5F).mul(.32F).add(.5F, .89F, .5F);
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
