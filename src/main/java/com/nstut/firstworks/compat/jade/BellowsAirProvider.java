package com.nstut.firstworks.compat.jade;

import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.content.BellowsBlock;
import com.nstut.firstworks.content.BellowsBlockEntity;
import com.nstut.firstworks.content.workshop.WorkshopBlockEntity;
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
        if (!(accessor.getBlockEntity() instanceof BellowsBlockEntity)) {
            return;
        }
        Direction facing = accessor.getBlockState().getValue(BellowsBlock.FACING);
        var outlets = TuyereBlock.outlets(accessor.getLevel(), accessor.getPosition().relative(facing));
        if (!outlets.isEmpty() && accessor.getLevel().getBlockEntity(outlets.get(0)) instanceof WorkshopBlockEntity workshop) {
            data.putBoolean(CONNECTED, true);
            data.putInt("AirLimit", com.nstut.firstworks.FirstworksConfig.BELLOWS_HOLD_TICKS.get()
                    + com.nstut.firstworks.FirstworksConfig.BELLOWS_DECAY_TICKS.get());
            data.putInt(AIR, workshop.getStokeTicks());
        } else {
            data.putBoolean(CONNECTED, false);
        }
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (!data.getBoolean(CONNECTED)) {
            JadeVisual.row(tooltip, "firstworks:crucible_furnace", Component.translatable("jade.firstworks.bellows.disconnected")
                    .withStyle(ChatFormatting.YELLOW));
            return;
        }
        JadeVisual.row(tooltip, "firstworks:crucible_furnace", Component.translatable("jade.firstworks.bellows.connected"));
        JadeVisual.meter(tooltip, data.getInt(AIR), data.getInt("AirLimit"), JadeVisual.FLUID,
                Component.translatable("jade.firstworks.bellows.air_reserve",
                (data.getInt(AIR) + 19) / 20));
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }
}
