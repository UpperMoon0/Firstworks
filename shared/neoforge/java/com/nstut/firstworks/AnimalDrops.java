package com.nstut.firstworks;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

final class AnimalDrops {
    private static final TagKey<net.minecraft.world.item.Item> RAW_HIDES = TagKey.create(Registries.ITEM, Identifier.parse("firstworks:raw_hides"));
    private static final TagKey<EntityType<?>> DROPS_BONES = tag("drops_bones");
    private static final TagKey<EntityType<?>> NO_BONE_DROPS = tag("no_bone_drops");
    private static final TagKey<EntityType<?>> LEATHER_DROPS_AS_RAW_HIDE = tag("leather_drops_as_raw_hide");
    private static final TagKey<EntityType<?>> NO_RAW_HIDE_DROPS = tag("no_raw_hide_drops");

    private static TagKey<EntityType<?>> tag(String name) {
        return TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("firstworks", name));
    }

    static void apply(LivingDropsEvent event) {
        LivingEntity mob = event.getEntity();
        var type = mob.getType().builtInRegistryHolder();
        int looting = 0;
        if (event.getSource() != null && event.getSource().getEntity() instanceof LivingEntity attacker) {
            var enchantment = mob.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(Enchantments.LOOTING);
            if (enchantment.isPresent()) looting = EnchantmentHelper.getEnchantmentLevel(enchantment.get(), attacker);
        }
        AnimalProfiles.Profile profile = AnimalProfiles.active.get(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString());
        if (PortSettings.active.replaceAnimalLeatherDrops && !type.is(NO_RAW_HIDE_DROPS)) {
            if (profile.hide != null) {
                int count = profile.hide.roll(mob.getRandom()::nextInt, looting);
                event.getDrops().removeIf(drop -> drop.getItem().getItem() == Items.LEATHER
                        || drop.getItem().is(RAW_HIDES));
                if (count > 0) {
                    ItemStack hide = WorkshopItems.INSTANCE.create("firstworks:raw_hide");
                    hide.setCount(count);
                    event.getDrops().add(new ItemEntity(mob.level(), mob.getX(), mob.getY(), mob.getZ(), hide));
                }
            } else if (type.is(LEATHER_DROPS_AS_RAW_HIDE)) {
                event.getDrops().forEach(drop -> {
                    if (drop.getItem().getItem() == Items.LEATHER) {
                        ItemStack hide = WorkshopItems.INSTANCE.create("firstworks:raw_hide");
                        hide.setCount(drop.getItem().getCount());
                        drop.setItem(hide);
                    }
                });
            }
        }
        if (!PortSettings.active.addAnimalBoneDrops || type.is(NO_BONE_DROPS)) return;
        int count;
        if (profile.bones != null) count = profile.bones.roll(mob.getRandom()::nextInt, looting);
        else {
            if (!type.is(DROPS_BONES)) return;
            count = 1 + mob.getRandom().nextInt(2);
            if (looting > 0) count += mob.getRandom().nextInt(looting + 1);
        }
        if (count > 0) event.getDrops().add(new ItemEntity(mob.level(), mob.getX(), mob.getY(), mob.getZ(), new ItemStack(Items.BONE, count)));
    }
}
