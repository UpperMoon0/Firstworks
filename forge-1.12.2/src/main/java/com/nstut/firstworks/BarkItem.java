package com.nstut.firstworks;

final class BarkItem extends CreativeGroup.MaterialItem {
    @Override public String getItemStackDisplayName(net.minecraft.item.ItemStack stack) {
        String wood = WorkshopItems.INSTANCE.appearance(stack);
        return net.minecraft.util.text.translation.I18n.translateToLocalFormatted("item.firstworks.tree_bark_named", WoodFamily.barkName(wood));
    }
}
