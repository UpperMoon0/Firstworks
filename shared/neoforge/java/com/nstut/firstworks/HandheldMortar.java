package com.nstut.firstworks;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.ItemUseAnimation;

/** Native adapter for the shared handheld mortar session. Sneaking still places the old block. */
final class HandheldMortar extends BlockItem {
    HandheldMortar(Block block, Properties properties) { super(block, properties.useBlockDescriptionPrefix().durability(128)); }
    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack=player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || player.isShiftKeyDown() || player.isSpectator()) return InteractionResult.PASS;
        if (level.isClientSide() ? player.getOffhandItem().isEmpty() : !work.begin(player)) return InteractionResult.FAIL;
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }
    @Override public InteractionResult useOn(UseOnContext context) {
        Player player=context.getPlayer();
        if (player != null && !player.isShiftKeyDown()) return use(context.getLevel(),player,context.getHand());
        return super.useOn(context);
    }
    @Override public int getUseDuration(ItemStack stack, LivingEntity entity) { return HandheldMortarWork.USE_TICKS; }
    @Override public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.NONE; }
    @Override public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!level.isClientSide() && entity instanceof Player && work.tick((Player) entity,stack,remaining)) entity.stopUsingItem();
    }
    @Override public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        if (!level.isClientSide() && entity instanceof Player) work.release((Player) entity,stack,remaining);
        return true;
    }
    @Override public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, Entity entity, net.minecraft.world.entity.EquipmentSlot slot) {
        if (entity instanceof Player) work.observe((Player) entity, stack);
    }

    private ItemStack output(ManualRecipe recipe) { return ProcessRecipe.result(recipe); }

    final HandheldMortarWork<Level,Player,ItemStack> work = new HandheldMortarWork<Level,Player,ItemStack>() {
        @Override Level level(Player player) { return player.level(); }
        @Override ItemStack main(Player player) { return player.getMainHandItem(); }
        @Override ItemStack off(Player player) { return player.getOffhandItem(); }
        @Override boolean eligible(Player player) { return player.isAlive() && !player.isSpectator(); }
        @Override boolean same(ItemStack a,ItemStack b) { return ItemStack.isSameItemSameComponents(a,b); }
        @Override int count(ItemStack stack) { return stack.getCount(); }
        @Override ItemStack snapshot(ItemStack stack,int count) { ItemStack result=stack.copy(); result.setCount(count); return result; }
        @Override ManualRecipe recipe(Level level, ItemStack input) {
            if (input.isEmpty()) return null;
            ManualRecipe recipe=ProcessRecipe.select(level,"mortar_and_pestle",WorkshopItems.INSTANCE.id(input),input.getCount(),"",0,input,ItemStack.EMPTY);
            return recipe == null || output(recipe).isEmpty() ? null : recipe;
        }
        @Override Object resultName(ManualRecipe recipe) { return output(recipe).getHoverName(); }
        @Override Object inputName(ItemStack input) { return input.getHoverName(); }
        @Override boolean event(Player player, ManualRecipe recipe, ItemStack consumed, boolean before) {
            return ScriptHooks.fire(player,"mortarGrinding",before,recipe.recipeId,consumed,output(recipe),ItemStack.EMPTY);
        }
        @Override void transfer(Player player, ItemStack input, ManualRecipe recipe) {
            if (!player.hasInfiniteMaterials()) input.shrink(recipe.required);
            player.getInventory().placeItemBackInInventory(output(recipe));
            if (!player.hasInfiniteMaterials()) main(player).hurtAndBreak(1, player, InteractionHand.MAIN_HAND);
        }
        @Override long time(Level level) { return level.getGameTime(); }
        @Override void cue(Player player, boolean crush, boolean finished) { player.level().playSound(null, player.getX(),player.getY(),player.getZ(), finished ? net.minecraft.sounds.SoundEvents.ITEM_PICKUP : net.minecraft.sounds.SoundEvents.STONE_HIT, net.minecraft.sounds.SoundSource.PLAYERS,.6F,finished ? 1.15F : crush ? .9F : 1.3F); }
        @Override void hint(Player player, String key, Object... args) {
            boolean progress = args.length > 0 && (key.endsWith(".tap") || key.endsWith(".hold"));
            net.minecraft.network.chat.MutableComponent message = net.minecraft.network.chat.Component.translatable(key, progress ? new Object[0] : args);
            if (progress) message.append(" ").append(net.minecraft.network.chat.Component.translatable("hint.firstworks.handheld_mortar.progress",args));
            HeatStationEntity.feedback(player,message); }
    };
}
