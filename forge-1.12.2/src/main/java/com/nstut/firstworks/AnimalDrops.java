package com.nstut.firstworks;

import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDropsEvent;

final class AnimalDrops {

    static void apply(LivingDropsEvent event) {
        EntityLivingBase mob = event.getEntityLiving();
        String type = String.valueOf(EntityList.getKey(mob));
        int looting = event.getLootingLevel();
        AnimalProfiles.Profile profile = AnimalProfiles.active.get(type);
        if (PortSettings.active.replaceAnimalLeatherDrops && !Animals.NO_RAW_HIDE_DROPS.contains(type)) {
            if (profile.hide != null) {
                int count = profile.hide.roll(mob.getRNG()::nextInt, looting);
                event.getDrops().removeIf(drop -> drop.getItem().getItem() == Items.LEATHER
                        || WorkshopItems.INSTANCE.id(drop.getItem()).equals("firstworks:raw_hide"));
                if (count > 0) {
                    ItemStack hide = WorkshopItems.INSTANCE.create("firstworks:raw_hide");
                    hide.setCount(count);
                    event.getDrops().add(new EntityItem(mob.world, mob.posX, mob.posY, mob.posZ, hide));
                }
            } else if (Animals.LEATHER_DROPS_AS_RAW_HIDE.contains(type)) {
                event.getDrops().forEach(drop -> {
                    if (drop.getItem().getItem() == Items.LEATHER) {
                        ItemStack hide = WorkshopItems.INSTANCE.create("firstworks:raw_hide");
                        hide.setCount(drop.getItem().getCount());
                        drop.setItem(hide);
                    }
                });
            }
        }
        if (!PortSettings.active.addAnimalBoneDrops || Animals.NO_BONE_DROPS.contains(type)) return;
        int count;
        if (profile.bones != null) count = profile.bones.roll(mob.getRNG()::nextInt, looting);
        else {
            if (!Animals.DROPS_BONES.contains(type)) return;
            count = 1 + mob.getRNG().nextInt(2);
            if (looting > 0) count += mob.getRNG().nextInt(looting + 1);
        }
        if (count > 0) event.getDrops().add(new EntityItem(mob.world, mob.posX, mob.posY, mob.posZ, new ItemStack(Items.BONE, count)));
    }
}
