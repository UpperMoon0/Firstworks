package com.nstut.firstworks;

import net.minecraft.item.EnumDyeColor;
import net.minecraftforge.client.event.ColorHandlerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = "firstworks", value = Side.CLIENT)
public final class WorkshopColors {
    static int barkColor(net.minecraft.item.ItemStack stack, int pixel) {
        String wood = stack.getTagCompound() == null ? "oak" : stack.getTagCompound().getString("FirstworksWood");
        return BarkPixels.color(wood, pixel, true, id -> net.minecraft.client.Minecraft.getMinecraft()
                .getResourceManager().getResource(new net.minecraft.util.ResourceLocation(id)).getInputStream());
    }

    @SubscribeEvent public static void colors(ColorHandlerEvent.Item event) {
        WorkshopItems items = WorkshopItems.INSTANCE;
        event.getItemColors().registerItemColorHandler(WorkshopColors::barkColor, items.create("firstworks:tree_bark").getItem());
        event.getItemColors().registerItemColorHandler((stack, layer) -> {
            if (layer != 0) return -1;
            return 0xFF000000 | EnumDyeColor.byMetadata(items.color(stack)).getColorValue();
        }, items.fleece(WorkshopCraft.RAW, 1, 0).getItem(), items.fleece(WorkshopCraft.CLEAN, 1, 0).getItem());
        event.getItemColors().registerItemColorHandler((stack, layer) -> layer == 1 ? 0xFF3F76E4 : -1,
                Firstworks.WATER_CLAY_BUCKET);
        event.getItemColors().registerItemColorHandler((stack, layer) -> layer == 1 ? 0xFF6B3F22 : -1,
                Tannin.clay, Tannin.bucket);
    }
}
