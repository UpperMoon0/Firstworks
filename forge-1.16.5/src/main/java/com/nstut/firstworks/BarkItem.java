package com.nstut.firstworks;

final class BarkItem extends CreativeGroup.MaterialItem {
    @Override public net.minecraft.util.text.ITextComponent getName(net.minecraft.item.ItemStack stack) {
        String wood = WorkshopItems.INSTANCE.appearance(stack);
        return new net.minecraft.util.text.TranslationTextComponent("item.firstworks.tree_bark_named", WoodFamily.barkName(wood));
    }
}
