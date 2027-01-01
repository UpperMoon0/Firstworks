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
            rightLeg.addChild(detail(leggings, false));
            leftLeg.addChild(detail(leggings, true));
        }

        private ModelRenderer detail(boolean leggings, boolean mirror) {
            // Raised thigh plates use the unused sleeves. Recessed boot lining uses the blank upper corner.
            ModelRenderer part = new ModelRenderer(this, 40, leggings ? 16 : 0);
            part.mirror = mirror;
            part.addBox(-2, 0, -2, 4, 12, 4, leggings ? 1.0F : 0.5F);
            return part;
        }
    }
}
