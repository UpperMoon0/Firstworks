package com.nstut.firstworks;

import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

@WailaPlugin
public final class JadePlugin implements IWailaPlugin, IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    @Override public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(this, WorkshopBarrelEntity.class);
        registration.registerBlockDataProvider(this, ManualStationEntity.class);
        registration.registerBlockDataProvider(this, WeavingLoomEntity.class);
        registration.registerBlockDataProvider(this, HeatStationEntity.class);
    }

    @Override public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(this, net.minecraft.world.level.block.Block.class);
    }

    @Override public ResourceLocation getUid() {
        return new ResourceLocation("firstworks", "station_progress");
    }

    @Override public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
        collect(tag, accessor.getBlockEntity());
    }

    @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        StationReadout mound = MoundInfo.current(accessor.getLevel(), accessor.getPosition());
        if (mound != null) {
            for (String[] fields : mound.lines) {
                addRow(tooltip, fields);
            }
        }
        if (accessor.getBlock() instanceof CharcoalPile) {
            tooltip.add(Component.translatable("jade.firstworks.charcoal_pile.stored",
                    accessor.getBlockState().getValue(CharcoalPile.AMOUNT)));
            return;
        }
        if (!(accessor.getBlock() instanceof WorkshopBarrel || accessor.getBlock() instanceof ManualStation
                || accessor.getBlock() instanceof WeavingLoom || accessor.getBlock() instanceof HeatStation)) return;
        CompoundTag tag = accessor.getServerData();
        for (int i = 0; i < 12; i++) {
            String row = tag.getString("firstworksLine" + i);
            if (row.isEmpty()) break;
            String[] fields = row.split("\\|", -1);
            if (!fields[0].startsWith("jade.firstworks.")) continue;
            addRow(tooltip, fields);
        }
    }

    private static void addRow(ITooltip tooltip, String[] fields) {
        Component label = translate(fields);
        float progress = StationReadout.progress(fields);
        if (progress < 0) {
            tooltip.add(label);
            return;
        }
        var helper = snownee.jade.api.ui.IElementHelper.get();
        tooltip.add(helper.progress(progress, label, helper.progressStyle().color(0xff376d82).textColor(0xffffffff),
                new snownee.jade.api.ui.BoxStyle(), false));
    }

    static Component translate(String[] fields) {
        Object[] args = StationReadout.arguments(fields, id -> {
            net.minecraft.world.item.ItemStack stack = WorkshopItems.INSTANCE.create(id);
            return stack.isEmpty() ? null : stack.getHoverName();
        }, id -> {
            net.minecraft.world.level.material.Fluid fluid = BarrelFluids.resolve(id);
            return fluid == null ? null : new net.minecraftforge.fluids.FluidStack(fluid, 1000).getDisplayName();
        });
        return Component.translatable(fields[0], args);
    }

    static void collect(CompoundTag tag, BlockEntity entity) {
        if (entity == null || entity.getLevel() == null) return;
        StationReadout view = new StationReadout();
        if (entity instanceof WorkshopBarrelEntity && entity.getBlockState().getBlock() instanceof WorkshopBarrel)
            view.barrel(((WorkshopBarrelEntity) entity).slots, entity.getBlockState().getValue(WorkshopBarrel.SEALED));
        else if (entity instanceof WeavingLoomEntity)
            view.loom(((WeavingLoomEntity) entity).slots);
        else if (entity instanceof ManualStationEntity && entity.getBlockState().getBlock() instanceof ManualStation)
            view.manual(((ManualStationEntity) entity).slots, ((ManualStation) entity.getBlockState().getBlock()).name());
        else if (entity instanceof HeatStationEntity && entity.getBlockState().getBlock() instanceof HeatStation) {
            HeatInventory.Station kind = HeatStation.kind(entity.getBlockState());
            if (kind != null) {
                view.heat(((HeatStationEntity) entity).slots, kind, entity.getLevel().getGameTime());
            } else {
                net.minecraft.core.BlockPos target = entity.getBlockPos().relative(entity.getBlockState().getValue(HeatStation.FACING));
                HeatInventory<?> furnace = null;
                if (entity.getLevel().hasChunkAt(target)
                        && entity.getLevel().getBlockState(target).getBlock() instanceof HeatStation
                        && HeatStation.kind(entity.getLevel().getBlockState(target)) == HeatInventory.Station.CRUCIBLE_FURNACE
                        && entity.getLevel().getBlockEntity(target) instanceof HeatStationEntity)
                    furnace = ((HeatStationEntity) entity.getLevel().getBlockEntity(target)).slots;
                view.bellows(furnace);
            }
        }
        int index = 0;
        for (String[] fields : view.lines) tag.putString("firstworksLine" + index++, String.join("|", fields));
    }
}
