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
        ServerData provider = new ServerData();
        registration.registerBlockDataProvider(provider, WorkshopBarrelEntity.class);
        registration.registerBlockDataProvider(provider, ManualStationEntity.class);
        registration.registerBlockDataProvider(provider, WeavingLoomEntity.class);
        registration.registerBlockDataProvider(provider, HeatStationEntity.class);
    }

    @Override public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(this, WorkshopBarrel.class);
        registration.registerBlockComponent(this, ManualStation.class);
        registration.registerBlockComponent(this, WeavingLoom.class);
        registration.registerBlockComponent(this, HeatStation.class);
    }

    @Override public Identifier getUid() {
        return Identifier.parse("firstworks:station_progress");
    }

    private static final class ServerData implements IServerDataProvider<BlockAccessor> {
        @Override public Identifier getUid() { return Identifier.parse("firstworks:station_data"); }

        @Override public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
            collect(tag, accessor.getBlockEntity());
        }
    }

    @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag tag = accessor.getServerData();
        for (int i = 0; i < 12; i++) {
            String row = tag.getStringOr("firstworksLine" + i, "");
            if (row.isEmpty()) break;
            String[] fields = row.split("\\|", -1);
            if (!fields[0].startsWith("jade.firstworks.")) continue;
            Object[] args = java.util.Arrays.copyOfRange(fields, 1, fields.length, Object[].class);
            tooltip.add(Component.translatable(fields[0], args));
        }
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
        else if (entity instanceof HeatStationEntity && entity.getBlockState().getBlock() instanceof HeatStation)
            view.heat(((HeatStationEntity) entity).slots, HeatStation.kind(entity.getBlockState()), entity.getLevel().getGameTime());
        int index = 0;
        for (String[] fields : view.lines) tag.putString("firstworksLine" + index++, String.join("|", fields));
    }
}
