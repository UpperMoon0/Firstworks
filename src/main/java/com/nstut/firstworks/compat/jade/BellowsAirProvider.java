package com.nstut.firstworks.compat.jade;

import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.content.BellowsBlock;
import com.nstut.firstworks.content.BellowsBlockEntity;
import com.nstut.firstworks.FirstworksConfig;
import com.nstut.firstworks.TuyereBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public enum BellowsAirProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    private static final ResourceLocation UID = Firstworks.id("bellows_air");
    private static final String CONNECTED = "FirstworksBellowsConnected";
    private static final String AIR = "FirstworksBellowsAir";

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        boolean pump = accessor.getBlockEntity() instanceof BellowsBlockEntity;
        var pos = accessor.getPosition();
        var level = accessor.getLevel();
        Direction facing = pump ? accessor.getBlockState().getValue(BellowsBlock.FACING) : null;
        var target = pump ? pos.relative(facing) : pos;
        var grid = TuyereBlock.network(level, target);
        data.putBoolean(CONNECTED, !pump || !grid.pipes.isEmpty() || !grid.sinks.isEmpty()
                || com.nstut.firstworks.AirPort.external(level, target, facing.getOpposite()));
        int amount = pump ? ((BellowsBlockEntity) accessor.getBlockEntity()).air.amount : grid.available(FirstworksConfig.AIR_PIPE_CAPACITY.get());
        data.putInt(AIR, amount);
        data.putInt("AirLimit", pump ? FirstworksConfig.BELLOWS_CAPACITY.get()
                : grid.pipes.size() * FirstworksConfig.AIR_PIPE_CAPACITY.get());
        data.putInt("Rate", pump ? FirstworksConfig.BELLOWS_PRODUCTION.get() : grid.demand);
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (!data.contains(AIR)) return;
        boolean pump = accessor.getBlock() instanceof BellowsBlock;
        JadeVisual.meter(tooltip, data.getInt(AIR), data.getInt("AirLimit"), JadeVisual.FLUID,
                Component.translatable("jade.firstworks.bellows.air_reserve", data.getInt(AIR), data.getInt("AirLimit")));
        if (!data.getBoolean(CONNECTED)) {
            JadeVisual.row(tooltip, "firstworks:tuyere", Component.translatable("jade.firstworks.bellows.disconnected")
                    .withStyle(ChatFormatting.YELLOW));
        } else if (pump || data.getInt("Rate") > 0) {
            JadeVisual.row(tooltip, pump ? "firstworks:bellows" : "firstworks:crucible_furnace",
                    Component.translatable(pump ? "jade.firstworks.air.production" : "jade.firstworks.air.demand",
                            data.getInt("Rate")));
        }
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }
}
