package com.nstut.firstworks;

import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

final class CreativeGroup {
    static Supplier<CreativeModeTab> tab;

    static void register(IEventBus bus) {
        DeferredRegister<CreativeModeTab> tabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "firstworks");
        tab = tabs.register("firstworks", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.firstworks"))
                .icon(() -> WorkshopItems.INSTANCE.create(CreativeEntries.ICON))
                .withSearchBar()
                .displayItems((parameters, output) -> {
                    for (Item item : BuiltInRegistries.ITEM) {
                        String id = BuiltInRegistries.ITEM.getKey(item).toString();
                        boolean variant = item instanceof BlockItem block
                                && (block.getBlock() instanceof WorkshopBarrel || block.getBlock() instanceof WeavingLoom);
                        if (CreativeEntries.includes(id, variant))
                            CreativeEntries.appearances(id, value -> output.accept(WorkshopItems.INSTANCE.display(id, value)));
                    }
                }).build());
        tabs.register(bus);
    }
}
