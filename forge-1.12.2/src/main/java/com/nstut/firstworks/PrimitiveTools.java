package com.nstut.firstworks;

import com.google.common.collect.Multimap;
import java.util.function.BiConsumer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraftforge.common.util.EnumHelper;

final class PrimitiveTools {
    // Legacy stacks break when damage is strictly greater than the configured maximum.
    static final Item.ToolMaterial BONE = EnumHelper.addToolMaterial("FIRSTWORKS_BONE", 1, 179, 4.25F, 1.25F, 10)
            .setRepairItem(new ItemStack(Items.BONE));
    static final Item.ToolMaterial FLINT = EnumHelper.addToolMaterial("FIRSTWORKS_FLINT", 1, 149, 5.5F, 1.5F, 6)
            .setRepairItem(new ItemStack(Items.FLINT));

    static final Item.ToolMaterial COPPER = EnumHelper.addToolMaterial("FIRSTWORKS_COPPER", 1, 219, 5.75F, 1.75F, 8);

    static void register(BiConsumer<String, Item> register, String name, Item.ToolMaterial tier) {
        register.accept(name + "_axe", new ItemAxe(tier, 6 + tier.getAttackDamage(), -3.2F) {});
        register.accept(name + "_pickaxe", new ItemPickaxe(tier) {});
        register.accept(name + "_shovel", new ItemSpade(tier));
        register.accept(name + "_sword", new ItemSword(tier));
        register.accept(name + "_hoe", new ItemHoe(tier) {
            @Override public boolean getIsRepairable(ItemStack stack, ItemStack material) {
                return material.getItem() == tier.getRepairItemStack().getItem();
            }

            @Override public Multimap<String, AttributeModifier> getItemAttributeModifiers(EntityEquipmentSlot slot) {
                Multimap<String, AttributeModifier> map = super.getItemAttributeModifiers(slot);
                if (slot == EntityEquipmentSlot.MAINHAND) {
                    map.removeAll(SharedMonsterAttributes.ATTACK_DAMAGE.getName());
                    map.removeAll(SharedMonsterAttributes.ATTACK_SPEED.getName());
                    map.put(SharedMonsterAttributes.ATTACK_DAMAGE.getName(),
                            new AttributeModifier(ATTACK_DAMAGE_MODIFIER, "Hoe damage", tier.getAttackDamage() - 1, 0));
                    map.put(SharedMonsterAttributes.ATTACK_SPEED.getName(),
                            new AttributeModifier(ATTACK_SPEED_MODIFIER, "Hoe speed", -2, 0));
                }
                return map;
            }
        });
    }

    static Item knife(Item.ToolMaterial tier, float speed) {
        return new Item() {
            @Override public int getItemEnchantability() { return tier.getEnchantability(); }

            @Override public boolean getIsRepairable(ItemStack stack, ItemStack material) {
                return material.getItem() == tier.getRepairItemStack().getItem();
            }

            @Override public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
                stack.damageItem(1, attacker);
                return true;
            }

            @Override public Multimap<String, AttributeModifier> getItemAttributeModifiers(EntityEquipmentSlot slot) {
                Multimap<String, AttributeModifier> map = super.getItemAttributeModifiers(slot);
                if (slot == EntityEquipmentSlot.MAINHAND) {
                    map.put(SharedMonsterAttributes.ATTACK_DAMAGE.getName(),
                            new AttributeModifier(ATTACK_DAMAGE_MODIFIER, "Knife damage", tier.getAttackDamage() + 1, 0));
                    map.put(SharedMonsterAttributes.ATTACK_SPEED.getName(),
                            new AttributeModifier(ATTACK_SPEED_MODIFIER, "Knife speed", speed, 0));
                }
                return map;
            }
        }.setMaxStackSize(1).setMaxDamage(tier.getMaxUses());
    }
}
