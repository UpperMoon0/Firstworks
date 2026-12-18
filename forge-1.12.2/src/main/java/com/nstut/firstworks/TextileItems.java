package com.nstut.firstworks;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

final class TextileItems implements TextileCraft.Materials<ItemStack> {
    static final TextileItems INSTANCE = new TextileItems();

    public boolean empty(ItemStack stack) { return stack.isEmpty(); }
    public String id(ItemStack stack) { return stack.getItem().getRegistryName().toString(); }
    public boolean planks(ItemStack stack) { return stack.getItem() == net.minecraft.item.Item.getItemFromBlock(Blocks.PLANKS); }

    public int dye(ItemStack stack) {
        return stack.getItem() == Items.DYE ? EnumDyeColor.byDyeDamage(stack.getMetadata()).getMetadata() : -1;
    }

    public int color(ItemStack stack) {
        return stack.hasTagCompound() ? stack.getTagCompound().getInteger("FirstworksFleeceColor") & 15 : 0;
    }

    public ItemStack fleece(String id, int amount, int color) {
        ItemStack stack = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)), amount);
        if (color != 0) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("FirstworksFleeceColor", color);
            stack.setTagCompound(tag);
        }
        return stack;
    }

    public ItemStack vanilla(boolean bed, int color) {
        return bed ? new ItemStack(Items.BED, 1, color) : new ItemStack(Blocks.WOOL, 1, color);
    }
}
