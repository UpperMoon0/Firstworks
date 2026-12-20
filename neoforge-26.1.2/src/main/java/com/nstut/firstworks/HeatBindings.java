package com.nstut.firstworks;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;

final class HeatBindings {
    static RenderPipeline.Builder bind(RenderPipeline.Builder builder) {
        return builder.withSampler("Sampler0")
                .withVertexFormat(DefaultVertexFormat.ENTITY, com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS);
    }
}
