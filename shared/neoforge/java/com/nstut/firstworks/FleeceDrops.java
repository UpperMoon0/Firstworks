package com.nstut.firstworks;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

final class FleeceDrops {
    static void register() {
        NeoForge.EVENT_BUS.addListener(FleeceDrops::shear);
        NeoForge.EVENT_BUS.addListener(FleeceDrops::death);
    }

    public static void shear(PlayerInteractEvent.EntityInteract event) {
        if (!PortSettings.active.enableTextileProgression) return;
        if (event.isCanceled() || !(event.getTarget() instanceof Sheep)) return;
        Sheep sheep = (Sheep) event.getTarget();
        ItemStack held = event.getItemStack();
        if (held.isEmpty() || !sheep.readyForShearing()) return;
        boolean knife = WorkshopItems.INSTANCE.knife(held);
        if (!knife && !(held.is(Tags.Items.TOOLS_SHEAR))) return;
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (event.getLevel().isClientSide()) return;
        Player player = event.getEntity();
        sheep.setSheared(true);
        sheep.playSound(SoundEvents.SHEEP_SHEAR, knife ? .8F : 1F, knife ? .85F : 1F);
        sheep.gameEvent(GameEvent.SHEAR, player);
        int amount = knife ? 1 : 3 + sheep.getRandom().nextInt(3);
        ItemStack fleece = WorkshopItems.INSTANCE.fleece(WorkshopCraft.RAW, amount, sheep.getColor().getId());
        sheep.spawnAtLocation((ServerLevel) event.getLevel(), fleece);
        int cost = knife ? 8 : 1;
        held.hurtAndBreak(cost, player, event.getHand());
    }

    public static void death(LivingDropsEvent event) {
        AnimalDrops.apply(event);
        if (!PortSettings.active.enableTextileProgression) return;
        if (!(event.getEntity() instanceof Sheep)) return;
        Sheep sheep = (Sheep) event.getEntity();
        event.getDrops().forEach(drop -> {
            if (drop.getItem().is(ItemTags.WOOL)) {
                int amount = 1 + sheep.getRandom().nextInt(2);
                drop.setItem(WorkshopItems.INSTANCE.fleece(WorkshopCraft.RAW, amount, sheep.getColor().getId()));
            }
        });
    }
}
