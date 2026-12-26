package com.nstut.firstworks;

import net.minecraft.block.Block;
import net.minecraft.item.ItemBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Native adapter for the shared handheld mortar session. Sneaking still places the old block. */
final class HandheldMortar extends ItemBlock {
    HandheldMortar(Block block) { super(block); setMaxStackSize(1); setMaxDamage(127); }
    @Override public ActionResult<ItemStack> onItemRightClick(World level, EntityPlayer player, EnumHand hand) {
        ItemStack stack=player.getHeldItem(hand);
        if (hand != EnumHand.MAIN_HAND || player.isSneaking() || player.isSpectator()) return new ActionResult<>(EnumActionResult.PASS,stack);
        if (level.isRemote ? player.getHeldItemOffhand().isEmpty() : !work.begin(player)) return new ActionResult<>(EnumActionResult.FAIL,stack);
        player.setActiveHand(hand);
        return new ActionResult<>(EnumActionResult.SUCCESS,stack);
    }
    @Override public EnumActionResult onItemUse(EntityPlayer player, World level, BlockPos pos, EnumHand hand, EnumFacing facing, float x, float y, float z) {
        if (!player.isSneaking()) return onItemRightClick(level,player,hand).getType();
        return super.onItemUse(player,level,pos,hand,facing,x,y,z);
    }
    @Override public int getMaxItemUseDuration(ItemStack stack) { return HandheldMortarWork.USE_TICKS; }
    @Override public EnumAction getItemUseAction(ItemStack stack) { return EnumAction.NONE; }
    @Override public void onUsingTick(ItemStack stack, EntityLivingBase entity, int remaining) {
        if (!entity.world.isRemote && entity instanceof EntityPlayer && work.tick((EntityPlayer) entity,stack,remaining)) entity.resetActiveHand();
    }
    @Override public void onPlayerStoppedUsing(ItemStack stack, World level, EntityLivingBase entity, int remaining) {
        if (!level.isRemote && entity instanceof EntityPlayer) work.release((EntityPlayer) entity,stack,remaining);
    }
    @Override public void onUpdate(ItemStack stack, World level, Entity entity, int slot, boolean selected) {
        if (!level.isRemote && entity instanceof EntityPlayer) work.observe((EntityPlayer) entity, stack);
    }

    private ItemStack output(ManualRecipe recipe) { if ("minecraft:bone_meal".equals(recipe.result)) return StackPatch.apply(new ItemStack(net.minecraft.init.Items.DYE,recipe.yieldCount,15),recipe.components);
        ItemStack result=WorkshopItems.INSTANCE.create(recipe.result);
        result.setCount(recipe.yieldCount);
        return StackPatch.apply(result,recipe.components); }

    final HandheldMortarWork<World,EntityPlayer,ItemStack> work = new HandheldMortarWork<World,EntityPlayer,ItemStack>() {
        @Override World level(EntityPlayer player) { return player.world; }
        @Override ItemStack main(EntityPlayer player) { return player.getHeldItemMainhand(); }
        @Override ItemStack off(EntityPlayer player) { return player.getHeldItemOffhand(); }
        @Override boolean eligible(EntityPlayer player) { return player.isEntityAlive() && !player.isSpectator(); }
        @Override boolean same(ItemStack a,ItemStack b) { return ItemStack.areItemsEqual(a,b) && ItemStack.areItemStackTagsEqual(a,b); }
        @Override int count(ItemStack stack) { return stack.getCount(); }
        @Override ItemStack snapshot(ItemStack stack,int count) { ItemStack result=stack.copy(); result.setCount(count); return result; }
        @Override ManualRecipe recipe(World level, ItemStack input) {
            if (input.isEmpty()) return null;
            String id=input.getItem() == net.minecraft.init.Items.COAL && input.getMetadata() == 1 ? "minecraft:charcoal" : input.getItem().getRegistryName().toString();
            ManualRecipe recipe=LegacyProcesses.active.select("mortar_and_pestle",id,input.getCount(),"",0,input,ItemStack.EMPTY);
            return recipe == null || output(recipe).isEmpty() ? null : recipe;
        }
        @Override Object resultName(ManualRecipe recipe) { return output(recipe).getDisplayName(); }
        @Override Object inputName(ItemStack input) { return input.getDisplayName(); }
        @Override boolean event(EntityPlayer player, ManualRecipe recipe, ItemStack consumed, boolean before) {
            return ScriptHooks.fire(player,"mortarGrinding",before,recipe.recipeId,consumed,output(recipe),ItemStack.EMPTY);
        }
        @Override void transfer(EntityPlayer player, ItemStack input, ManualRecipe recipe) {
            if (!player.isCreative()) input.shrink(recipe.required);
            player.inventory.placeItemBackInInventory(player.world, output(recipe));
            if (!player.isCreative()) main(player).damageItem(1, player);
        }
        @Override long time(World level) { return level.getTotalWorldTime(); }
        @Override void cue(EntityPlayer player, boolean crush, boolean finished) { player.world.playSound(null, player.posX,player.posY,player.posZ, finished ? net.minecraft.init.SoundEvents.ENTITY_ITEM_PICKUP : net.minecraft.init.SoundEvents.BLOCK_STONE_HIT, net.minecraft.util.SoundCategory.PLAYERS,.6F,finished ? 1.15F : crush ? .9F : 1.3F); }
        @Override void hint(EntityPlayer player, String key, Object... args) {
            boolean progress = args.length > 0 && (key.endsWith(".tap") || key.endsWith(".hold"));
            net.minecraft.util.text.ITextComponent message = new net.minecraft.util.text.TextComponentTranslation(key, progress ? new Object[0] : args);
            if (progress) message.appendText(" ").appendSibling(new net.minecraft.util.text.TextComponentTranslation("hint.firstworks.handheld_mortar.progress",args));
            player.sendStatusMessage(message,true); }
    };
}
