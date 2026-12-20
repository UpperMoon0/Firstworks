package com.nstut.firstworks;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

final class Ochre {
    private static final TagKey<Block> SOURCES = TagKey.create(Registries.BLOCK, Identifier.parse("firstworks:ochre_sources"));

    static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.HarvestCheck event) -> {
            Player player = event.getEntity();
            if (matches(player, event.getTargetBlock(), player.getMainHandItem())) event.setCanHarvest(true);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Ochre::drops);
    }

    private static boolean matches(Player player, BlockState state, ItemStack tool) {
        return !player.hasInfiniteMaterials() && state.is(SOURCES) && WorkshopItems.INSTANCE.knife(tool)
                && tool.getEnchantments().keySet().stream().noneMatch(holder -> holder.is(Enchantments.SILK_TOUCH));
    }

    private static void drops(BlockDropsEvent event) {
        if (event.isCanceled() || !event.getLevel().getGameRules().get(GameRules.BLOCK_DROPS)
                || !(event.getBreaker() instanceof Player player) || !matches(player, event.getState(), event.getTool())) return;
        var pos = event.getPos();
        event.getDrops().clear();
        event.getDrops().add(new ItemEntity(event.getLevel(), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                WorkshopItems.INSTANCE.create("firstworks:raw_ochre")));
        event.setDroppedExperience(0);
        player.getMainHandItem().hurtAndBreak(1, player, InteractionHand.MAIN_HAND);
    }
}
