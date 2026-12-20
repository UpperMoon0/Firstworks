package com.nstut.firstworks;

import net.minecraft.init.PotionTypes;
import net.minecraft.potion.PotionUtils;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

final class WorkshopItems implements WorkshopCraft.Materials<ItemStack> {
    static final WorkshopItems INSTANCE = new WorkshopItems();

    public boolean empty(ItemStack stack) { return stack.isEmpty(); }
    public String id(ItemStack stack) { return stack.getItem().getRegistryName().toString(); }
    public boolean planks(ItemStack stack) { return stack.getItem() == net.minecraft.item.Item.getItemFromBlock(Blocks.PLANKS); }

    public ItemStack create(String id) { return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id))); }

    public boolean waterBottle(ItemStack stack) {
        return stack.getItem() == Items.POTIONITEM && PotionUtils.getPotionFromItem(stack) == PotionTypes.WATER
                && PotionUtils.getEffectsFromStack(stack).isEmpty();
    }

    static boolean tagged(ItemStack stack, String tag) {
        if (stack.isEmpty()) return false;
        String name = INSTANCE.id(stack);
        String ore;
        switch (tag) {
            case "hammers":
                if (name.equals("firstworks:stone_hammer")) return true;
                ore = "firstworksHammer";
                break;
            case "charcoal_igniters":
                if (name.equals("firstworks:fire_starter") || name.equals("minecraft:flint_and_steel")) return true;
                ore = "firstworksCharcoalIgniter";
                break;
            case "workstation_igniters":
                if (name.equals("firstworks:fire_starter")) return true;
                ore = "firstworksWorkstationIgniter";
                break;
            case "resin_tapping_tools":
                if (name.equals("firstworks:resin_tap")) return true;
                ore = "firstworksResinTappingTool";
                break;
            case "primitive_knives":
                if (name.equals("firstworks:bone_knife") || name.equals("firstworks:flint_knife")
                        || name.equals("firstworks:copper_knife")) return true;
                ore = "firstworksPrimitiveKnife";
                break;
            default: return false;
        }
        for (int key : net.minecraftforge.oredict.OreDictionary.getOreIDs(stack))
            if (ore.equals(net.minecraftforge.oredict.OreDictionary.getOreName(key))) return true;
        return false;
    }

    static boolean igniter(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() == Items.FLINT_AND_STEEL || stack.getItem() == Items.FIRE_CHARGE
                || tagged(stack, "workstation_igniters"));
    }

    public boolean knife(ItemStack stack) {
        return tagged(stack, "primitive_knives");
    }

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
