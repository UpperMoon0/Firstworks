package com.nstut.firstworks;

import net.minecraft.item.Item;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.FlintAndSteelItem;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.world.BlockEvent;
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
        Foundry.load(net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get(), CopperSupply.active.raw);
        DeferredRegister<Item> items = DeferredRegister.create(ForgeRegistries.ITEMS, "firstworks");
        CLAY_BUCKET = items.register("clay_bucket", () -> new ClayBucket(false, CreativeGroup.properties()));
        WATER_CLAY_BUCKET = items.register("water_clay_bucket",
                () -> new ClayBucket(true, CreativeGroup.properties().craftRemainder(CLAY_BUCKET.get())));
        Supplier<Item> plant = items.register("plant_fibre", () -> new Item(CreativeGroup.properties()));
        PrimitiveTier.BONE.register(items, "bone");
        PrimitiveTier.COPPER.register(items, "copper");
        CopperArmor.register(items);
        PrimitiveTier.FLINT.register(items, "flint");
        Supplier<Item> copper = items.register("copper_knife", () -> PrimitiveTier.COPPER.knife(-1.8F));
        Supplier<Item> flint = items.register("flint_knife", () -> PrimitiveTier.FLINT.knife(-1.8F));
        Supplier<Item> bone = items.register("bone_knife", () -> PrimitiveTier.BONE.knife(-2.0F));
        items.register("copper_tongs", () -> new TongsItem(CreativeGroup.properties().durability(192)));
        for (ToolTypes.Tool tool : ToolTypes.all())
            items.register(tool.id, () -> tool.spindle() ? new HandSpindle(tool.durability, tool.scale)
                    : tool.kind.equals("tongs") ? new TongsItem(CreativeGroup.properties().durability(tool.durability))
                    : new Item(CreativeGroup.properties().durability(tool.durability)));
        items.register("primitive_tongs", () -> new TongsItem(CreativeGroup.properties().durability(64)));
        items.register("copper_spindle", () -> new HandSpindle(true));
        items.register("copper_hammer", () -> new Item(CreativeGroup.properties().durability(384)));
        items.register("copper_shears", () -> new net.minecraft.item.ShearsItem(CreativeGroup.properties().durability(128)));
        items.register("stone_hammer", () -> new Item(CreativeGroup.properties().durability(192)));
        items.register("fire_starter", () -> new FlintAndSteelItem(CreativeGroup.properties().durability(4)));
        items.register("retted_fibre", () -> new Item(CreativeGroup.properties()));
        items.register("twine", () -> new Item(CreativeGroup.properties()));
        items.register("hand_spindle", () -> new HandSpindle());
        for (String id : Materials.IDS) {
            if (id.equals("tuyere") || CastingBlock.isPart(id)) continue;
            if (!CopperSupply.active.registers(id)) continue;
            if (id.equals("plant_fibre") || id.equals("retted_fibre") || id.equals("twine")) {
                continue;
            }
            if (id.equals("tree_bark")) items.register(id, BarkItem::new);
            else if (id.equals("raw_fleece") || id.equals("clean_wool"))
                items.register(id, CreativeGroup.MaterialItem::new);
            else if (id.equals("cast_gold_billet")) items.register(id, () -> new Item(new Item.Properties()));
            else items.register(id, () -> new Item(CreativeGroup.properties()));
        }
        DeferredRegister<Block> blocks = DeferredRegister.create(ForgeRegistries.BLOCKS, "firstworks");
        CopperOre.register(blocks, items, FMLJavaModLoadingContext.get().getModEventBus());
        for (String part : CastingBlock.PARTS) {
            Supplier<Block> block = blocks.register(part, () -> new CastingBlock(part, Block.Properties.of(net.minecraft.block.material.Material.STONE)));
            items.register(part, () -> new BlockItem(block.get(), CreativeGroup.properties()));
        }
        Supplier<Block> tuyere = blocks.register("tuyere", () -> new TuyereBlock(Block.Properties.of(net.minecraft.block.material.Material.STONE)));
        items.register("tuyere", () -> new BlockItem(tuyere.get(), CreativeGroup.properties()));
        Supplier<Block> plaster = blocks.register("plaster_block", () -> new Block(Block.Properties.copy(Blocks.STONE).sound(SoundBank.MASONRY).strength(.75F)));
        items.register("plaster_block", () -> new BlockItem(plaster.get(), CreativeGroup.properties()));
        for (String name : ManualData.DYED_PLASTER) {
            Supplier<Block> dyed = blocks.register(name, () -> new Block(Block.Properties.copy(Blocks.STONE).sound(SoundBank.MASONRY).strength(.75F)));
            items.register(name, () -> new BlockItem(dyed.get(), CreativeGroup.properties()));
        }
        blocks.register(FMLJavaModLoadingContext.get().getModEventBus());
        ScriptWood.register(FMLJavaModLoadingContext.get().getModEventBus());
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

        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.BreakEvent event) -> {
            if (event.isCanceled() || !(event.getWorld() instanceof ServerWorld)
                    || event.getPlayer().isCreative()) return;
            ServerWorld level = (ServerWorld) event.getWorld();
            Block block = event.getState().getBlock();
            int amount;
            if (block == Blocks.TALL_GRASS || block == Blocks.LARGE_FERN) amount = 2;
            else if (block == Blocks.GRASS || block == Blocks.FERN) amount = 1;
            else return;
            ItemStack held = event.getPlayer().getMainHandItem();
            boolean knife = held.getItem() == bone.get() || held.getItem() == flint.get() || held.getItem() == copper.get();
            if (!FibreHarvest.succeeds(knife, level.getRandom()::nextDouble)) return;
            Block.popResource(level, event.getPos(), new ItemStack(plant.get(), amount));
            if (knife) held.hurtAndBreak(1, event.getPlayer(), p -> p.broadcastBreakEvent(net.minecraft.util.Hand.MAIN_HAND));
        });
    }

    // Vanilla skips block use when sneaking with a nonempty hand. Only opt in existing workshop actions.
    public static void sneakUse(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || event.getUseBlock() != net.minecraftforge.eventbus.api.Event.Result.DEFAULT
                || !event.getPlayer().isShiftKeyDown()) return;
        ItemStack held = event.getItemStack();
        Object tile = event.getWorld().getBlockEntity(event.getPos());
        boolean allow = false;
        if (tile instanceof HeatStationEntity) {
            HeatInventory.Station kind = HeatStation.kind(event.getWorld().getBlockState(event.getPos()));
            if (kind == null || event.getHand() != net.minecraft.util.Hand.MAIN_HAND) return;
            ItemStack off = event.getPlayer().getOffhandItem();
            allow = ((HeatStationEntity) tile).slots.sneakUse(kind, held, HotItems.protects(off),
                    WorkshopItems.tagged(held, "hammers"), WorkshopItems.tagged(off, "hammers"));
        } else if (tile instanceof WorkshopBarrelEntity) {
            WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) tile;
            allow = !barrel.locked() && barrel.slots.accept(held, 1, true) == 1;
        } else if (tile instanceof ManualStationEntity) {
            ManualStation block = (ManualStation) event.getWorld().getBlockState(event.getPos()).getBlock();
            allow = block.name().equals("pottery_wheel")
                    && (held.isEmpty() ? event.getHand() == net.minecraft.util.Hand.MAIN_HAND && HotItems.protects(event.getPlayer().getOffhandItem())
                    : event.getFace() == net.minecraft.util.Direction.UP
                    && ((ManualStationEntity) tile).slots.input.isEmpty()
                    && ((ManualStationEntity) tile).slots.offered("pottery_wheel", held) != null);
        }
        if (allow) event.setUseBlock(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
    }
}
