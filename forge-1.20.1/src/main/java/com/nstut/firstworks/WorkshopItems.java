package com.nstut.firstworks;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

final class WorkshopItems implements WorkshopCraft.Materials<ItemStack> {
    static final WorkshopItems INSTANCE = new WorkshopItems();

    public boolean empty(ItemStack stack) { return stack.isEmpty(); }
    public String id(ItemStack stack) { return ForgeRegistries.ITEMS.getKey(stack.getItem()).toString(); }
    public boolean planks(ItemStack stack) { return stack.is(ItemTags.PLANKS); }

    public ItemStack create(String id) { return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id))); }

    public boolean waterBottle(ItemStack stack) {
        return stack.getItem() == Items.POTION && PotionUtils.getPotion(stack) == Potions.WATER
                && PotionUtils.getMobEffects(stack).isEmpty();
    }

    static boolean tagged(ItemStack stack, String tag) {
        if (stack.isEmpty()) return false;
        return stack.is(ItemTags.create(new ResourceLocation("firstworks", tag)));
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
