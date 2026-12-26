package com.nstut.firstworks;

import net.minecraft.fluid.Fluids;
import net.minecraft.item.DyeColor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ColorHandlerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class WorkshopColors {
    @SubscribeEvent public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (String id : new String[]{"hand_spindle", "copper_spindle", "mortar_and_pestle"})
                net.minecraft.item.ItemModelsProperties.register(
                WorkshopItems.INSTANCE.create("firstworks:" + id).getItem(),
                new net.minecraft.util.ResourceLocation("firstworks", "spinning"),
                (stack, level, user) -> user != null && user.isUsingItem() && user.getUseItem() == stack
                        ? SpindleFrame.property(user.getTicksUsingItem()) : 0F);
        });
    }

    static int barkColor(net.minecraft.item.ItemStack stack, int pixel) {
        String wood = stack.getTag() == null ? "oak" : stack.getTag().getString("FirstworksWood");
        return BarkPixels.color(wood, pixel, false, id -> net.minecraft.client.Minecraft.getInstance()
                .getResourceManager().getResource(new net.minecraft.util.ResourceLocation(id)).getInputStream());
    }

    @SubscribeEvent public static void colors(ColorHandlerEvent.Item event) {
        WorkshopItems items = WorkshopItems.INSTANCE;
        event.getItemColors().register(WorkshopColors::barkColor, items.create("firstworks:tree_bark").getItem());
        event.getItemColors().register((stack, layer) -> {
            if (layer != 0) return -1;
            float[] rgb = DyeColor.byId(items.color(stack)).getTextureDiffuseColors();
            return 0xFF000000 | Math.round(rgb[0] * 255) << 16 | Math.round(rgb[1] * 255) << 8
                    | Math.round(rgb[2] * 255);
        }, items.fleece(WorkshopCraft.RAW, 1, 0).getItem(), items.fleece(WorkshopCraft.CLEAN, 1, 0).getItem());
        event.getItemColors().register((stack, layer) -> layer == 1 ? Fluids.WATER.getAttributes().getColor() : -1,
                Firstworks.WATER_CLAY_BUCKET.get());
        event.getItemColors().register((stack, layer) -> layer == 1 ? 0xFF6B3F22 : -1,
                Tannin.clay.get(), Tannin.bucket.get());
    }
}
