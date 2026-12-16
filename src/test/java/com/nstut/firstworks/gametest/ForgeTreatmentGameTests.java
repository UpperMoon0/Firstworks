package com.nstut.firstworks.gametest;

import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.content.workshop.*;
import com.nstut.firstworks.registry.ModBlocks;
import com.nstut.firstworks.registry.ModItems;
import com.nstut.firstworks.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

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
}
