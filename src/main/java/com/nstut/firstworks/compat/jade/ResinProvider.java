package com.nstut.firstworks.compat.jade;

import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.ResinCycle;
import com.nstut.firstworks.ResinTap;
import com.nstut.firstworks.content.ResinScarBlock;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public enum ResinProvider implements IBlockComponentProvider {
    INSTANCE;

    @Override public ResourceLocation getUid() { return Firstworks.id("resin"); }

    @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        var state = accessor.getBlockState();
        boolean cup = state.getBlock() instanceof ResinTap;
        int amount = cup ? state.getValue(ResinTap.FILL) : state.getValue(ResinScarBlock.AGE);
        int max = cup ? ResinCycle.CAPACITY : 3;
        if (amount == ResinCycle.DRY) {
            JadeVisual.row(tooltip, "firstworks:flint_knife", Component.translatable("hint.firstworks.resin.refresh"));
        } else {
            JadeVisual.meter(tooltip, amount, max, 0xffbf6712, Component.literal(cup ? amount + " / " + max : (amount * 100 / max) + "%"));
            if (amount == max || cup && amount > 0)
                JadeVisual.row(tooltip, "firstworks:resin", Component.translatable("hint.firstworks.resin.collect"));
        }
        if (!cup) JadeVisual.row(tooltip, "firstworks:resin_tap", Component.translatable("hint.firstworks.resin.mount"));
        else if (accessor.getPlayer().isShiftKeyDown()) tooltip.add(Component.translatable("hint.firstworks.resin.remove"));
    }
}
