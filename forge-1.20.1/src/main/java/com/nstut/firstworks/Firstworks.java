package com.nstut.firstworks;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.function.Supplier;

@Mod("firstworks")
public final class Firstworks {
    static Supplier<Item> CLAY_BUCKET;
    static Supplier<Item> WATER_CLAY_BUCKET;

    public Firstworks() {
        FirstworksSounds.register(FMLJavaModLoadingContext.get().getModEventBus());
        PortSettings.load(net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get());
        ToolTypes.load(net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get());
        Foundry.load(net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get());
        DeferredRegister<Item> items = DeferredRegister.create(ForgeRegistries.ITEMS, "firstworks");
        CLAY_BUCKET = items.register("clay_bucket", () -> new ClayBucket(false, new Item.Properties()));
        WATER_CLAY_BUCKET = items.register("water_clay_bucket",
                () -> new ClayBucket(true, new Item.Properties().craftRemainder(CLAY_BUCKET.get())));
        Supplier<Item> plant = items.register("plant_fibre", () -> new Item(new Item.Properties()));
        PrimitiveTier.BONE.register(items, "bone");
        PrimitiveTier.COPPER.register(items, "copper");
        CopperArmor.register(items);
        PrimitiveTier.FLINT.register(items, "flint");
        Supplier<Item> flint = items.register("flint_knife", () -> PrimitiveTier.FLINT.knife(-1.8F));
        Supplier<Item> bone = items.register("bone_knife", () -> PrimitiveTier.BONE.knife(-2.0F));
        Supplier<Item> copper = items.register("copper_knife", () -> PrimitiveTier.COPPER.knife(-1.8F));
        items.register("copper_tongs", () -> new TongsItem(new Item.Properties().durability(192)));
        for (ToolTypes.Tool tool : ToolTypes.all())
            items.register(tool.id, () -> tool.spindle() ? new HandSpindle(tool.durability, tool.scale)
                    : tool.kind.equals("tongs") ? new TongsItem(new Item.Properties().durability(tool.durability))
                    : new Item(new Item.Properties().durability(tool.durability)));
        items.register("primitive_tongs", () -> new TongsItem(new Item.Properties().durability(64)));
        items.register("copper_spindle", () -> new HandSpindle(true));
        items.register("copper_hammer", () -> new Item(new Item.Properties().durability(384)));
        items.register("copper_shears", () -> new net.minecraft.world.item.ShearsItem(new Item.Properties().durability(128)));
        items.register("stone_hammer", () -> new Item(new Item.Properties().durability(192)));
        items.register("fire_starter", () -> new FlintAndSteelItem(new Item.Properties().durability(4)));
        items.register("retted_fibre", () -> new Item(new Item.Properties()));
        items.register("twine", () -> new Item(new Item.Properties()));
        items.register("hand_spindle", () -> new HandSpindle());
        for (String id : Materials.IDS) {
            if (id.equals("tuyere") || CastingBlock.isPart(id)) continue;
            if (id.equals("plant_fibre") || id.equals("retted_fibre") || id.equals("twine")) {
                continue;
            }
            items.register(id, () -> id.equals("tree_bark") ? new BarkItem(new Item.Properties())
                    : new Item(new Item.Properties()));
        }
        DeferredRegister<Block> blocks = DeferredRegister.create(ForgeRegistries.BLOCKS, "firstworks");
        for (String part : CastingBlock.PARTS) {
            Supplier<Block> block = blocks.register(part, () -> new CastingBlock(part, Block.Properties.of()));
            items.register(part, () -> new BlockItem(block.get(), new Item.Properties()));
        }
        Supplier<Block> tuyere = blocks.register("tuyere", () -> new TuyereBlock(Block.Properties.of()));
        items.register("tuyere", () -> new BlockItem(tuyere.get(), new Item.Properties()));
        Supplier<Block> plaster = blocks.register("plaster_block", () -> new Block(Block.Properties.copy(Blocks.CALCITE).sound(SoundBank.MASONRY)));
        items.register("plaster_block", () -> new BlockItem(plaster.get(), new Item.Properties()));
        for (String name : ManualData.DYED_PLASTER) {
            Supplier<Block> dyed = blocks.register(name, () -> new Block(Block.Properties.copy(Blocks.CALCITE).sound(SoundBank.MASONRY)));
            items.register(name, () -> new BlockItem(dyed.get(), new Item.Properties()));
        }
        blocks.register(FMLJavaModLoadingContext.get().getModEventBus());
        WorkshopBarrel.register(FMLJavaModLoadingContext.get().getModEventBus(), items);
        HeatStation.register(FMLJavaModLoadingContext.get().getModEventBus(), items);
        ManualStation.register(FMLJavaModLoadingContext.get().getModEventBus(), items);
        WeavingLoom.register(FMLJavaModLoadingContext.get().getModEventBus(), items);
        ResinScar.register(FMLJavaModLoadingContext.get().getModEventBus(), items);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, Firstworks::sneakUse);
        CharcoalPile.register(FMLJavaModLoadingContext.get().getModEventBus(), items);
        Tannin.register(FMLJavaModLoadingContext.get().getModEventBus(), items);
        BasketBlock.register(FMLJavaModLoadingContext.get().getModEventBus(), items);
        FleeceDrops.register();
        HeldWork.register();
        HotItems.register();
        RecipeProgression.register();
        BarkHarvest.register();
        WorkshopRecipe.register(FMLJavaModLoadingContext.get().getModEventBus());
        ProcessRecipe.register(FMLJavaModLoadingContext.get().getModEventBus());
        items.register(FMLJavaModLoadingContext.get().getModEventBus());
        CreativeGroup.register(FMLJavaModLoadingContext.get().getModEventBus());

        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.BreakEvent event) -> {
            if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel)
                    || event.getPlayer().isCreative()) return;
            ServerLevel level = (ServerLevel) event.getLevel();
            Block block = event.getState().getBlock();
            int amount;
            if (block == Blocks.TALL_GRASS || block == Blocks.LARGE_FERN) amount = 2;
            else if (block == Blocks.GRASS || block == Blocks.FERN) amount = 1;
            else return;
            ItemStack held = event.getPlayer().getMainHandItem();
            boolean knife = held.getItem() == bone.get() || held.getItem() == flint.get() || held.getItem() == copper.get();
            if (!FibreHarvest.succeeds(knife, level.getRandom()::nextDouble)) return;
            Block.popResource(level, event.getPos(), new ItemStack(plant.get(), amount));
            if (knife) held.hurtAndBreak(1, event.getPlayer(), p -> p.broadcastBreakEvent(net.minecraft.world.InteractionHand.MAIN_HAND));
        });
    }

    // Vanilla skips block use when sneaking with a nonempty hand. Only opt in existing workshop actions.
    public static void sneakUse(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || event.getUseBlock() != net.minecraftforge.eventbus.api.Event.Result.DEFAULT
                || !event.getEntity().isShiftKeyDown()) return;
        ItemStack held = event.getItemStack();
        Object tile = event.getLevel().getBlockEntity(event.getPos());
        boolean allow = false;
        if (tile instanceof HeatStationEntity) {
            HeatInventory.Station kind = HeatStation.kind(event.getLevel().getBlockState(event.getPos()));
            if (kind == null || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
            ItemStack off = event.getEntity().getOffhandItem();
            allow = ((HeatStationEntity) tile).slots.sneakUse(kind, held, HotItems.protects(off),
                    WorkshopItems.tagged(held, "hammers"), WorkshopItems.tagged(off, "hammers"));
        } else if (tile instanceof WorkshopBarrelEntity) {
            WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) tile;
            allow = !barrel.locked() && barrel.slots.accept(held, 1, true) == 1;
        } else if (tile instanceof ManualStationEntity) {
            ManualStation block = (ManualStation) event.getLevel().getBlockState(event.getPos()).getBlock();
            allow = block.name().equals("pottery_wheel")
                    && (held.isEmpty() ? event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && HotItems.protects(event.getEntity().getOffhandItem())
                    : event.getFace() == net.minecraft.core.Direction.UP
                    && ((ManualStationEntity) tile).slots.input.isEmpty()
                    && ((ManualStationEntity) tile).slots.offered("pottery_wheel", held) != null);
        }
        if (allow) event.setUseBlock(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
    }
}
