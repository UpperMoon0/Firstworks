package com.nstut.firstworks;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

final class WorkshopItems implements WorkshopCraft.Materials<ItemStack> {
    String appearance(ItemStack stack) {
        String id = id(stack);
        if (WorkshopCraft.RAW.equals(id) || WorkshopCraft.CLEAN.equals(id)) return Integer.toHexString(color(stack) & 15);
        if (!"firstworks:tree_bark".equals(id)) return "";
        String wood = stack.getOrDefault(DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY)
                .copyTag().getStringOr("FirstworksWood", "");
        return wood.length() <= 128 && wood.matches("([a-z0-9_.-]+:)?[a-z0-9_./-]+") && !wood.contains("..") ? wood : "";
    }

    ItemStack display(String id, String value) {
        if (value.isEmpty()) return create(id);
        if ((WorkshopCraft.RAW.equals(id) || WorkshopCraft.CLEAN.equals(id)) && value.matches("[0-9a-f]"))
            return fleece(id, 1, Integer.parseInt(value, 16));
        ItemStack stack = create(id);
        if ("firstworks:tree_bark".equals(id) && value.length() <= 128) {
            net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA, stack,
                    tag -> tag.putString("FirstworksWood", value));
        }
        return stack;
    }

    static final WorkshopItems INSTANCE = new WorkshopItems();

    public boolean empty(ItemStack stack) { return stack.isEmpty(); }
    public String id(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(); }
    public boolean planks(ItemStack stack) { return stack.is(ItemTags.PLANKS); }

    public ItemStack create(String id) { return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))); }

    public boolean waterBottle(ItemStack stack) {
        PotionContents potion = stack.get(DataComponents.POTION_CONTENTS);
        return stack.getItem() == Items.POTION && potion != null && potion.is(Potions.WATER) && !potion.hasEffects();
    }

    @Override public boolean wheatFlour(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return stack.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                Identifier.fromNamespaceAndPath("c", "flours/wheat")));
    }

    static boolean tagged(ItemStack stack, String tag) {
        if (tag.equals("hammers") && !stack.isEmpty() && ToolTypes.matches(INSTANCE.id(stack), "hammer")) return true;
        if (stack.isEmpty()) return false;
        return stack.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                Identifier.fromNamespaceAndPath("firstworks", tag)));
    }

    static boolean igniter(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem().canPerformAction(stack, net.neoforged.neoforge.common.ItemAbilities.FIRESTARTER_LIGHT)
                || tagged(stack, "workstation_igniters"));
    }

    public boolean knife(ItemStack stack) {
        return tagged(stack, "primitive_knives");
    }

    public int dye(ItemStack stack) {
        DyeColor dye = stack.get(DataComponents.DYE);
        return dye == null ? -1 : dye.getId();
    }

    public int color(ItemStack stack) {
        return stack.getOrDefault(DataComponents.SHEEP_COLOR, DyeColor.WHITE).getId();
    }

    public ItemStack fleece(String id, int amount, int color) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)), amount);
        if (color != 0) stack.set(DataComponents.SHEEP_COLOR, DyeColor.byId(color));
        return stack;
    }

    public ItemStack vanilla(boolean bed, int color) {
        String id = "minecraft:" + DyeColor.byId(color).getName() + (bed ? "_bed" : "_wool");
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
    }
}
