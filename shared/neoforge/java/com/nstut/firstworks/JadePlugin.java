package com.nstut.firstworks;

import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

@WailaPlugin
public final class JadePlugin implements IWailaPlugin, IBlockComponentProvider {
    @Override public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(new MoundProvider(), net.minecraft.world.level.block.Block.class);
        ServerData provider = new ServerData();
        registration.registerBlockDataProvider(provider, WorkshopBarrelEntity.class);
        registration.registerBlockDataProvider(provider, ManualStationEntity.class);
        registration.registerBlockDataProvider(provider, WeavingLoomEntity.class);
        registration.registerBlockDataProvider(provider, HeatStationEntity.class);
    }

    @Override public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new MoundTooltip(), net.minecraft.world.level.block.Block.class);
        registration.registerBlockComponent(this, WorkshopBarrel.class);
        registration.registerBlockComponent(this, ManualStation.class);
        registration.registerBlockComponent(this, WeavingLoom.class);
        registration.registerBlockComponent(this, HeatStation.class);
        registration.registerBlockComponent(this, CharcoalPile.class);
    }

    @Override public Identifier getUid() {
        return Identifier.parse("firstworks:station_progress");
    }

    private static final class MoundProvider implements IServerDataProvider<BlockAccessor> {
        @Override public Identifier getUid() { return Identifier.parse("firstworks:charcoal_mound"); }

        @Override public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
            if (!(accessor.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return;
            CharcoalMounds.Status status = MoundData.get(level).status(accessor.getPosition(), level.getGameTime());
            if (status == null) return;
            StationReadout view = new StationReadout();
            view.mound(status);
            int index = 0;
            for (String[] fields : view.lines) tag.putString("firstworksMound" + index++, String.join("|", fields));
        }
    }

    private static final class MoundTooltip implements IBlockComponentProvider {
        @Override public Identifier getUid() { return Identifier.parse("firstworks:charcoal_mound"); }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            appendRows(tooltip, accessor.getServerData(), "firstworksMound");
        }
    }

    private static final class ServerData implements IServerDataProvider<BlockAccessor> {
        @Override public Identifier getUid() { return Identifier.parse("firstworks:station_data"); }

        @Override public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
            collect(tag, accessor.getBlockEntity());
        }
    }

    @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (accessor.getBlock() instanceof CharcoalPile) {
            tooltip.add(Component.translatable("jade.firstworks.charcoal_pile.stored",
                    accessor.getBlockState().getValue(CharcoalPile.AMOUNT)));
            return;
        }
        appendRows(tooltip, accessor.getServerData(), "firstworksLine");
    }

    private static void appendRows(ITooltip tooltip, CompoundTag tag, String prefix) {
        for (int i = 0; i < 12; i++) {
            String row = tag.getStringOr(prefix + i, "");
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
        var bar = new snownee.jade.api.view.ProgressView(snownee.jade.api.view.ProgressView.Part.of(progress),
                label, snownee.jade.api.ui.JadeUI.progressStyle(), snownee.jade.api.ui.BoxStyle.transparent());
        tooltip.add(snownee.jade.api.ui.JadeUI.progress(bar));
    }

    static Component translate(String[] fields) {
        Object[] args = StationReadout.arguments(fields, id -> {
            net.minecraft.world.item.ItemStack stack = WorkshopItems.INSTANCE.create(id);
            return stack.isEmpty() ? null : stack.getHoverName();
        }, id -> {
            net.minecraft.world.level.material.Fluid fluid = BarrelFluids.resolve(id);
            return fluid == null ? null : new net.neoforged.neoforge.fluids.FluidStack(fluid, 1000).getHoverName();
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
