package com.nstut.firstworks.gametest;

import com.nstut.firstworks.*;
import com.nstut.firstworks.content.workshop.*;
import com.nstut.firstworks.registry.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.*;
import java.util.Objects;

@GameTestHolder(Firstworks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CoolingGameTests {
    @GameTest(template = "empty")
    public static void breakingKilnDropsOneCompleteForgeBatch(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.KILN.get());
        WorkshopBlockEntity kiln = h.getBlockEntity(POS);
        var level = h.getLevel();
        var pos = h.absolutePos(POS);
        var batch = new ItemStack(Items.IRON_NUGGET, 64);
        var progress = new ForgeProgress("firstworks:large_batch", "draw,flatten", 1, 64);
        batch.set(ModDataComponents.FORGE_PROGRESS.get(), progress);
        ItemHeat.setTemperature(batch, level, 800, 3600);
        var saved = kiln.saveWithoutMetadata(level.registryAccess());
        saved.put("Input", batch.save(level.registryAccess()));
        kiln.loadWithComponents(saved, level.registryAccess());
        level.destroyBlock(pos, false);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(1),
                entity -> entity.getItem().is(Items.IRON_NUGGET));
        h.assertTrue(drops.size() == 1, "Breaking the kiln split the forged batch");
        var dropped = drops.getFirst().getItem();
        h.assertTrue(dropped.getCount() == 64 && progress.equals(dropped.get(ModDataComponents.FORGE_PROGRESS.get())),
                "Kiln drop lost batch size or progress");
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PRIMITIVE_TONGS.get()));
        drops.getFirst().playerTouch(player);
        h.assertTrue(TongsItem.held(player.getMainHandItem()).getCount() == 64 && drops.getFirst().isRemoved(),
                "Tongs could not recover the complete batch");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void loadedTongsSurviveRepairs(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var recipe = new net.minecraft.world.item.crafting.RepairItemRecipe(net.minecraft.world.item.crafting.CraftingBookCategory.MISC);
        for (int mask = 0; mask < 4; mask++) {
            ItemStack left = new ItemStack(ModItems.PRIMITIVE_TONGS.get());
            left.setDamageValue(40);
            ItemStack right = left.copy();
            if ((mask & 1) != 0) TongsItem.store(left, new ItemStack(Items.IRON_INGOT, 2));
            if ((mask & 2) != 0) TongsItem.store(right, new ItemStack(Items.GOLD_INGOT));
            var grid = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, java.util.List.of(left, right));
            helper.assertTrue(recipe.matches(grid, helper.getLevel()) == (mask == 0), "Tongs crafting repair " + mask);
            for (var menu : java.util.List.of(new net.minecraft.world.inventory.AnvilMenu(1, player.getInventory()),
                    new net.minecraft.world.inventory.GrindstoneMenu(2, player.getInventory()))) {
                var previous = player.containerMenu;
                try {
                    player.containerMenu = menu;
                    ItemStack empty = left.copy();
                    TongsItem.store(empty, ItemStack.EMPTY);
                    menu.getSlot(0).set(empty.copy());
                    menu.getSlot(1).set(empty.copy());
                    if (menu.getSlot(2).getItem().isEmpty())
                        throw new AssertionError("Missing empty tongs repair " + menu.getClass().getSimpleName());
                    menu.getSlot(0).set(left.copy());
                    menu.getSlot(1).set(right.copy());
                    if (menu.getSlot(2).getItem().isEmpty() != (mask != 0))
                        throw new AssertionError("Tongs repair " + menu.getClass().getSimpleName() + " " + mask);
                } finally {
                    player.containerMenu = previous;
                }
            }
        }
        helper.succeed();
    }

    private static final BlockPos POS=new BlockPos(3,1,3);
    @GameTest(template = "empty")
    public static void exposedWorkpiecesBurnByTemperatureEvenWithEmptyTongs(GameTestHelper h) {
        float mild = inventoryDamage(h, 600, false);
        float hot = inventoryDamage(h, 1050, false);
        h.assertTrue(mild > 0 && hot > mild, "Hotter exposed workpieces should cause more damage");
        h.assertTrue(inventoryDamage(h, 1050, true) == 0, "Loaded tongs should protect the player");
        h.assertTrue(inventoryDamage(h, 400, false) == 0, "Cool workpieces should be safe");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void pickupAndBurnSettingsAreIndependent(GameTestHelper h) {
        boolean pickup = FirstworksConfig.REQUIRE_TONGS_FOR_PICKUP.get();
        double scale = FirstworksConfig.BURN_DAMAGE_MULTIPLIER.get();
        int interval = FirstworksConfig.BURN_INTERVAL_TICKS.get();
        try {
            float baseline = inventoryDamage(h, 900, false);
            FirstworksConfig.REQUIRE_TONGS_FOR_PICKUP.set(false);
            FirstworksConfig.BURN_DAMAGE_MULTIPLIER.set(0.5);
            h.assertTrue(!HeatProtection.hazardous(900) && HeatProtection.hot(900), "Pickup protection still required");
            h.assertTrue(Math.abs(inventoryDamage(h, 900, false) - baseline / 2) < 0.01, "Incorrect burn multiplier");
            FirstworksConfig.BURN_INTERVAL_TICKS.set(40);
            h.assertTrue(inventoryDamage(h, 900, false) == 0, "Burn occurred before the configured interval");
            FirstworksConfig.BURN_INTERVAL_TICKS.set(20);
            FirstworksConfig.REQUIRE_TONGS_FOR_PICKUP.set(true);
            FirstworksConfig.BURN_DAMAGE_MULTIPLIER.set(0.0);
            h.assertTrue(HeatProtection.hazardous(900) && inventoryDamage(h, 900, false) == 0,
                    "Disabling damage also disabled pickup protection");
            h.succeed();
        } finally {
            FirstworksConfig.REQUIRE_TONGS_FOR_PICKUP.set(pickup);
            FirstworksConfig.BURN_DAMAGE_MULTIPLIER.set(scale);
            FirstworksConfig.BURN_INTERVAL_TICKS.set(interval);
        }
    }

    private static float inventoryDamage(GameTestHelper h, int degrees, boolean loaded) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var billet = new ItemStack(ModItems.ANNEALED_COPPER_BILLET.get());
        ItemHeat.setTemperature(billet, h.getLevel(), degrees, 3600);
        var tongs = new ItemStack(ModItems.PRIMITIVE_TONGS.get());
        player.setItemInHand(InteractionHand.OFF_HAND, tongs);
        if (loaded) TongsItem.store(tongs, billet);
        else player.getInventory().setItem(9, billet);
        float before = player.getHealth();
        player.tickCount = 20;
        CoolingEvents.playerTick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
        return before - player.getHealth();
    }

    @GameTest(template = "empty")
    public static void creativeTongsCaptureHotDropsAndStationItems(GameTestHelper h) {
        var level = h.getLevel();
        var player = h.makeMockPlayer(GameType.CREATIVE);
        player.getAbilities().instabuild = true;
        var tongs = new ItemStack(ModItems.COPPER_TONGS.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, tongs);
        var hot = new ItemStack(Items.COPPER_INGOT, 2);
        ItemHeat.setTemperature(hot, level, 900, 3600);
        var drop = new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, hot);
        drop.setNoPickUpDelay();
        drop.playerTouch(player);
        h.assertTrue(TongsItem.held(tongs).is(Items.COPPER_INGOT) && TongsItem.held(tongs).getCount() == 1
                && !drop.isRemoved() && drop.getItem().getCount() == 1, "Creative tongs bypassed hot drop");
        drop.playerTouch(player);
        h.assertTrue(!drop.isRemoved() && player.getInventory().countItem(Items.COPPER_INGOT) == 0,
                "Full creative tongs swallowed another item");
        TongsItem.release(player, InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.assertTrue(tongs.getDamageValue() == 0, "Creative release wore tongs");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        drop.playerTouch(player);
        h.assertTrue(drop.isRemoved(), "Creative bare-hand pickup blocked");

        h.setBlock(POS, ModBlocks.STONE_ANVIL.get());
        WorkshopBlockEntity anvil = h.getBlockEntity(POS);
        var billet = new ItemStack(ModItems.ANNEALED_COPPER_BILLET.get());
        ItemHeat.setTemperature(billet, level, 900, 3600);
        anvil.insert(billet, false);
        var primitive = new ItemStack(ModItems.PRIMITIVE_TONGS.get());
        player.setItemInHand(InteractionHand.OFF_HAND, primitive);
        h.assertTrue(anvil.takeStored(player) && anvil.getInput().isEmpty()
                && TongsItem.held(primitive).is(ModItems.ANNEALED_COPPER_BILLET.get()),
                "Creative offhand tongs bypassed the anvil");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void creativeTongsRequireRoomToUnload(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.CREATIVE);
        player.getAbilities().instabuild = true;
        var tongs = new ItemStack(ModItems.PRIMITIVE_TONGS.get());
        var hand = InteractionHand.OFF_HAND;
        player.setItemInHand(hand, tongs);
        player.setShiftKeyDown(true);
        TongsItem.store(tongs, new ItemStack(Items.COPPER_INGOT));
        var inventory = player.getInventory();
        for (int i = 0; i < 36; i++) inventory.setItem(i, new ItemStack(Items.STONE, 64));
        h.assertTrue(player.hasInfiniteMaterials(), "Expected Creative inventory behavior");
        tongs.use(h.getLevel(), player, hand);
        h.assertTrue(TongsItem.held(tongs).is(Items.COPPER_INGOT), "Full inventory lost the workpiece");
        inventory.setItem(9, new ItemStack(Items.COPPER_INGOT, 63));
        tongs.use(h.getLevel(), player, hand);
        h.assertTrue(TongsItem.held(tongs).isEmpty() && inventory.getItem(9).getCount() == 64,
                "Expected one workpiece to merge into the existing stack");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void sneakRetrievalWithTongsUsesServerDispatch(GameTestHelper h) {
        checkOffhandRetrieval(h, new ItemStack(ModItems.PRIMITIVE_TONGS.get()));
    }

    @GameTest(template = "empty")
    public static void customTongsWorkWithoutHeatProtectionTag(GameTestHelper h) {
        var tool = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(Firstworks.id("smith_tongs")));
        h.assertTrue(TongsItem.isTongs(tool) && !tool.is(com.nstut.firstworks.registry.ModTags.HEAT_PROTECTION),
                "Expected the untagged sample tongs");
        checkOffhandRetrieval(h, tool);
    }

    private static void checkOffhandRetrieval(GameTestHelper h, ItemStack tongs) {
        h.setBlock(POS, ModBlocks.STONE_ANVIL.get());
        WorkshopBlockEntity anvil = h.getBlockEntity(POS);
        var player = new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "HotSmith"));
        var hot = new ItemStack(ModItems.ANNEALED_COPPER_BILLET.get());
        ItemHeat.setTemperature(hot, h.getLevel(), 900, 3600);
        anvil.insert(hot, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STONE_HAMMER.get()));
        h.assertTrue(anvil.forge(player, "flatten"), "Unable to start billet");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, tongs);
        player.setShiftKeyDown(true);
        var pos = anvil.getBlockPos();
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),
                net.minecraft.core.Direction.UP, pos, false);
        var result = player.gameMode.useItemOn(player, h.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(result.consumesAction() && anvil.getInput().isEmpty() && tongs.getDamageValue() == 0
                && TongsItem.held(tongs).has(ModDataComponents.FORGE_PROGRESS.get()), "Sneak retrieval failed");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void tongsCarryForgingProgressThroughPersistenceAndDimension(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.STONE_ANVIL.get());
        WorkshopBlockEntity anvil = h.getBlockEntity(POS);
        var overworld = h.getLevel();
        var nether = overworld.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        h.assertTrue(nether != null, "Nether fixture missing");
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var billet = new ItemStack(ModItems.ANNEALED_COPPER_BILLET.get());
        ItemHeat.setTemperature(billet, overworld, 900, 3600);
        h.assertTrue(anvil.insert(billet, false), "anvil rejected hot billet");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STONE_HAMMER.get()));
        h.assertTrue(anvil.forge(player,"flatten"), "forge progress not started");
        var progress = anvil.getInput().get(ModDataComponents.FORGE_PROGRESS.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var tool = new ItemStack(ModItems.PRIMITIVE_TONGS.get());
        player.setItemInHand(InteractionHand.OFF_HAND, tool);
        h.assertTrue(anvil.takeStored(player) && anvil.getInput().isEmpty(), "capture failed");
        TongsItem.checkpoint(tool, overworld);
        var saved = ItemStack.parseOptional(overworld.registryAccess(), (net.minecraft.nbt.CompoundTag)tool.save(overworld.registryAccess()));
        TongsItem.cool(saved, nether, net.minecraft.core.BlockPos.ZERO);
        final double initial = ItemHeat.celsius(TongsItem.held(saved), nether);
        h.runAfterDelay(25, () -> {
            TongsItem.cool(saved, nether, net.minecraft.core.BlockPos.ZERO);
            var carried = TongsItem.held(saved);
            h.assertTrue(ItemHeat.celsius(carried, nether) < initial && Objects.equals(progress, carried.get(ModDataComponents.FORGE_PROGRESS.get())), "cooling or forge progress lost in tongs");
            TongsItem.checkpoint(saved, nether);
            TongsItem.cool(saved, overworld, player.blockPosition());
            h.setBlock(POS.east(), ModBlocks.CRUCIBLE_FURNACE.get());
            WorkshopBlockEntity furnace = h.getBlockEntity(POS.east());
            ItemStack rejected = TongsItem.held(saved);
            ItemStack original = rejected.copy();
            h.assertTrue(!furnace.insertCarried(rejected) && ItemStack.matches(original, rejected)
                    && furnace.getInput().isEmpty(), "forged payload partially entered crucible");
            h.assertTrue(anvil.insertCarried(TongsItem.held(saved)), "return insertion failed");
            h.assertTrue(Objects.equals(progress, anvil.getInput().get(ModDataComponents.FORGE_PROGRESS.get())), "anvil lost forge progress on return");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void fullInventoryLeavesBothStationSlotsAndLastTongsUseIntact(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.KILN.get());
        WorkshopBlockEntity kiln = h.getBlockEntity(POS);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var tongs = new ItemStack(ModItems.PRIMITIVE_TONGS.get());
        tongs.setDamageValue(tongs.getMaxDamage() - 1);
        player.setItemInHand(InteractionHand.OFF_HAND, tongs);
        for (int i = 0; i < player.getInventory().items.size(); i++)
            player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        var hot = new ItemStack(Items.COPPER_INGOT);
        ItemHeat.setTemperature(hot, h.getLevel(), 900, 3600);
        var regs = h.getLevel().registryAccess();
        var tag = kiln.saveWithoutMetadata(regs);
        tag.put("Input", hot.save(regs));
        tag.put("Output", hot.save(regs));
        kiln.loadWithComponents(tag, regs);
        kiln.takeStored(player);
        kiln.takeOutput(player);
        h.assertTrue(kiln.getInput().isEmpty() && !kiln.getOutput().isEmpty() && TongsItem.held(tongs).is(Items.COPPER_INGOT),
                "A loaded tool must conserve exactly one workpiece even with full inventory");
        player.setShiftKeyDown(true);
        tongs.getItem().use(h.getLevel(), player, InteractionHand.OFF_HAND);
        h.assertTrue(!tongs.isEmpty() && !TongsItem.held(tongs).isEmpty(), "Failed unload lost workpiece");
        player.getInventory().setItem(1, ItemStack.EMPTY);
        tongs.getItem().use(h.getLevel(), player, InteractionHand.OFF_HAND);
        h.assertTrue(!kiln.getOutput().isEmpty() && tongs.isEmpty() && player.getInventory().getItem(1).is(Items.COPPER_INGOT),
                "Last tongs use must transfer exactly once");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void inventorySamplesAmbientOffWorldBoundary(GameTestHelper h) {
        var level = h.getLevel();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var hot = new ItemStack(Items.COPPER_INGOT);
        ItemHeat.setTemperature(hot, level, 900, 3600);
        var air = CoolingProfiles.air();
        ItemHeat.profile(hot, level, 5, 20, air.id());
        player.setItemInHand(InteractionHand.MAIN_HAND, hot);
        h.succeedWhen(() -> {
            h.assertTrue(level.getGameTime() % 20 != 0, "Waiting for an offset tick");
            player.tickCount = 20;
            CoolingEvents.playerTick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
            double rate = player.getMainHandItem().get(ModDataComponents.HEAT.get()).multiplier();
            h.assertTrue(rate == CoolingSystem.ambientMultiplier(level, player.blockPosition()), "Stale biome rate");
        });
    }

    @GameTest(template = "empty")
    public static void waterPickupThenImmediateStorage(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.PRIMITIVE_TONGS.get()));
        var level = h.getLevel();
        var hot = new ItemStack(Items.COPPER_INGOT);
        ItemHeat.setTemperature(hot, level, 900, 3600);
        CoolingSystem.observe(hot, level, h.absolutePos(POS), water());
        var item = new ItemEntity(level, 0, 0, 0, hot);
        h.setBlock(POS, Blocks.CHEST);
        net.minecraft.world.level.block.entity.ChestBlockEntity chest = h.getBlockEntity(POS);
        h.runAtTickTime(4, () -> {
            double before = ItemHeat.celsius(item.getItem(), level);
            item.playerTouch(player);
            chest.setItem(0, player.getOffhandItem().copy());
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            var stored = TongsItem.held(chest.getItem(0));
            h.assertTrue(item.isRemoved() && stored.is(Items.COPPER_INGOT)
                    && stored.get(ModDataComponents.HEAT.get()).medium().equals(CoolingProfiles.air().id())
                    && Math.abs(ItemHeat.celsius(stored, level) - before) < 0.001, "Pickup lost the coolant timeline");
        });
        h.runAtTickTime(24, () -> {
            h.assertTrue(ItemHeat.celsius(TongsItem.held(chest.getItem(0)), level) > 870, "Chest retained water cooling");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void transformedChargeCannotInheritProgress(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.CRUCIBLE_FURNACE.get());
        WorkshopBlockEntity furnace = h.getBlockEntity(POS);
        var level = h.getLevel();
        var input = new ItemStack(Items.IRON_NUGGET, 2);
        ItemHeat.setTemperature(input, level, 900, 400);
        CoolingSystem.observe(input, level, furnace.getBlockPos(), water());
        var regs = level.registryAccess();
        var tag = furnace.saveWithoutMetadata(regs);
        tag.put("Input", input.save(regs));
        tag.putInt("Progress", 7);
        tag.putBoolean("Running", true);
        furnace.loadWithComponents(tag, regs);
        var original = furnace.activeRecipe().orElseThrow().id();
        h.runAtTickTime(1, () -> {
            h.assertTrue(furnace.getProgress() == 7 && furnace.isRunning(), "Same recipe lost progress");
            // Advance past completion without relying on local biome temperature.
            var charge = furnace.getInput();
            var heat = charge.get(ModDataComponents.HEAT.get());
            charge.set(ModDataComponents.HEAT.get(), new ItemHeat(heat.ticks(), heat.capacity(),
                    level.getGameTime(), 790, heat.maximumCelsius()));
            WorkshopBlockEntity.serverTick(level, furnace.getBlockPos(), furnace.getBlockState(), furnace);
            h.assertTrue(furnace.getInput().is(Items.GOLD_NUGGET)
                    && !original.equals(furnace.activeRecipe().orElseThrow().id())
                    && furnace.getProgress() == 0 && !furnace.isRunning(), "New recipe inherited progress");
            h.succeed();
        });
    }

    private static CoolingProfiles.Selected water() { return CoolingProfiles.select(Fluids.WATER.defaultFluidState()); }
    @GameTest(template="empty",timeoutTicks=35)
    public static void switchingMediaAndDuplicateObservationsNeverRestoreHeat(GameTestHelper h) {
        var stack=new ItemStack(Items.COPPER_INGOT);
        ItemHeat.setTemperature(stack,h.getLevel(),1000,3600);
        CoolingSystem.observe(stack,h.getLevel(),h.absolutePos(POS),water());
        double rate=ItemHeat.coolingRate(stack);
        h.assertTrue(Math.abs(rate-3)<0.0001,"Water rate is not ten times ordinary copper cooling");
        var saved=stack.save(h.getLevel().registryAccess());
        var restored=ItemStack.parse(h.getLevel().registryAccess(),saved).orElseThrow();
        h.runAtTickTime(10,()->{
            double before=ItemHeat.celsius(restored,h.getLevel());
            CoolingSystem.observe(restored,h.getLevel(),h.absolutePos(POS),CoolingProfiles.air());
            h.assertTrue(Math.abs(ItemHeat.celsius(restored,h.getLevel())-before)<0.0001,"Leaving water restored heat");
            for(int i=0;i<30;i++) { CoolingSystem.observe(restored,h.getLevel(),h.absolutePos(POS),water());CoolingSystem.observe(restored,h.getLevel(),h.absolutePos(POS),CoolingProfiles.air()); }
            h.assertTrue(Math.abs(ItemHeat.celsius(restored,h.getLevel())-before)<0.0001,"Repeated clicks minted cooling or heat");
        });
        h.runAtTickTime(20,()->{h.assertTrue(ItemHeat.celsius(restored,h.getLevel())<970 && ItemHeat.celsius(restored,h.getLevel())>950,"Air reverted to old timeline or retained water rate");h.succeed();});
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void droppedWaterAndFilledCauldronCoolButEmptyCauldronDoesNot(GameTestHelper h) {
        var wp=new BlockPos(2,1,2);var cp=new BlockPos(4,1,2);var ep=new BlockPos(6,1,2);
        h.setBlock(wp,Blocks.WATER);h.setBlock(cp,Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL,3));h.setBlock(ep,Blocks.CAULDRON);
        ItemEntity[] entities=new ItemEntity[3];BlockPos[] positions={wp,cp,ep};
        for(int i=0;i<3;i++) {
            var absolute=h.absolutePos(positions[i]);var stack=new ItemStack(Items.COPPER_INGOT);ItemHeat.setTemperature(stack,h.getLevel(),1000,3600);
            var item=new ItemEntity(h.getLevel(),absolute.getX()+0.5,absolute.getY()+0.4,absolute.getZ()+0.5,stack);
            item.setNoGravity(true);item.setDeltaMovement(0,0,0);h.getLevel().addFreshEntity(item);entities[i]=item;
        }
        h.runAtTickTime(20,()->{
            double wet=ItemHeat.celsius(entities[0].getItem(),h.getLevel()),cauldron=ItemHeat.celsius(entities[1].getItem(),h.getLevel()),dry=ItemHeat.celsius(entities[2].getItem(),h.getLevel());
            h.assertTrue(wet<970 && cauldron<970 && dry>980,"Dropped-item immersion was not limited to water contact");
            h.assertTrue(h.getBlockState(cp).getValue(LayeredCauldronBlock.LEVEL)==3,"Physical cooling consumed water");
            for(var item:entities)item.discard();h.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=20)
    public static void protectionBlocksManualCollectionAndPickupButAllowsAutomation(GameTestHelper h) {
        h.setBlock(POS,ModBlocks.KILN.get());WorkshopBlockEntity station=h.getBlockEntity(POS);
        var hot=new ItemStack(Items.COPPER_INGOT);ItemHeat.setTemperature(hot,h.getLevel(),900,3600);station.insert(hot,false);
        var p=h.makeMockPlayer(GameType.SURVIVAL);
        h.assertTrue(station.takeStored(p) && !station.getInput().isEmpty(),"Unprotected collection removed a hot stack");
        var item=new ItemEntity(h.getLevel(),0,0,0,station.getInput().copy());
        var pickup=new ItemEntityPickupEvent.Pre(p,item);NeoForge.EVENT_BUS.post(pickup);
        h.assertTrue(pickup.canPickup()==TriState.FALSE,"Unprotected pickup was allowed");
        var simulated=station.getItemHandler(null).extractItem(0,1,true);
        h.assertTrue(!simulated.isEmpty() && !station.getInput().isEmpty(),"Automation simulation changed or rejected hot input");
        var tongs = new ItemStack(ModItems.PRIMITIVE_TONGS.get());
        p.setItemInHand(InteractionHand.OFF_HAND,tongs);
        h.assertTrue(station.takeStored(p) && station.getInput().isEmpty(),"Offhand tongs failed to collect");
        h.assertTrue(TongsItem.held(tongs).getCount() == 1 && tongs.getDamageValue() == 0,"Capture must preserve workpiece and tool until discharge");
        h.assertTrue(!station.takeStored(p) && tongs.getDamageValue() == 0,"Empty station collection wore tongs");
        p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
        p.getInventory().setItem(9, new ItemStack(ModItems.PRIMITIVE_TONGS.get()));
        h.assertTrue(!HeatProtection.allow(p,item.getItem(),InteractionHand.MAIN_HAND),"Inventory tongs counted as equipped");
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.PRIMITIVE_TONGS.get()));
        h.assertTrue(HeatProtection.allow(p,item.getItem(),InteractionHand.OFF_HAND),"Mainhand protection failed for an offhand transaction");
        p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,new ItemStack(ModItems.PRIMITIVE_TONGS.get()));
        h.assertTrue(HeatProtection.allow(p,item.getItem(),InteractionHand.MAIN_HAND),"Tagged worn protection failed");
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,ItemStack.EMPTY);
        p.getAbilities().instabuild=true;
        h.assertTrue(HeatProtection.allow(p,item.getItem(),InteractionHand.MAIN_HAND),"Creative exemption failed");h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=20)
    public static void onlySuccessfulProtectedHotPickupsWearTongs(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var tongs = new ItemStack(ModItems.PRIMITIVE_TONGS.get());
        player.setItemInHand(InteractionHand.OFF_HAND,tongs);
        h.assertTrue(tongs.getMaxDamage() == 64 && tongs.getDamageValue() == 0,"Wrong starting durability");

        var pos = h.absolutePos(POS);
        var warm = new ItemStack(Items.COPPER_INGOT);
        ItemHeat.setTemperature(warm,h.getLevel(),499,3600);
        h.assertTrue(HeatProtection.allow(h.makeMockPlayer(GameType.SURVIVAL),warm,InteractionHand.MAIN_HAND),
                "Unworkable copper still required heat protection");
        var warmItem = new ItemEntity(h.getLevel(),pos.getX(),pos.getY(),pos.getZ(),warm);
        warmItem.playerTouch(player);
        h.assertTrue(warmItem.isRemoved() && tongs.getDamageValue() == 0,"A warm pickup wore tongs");

        var hot = new ItemStack(Items.COPPER_INGOT,4);
        ItemHeat.setTemperature(hot,h.getLevel(),500,3600);
        h.assertTrue(!HeatProtection.allow(h.makeMockPlayer(GameType.SURVIVAL),hot,InteractionHand.MAIN_HAND),
                "Workable copper was allowed bare-handed");
        var item = new ItemEntity(h.getLevel(),pos.getX(),pos.getY(),pos.getZ(),hot);
        item.setPickUpDelay(20);
        item.playerTouch(player);
        h.assertTrue(hot.getCount() == 4 && tongs.getDamageValue() == 0,"A delayed pickup wore tongs");
        item.setNoPickUpDelay();
        item.playerTouch(player);
        h.assertTrue(item.getItem().getCount() == 3 && TongsItem.held(tongs).getCount() == 1,
                "One item should be captured, leaving three on the ground");
        item.playerTouch(player);
        h.assertTrue(item.getItem().getCount() == 3 && TongsItem.held(tongs).getCount() == 1,"Full tongs captured again");
        player.setShiftKeyDown(true);
        tongs.getItem().use(h.getLevel(), player, InteractionHand.OFF_HAND);
        h.assertTrue(tongs.getDamageValue() == 1 && TongsItem.held(tongs).isEmpty(),"Successful unload wears once");

        tongs.setDamageValue(tongs.getMaxDamage() - 1);
        var last = new ItemStack(Items.COPPER_INGOT);
        ItemHeat.setTemperature(last,h.getLevel(),600,3600);
        var lastItem = new ItemEntity(h.getLevel(),pos.getX(),pos.getY(),pos.getZ(),last);
        lastItem.playerTouch(player);
        h.assertTrue(lastItem.isRemoved() && !TongsItem.held(tongs).isEmpty(),"The final capture lost the item");
        tongs.getItem().use(h.getLevel(), player, InteractionHand.OFF_HAND);
        h.assertTrue(player.getOffhandItem().isEmpty(),"The final successful unload did not break the tongs");
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=20)
    public static void explicitProtectionAndAmbientOverridesRemainRespected(GameTestHelper h) {
        var p=h.makeMockPlayer(GameType.SURVIVAL);var hot=new ItemStack(Items.COPPER_INGOT);ItemHeat.setTemperature(hot,h.getLevel(),900,3600);
        boolean protection=FirstworksConfig.REQUIRE_HEAT_PROTECTION.get(),ambient=FirstworksConfig.ENABLE_AMBIENT_COOLING.get();
        try {
            FirstworksConfig.REQUIRE_HEAT_PROTECTION.set(false);FirstworksConfig.ENABLE_AMBIENT_COOLING.set(false);
            h.assertTrue(HeatProtection.allow(p,hot,InteractionHand.MAIN_HAND),"Explicit protection=false ignored");
            h.assertTrue(CoolingSystem.ambientMultiplier(h.getLevel(),h.absolutePos(POS))==1,"Explicit ambient=false ignored");
        } finally { FirstworksConfig.REQUIRE_HEAT_PROTECTION.set(protection);FirstworksConfig.ENABLE_AMBIENT_COOLING.set(ambient); }
        h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=30)
    public static void treatmentsLatchConvertOnceAndKeepUnrelatedComponents(GameTestHelper h) {
        var stack=new ItemStack(Items.IRON_NUGGET,4);stack.set(DataComponents.CUSTOM_NAME,Component.literal("Paid workpiece"));
        ItemHeat.setTemperature(stack,h.getLevel(),1000,100);
        CoolingSystem.observe(stack,h.getLevel(),h.absolutePos(POS),water());
        h.assertTrue(stack.get(ModDataComponents.COOLING_TREATMENT.get()).recipe().equals("firstworks:gametest_cooling_priority_a"),"Treatment priority/ID ordering failed");
        var encoded=stack.save(h.getLevel().registryAccess());var restored=ItemStack.parse(h.getLevel().registryAccess(),encoded).orElseThrow();
        // Selection survives leaving the entry medium; completing the thermal timeline still fires once.
        h.runAtTickTime(2,()->CoolingSystem.observe(restored,h.getLevel(),h.absolutePos(POS),CoolingProfiles.air()));
        h.runAtTickTime(8,()->{
            var converted=CoolingSystem.observe(restored,h.getLevel(),h.absolutePos(POS),water());
            h.assertTrue(converted.is(Items.GOLD_NUGGET) && converted.getCount()==2,"Treatment count conversion failed");
            h.assertTrue(Objects.equals(converted.get(DataComponents.CUSTOM_NAME),Component.literal("Paid workpiece")),"Treatment erased unrelated name");
            h.assertTrue("quenched".equals(converted.get(ModDataComponents.THERMAL_MARKER.get())),"Persistent marker missing");
            for(int i=0;i<10;i++)converted=CoolingSystem.observe(converted,h.getLevel(),h.absolutePos(POS),water());
            h.assertTrue(converted.getCount()==2,"Repeated observation duplicated conversion");
            double before=ItemHeat.celsius(converted,h.getLevel());ItemHeat.setTemperature(converted,h.getLevel(),1000,100);
            h.assertTrue(ItemHeat.celsius(converted,h.getLevel())==before,"Permanent treatment restriction allowed reheating");h.succeed();
        });
    }
    @GameTest(template="empty",timeoutTicks=20)
    public static void missingTreatmentAndIncompatibleForgeProgressPreserveItems(GameTestHelper h) {
        var stack=new ItemStack(Items.IRON_NUGGET,4);ItemHeat.setTemperature(stack,h.getLevel(),700,100);
        stack.set(ModDataComponents.COOLING_TREATMENT.get(),new CoolingTreatmentState("firstworks:water","firstworks:deleted_recipe",800,false));
        var result=CoolingSystem.observe(stack,h.getLevel(),h.absolutePos(POS),water());
        h.assertTrue(result.is(Items.IRON_NUGGET) && result.getCount()==4 && result.get(ModDataComponents.COOLING_TREATMENT.get()).finished(),"Missing recipe changed or reselected treatment");
        var forged=new ItemStack(Items.IRON_NUGGET,4);var progress=new ForgeProgress("firstworks:example","draw",1,4);forged.set(ModDataComponents.FORGE_PROGRESS.get(),progress);ItemHeat.setTemperature(forged,h.getLevel(),1000,100);
        CoolingSystem.observe(forged,h.getLevel(),h.absolutePos(POS),water());
        h.assertTrue(forged.get(ModDataComponents.COOLING_TREATMENT.get()).recipe().isEmpty(),"Incompatible partly forged item selected transformation");
        h.assertTrue(forged.get(ModDataComponents.FORGE_PROGRESS.get()).equals(progress),"Cooling lost forging progress");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=20)
    public static void lavaCannotQuenchAndDimensionTransitionsDoNotRestoreHeat(GameTestHelper h) {
        h.assertTrue(CoolingProfiles.select(Fluids.LAVA.defaultFluidState()).profile().medium().equals("air"),"Lava counted as coolant");
        var stack=new ItemStack(Items.COPPER_INGOT);var now=h.getLevel().getGameTime();
        stack.set(ModDataComponents.HEAT.get(),new ItemHeat(3000,3600,now-1000,500,1100,10,20,"minecraft:the_nether"));
        h.assertTrue(ItemHeat.celsius(stack,h.getLevel())==500,"Destination time was applied to departure state");
        ItemHeat.profile(stack,h.getLevel(),1,20);
        h.assertTrue(ItemHeat.celsius(stack,h.getLevel())==500,"Adopting destination profile changed temperature");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=20)
    public static void taggedShearsAndCancelledDualTaggedInteractionsAreSingleTransactions(GameTestHelper h) {
        var p=h.makeMockPlayer(GameType.SURVIVAL);var sheep=new Sheep(EntityType.SHEEP,h.getLevel());sheep.setAge(0);
        var shears=new ItemStack(Items.WOODEN_HOE);p.setItemInHand(InteractionHand.OFF_HAND,shears);
        var e=new PlayerInteractEvent.EntityInteract(p,InteractionHand.OFF_HAND,sheep);NeoForge.EVENT_BUS.post(e);
        h.assertTrue(e.isCanceled() && sheep.isSheared() && shears.getDamageValue()==1,"Tag-only modded tool was not sheared exactly once in the correct hand");
        var dual=new Sheep(EntityType.SHEEP,h.getLevel());dual.setAge(0);var tool=new ItemStack(ModItems.FLINT_KNIFE.get());p.setItemInHand(InteractionHand.MAIN_HAND,tool);
        var d=new PlayerInteractEvent.EntityInteract(p,InteractionHand.MAIN_HAND,dual);NeoForge.EVENT_BUS.post(d);
        h.assertTrue(d.isCanceled() && dual.isSheared() && tool.getDamageValue()==8,"Dual-tag knife/shears duplicated damage");
        var cancelled=new Sheep(EntityType.SHEEP,h.getLevel());cancelled.setAge(0);var c=new PlayerInteractEvent.EntityInteract(p,InteractionHand.MAIN_HAND,cancelled);c.setCanceled(true);
        GameplayEvents.knifeShearFleece(c);GameplayEvents.shearFleece(c);
        h.assertTrue(!cancelled.isSheared() && tool.getDamageValue()==8,"Cancelled interaction was processed");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=40)
    public static void snowAndIceQuenchDroppedItemsOnContact(GameTestHelper h) {
        var blocks = new Block[]{
                Blocks.SNOW, Blocks.SNOW_BLOCK, Blocks.POWDER_SNOW, Blocks.POWDER_SNOW_CAULDRON,
                Blocks.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.ICE
        };
        ItemEntity[] items = new ItemEntity[blocks.length];
        for (int i = 0; i < blocks.length; i++) {
            var pos = new BlockPos(2 + (i % 3) * 2, 1, 2 + (i / 3) * 2);
            h.setBlock(pos.below(), Blocks.STONE);
            h.setBlock(pos, blocks[i]);
            var absolute = h.absolutePos(pos);
            var hot = new ItemStack(Items.COPPER_INGOT);
            ItemHeat.setTemperature(hot, h.getLevel(), 1000, 3600);
            boolean inside = blocks[i] == Blocks.POWDER_SNOW || blocks[i] == Blocks.POWDER_SNOW_CAULDRON;
            double height = inside ? 0.4 : i == blocks.length - 1 ? 1.25 : 1.1;
            var item = new ItemEntity(h.getLevel(), absolute.getX() + 0.5, absolute.getY() + height,
                    absolute.getZ() + 0.5, hot);
            item.setNoGravity(inside || i == blocks.length - 1);
            item.setDeltaMovement(0, 0, 0);
            h.getLevel().addFreshEntity(item);
            items[i] = item;
        }
        h.runAtTickTime(20, () -> {
            for (int i = 0; i < items.length; i++) {
                var stack = items[i].getItem();
                String expected = i < 4 ? "firstworks:snow" : i < items.length - 1 ? "firstworks:ice" : "firstworks:air";
                h.assertTrue(stack.get(ModDataComponents.HEAT.get()).medium().equals(expected),
                        "Incorrect cooling medium for fixture " + i + " (" + blocks[i] + ")");
                double rate = ItemHeat.coolingRate(stack);
                h.assertTrue(i == items.length - 1 ? rate < 1 : Math.abs(rate - 3) < 0.0001,
                        "Cooling rate did not match contact for " + blocks[i]);
                items[i].discard();
            }
            h.assertTrue(h.getBlockState(new BlockPos(2, 1, 4)).is(Blocks.POWDER_SNOW_CAULDRON)
                    && h.getBlockState(new BlockPos(2, 1, 4)).getValue(LayeredCauldronBlock.LEVEL) == 1,
                    "Quenching consumed powder snow");
            h.succeed();
        });
    }

    @GameTest(template="empty",timeoutTicks=20)
    public static void usingHotItemsOnCoolantsDoesNotStartQuenching(GameTestHelper h) {
        var hot = new ItemStack(Items.COPPER_INGOT);
        ItemHeat.setTemperature(hot, h.getLevel(), 1000, 3600);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.OFF_HAND, hot);
        var absolute = h.absolutePos(POS);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(absolute),
                net.minecraft.core.Direction.UP, absolute, false);
        for (var coolant : new Block[]{
                Blocks.WATER_CAULDRON, Blocks.POWDER_SNOW_CAULDRON, Blocks.SNOW, Blocks.POWDER_SNOW, Blocks.ICE
        }) {
            h.setBlock(POS, coolant);
            var event = new PlayerInteractEvent.RightClickBlock(player, InteractionHand.OFF_HAND, absolute, hit);
            NeoForge.EVENT_BUS.post(event);
            h.assertTrue(!event.isCanceled() && !player.isUsingItem() && ItemHeat.coolingRate(hot) < 1,
                    "Using a hot item started quenching on " + coolant);
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=20)
    public static void crucibleNonePolicyLeavesEligibleOutputCold(GameTestHelper h) {
        h.setBlock(POS,ModBlocks.CRUCIBLE_FURNACE.get());WorkshopBlockEntity furnace=h.getBlockEntity(POS);
        furnace.getItemHandler(null).insertItem(0,new ItemStack(Items.RAW_GOLD),false);furnace.insertFuel(new ItemStack(Items.COAL),false);furnace.ignite();
        for(int i=0;i<5;i++) WorkshopBlockEntity.serverTick(h.getLevel(),furnace.getBlockPos(),furnace.getBlockState(),furnace);
        h.assertTrue(furnace.getOutput().is(Items.COPPER_INGOT) && !furnace.getOutput().has(ModDataComponents.HEAT.get()),"result_heat=none heated an eligible custom output");h.succeed();
    }
    @GameTest(template="empty",timeoutTicks=20)
    public static void crucibleOutputsUseStationHeatAndSimulationPreservesIt(GameTestHelper h) {
        h.setBlock(POS,ModBlocks.CRUCIBLE_FURNACE.get());WorkshopBlockEntity furnace=h.getBlockEntity(POS);
        furnace.getItemHandler(null).insertItem(0,new ItemStack(Items.RAW_COPPER,3),false);furnace.getItemHandler(null).insertItem(1,new ItemStack(ModItems.CASTING_MOLD.get()),false);furnace.insertFuel(new ItemStack(Items.COAL),false);furnace.ignite();
        ThermalTestSupport.tickHot(h.getLevel(),furnace.getBlockPos(),furnace,300);
        h.assertTrue(furnace.getOutput().is(ModItems.CAST_COPPER_BILLET.get()),"Copper fixture did not complete");
        double temperature=ItemHeat.celsius(furnace.getOutput(),h.getLevel());
        h.assertTrue(Math.abs(temperature-Math.min(1100,furnace.getTemperature()))<0.01,"Output used recipe threshold instead of actual clamped station heat");
        var before=furnace.getOutput().copy();var sim=furnace.getItemHandler(null).extractItem(3,64,true);
        h.assertTrue(ItemStack.matches(before,furnace.getOutput()) && ItemHeat.celsius(sim,h.getLevel())==temperature,"Simulated extraction changed or reheated output");
        var real=furnace.getItemHandler(null).extractItem(3,64,false);
        h.assertTrue(ItemHeat.celsius(real,h.getLevel())==temperature && furnace.getOutput().isEmpty(),"Real extraction lost absolute heat");h.succeed();
    }
}
