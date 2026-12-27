package com.nstut.firstworks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.nstut.firstworks.content.mortar.MortarBlock;
import com.nstut.firstworks.content.mortar.MortarBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;

public final class MortarBlockEntityRenderer implements BlockEntityRenderer<MortarBlockEntity> {
    private final ItemRenderer itemRenderer;

    public MortarBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        itemRenderer = Minecraft.getInstance().getItemRenderer();
    }

    @Override
    public void render(MortarBlockEntity mortar, float partialTick, PoseStack poseStack,
            MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = mortar.getBlockState().getValue(MortarBlock.FACING);
        float facingRotation = switch (facing) {
            case SOUTH -> 180.0F;
            case WEST -> 270.0F;
            case EAST -> 90.0F;
            default -> 0.0F;
        };

        ItemStack visible = mortar.getOutput().isEmpty() ? mortar.getInput() : mortar.getOutput();
        if (!visible.isEmpty()) {
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.24F, 0.5F);
            poseStack.mulPose(Axis.YP.rotationDegrees(facingRotation));
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            float size = mortar.getStageIndex() > 0 ? 0.23F : 0.28F;
            poseStack.scale(size, size, size);
            itemRenderer.renderStatic(visible, ItemDisplayContext.FIXED, packedLight, packedOverlay,
                    poseStack, buffers, mortar.getLevel(), 0);
            poseStack.popPose();
        }

        float phase = mortar.getGrindingProgress(partialTick);
        float stroke = mortar.isGrinding() ? (float) Math.sin(phase * 0.72F) : 0.0F;
        TextureAtlasSprite stone = Minecraft.getInstance().getBlockRenderer()
                .getBlockModel(mortar.getBlockState()).getParticleIcon();

        poseStack.pushPose();
        float radius = mortar.isGrinding() ? 0.055F : 0;
        poseStack.translate(0.5F + Math.cos(phase * 0.35F) * radius,
                0.54F + mortar.getCrushPulse(partialTick) * 0.13F,
                0.5F + Math.sin(phase * 0.35F) * radius);
        poseStack.mulPose(Axis.YP.rotationDegrees(facingRotation));
        poseStack.mulPose(Axis.ZP.rotationDegrees(mortar.getCrushPulse(partialTick) > 0 ? 0 : 27.0F + stroke * 6.0F));
        var vertices = buffers.getBuffer(Sheets.solidBlockSheet());
        renderCuboid(poseStack, vertices, stone, -.085F, -.34F, -.085F, .085F, -.17F, .085F, packedLight, packedOverlay);
        renderCuboid(poseStack, vertices, stone, -.07F, -.17F, -.07F, .07F, -.11F, .07F, packedLight, packedOverlay);
        renderCuboid(poseStack, vertices, stone, -.056F, -.11F, -.056F, .056F, .265F, .056F, packedLight, packedOverlay);
        renderCuboid(poseStack, vertices, stone, -.069F, .265F, -.069F, .069F, .33F, .069F, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static float spriteU(TextureAtlasSprite sprite, float texel) {
        float t = Mth.clamp(texel / 16.0F, 0.0F, 1.0F);
        return Mth.lerp(t, sprite.getU0(), sprite.getU1());
    }

    private static float spriteV(TextureAtlasSprite sprite, float texel) {
        float t = Mth.clamp(texel / 16.0F, 0.0F, 1.0F);
        return Mth.lerp(t, sprite.getV0(), sprite.getV1());
    }

    static void renderCuboid(PoseStack poseStack, VertexConsumer vertices, TextureAtlasSprite sprite,
            float minX, float minY, float minZ, float maxX, float maxY, float maxZ,
            int light, int overlay) {
        float sizeX = Math.min(16.0F, Math.max(1.0F, (maxX - minX) * 16.0F));
        float sizeY = Math.min(16.0F, Math.max(1.0F, (maxY - minY) * 16.0F));
        float sizeZ = Math.min(16.0F, Math.max(1.0F, (maxZ - minZ) * 16.0F));

        float u0_xz = (16.0F - sizeX) / 2.0F;
        float u1_xz = u0_xz + sizeX;
        float v0_xz = (16.0F - sizeZ) / 2.0F;
        float v1_xz = v0_xz + sizeZ;

        float u0_sideX = (16.0F - sizeX) / 2.0F;
        float u1_sideX = u0_sideX + sizeX;
        float u0_sideZ = (16.0F - sizeZ) / 2.0F;
        float u1_sideZ = u0_sideZ + sizeZ;
        float v0_side = (16.0F - sizeY) / 2.0F;
        float v1_side = v0_side + sizeY;

        // Bottom face (y-)
        face(poseStack, vertices, sprite,
                minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, minX, minY, maxZ,
                u0_xz, v0_xz, u1_xz, v1_xz,
                0, -1, 0, light, overlay);
        // Top face (y+)
        face(poseStack, vertices, sprite,
                minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, minX, maxY, minZ,
                u0_xz, v0_xz, u1_xz, v1_xz,
                0, 1, 0, light, overlay);
        // North face (z-)
        face(poseStack, vertices, sprite,
                maxX, minY, minZ, minX, minY, minZ, minX, maxY, minZ, maxX, maxY, minZ,
                u0_sideX, v0_side, u1_sideX, v1_side,
                0, 0, -1, light, overlay);
        // South face (z+)
        face(poseStack, vertices, sprite,
                minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ,
                u0_sideX, v0_side, u1_sideX, v1_side,
                0, 0, 1, light, overlay);
        // West face (x-)
        face(poseStack, vertices, sprite,
                minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ,
                u0_sideZ, v0_side, u1_sideZ, v1_side,
                -1, 0, 0, light, overlay);
        // East face (x+)
        face(poseStack, vertices, sprite,
                maxX, minY, maxZ, maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ,
                u0_sideZ, v0_side, u1_sideZ, v1_side,
                1, 0, 0, light, overlay);
    }

    private static void face(PoseStack poseStack, VertexConsumer vertices, TextureAtlasSprite sprite,
            float x1, float y1, float z1, float x2, float y2, float z2,
            float x3, float y3, float z3, float x4, float y4, float z4,
            float u0, float v0, float u1, float v1,
            float nx, float ny, float nz, int light, int overlay) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f matrix = pose.pose();
        vertex(vertices, matrix, pose, x1, y1, z1, spriteU(sprite, u0), spriteV(sprite, v1), nx, ny, nz, light, overlay);
        vertex(vertices, matrix, pose, x2, y2, z2, spriteU(sprite, u1), spriteV(sprite, v1), nx, ny, nz, light, overlay);
        vertex(vertices, matrix, pose, x3, y3, z3, spriteU(sprite, u1), spriteV(sprite, v0), nx, ny, nz, light, overlay);
        vertex(vertices, matrix, pose, x4, y4, z4, spriteU(sprite, u0), spriteV(sprite, v0), nx, ny, nz, light, overlay);
    }

    private static void vertex(VertexConsumer vertices, Matrix4f matrix, PoseStack.Pose pose,
            float x, float y, float z, float u, float v, float nx, float ny, float nz,
            int light, int overlay) {
        vertices.addVertex(matrix, x, y, z)
                .setColor(0xFFFFFFFF)
                .setUv(u, v)
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }
}
