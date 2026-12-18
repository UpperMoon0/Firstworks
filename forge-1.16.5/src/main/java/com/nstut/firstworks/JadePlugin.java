package com.nstut.firstworks;

import mcp.mobius.waila.api.*;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.world.World;

@WailaPlugin("firstworks")
public final class JadePlugin implements IWailaPlugin, IComponentProvider, IServerDataProvider<TileEntity> {
    @Override public void register(IRegistrar registration) {
        registration.registerBlockDataProvider(this, WorkshopBarrelEntity.class);
        registration.registerBlockDataProvider(this, ManualStationEntity.class);
        registration.registerBlockDataProvider(this, WeavingLoomEntity.class);
        registration.registerBlockDataProvider(this, HeatStationEntity.class);
        registration.registerComponentProvider(this, TooltipPosition.BODY, WorkshopBarrel.class);
        registration.registerComponentProvider(this, TooltipPosition.BODY, ManualStation.class);
        registration.registerComponentProvider(this, TooltipPosition.BODY, WeavingLoom.class);
        registration.registerComponentProvider(this, TooltipPosition.BODY, HeatStation.class);
    }

    @Override public void appendServerData(CompoundNBT tag, ServerPlayerEntity player, World level, TileEntity entity) {
        collect(tag, entity);
    }

    @Override public void appendBody(java.util.List<ITextComponent> tooltip, IDataAccessor accessor, IPluginConfig config) {
        CompoundNBT tag = accessor.getServerData();
        for (int i = 0; i < 12; i++) {
            String row = tag.getString("firstworksLine" + i);
            if (row.isEmpty()) break;
            String[] fields = row.split("\\|", -1);
            if (!fields[0].startsWith("jade.firstworks.")) continue;
            Object[] args = java.util.Arrays.copyOfRange(fields, 1, fields.length, Object[].class);
            tooltip.add(new TranslationTextComponent(fields[0], args));
        }
    }

    static void collect(CompoundNBT tag, TileEntity entity) {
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
