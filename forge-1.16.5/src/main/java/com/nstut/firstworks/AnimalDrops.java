package com.nstut.firstworks;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ITag;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.entity.living.LivingDropsEvent;

final class AnimalDrops {
    private static final ITag.INamedTag<net.minecraft.item.Item> RAW_HIDES = net.minecraft.tags.ItemTags.createOptional(new ResourceLocation("firstworks", "raw_hides"));
    private static final ITag.INamedTag<EntityType<?>> DROPS_BONES = tag("drops_bones");
    private static final ITag.INamedTag<EntityType<?>> NO_BONE_DROPS = tag("no_bone_drops");
    private static final ITag.INamedTag<EntityType<?>> LEATHER_DROPS_AS_RAW_HIDE = tag("leather_drops_as_raw_hide");
    private static final ITag.INamedTag<EntityType<?>> NO_RAW_HIDE_DROPS = tag("no_raw_hide_drops");

    private static ITag.INamedTag<EntityType<?>> tag(String name) {
        return EntityTypeTags.createOptional(new ResourceLocation("firstworks", name));
    }

    static void apply(LivingDropsEvent event) {
        LivingEntity mob = event.getEntityLiving();
        EntityType<?> type = mob.getType();
        int looting = event.getLootingLevel();
        AnimalProfiles.Profile profile = AnimalProfiles.active.get(String.valueOf(type.getRegistryName()));
        if (PortSettings.active.replaceAnimalLeatherDrops && !type.is(NO_RAW_HIDE_DROPS)) {
            if (profile.hide != null) {
                int count = profile.hide.roll(mob.getRandom()::nextInt, looting);
                event.getDrops().removeIf(drop -> drop.getItem().getItem() == Items.LEATHER
                        || drop.getItem().getItem().is(RAW_HIDES));
                if (count > 0) {
                    ItemStack hide = WorkshopItems.INSTANCE.create("firstworks:raw_hide");
                    hide.setCount(count);
                    event.getDrops().add(new ItemEntity(mob.level, mob.getX(), mob.getY(), mob.getZ(), hide));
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
        if (count > 0) event.getDrops().add(new ItemEntity(mob.level, mob.getX(), mob.getY(), mob.getZ(), new ItemStack(Items.BONE, count)));
    }
}
