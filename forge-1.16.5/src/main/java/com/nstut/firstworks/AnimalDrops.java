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
        if (PortSettings.active.replaceAnimalLeatherDrops && type.is(LEATHER_DROPS_AS_RAW_HIDE) && !type.is(NO_RAW_HIDE_DROPS)) {
            event.getDrops().forEach(drop -> {
                if (drop.getItem().getItem() == Items.LEATHER) {
                    ItemStack hide = WorkshopItems.INSTANCE.create("firstworks:raw_hide");
                    hide.setCount(drop.getItem().getCount());
                    drop.setItem(hide);
                }
            });
        }
        if (!PortSettings.active.addAnimalBoneDrops || !type.is(DROPS_BONES) || type.is(NO_BONE_DROPS)) return;
        int looting = event.getLootingLevel();
        int count = 1 + mob.getRandom().nextInt(2);
        if (looting > 0) count += mob.getRandom().nextInt(looting + 1);
        event.getDrops().add(new ItemEntity(mob.level, mob.getX(), mob.getY(), mob.getZ(), new ItemStack(Items.BONE, count)));
    }
}
