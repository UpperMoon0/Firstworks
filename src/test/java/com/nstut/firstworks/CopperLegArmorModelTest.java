package com.nstut.firstworks;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nstut.firstworks.client.CopperLegArmorModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.EquipmentSlot;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CopperLegArmorModelTest {
    @Test
    void eachSlotOwnsItsDetailOnBothLegs() {
        var leggings = CopperLegArmorModel.forSlot(EquipmentSlot.LEGS, null);
        var boots = CopperLegArmorModel.forSlot(EquipmentSlot.FEET, null);
        assertSame(boots, CopperLegArmorModel.forSlot(EquipmentSlot.HEAD, boots));
        for (var leg : new ModelPart[]{leggings.rightLeg, leggings.leftLeg}) {
            assertFalse(leg.hasChild("boot_lining"));
            checkDetail(leg.getChild("thigh_plate"), 3, 16);
        }
        for (var leg : new ModelPart[]{boots.rightLeg, boots.leftLeg}) {
            assertFalse(leg.hasChild("thigh_plate"));
            checkDetail(leg.getChild("boot_lining"), 2.5F, 0);
        }
    }

    private static void checkDetail(ModelPart part, float radius, int textureY) {
        var vertices = new Bounds();
        part.render(new PoseStack(), vertices, 0, 0);
        assertEquals(24, vertices.count);
        assertEquals(radius, vertices.radius);
        assertEquals(40, vertices.minU);
        assertEquals(textureY, vertices.minV);
    }

    private static final class Bounds implements VertexConsumer {
        int count;
        float radius, minU = 64, minV = 32;

        public VertexConsumer addVertex(float x, float y, float z) {
            count++;
            radius = Math.max(radius, Math.abs(z) * 16);
            return this;
        }

        public VertexConsumer setUv(float u, float v) {
            minU = Math.min(minU, u * 64);
            minV = Math.min(minV, v * 32);
            return this;
        }

        public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        public VertexConsumer setUv1(int u, int v) { return this; }
        public VertexConsumer setUv2(int u, int v) { return this; }
        public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
