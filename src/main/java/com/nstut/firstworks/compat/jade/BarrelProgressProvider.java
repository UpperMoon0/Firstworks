package com.nstut.firstworks.compat.jade;

import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.content.barrel.BarrelBlock;
import com.nstut.firstworks.content.barrel.BarrelBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec2;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IElementHelper;

public enum BarrelProgressProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    private static final ResourceLocation UID = Firstworks.id("barrel_progress");
    private static final String ACTIVE = "FirstworksActive";
    private static final String PROGRESS = "FirstworksProgress";
    private static final String DURATION = "FirstworksDuration";
    private static final String CANCELLED = "FirstworksCancelled";
    private static final String SEALED = "FirstworksSealed";
    private static final String OUTPUT_ITEM = "FirstworksOutputItem";
    private static final String OUTPUT_FLUID = "FirstworksOutputFluid";
    private static final String TOTAL_FLUID = "FirstworksTotalFluid";
    private static final String CAPACITY = "FirstworksCapacity";

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof BarrelBlockEntity barrel)) return;
        int duration = barrel.getActiveDuration();
        data.putBoolean(ACTIVE, duration > 0);
        data.putInt(PROGRESS, barrel.getProgress());
        data.putInt(DURATION, duration);
        data.putBoolean(CANCELLED, barrel.isProcessCancelled());
        data.putBoolean(SEALED, accessor.getBlockState().getValue(BarrelBlock.SEALED));
        barrel.getActiveRecipe().ifPresent(holder -> {
            var recipe = holder.value();
            if (!recipe.result().isEmpty()) {
                JadeVisual.put(data, "Result", recipe.result());
                data.putString(OUTPUT_ITEM, recipe.result().getDescriptionId());
            }
            if (!recipe.outputFluid().equals(com.nstut.firstworks.content.barrel.BarrelRecipe.NO_FLUID)) {
                var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.get(recipe.outputFluid());
                if (fluid != Fluids.EMPTY) {
                    data.putString(OUTPUT_FLUID, fluid.getFluidType().getDescriptionId());
                }
            }
        });
        if (barrel.hasOutput()) {
            JadeVisual.put(data, "Stored", barrel.getOutput());
            JadeVisual.put(data, "Bonus", barrel.getByproduct());
            data.putInt("StoredCount", barrel.getOutput().getCount());
            data.putInt("BonusCount", barrel.getByproduct().getCount());
        }
        appendFluidData(data, barrel);
        data.putInt(TOTAL_FLUID, barrel.getTotalFluidAmount());
        data.putInt(CAPACITY, com.nstut.firstworks.content.barrel.BarrelBlockEntity.CAPACITY);
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (data.getInt("StoredCount") > 0 || data.getInt("BonusCount") > 0) {
            for (String key : new String[]{"Stored", "Bonus"}) {
                int count = data.getInt(key + "Count");
                if (count > 0) JadeVisual.row(tooltip, data.getString("FWIcon" + key),
                        Component.literal("×" + count));
            }
        } else if (data.getBoolean(CANCELLED)) {
            tooltip.add(Component.translatable("jade.firstworks.barrel.cancelled"));
        } else if (!data.getBoolean(ACTIVE)) {
            tooltip.add(Component.translatable(data.getBoolean(SEALED)
                    ? "jade.firstworks.barrel.waiting"
                    : "jade.firstworks.barrel.open"));
        } else {
        int progress = data.getInt(PROGRESS);
        int duration = Math.max(1, data.getInt(DURATION));
        float fraction = Mth.clamp((float) progress / duration, 0.0F, 1.0F);
        int secondsLeft = Math.max(0, (duration - progress + 19) / 20);
        String timeLeft = secondsLeft >= 60
                ? "%d:%02d".formatted(secondsLeft / 60, secondsLeft % 60)
                : "%d s".formatted(secondsLeft);
        IElementHelper helper = IElementHelper.get();
        boolean hasItemOutput = data.contains(OUTPUT_ITEM);
        boolean hasFluidOutput = data.contains(OUTPUT_FLUID);
        if (hasItemOutput && hasFluidOutput) {
            JadeVisual.row(tooltip, data.getString("FWIconResult"), Component.translatable("jade.firstworks.barrel.making_both",
                    Component.translatable(data.getString(OUTPUT_ITEM)).withStyle(ChatFormatting.GOLD),
                    Component.translatable(data.getString(OUTPUT_FLUID)).withStyle(ChatFormatting.GOLD))
                    .withStyle(ChatFormatting.WHITE));
        } else if (hasItemOutput) {
            JadeVisual.row(tooltip, data.getString("FWIconResult"), Component.translatable("jade.firstworks.barrel.making",
                    Component.translatable(data.getString(OUTPUT_ITEM)).withStyle(ChatFormatting.GOLD))
                    .withStyle(ChatFormatting.WHITE));
        } else if (hasFluidOutput) {
            JadeVisual.row(tooltip, "minecraft:bucket", Component.translatable("jade.firstworks.barrel.making",
                    Component.translatable(data.getString(OUTPUT_FLUID)).withStyle(ChatFormatting.GOLD))
                    .withStyle(ChatFormatting.WHITE));
        }
        tooltip.add(helper.progress(
                fraction,
                Component.translatable("jade.firstworks.barrel.processing", timeLeft)
                        .withStyle(ChatFormatting.WHITE),
                helper.progressStyle()
                        .color(0xFF302B27, 0xFF51463C)
                        .textColor(0xFFFFFFFF),
                BoxStyle.getTransparent(),
                false).size(new Vec2(140, 12)));
        }
        appendStoredFluids(tooltip, data);
    }

    public static void appendFluidData(CompoundTag data, BarrelBlockEntity barrel) {
        writeFluid(data, "Input", barrel.getInputTank().getFluid());
        writeFluid(data, "Output", barrel.getOutputTank().getFluid());
    }

    private static void writeFluid(CompoundTag data, String store, net.neoforged.neoforge.fluids.FluidStack fluid) {
        data.putInt("Firstworks" + store + "Amount", fluid.getAmount());
        if (!fluid.isEmpty()) data.putString("Firstworks" + store + "Name",
                fluid.getFluidType().getDescriptionId(fluid));
        else data.remove("Firstworks" + store + "Name");
    }

    private void appendStoredFluids(ITooltip tooltip, CompoundTag data) {
        boolean mixed = data.getInt("FirstworksInputAmount") > 0 && data.getInt("FirstworksOutputAmount") > 0;
        int total = data.getInt(TOTAL_FLUID);
        int capacity = data.getInt(CAPACITY);
        for (String store : java.util.List.of("Input", "Output")) {
            if (data.getInt("Firstworks" + store + "Amount") <= 0) continue;
            Component name = data.contains("Firstworks" + store + "Name")
                    ? Component.translatable(data.getString("Firstworks" + store + "Name"))
                    : Component.translatable("jade.firstworks.barrel.empty");
            if (!mixed) {
                JadeVisual.meter(tooltip, total, capacity, JadeVisual.FLUID, Component.translatable(
                        store.equals("Input") ? "jade.firstworks.barrel.input_tank" : "jade.firstworks.barrel.output_tank",
                        name, total, capacity).withStyle(ChatFormatting.WHITE));
                return;
            }
            JadeVisual.row(tooltip, "minecraft:bucket", Component.translatable("jade.firstworks.barrel." + store.toLowerCase(java.util.Locale.ROOT) + "_fluid",
                    name, data.getInt("Firstworks" + store + "Amount")));
        }
        if (!data.getBoolean(SEALED) && mixed) JadeVisual.row(tooltip, "minecraft:bucket", Component.translatable("jade.firstworks.barrel.drain_hint"));
        JadeVisual.meter(tooltip, data.getInt(TOTAL_FLUID), data.getInt(CAPACITY), JadeVisual.FLUID,
                Component.translatable("jade.firstworks.barrel.fluid_capacity",
                data.getInt(TOTAL_FLUID), data.getInt(CAPACITY)).withStyle(ChatFormatting.WHITE));
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }
}
