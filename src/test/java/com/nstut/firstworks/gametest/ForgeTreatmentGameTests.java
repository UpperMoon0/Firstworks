package com.nstut.firstworks.gametest;

import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.compat.jade.WorkshopProgressProvider;
import com.nstut.firstworks.content.workshop.*;
import com.nstut.firstworks.registry.ModBlocks;
import com.nstut.firstworks.registry.ModItems;
import com.nstut.firstworks.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import snownee.jade.api.BlockAccessor;

import java.lang.reflect.Proxy;
import java.util.List;

@GameTestHolder(Firstworks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ForgeTreatmentGameTests {
    private static final BlockPos POS = new BlockPos(3, 1, 3);

    private static WorkshopBlockEntity anvil(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.STONE_ANVIL.get());
        return h.getBlockEntity(POS);
    }

    private static ItemStack hot(GameTestHelper h, ItemStack stack, int temperature) {
        ItemHeat.setTemperature(stack, h.getLevel(), temperature, 3600);
        return stack;
    }

    private static ItemStack observe(GameTestHelper h, ItemStack stack, CoolingProfiles.Selected medium) {
        return CoolingSystem.observe(stack, h.getLevel(), h.absolutePos(POS), medium);
    }

    private static CoolingProfiles.Selected water() {
        return CoolingProfiles.select(Fluids.WATER.defaultFluidState());
    }

    @GameTest(template = "empty")
    public static void materialHoverOnlyAddsMeaningfulState(GameTestHelper h) {
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var lines = new java.util.ArrayList<Component>();
        var billet = new ItemStack(ModItems.ANNEALED_COPPER_BILLET.get());
        for (var stack : java.util.List.of(new ItemStack(ModItems.GROUND_OCHRE.get()),
                new ItemStack(ModItems.RAW_OCHRE.get()), billet)) {
            NeoForge.EVENT_BUS.post(new ItemTooltipEvent(stack, player, lines, TooltipFlag.NORMAL, Item.TooltipContext.EMPTY));
            h.assertTrue(lines.stream().noneMatch(line -> line.getContents() instanceof TranslatableContents text
                    && (text.getKey().startsWith("tooltip.firstworks.") || text.getKey().equals("heat.firstworks.tooltip"))),
                    "Unexpected material recipe or ambient heat tooltip");
            lines.clear();
        }
        ItemHeat.setTemperature(billet, h.getLevel(), 900, 3600);
        WorkpieceEvents.tooltip(new ItemTooltipEvent(billet, player, lines, TooltipFlag.NORMAL, Item.TooltipContext.EMPTY));
        h.assertTrue(lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents text
                && text.getKey().equals("heat.firstworks.tooltip")), "Missing hot workpiece state");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void stationSlotsRejectOversizedCoolingResults(GameTestHelper h) {
        var anvil = anvil(h);
        var kilnPos = POS.east();
        h.setBlock(kilnPos, ModBlocks.KILN.get());
        WorkshopBlockEntity kiln = h.getBlockEntity(kilnPos);
        var billet = hot(h, new ItemStack(ModItems.ANNEALED_COPPER_BILLET.get()), 900);
        var pending = observe(h, billet, CoolingProfiles.snow());
        h.assertTrue(kiln.insert(pending.copy(), false) && anvil.insert(pending.copy(), false), "Insertion failed");
        h.runAtTickTime(10, () -> {
            var loose = observe(h, pending, CoolingProfiles.air());
            h.assertTrue(loose.is(Items.COPPER_INGOT) && loose.getCount() == 2, "Loose treatment failed");
            for (var station : List.of(kiln, anvil)) {
                var input = station.getInput();
                h.assertTrue(input.is(ModItems.ANNEALED_COPPER_BILLET.get()) && input.getCount() == 1
                        && input.get(ModDataComponents.COOLING_TREATMENT.get()).finished()
                        && !input.has(ModDataComponents.THERMAL_MARKER.get())
                        && !CoolingTreatmentState.blocksReheating(input), "Oversized result changed station input");
            }
            h.succeed();
        });
    }

    private static ItemStack pendingExpansion(GameTestHelper h) {
        var billet = hot(h, new ItemStack(ModItems.ANNEALED_COPPER_BILLET.get()), 900);
        return observe(h, billet, CoolingProfiles.snow());
    }

    private static void checkRejectedExpansion(GameTestHelper h, ItemStack stack, BlockPos destination) {
        checkRejectedExpansion(h, stack, destination, ModItems.ANNEALED_COPPER_BILLET.get());
    }

    private static void checkRejectedExpansion(GameTestHelper h, ItemStack stack, BlockPos destination, Item original) {
        h.assertTrue(stack.is(original) && stack.getCount() == 1,
                "Overdue extraction must return one unchanged " + original + ", got " + stack);
        var treatment = stack.get(ModDataComponents.COOLING_TREATMENT.get());
        var heat = stack.get(ModDataComponents.HEAT.get());
        h.assertTrue(treatment != null && treatment.finished() && !stack.has(ModDataComponents.THERMAL_MARKER.get())
                && !CoolingTreatmentState.blocksReheating(stack), "Rejected expansion left pending or permanent effects");
        h.assertTrue(heat != null && heat.medium().equals(CoolingProfiles.air().id())
                && heat.multiplier() == CoolingSystem.ambientMultiplier(h.getLevel(), destination),
                "Extraction lost destination air cooling");
    }

    private static ItemStack pendingMold(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.CRUCIBLE_FURNACE.get());
        return observe(h, hot(h, new ItemStack(ModItems.CASTING_MOLD.get()), 900), CoolingProfiles.snow());
    }

    @GameTest(template = "empty")
    public static void crucibleCatalystChecksOverdueSlotLimit(GameTestHelper h) {
        var mold = pendingMold(h);
        WorkshopBlockEntity furnace = h.getBlockEntity(POS);
        var handler = furnace.getItemHandler(null);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var tongs = new ItemStack(ModItems.PRIMITIVE_TONGS.get());
        player.setItemInHand(InteractionHand.OFF_HAND, tongs);
        h.runAtTickTime(5, () -> {
            for (boolean tickFirst : new boolean[]{true, false}) {
                h.assertTrue(handler.insertItem(1, mold.copy(), false).isEmpty(), "Catalyst insertion failed");
                if (tickFirst) {
                    WorkshopBlockEntity.serverTick(h.getLevel(), furnace.getBlockPos(), furnace.getBlockState(), furnace);
                } else {
                    var before = furnace.getCatalyst().copy();
                    for (int i = 0; i < player.getInventory().items.size(); i++)
                        player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
                    furnace.takeStored(player);
                    h.assertTrue(furnace.getCatalyst().isEmpty() && !TongsItem.held(tongs).isEmpty(),
                            "Empty tongs should capture catalyst despite full inventory");
                    player.getInventory().setItem(0, ItemStack.EMPTY);
                }
                if (tickFirst) h.assertTrue(furnace.takeStored(player) && furnace.getCatalyst().isEmpty(), "Manual pickup failed");
                player.tickCount = 20;
                CoolingEvents.playerTick(new PlayerTickEvent.Post(player));
                checkRejectedExpansion(h, TongsItem.held(tongs), player.blockPosition(),
                        ModItems.CASTING_MOLD.get());
                TongsItem.release(player, InteractionHand.OFF_HAND, ItemStack.EMPTY);
            }
            h.assertTrue(tongs.getDamageValue() == 2, "Expected one tongs use per pickup");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void breakingCrucibleChecksOverdueCatalystLimit(GameTestHelper h) {
        var mold = pendingMold(h);
        WorkshopBlockEntity furnace = h.getBlockEntity(POS);
        h.runAtTickTime(5, () -> {
            h.assertTrue(furnace.getItemHandler(null).insertItem(1, mold, false).isEmpty(), "Mold insertion failed");
            h.setBlock(POS, Blocks.AIR);
            var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(POS)));
            h.assertTrue(drops.size() == 1, "Expected one dropped catalyst");
            checkRejectedExpansion(h, observe(h, drops.getFirst().getItem(), CoolingProfiles.air()),
                    h.absolutePos(POS), ModItems.CASTING_MOLD.get());
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void outputUsesItsOwnLimitBeforeAutomationSplitsTheBatch(GameTestHelper h) {
        var mold = pendingMold(h);
        WorkshopBlockEntity furnace = h.getBlockEntity(POS);
        var handler = furnace.getItemHandler(null);
        h.runAtTickTime(5, () -> {
            var regs = h.getLevel().registryAccess();
            var saved = furnace.saveWithoutMetadata(regs);
            saved.put("Output", mold.save(regs));
            furnace.loadWithComponents(saved, regs);
            var preview = handler.extractItem(3, 1, true);
            h.assertTrue(ItemStack.matches(furnace.getOutput(), mold), "Simulation changed the output");
            var taken = handler.extractItem(3, 1, false);
            h.assertTrue(taken.is(Items.COPPER_INGOT) && taken.getCount() == 1 && ItemStack.matches(taken, preview)
                    && ItemStack.matches(taken, furnace.getOutput()) && CoolingTreatmentState.blocksReheating(taken),
                    "Output slot should allow both ingots before splitting");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void manualKilnExtractionChecksOverdueSlotLimit(GameTestHelper h) {
        manualExtraction(h, ModBlocks.KILN.get());
    }

    @GameTest(template = "empty")
    public static void manualAnvilExtractionChecksOverdueSlotLimit(GameTestHelper h) {
        manualExtraction(h, ModBlocks.STONE_ANVIL.get());
    }

    private static void manualExtraction(GameTestHelper h, Block block) {
        h.setBlock(POS, block);
        var pending = pendingExpansion(h);
        WorkshopBlockEntity station = h.getBlockEntity(POS);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.PRIMITIVE_TONGS.get()));
        h.runAtTickTime(5, () -> {
            h.assertTrue(station.insert(pending, false) && station.takeStored(player) && station.getInput().isEmpty(),
                    "Immediate manual pickup failed");
            player.tickCount = 20;
            CoolingEvents.playerTick(new PlayerTickEvent.Post(player));
            checkRejectedExpansion(h, TongsItem.held(player.getOffhandItem()), player.blockPosition());
            h.assertTrue(player.getOffhandItem().getDamageValue() == 0, "Tool wear occurs on discharge");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void automatedKilnExtractionChecksOverdueSlotLimit(GameTestHelper h) {
        automatedExtraction(h, ModBlocks.KILN.get());
    }

    @GameTest(template = "empty")
    public static void automatedAnvilExtractionChecksOverdueSlotLimit(GameTestHelper h) {
        automatedExtraction(h, ModBlocks.STONE_ANVIL.get());
    }

    private static void automatedExtraction(GameTestHelper h, Block block) {
        h.setBlock(POS, block);
        var pending = pendingExpansion(h);
        WorkshopBlockEntity station = h.getBlockEntity(POS);
        var handler = station.getItemHandler(null);
        h.runAtTickTime(5, () -> {
            h.assertTrue(station.insert(pending.copy(), false), "Control insertion failed");
            WorkshopBlockEntity.serverTick(h.getLevel(), station.getBlockPos(), station.getBlockState(), station);
            var control = handler.extractItem(0, 1, false);
            checkRejectedExpansion(h, control, station.getBlockPos());
            for (int amount : new int[]{1, 64}) {
                h.assertTrue(station.insert(pending.copy(), false), "Overdue insertion failed");
                var before = station.getInput().copy();
                var preview = handler.extractItem(0, amount, true);
                h.assertTrue(ItemStack.matches(before, station.getInput()), "Simulation changed station input");
                var actual = handler.extractItem(0, amount, false);
                checkRejectedExpansion(h, observe(h, actual.copy(), CoolingProfiles.air()), station.getBlockPos());
                checkRejectedExpansion(h, preview, station.getBlockPos());
                h.assertTrue(station.getInput().isEmpty() && ItemStack.matches(control, actual)
                        && ItemStack.matches(preview, actual), "Extraction differed from tick or preview for " + amount);
            }
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void partialAnvilExtractionResolvesTreatmentBeforeSplitting(GameTestHelper h) {
        var station = anvil(h);
        var handler = station.getItemHandler(null);
        var shards = hot(h, new ItemStack(Items.PRISMARINE_SHARD, 2), 900);
        var pending = observe(h, shards, CoolingProfiles.ice());
        h.runAtTickTime(5, () -> {
            h.assertTrue(handler.insertItem(0, pending, false).isEmpty(), "Anvil rejected the batch");
            var before = station.getInput().copy();
            var preview = handler.extractItem(0, 1, true);
            h.assertTrue(ItemStack.matches(before, station.getInput()), "Preview modified the batch");
            var extracted = handler.extractItem(0, 1, false);
            h.assertTrue(extracted.getCount() == 1 && extracted.has(ModDataComponents.THERMAL_MARKER.get())
                    && ItemStack.matches(preview, extracted) && ItemStack.matches(station.getInput(), extracted),
                    "Both shards must receive the valid two-item treatment before splitting");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void reloadedTreatmentMustMatchOriginalMedium(GameTestHelper h) {
        var ingot = hot(h, new ItemStack(Items.COPPER_INGOT), 850);
        // Saved latch predates a pack change from ice to water at the same ID.
        ingot.set(ModDataComponents.COOLING_TREATMENT.get(),
                new CoolingTreatmentState("firstworks:ice", "firstworks:gametest_cooling_lock", 899, false));
        var result = observe(h, ingot, water());
        h.assertTrue(!CoolingTreatmentState.blocksReheating(result)
                && result.get(ModDataComponents.COOLING_TREATMENT.get()).finished(), "Applied a different medium");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void noCountdownWhenCoolingStopsAtForgeMinimum(GameTestHelper h) {
        var anvil = anvil(h);
        var ingot = hot(h, new ItemStack(Items.COPPER_INGOT), 800);
        ItemHeat.profile(ingot, h.getLevel(), 1, 500);
        h.assertTrue(anvil.insert(ingot, false), "Insertion failed");
        var line = HeatTooltip.line(anvil.getInput(), h.getLevel(), TemperatureUnit.CELSIUS);
        var hint = (TranslatableContents) anvil.anvilHint("flatten", true).getContents();
        h.assertTrue(ItemHeat.workable(anvil.getInput(), h.getLevel()) && line.getSiblings().isEmpty()
                && hint.getArgs().length == 2, "Displayed a finite forging window");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void immediateStorageAfterDimensionTravelUsesDestinationClock(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var level = h.getLevel();
        var stack = new ItemStack(Items.COPPER_INGOT);
        stack.set(ModDataComponents.HEAT.get(), new ItemHeat(3000, 3600, level.getGameTime() - 1000,
                800, 1100, 1, 20, "minecraft:the_nether", "firstworks:air"));
        player.getInventory().setItem(0, stack);
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerChangedDimensionEvent(
                player, net.minecraft.world.level.Level.NETHER, level.dimension()));
        var stored = player.getInventory().removeItemNoUpdate(0);
        h.assertTrue(ItemHeat.celsius(stored, level) == 800, "Travel changed departure temperature");
        h.runAtTickTime(5, () -> {
            h.assertTrue(ItemHeat.celsius(stored, level) < 800, "Stored item retained departure clock");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void onlyOneCompatibleBatchCanRetainAStrike(GameTestHelper h) {
        var station = anvil(h);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STONE_HAMMER.get()));
        for (int i = 0; i < 2; i++) station.insert(hot(h, new ItemStack(Items.PRISMARINE_SHARD), 900), false);
        h.assertTrue(station.forge(player, "draw"), "Expected a first hammer strike");
        var batch = station.getItemHandler(null).extractItem(0, 2, false);
        var progress = batch.get(ModDataComponents.FORGE_PROGRESS.get());
        h.assertTrue(progress != null && progress.completed() == 1, "Lost strike on extraction");
        var expanded = observe(h, batch.copy(), water());
        var wrongItem = observe(h, batch.copy(), CoolingProfiles.snow());
        var compatible = observe(h, batch.copy(), CoolingProfiles.ice());
        var stale = compatible.copy();
        stale.set(ModDataComponents.FORGE_PROGRESS.get(), new ForgeProgress(progress.recipe(), "bend,draw", 1, 2));
        h.runAtTickTime(5, () -> {
            for (var rejected : new ItemStack[]{expanded, wrongItem, stale}) {
                var result = observe(h, rejected, CoolingProfiles.air());
                h.assertTrue(result.getCount() == 2 && result.is(Items.PRISMARINE_SHARD)
                        && !result.has(ModDataComponents.THERMAL_MARKER.get()), "Incompatible transformation accepted");
            }
            var result = observe(h, compatible, CoolingProfiles.air());
            h.assertTrue(result.getCount() == 2 && result.has(ModDataComponents.THERMAL_MARKER.get())
                    && station.insert(result, false) && result.isEmpty() && station.getProgress() == 1,
                    "Compatible transformation lost the original batch or strike");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void damageableResultRejectsStackableComponents(GameTestHelper h) {
        var diamond = hot(h, new ItemStack(Items.DIAMOND), 900);
        var changed = observe(h, diamond.copy(), water());
        diamond.set(DataComponents.MAX_STACK_SIZE, 4);
        var invalid = observe(h, diamond, water());
        h.assertTrue(invalid.get(ModDataComponents.COOLING_TREATMENT.get()).recipe().isEmpty(), "Invalid result selected");
        var valid = changed.copy();
        changed.set(DataComponents.MAX_STACK_SIZE, 4);
        h.runAtTickTime(5, () -> {
            var result = observe(h, changed, water());
            h.assertTrue(result.is(Items.DIAMOND) && result.getMaxStackSize() == 4
                    && !result.has(ModDataComponents.THERMAL_MARKER.get()), "Invalid result committed");
            var tool = observe(h, valid, water());
            h.assertTrue(tool.is(Items.IRON_PICKAXE) && ItemStack.validateComponents(tool.getComponents()).isSuccess(),
                    "Legal transformation rejected");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void coldAssemblyClearsTransientState(GameTestHelper h) {
        var station = anvil(h);
        var plain = new ItemStack(Items.PRISMARINE_SHARD);
        station.insert(observe(h, hot(h, plain.copy(), 900), CoolingProfiles.air()), false);
        station.insert(plain.copy(), false);
        var batch = station.getInput();
        h.assertTrue(batch.getCount() == 2 && !batch.has(ModDataComponents.HEAT.get())
                && !batch.has(ModDataComponents.COOLING_TREATMENT.get())
                && ItemStack.isSameItemSameComponents(batch, plain), "Cold batch cannot stack");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void coldAssemblyKeepsPermanentEffectsAndTooltip(GameTestHelper h) {
        var station = anvil(h);
        var cold = new ItemStack(Items.PRISMARINE_SHARD);
        cold.set(ModDataComponents.THERMAL_MARKER.get(), "tempered");
        cold.set(ModDataComponents.BLOCK_REHEATING.get(), true);
        var warm = hot(h, new ItemStack(Items.PRISMARINE_SHARD), 600);
        warm.applyComponents(cold.getComponentsPatch());
        warm.set(ModDataComponents.COOLING_TREATMENT.get(),
                new CoolingTreatmentState("firstworks:water", "firstworks:finished", 700, true));
        h.assertTrue(station.insert(warm, false) && station.insert(cold.copy(), false), "Completed treatment blocked assembly");
        var batch = station.getInput();
        h.assertTrue(!batch.has(ModDataComponents.COOLING_TREATMENT.get())
                && ItemStack.isSameItemSameComponents(batch, cold), "Lost permanent components");
        var lines = new java.util.ArrayList<Component>();
        WorkpieceEvents.tooltip(new ItemTooltipEvent(batch, null, lines, TooltipFlag.NORMAL, Item.TooltipContext.EMPTY));
        h.assertTrue(lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents text
                && text.getKey().equals("heat.firstworks.locked")), "Cold tooltip omitted reheating lock");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void anvilAndInventoryAgreeOnWorkableTime(GameTestHelper h) {
        var station = anvil(h);
        station.insert(hot(h, new ItemStack(Items.COPPER_INGOT), 800), false);
        var hint = (TranslatableContents) station.anvilHint("flatten", true).getContents();
        var tooltip = HeatTooltip.line(station.getInput(), h.getLevel(), TemperatureUnit.CELSIUS);
        var window = (TranslatableContents) tooltip.getSiblings().getFirst().getContents();
        h.assertTrue(window.getArgs()[0].equals(50) && hint.getArgs()[2].equals(50), "Expected 50 workable seconds");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void coldLockedAnvilDoesNotRecommendReheating(GameTestHelper h) {
        var station = anvil(h);
        var ingot = hot(h, new ItemStack(Items.COPPER_INGOT), 438);
        ingot.set(ModDataComponents.BLOCK_REHEATING.get(), true);
        station.insert(ingot, false);
        var hint = (TranslatableContents) station.anvilHint("flatten", true).getContents();
        h.assertTrue(hint.getKey().equals("hint.firstworks.anvil.locked"), "Locked billet prompted reheating");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void overdueTreatmentSurvivesEitherAssemblyOrder(GameTestHelper h) {
        var level = h.getLevel();
        var first = anvil(h);
        var other = POS.east();
        h.setBlock(other, ModBlocks.STONE_ANVIL.get());
        WorkshopBlockEntity second = h.getBlockEntity(other);
        var old = new ItemStack(Items.PRISMARINE_SHARD);
        ItemHeat.setTemperature(old, level, 850, 1200);
        observe(h, old, water());
        h.runAtTickTime(110, () -> {
            var fresh = new ItemStack(Items.PRISMARINE_SHARD);
            ItemHeat.setTemperature(fresh, level, 850, 1200);
            observe(h, fresh, water());
            h.assertTrue(ItemHeat.celsius(old, level) == 20 && ItemHeat.celsius(fresh, level) == 850,
                    "Expected one overdue and one fresh treatment");
            h.assertTrue(first.insert(old.copy(), false) && second.insert(fresh.copy(), false), "First insertion failed");
            var handler = second.getItemHandler(null);
            h.assertTrue(handler.insertItem(0, old, true).isEmpty() && second.getInput().getCount() == 1
                    && ItemHeat.celsius(second.getInput(), level) == 850 && old.getCount() == 1
                    && old.get(ModDataComponents.COOLING_TREATMENT.get()).due(20), "Simulation changed treatment");
            h.assertTrue(first.insert(fresh, false) && second.insert(old, false), "Failed to assemble treated shards");
            for (var station : List.of(first, second)) {
                var batch = station.getInput();
                h.assertTrue(batch.getCount() == 2 && ItemHeat.celsius(batch, level) == 20,
                        "Order of insertion granted heat");
                h.assertTrue(batch.get(ModDataComponents.COOLING_TREATMENT.get()).due(20),
                        "Assembly lost the overdue treatment");
            }
        });
        h.runAtTickTime(112, () -> {
            var batch = first.getInput();
            h.assertTrue(CoolingTreatmentState.blocksReheating(batch)
                    && !batch.has(ModDataComponents.HEAT.get())
                    && !batch.has(ModDataComponents.COOLING_TREATMENT.get())
                    && ItemStack.matches(batch, second.getInput()), "Treatment did not finish equally in both orders");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void castingHeatDoesNotImplyWorkability(GameTestHelper h) {
        var station = anvil(h);
        for (var item : List.of(ModItems.CAST_COPPER_BILLET.get(), ModItems.COPPER_FASTENERS.get(),
                Items.STICK, ModItems.ANNEALED_COPPER_BILLET.get())) {
            var stack = hot(h, new ItemStack(item), 900);
            boolean ready = stack.is(ModItems.ANNEALED_COPPER_BILLET.get());
            String status = ready ? "workable" : stack.is(ModItems.CAST_COPPER_BILLET.get()) ? "annealing" : "hot";
            h.assertTrue(station.canInsert(stack) == ready && ItemHeat.workable(stack, h.getLevel()) == ready
                    && ItemHeat.state(stack, h.getLevel()).equals(status), "Incorrect readiness for " + item);
            var line = HeatTooltip.line(stack, h.getLevel(), TemperatureUnit.CELSIUS);
            var label = (Component) ((TranslatableContents) line.getContents()).getArgs()[1];
            h.assertTrue(((TranslatableContents) label.getContents()).getKey().equals("heat.firstworks.status." + status)
                    && line.getSiblings().size() == (ready ? 1 : 0), "Incorrect heat label or countdown for " + item);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void jadeUsesSelectedCatalystThreshold(GameTestHelper h) {
        var station = anvil(h);
        var copper = hot(h, new ItemStack(Items.COPPER_INGOT), 700);
        h.assertTrue(ItemHeat.workable(copper, h.getLevel()) && station.insert(copper, false)
                && station.insert(new ItemStack(Items.NETHER_STAR), false), "Expected a workable generic preview");
        h.assertTrue(station.activeRecipe().orElseThrow().value().forge().orElseThrow().minimumTemperature() == 900
                && ((TranslatableContents) station.anvilHint("draw", true).getContents()).getKey()
                .equals("hint.firstworks.anvil.reheat"), "Expected the catalyst recipe to require reheating");
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var accessor = (BlockAccessor) Proxy.newProxyInstance(BlockAccessor.class.getClassLoader(),
                new Class<?>[]{BlockAccessor.class}, (proxy, method, args) ->
                        method.getName().equals("getPlayer") ? player : station);
        var data = new CompoundTag();
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(data.getString("HeatState").equals("warm"), "Jade ignored the 900 degree threshold");
        ItemHeat.setTemperature(station.getInput(), h.getLevel(), 900, 3600);
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(data.getString("HeatState").equals("workable"), "Jade rejected equality at 900 degrees");
        h.succeed();
    }
}
