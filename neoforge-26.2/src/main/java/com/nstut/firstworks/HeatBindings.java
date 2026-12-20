package com.nstut.firstworks;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;

final class HeatBindings {
    static RenderPipeline.Builder bind(RenderPipeline.Builder builder) {
        return builder.withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.SAMPLER0)
                .withVertexBinding(0, DefaultVertexFormat.ENTITY)
                .withPrimitiveTopology(com.mojang.blaze3d.PrimitiveTopology.QUADS);
    }
}
