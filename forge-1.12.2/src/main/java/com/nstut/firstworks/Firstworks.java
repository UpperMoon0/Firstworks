package com.nstut.firstworks;

import net.minecraft.item.Item;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraft.util.ResourceLocation;

@Mod(modid = "firstworks", name = "Firstworks", acceptedMinecraftVersions = "[1.12.2]", useMetadata = true)
@Mod.EventBusSubscriber(modid = "firstworks")
public final class Firstworks {
    private static final Item FIBRE = new Item();
    private static final Item TWINE = new Item();
    private static final Item SPINDLE = new HandSpindle(() -> FIBRE, () -> TWINE);

    @SubscribeEvent
    public static void register(RegistryEvent.Register<Item> event) {
        for (String id : Materials.IDS) {
            Item item = id.equals("retted_fibre") ? FIBRE : id.equals("twine") ? TWINE : new Item();
            event.getRegistry().register(item.setTranslationKey("firstworks." + id)
                    .setRegistryName("firstworks", id));
        }
        event.getRegistry().register(SPINDLE.setTranslationKey("firstworks.hand_spindle")
                .setRegistryName("firstworks", "hand_spindle"));
    }

    @Mod.EventBusSubscriber(modid = "firstworks", value = Side.CLIENT)
    public static final class Client {
        @SubscribeEvent
        public static void models(ModelRegistryEvent event) {
            ModelLoader.setCustomModelResourceLocation(SPINDLE, 0,
                    new ModelResourceLocation(SPINDLE.getRegistryName(), "inventory"));
            for (String id : Materials.IDS) {
                ResourceLocation key = new ResourceLocation("firstworks", id);
                ModelLoader.setCustomModelResourceLocation(ForgeRegistries.ITEMS.getValue(key), 0,
                        new ModelResourceLocation(key, "inventory"));
            }
        }
    }
}
