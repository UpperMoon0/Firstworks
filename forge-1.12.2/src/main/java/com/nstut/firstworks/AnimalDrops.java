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
        if (PortSettings.active.replaceAnimalLeatherDrops && Animals.LEATHER_DROPS_AS_RAW_HIDE.contains(type) && !Animals.NO_RAW_HIDE_DROPS.contains(type)) {
            event.getDrops().forEach(drop -> {
                if (drop.getItem().getItem() == Items.LEATHER) {
                    ItemStack hide = WorkshopItems.INSTANCE.create("firstworks:raw_hide");
                    hide.setCount(drop.getItem().getCount());
                    drop.setItem(hide);
                }
            });
        }
        if (!PortSettings.active.addAnimalBoneDrops || !Animals.DROPS_BONES.contains(type) || Animals.NO_BONE_DROPS.contains(type)) return;
        int looting = event.getLootingLevel();
        int count = 1 + mob.getRNG().nextInt(2);
        if (looting > 0) count += mob.getRNG().nextInt(looting + 1);
        event.getDrops().add(new EntityItem(mob.world, mob.posX, mob.posY, mob.posZ, new ItemStack(Items.BONE, count)));
    }
}
