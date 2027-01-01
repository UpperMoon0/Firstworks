package com.nstut.firstworks;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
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
            if (leggings) {
                // Match the chest footprint at body Y=13, moving with the torso instead of the legs.
                // Legacy boxes only support uniform inflation. Scale just this child vertically.
                ModelRenderer plate = new ModelRenderer(this, 0, 0) {
                    @Override
                    public void render(float scale) {
                        GlStateManager.pushMatrix();
                        try {
                            GlStateManager.translate(0, 13 * scale, 0);
                            GlStateManager.scale(1, 3.9F / 7, 1);
                            super.render(scale);
                        } finally {
                            GlStateManager.popMatrix();
                        }
                    }
                };
                plate.addBox(-4, 1, -2, 8, 5, 4, 1.0F);
                bipedBody.addChild(plate);
            } else {
                bipedRightLeg.addChild(lining(false));
                bipedLeftLeg.addChild(lining(true));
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
