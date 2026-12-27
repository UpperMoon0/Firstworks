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
    String appearance(ItemStack stack) {
        String id = id(stack);
        if (WorkshopCraft.RAW.equals(id) || WorkshopCraft.CLEAN.equals(id)) return Integer.toHexString(color(stack) & 15);
        if (!"firstworks:tree_bark".equals(id)) return "";
        String wood = stack.getTag() == null ? "" : stack.getTag().getString("FirstworksWood");
        return wood.length() <= 128 && wood.matches("([a-z0-9_.-]+:)?[a-z0-9_./-]+") && !wood.contains("..") ? wood : "";
    }

    ItemStack display(String id, String value) {
        if (value.isEmpty()) return create(id);
        if ((WorkshopCraft.RAW.equals(id) || WorkshopCraft.CLEAN.equals(id)) && value.matches("[0-9a-f]"))
            return fleece(id, 1, Integer.parseInt(value, 16));
        ItemStack stack = create(id);
        if ("firstworks:tree_bark".equals(id) && value.length() <= 128) {
            stack.getOrCreateTag().putString("FirstworksWood", value);
        }
        return stack;
    }

    static final WorkshopItems INSTANCE = new WorkshopItems();

    public boolean empty(ItemStack stack) { return stack.isEmpty(); }
    public String id(ItemStack stack) { return stack.getItem().getRegistryName().toString(); }
    public boolean planks(ItemStack stack) { return stack.getItem().is(ItemTags.PLANKS); }

    public ItemStack create(String id) { return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id))); }

    public boolean waterBottle(ItemStack stack) {
        return stack.getItem() == Items.POTION && PotionUtils.getPotion(stack) == Potions.WATER
                && PotionUtils.getMobEffects(stack).isEmpty();
    }

    @Override public boolean wheatFlour(ItemStack stack) {
        if (stack.isEmpty()) return false;
        net.minecraft.tags.ITag<net.minecraft.item.Item> values = net.minecraft.tags.ItemTags.getAllTags()
                .getTag(new net.minecraft.util.ResourceLocation("c", "flours/wheat"));
        return values != null && values.contains(stack.getItem());
    }

    static boolean tagged(ItemStack stack, String tag) {
        if (tag.equals("hammers") && !stack.isEmpty() && ToolTypes.matches(INSTANCE.id(stack), "hammer")) return true;
        if (stack.isEmpty()) return false;
        net.minecraft.tags.ITag<net.minecraft.item.Item> values = net.minecraft.tags.ItemTags.getAllTags()
                .getTag(new net.minecraft.util.ResourceLocation("firstworks", tag));
        return values != null && values.contains(stack.getItem());
    }

    static boolean igniter(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof net.minecraft.item.FlintAndSteelItem || stack.getItem() == Items.FIRE_CHARGE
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
