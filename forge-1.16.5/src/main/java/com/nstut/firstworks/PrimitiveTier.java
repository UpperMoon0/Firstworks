package com.nstut.firstworks;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.attributes.Attribute;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.item.AxeItem;
import net.minecraft.item.HoeItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.PickaxeItem;
import net.minecraft.item.ShovelItem;
import net.minecraft.item.SwordItem;
import net.minecraft.item.IItemTier;
import net.minecraft.item.TieredItem;
import net.minecraft.item.crafting.Ingredient;
import net.minecraftforge.registries.DeferredRegister;

enum PrimitiveTier implements IItemTier {
    BONE(250, 4.25F, 1.25F, 10, Items.BONE),
    FLINT(150, 5.5F, 2.0F, 6, Items.FLINT),
    COPPER(220, 6, 2, 8, null);

    private final int uses;
    private final float speed;
    private final float damage;
    private final int enchantment;
    private final Item repair;

    PrimitiveTier(int uses, float speed, float damage, int enchantment, Item repair) {
        this.uses = uses;
        this.speed = speed;
        this.damage = damage;
        this.enchantment = enchantment;
        this.repair = repair;
    }

    public int getUses() { return uses; }
    public float getSpeed() { return speed; }
    public float getAttackDamageBonus() { return damage; }
    public int getLevel() { return this == COPPER ? 2 : 1; }
    public int getEnchantmentValue() { return enchantment; }
    public Ingredient getRepairIngredient() {
        if (this != COPPER) return Ingredient.of(repair);
        return Ingredient.of(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                new net.minecraft.util.ResourceLocation("firstworks", "copper_ingot")));
    }

    void register(DeferredRegister<Item> items, String prefix) {
        items.register(prefix + "_axe", () -> new AxeItem(this, 7, -3.2F, CreativeGroup.properties()));
        items.register(prefix + "_pickaxe", () -> new PickaxeItem(this, 1, -2.8F, CreativeGroup.properties()));
        items.register(prefix + "_shovel", () -> new ShovelItem(this, 1.5F, -3, CreativeGroup.properties()));
        items.register(prefix + "_hoe", () -> new HoeItem(this, -1, -2, CreativeGroup.properties()));
        items.register(prefix + "_sword", () -> new SwordItem(this, 3, -2.4F, CreativeGroup.properties()));
    }

    Item knife(float attackSpeed) {
        return new TieredItem(this, CreativeGroup.properties()) {
            private final Multimap<Attribute, AttributeModifier> modifiers =
                    ImmutableMultimap.<Attribute, AttributeModifier>builder()
                    .put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID,
                            "Knife damage", 1 + damage, AttributeModifier.Operation.ADDITION))
                    .put(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID,
                            "Knife speed", attackSpeed, AttributeModifier.Operation.ADDITION)).build();

            @Override public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlotType slot) {
                return slot == EquipmentSlotType.MAINHAND ? modifiers : super.getDefaultAttributeModifiers(slot);
            }

            @Override public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
                stack.hurtAndBreak(1, attacker, user -> user.broadcastBreakEvent(EquipmentSlotType.MAINHAND));
                return true;
            }
        };
    }
}
