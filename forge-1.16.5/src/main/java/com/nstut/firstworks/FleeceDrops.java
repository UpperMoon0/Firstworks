package com.nstut.firstworks;

import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.SoundEvents;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

final class FleeceDrops {
    static void register() {
        MinecraftForge.EVENT_BUS.addListener(FleeceDrops::shear);
        MinecraftForge.EVENT_BUS.addListener(FleeceDrops::death);
    }

    public static void shear(PlayerInteractEvent.EntityInteract event) {
        if (!PortSettings.active.enableTextileProgression) return;
        if (event.isCanceled() || !(event.getTarget() instanceof SheepEntity)) return;
        SheepEntity sheep = (SheepEntity) event.getTarget();
        ItemStack held = event.getItemStack();
        if (held.isEmpty() || !sheep.readyForShearing()) return;
        boolean knife = WorkshopItems.INSTANCE.knife(held);
        if (!knife && !(held.getItem() == Items.SHEARS)) return;
        event.setCancellationResult(ActionResultType.SUCCESS);
        event.setCanceled(true);
        if (event.getWorld().isClientSide()) return;
        PlayerEntity player = event.getPlayer();
        sheep.setSheared(true);
        sheep.playSound(SoundEvents.SHEEP_SHEAR, knife ? .8F : 1F, knife ? .85F : 1F);
        int amount = knife ? 1 : 3 + sheep.getRandom().nextInt(3);
        ItemStack fleece = WorkshopItems.INSTANCE.fleece(WorkshopCraft.RAW, amount, sheep.getColor().getId());
        sheep.spawnAtLocation(fleece);
        int cost = knife ? 8 : 1;
        held.hurtAndBreak(cost, player, p -> p.broadcastBreakEvent(event.getHand()));
    }

    public static void death(LivingDropsEvent event) {
        AnimalDrops.apply(event);
        if (!PortSettings.active.enableTextileProgression) return;
        if (!(event.getEntityLiving() instanceof SheepEntity)) return;
        SheepEntity sheep = (SheepEntity) event.getEntityLiving();
        event.getDrops().forEach(drop -> {
            if (drop.getItem().getItem().is(ItemTags.WOOL)) {
                int amount = 1 + sheep.getRandom().nextInt(2);
                drop.setItem(WorkshopItems.INSTANCE.fleece(WorkshopCraft.RAW, amount, sheep.getColor().getId()));
            }
        });
    }
}
