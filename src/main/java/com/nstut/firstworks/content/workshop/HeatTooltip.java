package com.nstut.firstworks.content.workshop;

import com.nstut.firstworks.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class HeatTooltip {
    public static Component line(ItemStack stack, Level level, TemperatureUnit unit) {
        double temperature = ItemHeat.celsius(stack, level);
        var forge = ItemHeat.previewForge(stack, level);
        String state = ItemHeat.state(stack, temperature, forge);
        boolean workable = "workable".equals(state);
        boolean warm = temperature > ThermalModel.AMBIENT;
        var line = Component.translatable("heat.firstworks.tooltip", unit.format(temperature),
                Component.translatable("heat.firstworks.status." + state));
        if (workable && stack.has(ModDataComponents.HEAT.get())) {
            ItemHeat.workableSeconds(stack, level, forge.orElseThrow().minimumTemperature())
                    .ifPresent(seconds -> line.append(Component.translatable("heat.firstworks.window", seconds)));
        }
        return line.withStyle(workable ? ChatFormatting.GOLD : warm ? ChatFormatting.RED : ChatFormatting.GRAY);
    }

    public static Component reheatingBlocked() {
        return Component.translatable("heat.firstworks.locked").withStyle(ChatFormatting.RED);
    }

    private HeatTooltip() {}
}
