package com.nstut.firstworks;

import net.minecraft.item.Items;
import net.minecraft.potion.Potions;
import net.minecraft.potion.PotionUtils;
import net.minecraft.item.DyeColor;
import net.minecraft.item.DyeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

final class WorkshopItems implements WorkshopCraft.Materials<ItemStack> {
    static final WorkshopItems INSTANCE = new WorkshopItems();

    public boolean empty(ItemStack stack) { return stack.isEmpty(); }
    public String id(ItemStack stack) { return stack.getItem().getRegistryName().toString(); }
    public boolean planks(ItemStack stack) { return stack.getItem().is(ItemTags.PLANKS); }

    public ItemStack create(String id) { return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id))); }

    public boolean waterBottle(ItemStack stack) {
        return stack.getItem() == Items.POTION && PotionUtils.getPotion(stack) == Potions.WATER
                && PotionUtils.getMobEffects(stack).isEmpty();
    }

    static boolean tagged(ItemStack stack, String tag) {
        if (stack.isEmpty()) return false;
        net.minecraft.tags.ITag<net.minecraft.item.Item> values = net.minecraft.tags.ItemTags.getAllTags()
                .getTag(new net.minecraft.util.ResourceLocation("firstworks", tag));
        return values != null && values.contains(stack.getItem());
    }

    static boolean igniter(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() == Items.FLINT_AND_STEEL || stack.getItem() == Items.FIRE_CHARGE
                || tagged(stack, "workstation_igniters"));
    }

    public boolean knife(ItemStack stack) {
        return tagged(stack, "primitive_knives");
    }

    public int dye(ItemStack stack) {
        return stack.getItem() instanceof DyeItem ? ((DyeItem) stack.getItem()).getDyeColor().getId() : -1;
    }

    public int color(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getInt("FirstworksFleeceColor") & 15 : 0;
    }

    public ItemStack fleece(String id, int amount, int color) {
        ItemStack stack = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)), amount);
        if (color != 0) stack.getOrCreateTag().putInt("FirstworksFleeceColor", color);
        return stack;
    }

    public ItemStack vanilla(boolean bed, int color) {
        String id = "minecraft:" + DyeColor.byId(color).getName() + (bed ? "_bed" : "_wool");
        return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)));
    }
}
