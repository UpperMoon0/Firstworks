package com.nstut.firstworks;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.UseAction;
import net.minecraft.item.ItemUseContext;
import net.minecraft.block.Block;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** Native adapter for the shared handheld mortar session. Sneaking still places the old block. */
final class HandheldMortar extends BlockItem {
    HandheldMortar(Block block, Properties properties) { super(block, properties.durability(128)); }
    @Override public ActionResult<ItemStack> use(World level, PlayerEntity player, Hand hand) {
        ItemStack stack=player.getItemInHand(hand);
        if (hand != Hand.MAIN_HAND || player.isShiftKeyDown() || player.isSpectator()) return ActionResult.pass(stack);
        if (level.isClientSide() ? player.getOffhandItem().isEmpty() : !work.begin(player)) return ActionResult.fail(stack);
        player.startUsingItem(hand);
        return ActionResult.consume(stack);
    }
    @Override public ActionResultType useOn(ItemUseContext context) {
        PlayerEntity player=context.getPlayer();
        if (player != null && !player.isShiftKeyDown()) return use(context.getLevel(),player,context.getHand()).getResult();
        return super.useOn(context);
    }
    @Override public int getUseDuration(ItemStack stack) { return HandheldMortarWork.USE_TICKS; }
    @Override public UseAction getUseAnimation(ItemStack stack) { return UseAction.NONE; }
    @Override public void onUseTick(World level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!level.isClientSide() && entity instanceof PlayerEntity && work.tick((PlayerEntity) entity,stack,remaining)) entity.stopUsingItem();
    }
    @Override public void releaseUsing(ItemStack stack, World level, LivingEntity entity, int remaining) {
        if (!level.isClientSide() && entity instanceof PlayerEntity) work.release((PlayerEntity) entity,stack,remaining);

    }
    @Override public void inventoryTick(ItemStack stack, World level, Entity entity, int slot, boolean selected) {
        if (!level.isClientSide() && entity instanceof PlayerEntity) work.observe((PlayerEntity) entity, stack);
    }

    private ItemStack output(ManualRecipe recipe) { return ProcessRecipe.result(recipe); }

    final HandheldMortarWork<World,PlayerEntity,ItemStack> work = new HandheldMortarWork<World,PlayerEntity,ItemStack>() {
        @Override World level(PlayerEntity player) { return player.level; }
        @Override ItemStack main(PlayerEntity player) { return player.getMainHandItem(); }
        @Override ItemStack off(PlayerEntity player) { return player.getOffhandItem(); }
        @Override boolean eligible(PlayerEntity player) { return player.isAlive() && !player.isSpectator(); }
        @Override boolean same(ItemStack a,ItemStack b) { return ItemStack.isSame(a,b) && ItemStack.tagMatches(a,b); }
        @Override int count(ItemStack stack) { return stack.getCount(); }
        @Override ItemStack snapshot(ItemStack stack,int count) { ItemStack result=stack.copy(); result.setCount(count); return result; }
        @Override ManualRecipe recipe(World level, ItemStack input) {
            if (input.isEmpty()) return null;
            ManualRecipe recipe=ProcessRecipe.select(level,"mortar_and_pestle",WorkshopItems.INSTANCE.id(input),input.getCount(),"",0,input,ItemStack.EMPTY);
            return recipe == null || output(recipe).isEmpty() ? null : recipe;
        }
        @Override Object resultName(ManualRecipe recipe) { return output(recipe).getHoverName(); }
        @Override Object inputName(ItemStack input) { return input.getHoverName(); }
        @Override boolean event(PlayerEntity player, ManualRecipe recipe, ItemStack consumed, boolean before) {
            return ScriptHooks.fire(player,"mortarGrinding",before,recipe.recipeId,consumed,output(recipe),ItemStack.EMPTY);
        }
        @Override void transfer(PlayerEntity player, ItemStack input, ManualRecipe recipe) {
            if (!player.isCreative()) input.shrink(recipe.required);
            player.inventory.placeItemBackInInventory(player.level,output(recipe));
            if (!player.isCreative()) main(player).hurtAndBreak(1, player, p -> p.broadcastBreakEvent(Hand.MAIN_HAND));
        }
        @Override long time(World level) { return level.getGameTime(); }
        @Override void cue(PlayerEntity player, boolean crush, boolean finished) { player.level.playSound(null, player.getX(),player.getY(),player.getZ(), finished ? net.minecraft.util.SoundEvents.ITEM_PICKUP : net.minecraft.util.SoundEvents.STONE_HIT, net.minecraft.util.SoundCategory.PLAYERS,.6F,finished ? 1.15F : crush ? .9F : 1.3F); }
        @Override void hint(PlayerEntity player, String key, Object... args) {
            boolean progress = args.length > 0 && (key.endsWith(".tap") || key.endsWith(".hold"));
            net.minecraft.util.text.IFormattableTextComponent message = new net.minecraft.util.text.TranslationTextComponent(key, progress ? new Object[0] : args);
            if (progress) message.append(" ").append(new net.minecraft.util.text.TranslationTextComponent("hint.firstworks.handheld_mortar.progress",args));
            player.displayClientMessage(message,true); }
    };
}
