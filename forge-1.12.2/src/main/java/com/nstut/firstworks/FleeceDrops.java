package com.nstut.firstworks;

import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = "firstworks")
public final class FleeceDrops {
    @SubscribeEvent
    public static void shear(PlayerInteractEvent.EntityInteract event) {
        if (event.isCanceled() || !(event.getTarget() instanceof EntitySheep)) return;
        EntitySheep sheep = (EntitySheep) event.getTarget();
        ItemStack held = event.getItemStack();
        if (held.isEmpty() || !sheep.isEntityAlive() || sheep.isChild() || sheep.getSheared()) return;
        String id = TextileItems.INSTANCE.id(held);
        boolean knife = id.equals("firstworks:bone_knife") || id.equals("firstworks:flint_knife")
                || id.equals("firstworks:copper_knife");
        if (!knife && !(held.getItem() == Items.SHEARS)) return;
        event.setCancellationResult(EnumActionResult.SUCCESS);
        event.setCanceled(true);
        if (event.getWorld().isRemote) return;
        EntityPlayer player = event.getEntityPlayer();
        sheep.setSheared(true);
        sheep.playSound(SoundEvents.ENTITY_SHEEP_SHEAR, knife ? .8F : 1F, knife ? .85F : 1F);
        int amount = knife ? 1 : 3 + sheep.getRNG().nextInt(3);
        ItemStack fleece = TextileItems.INSTANCE.fleece(TextileCraft.RAW, amount, sheep.getFleeceColor().getMetadata());
        sheep.entityDropItem(fleece, 1F);
        int cost = knife ? 8 : 1;
        held.damageItem(cost, player);
    }

    @SubscribeEvent
    public static void death(LivingDropsEvent event) {
        if (!(event.getEntityLiving() instanceof EntitySheep)) return;
        EntitySheep sheep = (EntitySheep) event.getEntityLiving();
        event.getDrops().forEach(drop -> {
            if (drop.getItem().getItem() == Item.getItemFromBlock(Blocks.WOOL)) {
                int amount = 1 + sheep.getRNG().nextInt(2);
                drop.setItem(TextileItems.INSTANCE.fleece(TextileCraft.RAW, amount, sheep.getFleeceColor().getMetadata()));
            }
        });
    }
}
