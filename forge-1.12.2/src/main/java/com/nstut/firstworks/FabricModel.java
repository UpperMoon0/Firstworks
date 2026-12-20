package com.nstut.firstworks;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraftforge.client.model.BakedModelWrapper;
import java.util.ArrayList;
import java.util.List;

/** A generated loom part uses the output item's particle sprite, with its first tint layer. */
final class FabricModel extends BakedModelWrapper<IBakedModel> {
    private final TextureAtlasSprite sprite;

    FabricModel(IBakedModel model, TextureAtlasSprite sprite) {
        this(model, sprite, null);
    }

    private final Integer color;

    FabricModel(IBakedModel model, TextureAtlasSprite sprite, Integer color) {
        this(model, sprite, color, null);
    }

    private final StationView.Part part;

    FabricModel(IBakedModel model, TextureAtlasSprite sprite, Integer color, StationView.Part part) {
        super(model);
        this.part = part;
        this.color = color;
        this.sprite = sprite;
    }

    @Override public List<BakedQuad> getQuads(net.minecraft.block.state.IBlockState state, net.minecraft.util.EnumFacing side, long random) {
        List<BakedQuad> source = originalModel.getQuads(state, side, random);
        if (source.isEmpty()) return source;
        List<BakedQuad> mapped = new ArrayList<>(source.size());
        for (BakedQuad q : source) {
            BakedQuad changed = new net.minecraft.client.renderer.block.model.BakedQuadRetextured(q, sprite);
            int[] vertices = changed.getVertexData();
            if (part != null && q.getFormat().hasUvOffset(0)) {
                for (int i = q.getFormat().getUvOffsetById(0) / 4; i < vertices.length; i += vertices.length / 4) {
                    float u = (Float.intBitsToFloat(vertices[i]) - sprite.getMinU()) / (sprite.getMaxU() - sprite.getMinU());
                    float v = (Float.intBitsToFloat(vertices[i + 1]) - sprite.getMinV()) / (sprite.getMaxV() - sprite.getMinV());
                    u = LoomView.textureU(part, u, q.getFace().getAxis() == net.minecraft.util.EnumFacing.Axis.X);
                    v = LoomView.textureV(part, v);
                    vertices[i] = Float.floatToRawIntBits(sprite.getMinU() + u * (sprite.getMaxU() - sprite.getMinU()));
                    vertices[i + 1] = Float.floatToRawIntBits(sprite.getMinV() + v * (sprite.getMaxV() - sprite.getMinV()));
                }
            }
            if (color != null && q.getFormat().hasColor()) {
                int abgr = (color & 0xff00ff00) | (color & 255) << 16 | (color >> 16 & 255);
                for (int i = q.getFormat().getColorOffset() / 4; i < vertices.length; i += vertices.length / 4)
                    vertices[i] = abgr;
            }
            mapped.add(new BakedQuad(vertices, color == null ? 0 : -1, q.getFace(), sprite,
                    q.shouldApplyDiffuseLighting(), q.getFormat()));
        }
        return mapped;
    }
}
