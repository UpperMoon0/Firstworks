package com.nstut.firstworks;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/** Native NBT is parsed once per recipe and copied into each new result. */
final class StackPatch {
    private final NBTTagCompound tag;
    private final int damage, mapId;

    StackPatch(CoolingPatch patch) {
        damage = patch.damage;
        mapId = patch.mapId;
        try {
            tag = net.minecraft.nbt.JsonToNBT.getTagFromJson(patch.nbt(true, key ->
                    net.minecraft.enchantment.Enchantment.getEnchantmentID(
                            net.minecraft.enchantment.Enchantment.getEnchantmentByLocation(key)), json ->
                    net.minecraft.util.text.ITextComponent.Serializer.jsonToComponent(json).getFormattedText()));
            net.minecraft.nbt.NBTTagList attributes = tag.getTagList("AttributeModifiers", 10);
            for (int i = 0; i < attributes.tagCount(); i++) {
                NBTTagCompound modifier = attributes.getCompoundTagAt(i);
                modifier.setUniqueId("UUID", java.util.UUID.nameUUIDFromBytes(
                        modifier.getString("Name").getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            }
            net.minecraft.nbt.NBTTagList effects = tag.getTagList("CustomPotionEffects", 10);
            for (int i = 0; i < effects.tagCount(); i++) {
                NBTTagCompound entry = effects.getCompoundTagAt(i);
                String key = entry.getString("Id");
                net.minecraft.potion.Potion effect = net.minecraft.potion.Potion.getPotionFromResourceLocation(key);
                int id = effect == null ? -1 : net.minecraft.potion.Potion.getIdFromPotion(effect);
                if (id < 0 || id > 255) throw new com.google.gson.JsonParseException("Invalid effect " + key);
                entry.setByte("Id", (byte) id);
                entry.setByte("Amplifier", (byte) entry.getInteger("Amplifier"));
            }
        } catch (net.minecraft.nbt.NBTException invalid) {
            throw new com.google.gson.JsonParseException("Invalid result data", invalid);
        }
    }

    static boolean matches(ItemStack stack, ProcessIngredient condition) {
        if (stack.isEmpty()) return false;
        if (condition.nativeIngredient != null) return condition.nativeIngredient.matches(stack);
        StackPatch patch = condition.patch;
        if (patch.mapId >= 0 && (stack.getItem() != net.minecraft.init.Items.FILLED_MAP
                || stack.getMetadata() != patch.mapId)) return false;
        if (patch.damage >= 0 && stack.getItemDamage() != patch.damage) return false;
        if (condition.strict) {
            ItemStack expected = apply(new ItemStack(stack.getItem()), patch);
            return !expected.isEmpty() && java.util.Objects.equals(expected.getTagCompound(), stack.getTagCompound());
        }
        return patch.tag.isEmpty() || net.minecraft.nbt.NBTUtil.areNBTEquals(patch.tag, stack.getTagCompound(), true);
    }

    static ItemStack apply(ItemStack stack, StackPatch patch) {
        if (patch == null || stack.isEmpty()) return stack;
        if (patch.mapId >= 0) {
            if (stack.getItem() != net.minecraft.init.Items.FILLED_MAP) return ItemStack.EMPTY;
            stack.setItemDamage(patch.mapId);
        }
        if (patch.damage >= 0) {
            if (patch.damage >= stack.getMaxDamage()) return ItemStack.EMPTY;
            stack.setItemDamage(patch.damage);
        }
        if (!patch.tag.isEmpty()) {
            NBTTagCompound data = stack.getTagCompound();
            if (data == null) data = new NBTTagCompound();
            data.merge(patch.tag);
            stack.setTagCompound(data);
        }
        return stack;
    }
}
