package com.nstut.firstworks;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT)
public final class WorkshopColors implements ItemTintSource {
    private static final MapCodec<WorkshopColors> CODEC = MapCodec.unit(WorkshopColors::new);

    @SubscribeEvent public static void register(RegisterColorHandlersEvent.ItemTintSources event) {
        event.register(Identifier.fromNamespaceAndPath("firstworks", "fleece"), CODEC);
    }

    @Override public int calculate(ItemStack stack, ClientLevel level, LivingEntity owner) {
        return DyeColor.byId(WorkshopItems.INSTANCE.color(stack)).getTextureDiffuseColor();
    }

    @Override public MapCodec<WorkshopColors> type() { return CODEC; }
}
