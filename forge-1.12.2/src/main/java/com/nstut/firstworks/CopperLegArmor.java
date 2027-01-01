package com.nstut.firstworks;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

final class CopperLegArmor extends ItemArmor {
    CopperLegArmor(ArmorMaterial material, EntityEquipmentSlot slot) {
        super(material, 0, slot);
    }

    @Override
    public String getArmorTexture(ItemStack stack, net.minecraft.entity.Entity wearer, EntityEquipmentSlot slot, String type) {
        return slot == EntityEquipmentSlot.FEET ? "firstworks:textures/models/armor/copper_boots.png" : null;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public ModelBiped getArmorModel(EntityLivingBase wearer, ItemStack stack, EntityEquipmentSlot slot, ModelBiped original) {
        if (slot == EntityEquipmentSlot.LEGS) return Model.LEGGINGS;
        if (slot == EntityEquipmentSlot.FEET) return Model.BOOTS;
        return original;
    }

    private static final class Model extends ModelBiped {
        static final Model LEGGINGS = new Model(true);
        static final Model BOOTS = new Model(false);

        private Model(boolean leggings) {
            super(leggings ? 0.5F : 1.0F);
            bipedRightLeg.addChild(detail(leggings, false));
            bipedLeftLeg.addChild(detail(leggings, true));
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
