package com.nstut.firstworks;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Weapon;
import net.neoforged.neoforge.registries.DeferredRegister;

final class PrimitiveTools {
    static final ToolMaterial BONE = new ToolMaterial(BlockTags.INCORRECT_FOR_STONE_TOOL, 250, 4.25F, 1.25F, 10, repair("bone"));
    static final ToolMaterial FLINT = new ToolMaterial(BlockTags.INCORRECT_FOR_STONE_TOOL, 150, 5.5F, 2.0F, 6, repair("flint"));
    static final ToolMaterial COPPER = new ToolMaterial(BlockTags.INCORRECT_FOR_IRON_TOOL, 220, 6.0F, 2.0F, 8, repair("copper"));

    private static TagKey<Item> repair(String name) {
        return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("firstworks", "repair_" + name));
    }

    static void register(DeferredRegister.Items items, String prefix, ToolMaterial material) {
        items.registerItem(prefix + "_pickaxe", props -> new Item(props.pickaxe(material, 1, -2.8F)));
        items.registerItem(prefix + "_sword", props -> new Item(props.sword(material, 3, -2.4F)));
        items.registerItem(prefix + "_shovel", props -> new ShovelItem(material, 1.5F, -3, props));
        items.registerItem(prefix + "_axe", props -> new AxeItem(material, 7, -3.2F, props));
        items.registerItem(prefix + "_hoe", props -> new HoeItem(material, -1, -2, props));
    }

    static Item knife(Item.Properties props, ToolMaterial material, float speed) {
        var attributes = ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID,
                        1 + material.attackDamageBonus(), AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID,
                        speed, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build();
        return new Item(props.durability(material.durability()).repairable(material.repairItems())
                .enchantable(material.enchantmentValue()).attributes(attributes).component(DataComponents.WEAPON, new Weapon(1)));
    }
}
