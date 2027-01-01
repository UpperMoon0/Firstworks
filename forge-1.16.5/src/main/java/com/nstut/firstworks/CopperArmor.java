package com.nstut.firstworks;

import net.minecraft.item.*;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.SoundEvents;
import net.minecraftforge.registries.DeferredRegister;

enum CopperArmor implements IArmorMaterial {
    INSTANCE;

    static void register(DeferredRegister<Item> items) {
        for (net.minecraft.inventory.EquipmentSlotType slot : new net.minecraft.inventory.EquipmentSlotType[]{net.minecraft.inventory.EquipmentSlotType.HEAD, net.minecraft.inventory.EquipmentSlotType.CHEST, net.minecraft.inventory.EquipmentSlotType.LEGS, net.minecraft.inventory.EquipmentSlotType.FEET}) {
            items.register("copper_" + new String[]{"boots","leggings","chestplate","helmet"}[slot.getIndex()], () ->
                    slot == net.minecraft.inventory.EquipmentSlotType.LEGS || slot == net.minecraft.inventory.EquipmentSlotType.FEET
                            ? new CopperLegArmor(slot)
                            : new ArmorItem(INSTANCE, slot, CreativeGroup.properties()));
        }
    }

    public int getDurabilityForSlot(net.minecraft.inventory.EquipmentSlotType slot) { return new int[]{13,15,16,11}[slot.getIndex()] * 11; }
    public int getDefenseForSlot(net.minecraft.inventory.EquipmentSlotType slot) { return new int[]{1,4,5,2}[slot.getIndex()]; }
    public int getEnchantmentValue() { return 9; }
    public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_IRON; }
    public Ingredient getRepairIngredient() { return PrimitiveTier.COPPER.getRepairIngredient(); }
    public String getName() { return "firstworks:copper"; }
    public float getToughness() { return 0; }
    public float getKnockbackResistance() { return 0; }
}
