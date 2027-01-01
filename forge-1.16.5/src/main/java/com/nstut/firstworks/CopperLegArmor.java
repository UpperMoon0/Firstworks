package com.nstut.firstworks;

import net.minecraft.client.renderer.entity.model.BipedModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

final class CopperLegArmor extends ArmorItem {
    CopperLegArmor(EquipmentSlotType slot) {
        super(CopperArmor.INSTANCE, slot, CreativeGroup.properties());
    }

    @Override
    public String getArmorTexture(ItemStack stack, net.minecraft.entity.Entity wearer, EquipmentSlotType slot, String type) {
        return slot == EquipmentSlotType.FEET ? "firstworks:textures/models/armor/copper_boots.png" : null;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    @SuppressWarnings("unchecked")
    public <A extends BipedModel<?>> A getArmorModel(LivingEntity wearer, ItemStack stack, EquipmentSlotType slot, A original) {
        if (slot == EquipmentSlotType.LEGS) return (A) Model.LEGGINGS;
        if (slot == EquipmentSlotType.FEET) return (A) Model.BOOTS;
        return original;
    }

    private static final class Model extends BipedModel<LivingEntity> {
        static final Model LEGGINGS = new Model(true);
        static final Model BOOTS = new Model(false);

        private Model(boolean leggings) {
            super(leggings ? 0.5F : 1.0F);
            if (leggings) {
                // Match the chest footprint at body Y=13, moving with the torso instead of the legs.
                ModelRenderer plate = new ModelRenderer(this, 0, 0);
                plate.addBox(-4, 12.45F, -2, 8, 5, 4, 1, -0.55F, 1);
                body.addChild(plate);
            } else {
                rightLeg.addChild(lining(false));
                leftLeg.addChild(lining(true));
            }
        }

        private ModelRenderer lining(boolean mirror) {
            ModelRenderer part = new ModelRenderer(this, 40, 0);
            part.mirror = mirror;
            part.addBox(-2, 0, -2, 4, 12, 4, 0.5F);
            return part;
        }
    }
}
