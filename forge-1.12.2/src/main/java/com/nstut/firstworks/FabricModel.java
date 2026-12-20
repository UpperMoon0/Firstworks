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
        super(model);
        this.sprite = sprite;
    }

    @Override public List<BakedQuad> getQuads(net.minecraft.block.state.IBlockState state, net.minecraft.util.EnumFacing side, long random) {
        List<BakedQuad> source = originalModel.getQuads(state, side, random);
        if (source.isEmpty()) return source;
        List<BakedQuad> mapped = new ArrayList<>(source.size());
        for (BakedQuad q : source) {
            BakedQuad changed = new net.minecraft.client.renderer.block.model.BakedQuadRetextured(q, sprite);
            mapped.add(new BakedQuad(changed.getVertexData(), 0, q.getFace(), sprite,
                    q.shouldApplyDiffuseLighting(), q.getFormat()));
        }
        return mapped;
    }
}
