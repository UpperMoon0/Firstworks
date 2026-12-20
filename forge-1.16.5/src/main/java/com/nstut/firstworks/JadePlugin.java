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
        registration.registerComponentProvider(this, TooltipPosition.BODY, net.minecraft.block.Block.class);
    }

    @Override public void appendServerData(CompoundNBT tag, ServerPlayerEntity player, World level, TileEntity entity) {
        collect(tag, entity);
    }

    @Override public void appendBody(java.util.List<ITextComponent> tooltip, IDataAccessor accessor, IPluginConfig config) {
        StationReadout mound = MoundInfo.current(accessor.getWorld(), accessor.getPosition());
        if (mound != null) {
            for (String[] fields : mound.lines) {
                tooltip.add(translate(fields));
            }
        }
        if (accessor.getBlock() instanceof CharcoalPile) {
            tooltip.add(new TranslationTextComponent("jade.firstworks.charcoal_pile.stored",
                    accessor.getBlockState().getValue(CharcoalPile.AMOUNT)));
            return;
        }
        if (!(accessor.getBlock() instanceof WorkshopBarrel || accessor.getBlock() instanceof ManualStation
                || accessor.getBlock() instanceof WeavingLoom || accessor.getBlock() instanceof HeatStation)) return;
        CompoundNBT tag = accessor.getServerData();
        for (int i = 0; i < 12; i++) {
            String row = tag.getString("firstworksLine" + i);
            if (row.isEmpty()) break;
            String[] fields = row.split("\\|", -1);
            if (!fields[0].startsWith("jade.firstworks.")) continue;
            tooltip.add(translate(fields));
        }
    }

    static ITextComponent translate(String[] fields) {
        Object[] args = StationReadout.arguments(fields, id -> {
            net.minecraft.item.ItemStack stack = WorkshopItems.INSTANCE.create(id);
            return stack.isEmpty() ? null : stack.getHoverName();
        }, id -> {
            net.minecraft.fluid.Fluid fluid = BarrelFluids.resolve(id);
            return fluid == null ? null : new net.minecraftforge.fluids.FluidStack(fluid, 1000).getDisplayName();
        });
        return new TranslationTextComponent(fields[0], args);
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
        else if (entity instanceof HeatStationEntity && entity.getBlockState().getBlock() instanceof HeatStation) {
            HeatInventory.Station kind = HeatStation.kind(entity.getBlockState());
            if (kind != null) {
                view.heat(((HeatStationEntity) entity).slots, kind, entity.getLevel().getGameTime());
            } else {
                net.minecraft.util.math.BlockPos target = entity.getBlockPos().relative(entity.getBlockState().getValue(HeatStation.FACING));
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
