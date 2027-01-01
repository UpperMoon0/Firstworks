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
        if (leggings) {
            // The chest ends at body Y=13. Share its 10 x 6 footprint and torso transform,
            // but keep the lower plate on the leggings model so it unequips with the knees.
            mesh.getRoot().getChild("body").addOrReplaceChild("lower_plate",
                    CubeListBuilder.create().texOffs(0, 0)
                            .addBox(-4, 12.45F, -2, 8, 5, 4, new CubeDeformation(1, -0.55F, 1)),
                    PartPose.ZERO);
        } else {
            addLining(mesh.getRoot().getChild("right_leg"), false);
            addLining(mesh.getRoot().getChild("left_leg"), true);
        }
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static void addLining(PartDefinition leg, boolean mirror) {
        leg.addOrReplaceChild("boot_lining", CubeListBuilder.create().texOffs(40, 0).mirror(mirror)
                .addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(0.5F)), PartPose.ZERO);
    }
}
