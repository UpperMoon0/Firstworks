package com.nstut.firstworks;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class WorkshopColors {
    @SubscribeEvent public static void colors(RegisterColorHandlersEvent.Item event) {
        WorkshopItems items = WorkshopItems.INSTANCE;
        event.register((stack, layer) -> {
            if (layer != 0) return -1;
            float[] rgb = DyeColor.byId(items.color(stack)).getTextureDiffuseColors();
            return 0xFF000000 | Math.round(rgb[0] * 255) << 16 | Math.round(rgb[1] * 255) << 8
                    | Math.round(rgb[2] * 255);
        }, items.fleece(WorkshopCraft.RAW, 1, 0).getItem(), items.fleece(WorkshopCraft.CLEAN, 1, 0).getItem());
        event.register((stack, layer) -> layer == 1 ? IClientFluidTypeExtensions.of(Fluids.WATER).getTintColor() : -1,
                Firstworks.WATER_CLAY_BUCKET.get());
        event.register((stack, layer) -> layer == 1 ? 0xFF6B3F22 : -1,
                Tannin.clay.get(), Tannin.bucket.get());
    }
}
