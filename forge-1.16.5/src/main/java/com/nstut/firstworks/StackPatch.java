package com.nstut.firstworks;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;

/** Native NBT is parsed once per recipe and copied into each new result. */
final class StackPatch {
    private final CompoundNBT tag;
    private final int damage;

    StackPatch(CoolingPatch patch) {
        damage = patch.damage;
        try {
            tag = net.minecraft.nbt.JsonToNBT.parseTag(patch.nbt(false));
            normalizeDisplay(tag);
            net.minecraft.nbt.ListNBT attributes = tag.getList("AttributeModifiers", 10);
            for (int i = 0; i < attributes.size(); i++) {
                CompoundNBT modifier = attributes.getCompound(i);
                modifier.putUUID("UUID", java.util.UUID.nameUUIDFromBytes(
                        modifier.getString("Name").getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            }
            net.minecraft.nbt.ListNBT effects = tag.getList("CustomPotionEffects", 10);
            for (int i = 0; i < effects.size(); i++) {
                CompoundNBT entry = effects.getCompound(i);
                String key = entry.getString("Id");
                net.minecraft.potion.Effect effect = net.minecraftforge.registries.ForgeRegistries.POTIONS.getValue(new net.minecraft.util.ResourceLocation(key));
                int id = effect == null ? -1 : net.minecraft.potion.Effect.getId(effect);
                if (id < 0 || id > 255) throw new com.google.gson.JsonParseException("Invalid effect " + key);
                entry.putByte("Id", (byte) id);
                entry.putByte("Amplifier", (byte) entry.getInt("Amplifier"));
            }
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException invalid) {
            throw new com.google.gson.JsonParseException("Invalid result data", invalid);
        }
    }

    // Equivalent literal text may be encoded as a string or a component object.
    private static void normalizeDisplay(CompoundNBT data) {
        if (!data.contains("display", 10)) return;
        CompoundNBT display = data.getCompound("display");
        if (display.contains("Name", 8)) display.putString("Name", normalize(display.getString("Name")));
        net.minecraft.nbt.ListNBT lore = display.getList("Lore", 8);
        for (int i = 0; i < lore.size(); i++)
            lore.set(i, net.minecraft.nbt.StringNBT.valueOf(normalize(lore.getString(i))));
    }

    private static String normalize(String json) {
        return net.minecraft.util.text.ITextComponent.Serializer.toJson(
                java.util.Objects.requireNonNull(net.minecraft.util.text.ITextComponent.Serializer.fromJson(json)));
    }

    static boolean matches(ItemStack stack, ProcessIngredient condition) {
        if (stack.isEmpty()) return false;
        if (condition.nativeIngredient != null) return condition.nativeIngredient.matches(stack);
        StackPatch patch = condition.patch;
        if (patch.damage >= 0 && stack.getDamageValue() != patch.damage) return false;
        CompoundNBT actual = stack.getTag();
        if (actual != null && patch.tag.contains("display", 10)) {
            actual = actual.copy();
            try {
                normalizeDisplay(actual);
            } catch (RuntimeException invalidText) {
                return false;
            }
        }
        if (condition.strict) {
            ItemStack expected = apply(new ItemStack(stack.getItem()), patch);
            return !expected.isEmpty() && java.util.Objects.equals(expected.getTag(), actual);
        }
        return patch.tag.isEmpty() || net.minecraft.nbt.NBTUtil.compareNbt(patch.tag, actual, true);
    }

    static ItemStack apply(ItemStack stack, StackPatch patch) {
        if (patch == null || stack.isEmpty()) return stack;
        if (patch.damage >= 0) {
            if (patch.damage >= stack.getMaxDamage()) return ItemStack.EMPTY;
            stack.setDamageValue(patch.damage);
        }
        if (!patch.tag.isEmpty()) {
            CompoundNBT data = stack.getTag();
            if (data == null) data = new CompoundNBT();
            data.merge(patch.tag);
            stack.setTag(data);
        }
        return stack;
    }
}
