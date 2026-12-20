package com.nstut.firstworks;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

@Mod("firstworks")
public final class Firstworks {
    static Supplier<Item> CLAY_BUCKET;
    static Supplier<Item> WATER_CLAY_BUCKET;

    public Firstworks(IEventBus bus) {
        PortSettings.load(net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get());
        ConfiguredWoods.register(bus);
        DeferredRegister.Items items = DeferredRegister.createItems("firstworks");
        CLAY_BUCKET = items.registerItem("clay_bucket", props -> new ClayBucket(false, props));
        WATER_CLAY_BUCKET = items.registerItem("water_clay_bucket",
                props -> new ClayBucket(true, props.craftRemainder(CLAY_BUCKET.get())));
        Supplier<Item> plant = items.registerItem("plant_fibre", props -> new Item(props));
        PrimitiveTools.register(items, "bone", PrimitiveTools.BONE);
        PrimitiveTools.register(items, "flint", PrimitiveTools.FLINT);
        Supplier<Item> copper = items.registerItem("copper_knife", props -> PrimitiveTools.knife(props, PrimitiveTools.COPPER, -1.8F));
        Supplier<Item> flint = items.registerItem("flint_knife", props -> PrimitiveTools.knife(props, PrimitiveTools.FLINT, -1.8F));
        Supplier<Item> bone = items.registerItem("bone_knife", props -> PrimitiveTools.knife(props, PrimitiveTools.BONE, -2.0F));
        items.registerItem("primitive_tongs", props -> new Item(props.durability(64)));
        items.registerItem("stone_hammer", props -> new Item(props.durability(192)));
        items.registerItem("fire_starter", props -> new FlintAndSteelItem(props.durability(4)));
        items.registerSimpleItem("retted_fibre");
        items.registerSimpleItem("twine");
        items.registerItem("hand_spindle", props -> new HandSpindle(props));
        for (String id : Materials.IDS) {
            if (id.equals("plant_fibre") || id.equals("retted_fibre") || id.equals("twine")) {
                continue;
            }
            if (id.equals("tree_bark")) items.registerItem(id, BarkItem::new);
            else items.registerSimpleItem(id);
        }
        DeferredRegister.Blocks blocks = DeferredRegister.createBlocks("firstworks");
        items.registerSimpleBlockItem("plaster_block", blocks.registerSimpleBlock("plaster_block",
                () -> Block.Properties.ofFullCopy(Blocks.CALCITE)));
        blocks.register(bus);
        WorkshopBarrel.register(bus, items);
        bus.addListener(StationItems::register);
        bus.addListener(HeldWork::register);
        HeatStation.register(bus, items);
        ManualStation.register(bus, items);
        WeavingLoom.register(bus, items);
        ResinScar.register(bus, items);
        CharcoalPile.register(bus, items);
        Tannin.register(bus, items);
        BasketBlock.register(bus, items);
        FleeceDrops.register();
        HotItems.register();
        RecipeProgression.register();
        Ochre.register();
        BarkHarvest.register();
        WorkshopRecipe.register(bus);
        ProcessRecipe.register(bus);
        items.register(bus);
        CreativeGroup.register(bus);

        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BreakBlockEvent event) -> {
            if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel)
                    || event.getPlayer().hasInfiniteMaterials()) return;
            ServerLevel level = (ServerLevel) event.getLevel();
            Block block = event.getState().getBlock();
            int amount;
            if (block == Blocks.TALL_GRASS || block == Blocks.LARGE_FERN) amount = 2;
            else if (block == Blocks.SHORT_GRASS || block == Blocks.FERN) amount = 1;
            else return;
            ItemStack held = event.getPlayer().getMainHandItem();
            boolean knife = held.getItem() == bone.get() || held.getItem() == flint.get() || held.getItem() == copper.get();
            if (!FibreHarvest.succeeds(knife, level.getRandom()::nextDouble)) return;
            Block.popResource(level, event.getPos(), new ItemStack(plant.get(), amount));
            if (knife) held.hurtAndBreak(1, event.getPlayer(), net.minecraft.world.InteractionHand.MAIN_HAND);
        });
    }
}
