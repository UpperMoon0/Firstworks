package com.nstut.firstworks.content.workshop;

import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Firstworks.MOD_ID)
public final class WorkpieceEvents {
    @SubscribeEvent public static void tooltip(ItemTooltipEvent event) {
        var player = event.getEntity();
        var stack = event.getItemStack();
        var payload = TongsItem.held(stack);
        if (!payload.isEmpty()) {
            event.getToolTip().add(Component.translatable("tooltip.firstworks.tongs_payload", payload.getHoverName()));
            if (player != null && HeatProtection.hot(ItemHeat.celsius(payload, player.level()))
                    && com.nstut.firstworks.FirstworksConfig.BURN_DAMAGE_MULTIPLIER.get() > 0)
                event.getToolTip().add(Component.translatable("hint.firstworks.tongs.hot").withStyle(ChatFormatting.RED));
            stack = payload;
        }
        if (player != null && ItemHeat.celsius(stack, player.level()) > ThermalModel.AMBIENT) {
            event.getToolTip().add(HeatTooltip.line(stack, player.level(),
                    com.nstut.firstworks.FirstworksClientConfig.SPEC.isLoaded()
                            ? com.nstut.firstworks.FirstworksClientConfig.HEAT_UNIT.get() : TemperatureUnit.CELSIUS));
        }
        if (CoolingTreatmentState.blocksReheating(stack)) event.getToolTip().add(HeatTooltip.reheatingBlocked());
        var progress = stack.get(ModDataComponents.FORGE_PROGRESS.get());
        if (progress != null) event.getToolTip().add(Component.translatable("jade.firstworks.workshop.progress",
                progress.completed(), progress.sequence().split(",").length).withStyle(ChatFormatting.GRAY));
    }
    @SubscribeEvent public static void coolInventory(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (player.level().isClientSide || player.tickCount % 20 != 0) return;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            var stack = player.getInventory().getItem(i);
            ItemHeat.clearExpired(stack, player.level());
        }
    }
    private WorkpieceEvents() {}
}
