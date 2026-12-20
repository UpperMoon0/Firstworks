package com.nstut.firstworks;

final class BarkItem extends net.minecraft.world.item.Item {
    BarkItem(Properties properties) { super(properties); }

    @Override public net.minecraft.network.chat.Component getName(net.minecraft.world.item.ItemStack stack) {
        String wood = WorkshopItems.INSTANCE.appearance(stack);
        return net.minecraft.network.chat.Component.translatable("item.firstworks.tree_bark_named", WoodFamily.barkName(wood));
    }
}
