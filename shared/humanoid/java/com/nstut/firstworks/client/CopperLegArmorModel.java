package com.nstut.firstworks.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

public final class CopperLegArmorModel extends HumanoidModel<LivingEntity> {
    private static final CopperLegArmorModel LEGGINGS = new CopperLegArmorModel(true);
    private static final CopperLegArmorModel BOOTS = new CopperLegArmorModel(false);

    private CopperLegArmorModel(boolean leggings) {
        super(createLayer(leggings).bakeRoot());
    }

    public static HumanoidModel<?> forSlot(EquipmentSlot slot, HumanoidModel<?> original) {
        return switch (slot) {
            case LEGS -> LEGGINGS;
            case FEET -> BOOTS;
            default -> original;
        };
    }

    private static LayerDefinition createLayer(boolean leggings) {
        var mesh = HumanoidModel.createMesh(new CubeDeformation(leggings ? 0.5F : 1.0F), 0);
        addDetail(mesh.getRoot().getChild("right_leg"), leggings, false);
        addDetail(mesh.getRoot().getChild("left_leg"), leggings, true);
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static void addDetail(PartDefinition leg, boolean leggings, boolean mirror) {
        // Raised thigh plates use the unused sleeves. Recessed boot lining uses the blank upper corner.
        leg.addOrReplaceChild(leggings ? "thigh_plate" : "boot_lining",
                CubeListBuilder.create().texOffs(40, leggings ? 16 : 0).mirror(mirror)
                        .addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(leggings ? 1.0F : 0.5F)), PartPose.ZERO);
    }
}
