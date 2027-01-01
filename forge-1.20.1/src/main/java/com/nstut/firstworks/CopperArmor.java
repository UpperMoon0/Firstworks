package com.nstut.firstworks;

import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.registries.DeferredRegister;

enum CopperArmor implements ArmorMaterial {
    INSTANCE;

    static void register(DeferredRegister<Item> items) {
        for (ArmorItem.Type slot : ArmorItem.Type.values()) {
            items.register("copper_" + slot.getName(), () ->
                    slot == ArmorItem.Type.LEGGINGS || slot == ArmorItem.Type.BOOTS
                            ? new CopperLegArmor(slot)
                            : new ArmorItem(INSTANCE, slot, new Item.Properties()));
        }
    }

    public int getDurabilityForType(ArmorItem.Type slot) { return new int[]{13,15,16,11}[slot.getSlot().getIndex()] * 11; }
    public int getDefenseForType(ArmorItem.Type slot) { return new int[]{1,4,5,2}[slot.getSlot().getIndex()]; }
    public int getEnchantmentValue() { return 9; }
    public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_IRON; }
    public Ingredient getRepairIngredient() { return PrimitiveTier.COPPER.getRepairIngredient(); }
    public String getName() { return "firstworks:copper"; }
    public float getToughness() { return 0; }
    public float getKnockbackResistance() { return 0; }
}
