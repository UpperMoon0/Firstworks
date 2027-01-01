package com.nstut.firstworks.client;

import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.content.ColoredFleeceItem;
import com.nstut.firstworks.registry.ModBlockEntities;
import com.nstut.firstworks.registry.ModFluids;
import com.nstut.firstworks.registry.ModItems;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

@EventBusSubscriber(modid = Firstworks.MOD_ID, value = Dist.CLIENT)
public final class ClientEvents {

    @SubscribeEvent
    public static void copperLegArmor(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity wearer, ItemStack stack,
                                                         EquipmentSlot slot, HumanoidModel<?> original) {
                return CopperLegArmorModel.forSlot(slot, original);
            }
        }, BuiltInRegistries.ITEM.get(Firstworks.id("copper_leggings")),
                BuiltInRegistries.ITEM.get(Firstworks.id("copper_boots")));
    }

    @SubscribeEvent
    public static void heatBuffer(net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent event) {
        // Draw after the base item/block sheets, otherwise their later flush hides the glow.
        event.registerRenderBuffer(HeatRenderType.GLOW);
        event.registerRenderBuffer(HeatRenderType.GUI_GLOW);
    }

    @SubscribeEvent
    public static void heatModels(ModelEvent.ModifyBakingResult event) {
        // Mods such as LimaCore retrieve concrete model types during renderer setup.
        // Even subclasses of SimpleBakedModel can be part of that contract.
        event.getModels().replaceAll((id, model) -> id.getVariant().equals("inventory")
                && model.getClass() == SimpleBakedModel.class
                ? new HeatGlowModel(model) : model);
    }

    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(ModelResourceLocation.standalone(Firstworks.id("block/quern_runner")));
        event.register(WorkshopBlockEntityRenderer.POTTERY_HEAD);
        event.register(WorkshopBlockEntityRenderer.KILN_EMBERS);
        event.register(WorkshopBlockEntityRenderer.CRUCIBLE_CONTENTS);
        event.register(WorkshopBlockEntityRenderer.CASTING_MOLD);
        event.register(WorkshopBlockEntityRenderer.CASTING_METAL);
        event.register(BellowsBlockEntityRenderer.BAG);
        event.register(BellowsBlockEntityRenderer.TOP);
        net.minecraft.client.Minecraft.getInstance().getResourceManager()
                .listResources("models/forge_workpieces", id -> id.getPath().endsWith(".json")).keySet().forEach(id ->
                    event.register(ModelResourceLocation.standalone(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                            id.getNamespace(), id.getPath().substring(7, id.getPath().length() - 5)))));
    }

    @SubscribeEvent
    public static void registerClientReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(TreeBarkTextureManager.INSTANCE);
    }

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        com.nstut.firstworks.content.workshop.ItemHeat.setClientLevelSupplier(() -> {
            var minecraft = net.minecraft.client.Minecraft.getInstance();
            return minecraft.isSameThread() ? minecraft.level : null;
        });
        event.enqueueWork(() -> {
            for (var item : ModItems.ITEMS.getEntries()) {
                if (!(item.get() instanceof com.nstut.firstworks.content.HandSpindleItem) && item.get() != ModItems.MORTAR_AND_PESTLE.get()) continue;
                ItemProperties.register(item.get(), Firstworks.id("spinning"),
                        (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack
                                ? ((entity.getTicksUsingItem() + 7) % 8 + 1) / 8F : 0F);
            }
        });
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.BARREL.get(), BarrelBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.LOOM.get(), LoomBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.BRICK_MOLD.get(), BrickMoldBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.MORTAR.get(), MortarBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.QUERN.get(), QuernBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CASTING.get(), com.nstut.firstworks.CastingRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.WORKSHOP.get(), WorkshopBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.BELLOWS.get(), BellowsBlockEntityRenderer::new);
    }

    @SubscribeEvent
    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) -> tintIndex == 0
                        ? ColoredFleeceItem.color(stack).getTextureDiffuseColor()
                        : 0xFFFFFFFF,
                ModItems.RAW_FLEECE.get(), ModItems.CLEAN_WOOL.get());

        event.register((stack, tintIndex) -> {
            if (tintIndex != 1) return 0xFFFFFFFF;
            return IClientFluidTypeExtensions.of(Fluids.WATER).getTintColor();
        }, ModItems.WATER_CLAY_BUCKET.get());

        event.register((stack, tintIndex) -> {
            if (tintIndex != 1) return 0xFFFFFFFF;
            return IClientFluidTypeExtensions.of(ModFluids.TANNIN_SOLUTION.get()).getTintColor();
        }, ModItems.TANNIN_CLAY_BUCKET.get(), ModItems.TANNIN_SOLUTION_BUCKET.get());
    }

    private ClientEvents() {}
}
