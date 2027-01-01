package com.nstut.firstworks;

import com.nstut.firstworks.client.CopperLegArmorModel;
import java.util.function.Consumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

final class CopperLegArmor extends ArmorItem {
    CopperLegArmor(Type type) {
        super(CopperArmor.INSTANCE, type, new Properties());
    }

    @Override
    public String getArmorTexture(ItemStack stack, net.minecraft.world.entity.Entity wearer, EquipmentSlot slot, String type) {
        return slot == EquipmentSlot.FEET ? "firstworks:textures/models/armor/copper_boots.png" : null;
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity wearer, ItemStack stack,
                                                         EquipmentSlot slot, HumanoidModel<?> original) {
                return CopperLegArmorModel.forSlot(slot, original);
            }
        });
    }
}
