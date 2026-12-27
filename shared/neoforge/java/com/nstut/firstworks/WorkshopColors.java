package com.nstut.firstworks;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSources;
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
        event.register(Identifier.fromNamespaceAndPath("firstworks", "bark"), BarkTint.CODEC);
    }

    @SubscribeEvent public static void fluids(RegisterFluidModelsEvent event) {
        Material air = new Material(Identifier.parse("firstworks:block/compressed_air"));
        event.register(new FluidModel.Unbaked(air, air, null, FluidTintSources.constant(-1)),
                Tannin.air, Tannin.airFlowing);
        Material copper = new Material(Identifier.parse("firstworks:block/molten_copper"));
        event.register(new FluidModel.Unbaked(copper, copper, null, FluidTintSources.constant(-1)),
                Tannin.copper, Tannin.copperFlowing);
        Material iron = new Material(Identifier.parse("firstworks:block/molten_iron"));
        event.register(new FluidModel.Unbaked(iron, iron, null, FluidTintSources.constant(-1)),
                Tannin.iron, Tannin.ironFlowing);
        Material gold = new Material(Identifier.parse("firstworks:block/molten_gold"));
        event.register(new FluidModel.Unbaked(gold, gold, null, FluidTintSources.constant(-1)),
                Tannin.gold, Tannin.goldFlowing);
        event.register(new FluidModel.Unbaked(new Material(Identifier.parse("minecraft:block/water_still")),
                new Material(Identifier.parse("minecraft:block/water_flow")),
                new Material(Identifier.parse("minecraft:block/water_overlay")),
                FluidTintSources.constant(0xFF6B3F22)), Tannin.source, Tannin.flowing);
    }

    @Override public int calculate(ItemStack stack, ClientLevel level, LivingEntity owner) {
        return DyeColor.byId(WorkshopItems.INSTANCE.color(stack)).getTextureDiffuseColor();
    }

    record BarkTint(int pixel) implements ItemTintSource {
        static final MapCodec<BarkTint> CODEC = com.mojang.serialization.Codec.intRange(0, 255)
                .fieldOf("pixel").xmap(BarkTint::new, BarkTint::pixel);

        @Override public int calculate(ItemStack stack, ClientLevel level, LivingEntity owner) {
            return barkColor(stack, pixel);
        }

        @Override public MapCodec<BarkTint> type() { return CODEC; }
    }

    // All tint sources for a model see the same immutable component. Copy its tag only once.
    private record LastWood(net.minecraft.world.item.component.CustomData data, String wood) {}
    private static final ThreadLocal<LastWood> LAST = new ThreadLocal<>();

    static int barkColor(ItemStack stack, int pixel) {
        var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        LastWood last = LAST.get();
        if (last == null || last.data() != data) {
            last = new LastWood(data, data == null ? "oak" : data.copyTag().getStringOr("FirstworksWood", "oak"));
            LAST.set(last);
        }
        String wood = last.wood();
        return BarkPixels.color(wood, pixel, false, id -> net.minecraft.client.Minecraft.getInstance()
                .getResourceManager().open(Identifier.parse(id)));
    }

    @Override public MapCodec<WorkshopColors> type() { return CODEC; }
}
