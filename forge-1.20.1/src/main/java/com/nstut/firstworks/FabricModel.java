package com.nstut.firstworks;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraftforge.client.model.BakedModelWrapper;
import java.util.ArrayList;
import java.util.List;

/** A generated loom part uses the output item's particle sprite, with its first tint layer. */
final class FabricModel extends BakedModelWrapper<BakedModel> {
    private final TextureAtlasSprite sprite;

    FabricModel(BakedModel model, TextureAtlasSprite sprite) {
        this(model, sprite, null);
    }

    private final StationView.Part part;

    FabricModel(BakedModel model, TextureAtlasSprite sprite, StationView.Part part) {
        super(model);
        this.part = part;
        this.sprite = sprite;
    }

    @Override public List<BakedQuad> getQuads(net.minecraft.world.level.block.state.BlockState state, net.minecraft.core.Direction side, net.minecraft.util.RandomSource random) {
        return remap(originalModel.getQuads(state, side, random));
    }

    // Forge's block renderer calls this overload directly, bypassing the vanilla method.
    @Override public List<BakedQuad> getQuads(net.minecraft.world.level.block.state.BlockState state, net.minecraft.core.Direction side, net.minecraft.util.RandomSource random,
                                               net.minecraftforge.client.model.data.ModelData data,
                                               net.minecraft.client.renderer.RenderType layer) {
        return remap(originalModel.getQuads(state, side, random, data, layer));
    }

    private List<BakedQuad> remap(List<BakedQuad> source) {
        if (source.isEmpty()) return source;
        List<BakedQuad> mapped = new ArrayList<>(source.size());
        for (BakedQuad q : source) {
            TextureAtlasSprite from = q.getSprite();
            int[] data = q.getVertices().clone();
            for (int i = 0; i < data.length; i += data.length / 4) {
                float u = (Float.intBitsToFloat(data[i + 4]) - from.getU0()) / (from.getU1() - from.getU0());
                float v = (Float.intBitsToFloat(data[i + 5]) - from.getV0()) / (from.getV1() - from.getV0());
                u = LoomView.textureU(part, u, q.getDirection().getAxis() == net.minecraft.core.Direction.Axis.X);
                v = LoomView.textureV(part, v);
                data[i + 4] = Float.floatToRawIntBits(sprite.getU0() + u * (sprite.getU1() - sprite.getU0()));
                data[i + 5] = Float.floatToRawIntBits(sprite.getV0() + v * (sprite.getV1() - sprite.getV0()));
            }
            mapped.add(new BakedQuad(data, 0, q.getDirection(), sprite, q.isShade()));
        }
        return mapped;
    }
}
