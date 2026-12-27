package com.nstut.firstworks.compat.jade;

import com.nstut.firstworks.content.BellowsBlock;
import com.nstut.firstworks.content.BellowsBlockEntity;
import com.nstut.firstworks.content.barrel.BarrelBlock;
import com.nstut.firstworks.content.barrel.BarrelBlockEntity;
import com.nstut.firstworks.content.brick_mold.BrickMoldBlock;
import com.nstut.firstworks.content.brick_mold.BrickMoldBlockEntity;
import com.nstut.firstworks.content.charcoal.CharcoalPileBlock;
import com.nstut.firstworks.content.loom.LoomBlock;
import com.nstut.firstworks.content.loom.LoomBlockEntity;
import com.nstut.firstworks.content.mortar.MortarBlock;
import com.nstut.firstworks.content.mortar.MortarBlockEntity;
import com.nstut.firstworks.content.quern.QuernBlock;
import com.nstut.firstworks.content.quern.QuernBlockEntity;
import com.nstut.firstworks.content.workshop.WorkshopBlock;
import com.nstut.firstworks.content.workshop.WorkshopBlockEntity;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin
public final class FirstworksJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(BarrelProgressProvider.INSTANCE, BarrelBlockEntity.class);
        registration.registerBlockDataProvider(LoomProgressProvider.INSTANCE, LoomBlockEntity.class);
        registration.registerBlockDataProvider(BrickMoldProgressProvider.INSTANCE, BrickMoldBlockEntity.class);
        registration.registerBlockDataProvider(MortarProgressProvider.INSTANCE, MortarBlockEntity.class);
        registration.registerBlockDataProvider(CharcoalMoundProvider.INSTANCE, Block.class);
        registration.registerBlockDataProvider(QuernProgressProvider.INSTANCE, QuernBlockEntity.class);
        registration.registerBlockDataProvider(WorkshopProgressProvider.INSTANCE, WorkshopBlockEntity.class);
        registration.registerBlockDataProvider(BellowsAirProvider.INSTANCE, com.nstut.firstworks.AirPipeEntity.class);
        registration.registerBlockDataProvider(BellowsAirProvider.INSTANCE, BellowsBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        // Only replace Jade's generic tank if our own reserve meter was actually rendered.
        registration.addTooltipCollectedCallback((box, accessor) -> {
            var tooltip = box.getTooltip();
            var workshop = tooltip.get(com.nstut.firstworks.Firstworks.id("workshop_progress"));
            var bellows = tooltip.get(com.nstut.firstworks.Firstworks.id("bellows_air"));
            if ((workshop != null && !workshop.isEmpty()) || (bellows != null && !bellows.isEmpty()))
                tooltip.remove(snownee.jade.api.JadeIds.UNIVERSAL_FLUID_STORAGE);
        });
        registration.registerBlockComponent(ResinProvider.INSTANCE, com.nstut.firstworks.ResinTap.class);
        registration.registerBlockComponent(ResinProvider.INSTANCE, com.nstut.firstworks.content.ResinScarBlock.class);
        registration.registerBlockComponent(BarrelProgressProvider.INSTANCE, BarrelBlock.class);
        registration.registerBlockComponent(LoomProgressProvider.INSTANCE, LoomBlock.class);
        registration.registerBlockComponent(BrickMoldProgressProvider.INSTANCE, BrickMoldBlock.class);
        registration.registerBlockComponent(MortarProgressProvider.INSTANCE, MortarBlock.class);
        registration.registerBlockComponent(CharcoalMoundProvider.INSTANCE, Block.class);
        registration.registerBlockComponent(CharcoalPileProvider.INSTANCE, CharcoalPileBlock.class);
        registration.registerBlockComponent(QuernProgressProvider.INSTANCE, QuernBlock.class);
        registration.registerBlockComponent(WorkshopProgressProvider.INSTANCE, WorkshopBlock.class);
        registration.registerBlockComponent(BellowsAirProvider.INSTANCE, com.nstut.firstworks.TuyereBlock.class);
        registration.registerBlockComponent(BellowsAirProvider.INSTANCE, BellowsBlock.class);
    }
}
