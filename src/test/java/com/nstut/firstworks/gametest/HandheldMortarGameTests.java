package com.nstut.firstworks.gametest;

import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.FirstworksConfig;
import com.nstut.firstworks.content.mortar.HandheldMortarItem;
import com.nstut.firstworks.registry.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Firstworks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HandheldMortarGameTests {
    private static Player player(GameTestHelper h, ItemStack input) {
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MORTAR_AND_PESTLE.get()));
        p.setItemInHand(InteractionHand.OFF_HAND, input);
        return p;
    }
    private static HandheldMortarItem mortar(Player p) {
        return (HandheldMortarItem)p.getMainHandItem().getItem();
    }
    private static void start(Player p) {
        mortar(p).use(p.level(), p, InteractionHand.MAIN_HAND);
    }
    private static void tick(Player p, int held) {
        var stack = p.getMainHandItem();
        mortar(p).onUseTick(p.level(), p, stack, mortar(p).getUseDuration(stack, p) - held + 1);
    }
    private static void release(Player p, int held) {
        var stack = p.getMainHandItem();
        mortar(p).releaseUsing(stack, p.level(), p, mortar(p).getUseDuration(stack, p) - held);
        p.stopUsingItem();
    }
    private static void check(GameTestHelper h, boolean condition, String message) {
        if (!condition) h.fail(message);
    }

    @GameTest(template = "empty", timeoutTicks = 25)
    public static void tapHoldPauseAndComplete(GameTestHelper h) {
        var p = player(h, new ItemStack(Items.AMETHYST_SHARD, 2));
        start(p);
        tick(p, 8);
        release(p, 8);
        check(h, p.getPersistentData().getInt("starts") == 0, "Long hold counted as crush");
        start(p);
        release(p, 1);
        check(h, p.getOffhandItem().getCount() == 2, "Consumed before final stage");
        check(h, p.getPersistentData().getInt("starts") == 1, "Starting hook not fired");
        h.runAtTickTime(2, () -> {
            start(p); release(p, 2);
            check(h, p.getOffhandItem().getCount() == 2, "Tap advanced held grind");
        });
        h.runAtTickTime(4, () -> { start(p); tick(p, 7); release(p, 7); });
        h.runAtTickTime(10, () -> {
            check(h, p.getOffhandItem().getCount() == 2, "Paused grind advanced without use");
            start(p); tick(p, 7);
        });
        h.runAtTickTime(11, () -> {
            tick(p, 8);
            check(h, p.getOffhandItem().getCount() == 1, "Expected exactly one consumed ingredient");
            check(h, p.getInventory().contains(new ItemStack(Items.DIAMOND)), "Output missing");
            check(h, p.getPersistentData().getInt("completions") == 1, "Completion hook not fired exactly once");
            check(h, !p.isUsingItem(), "Completed gesture did not stop");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void changingOffhandCannotCarryProgress(GameTestHelper h) {
        var p = player(h, new ItemStack(Items.AMETHYST_SHARD));
        start(p); release(p, 1);
        h.runAtTickTime(2, () -> {
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.AMETHYST_SHARD));
            start(p);
            tick(p, 10); release(p, 10);
        });
        h.runAtTickTime(4, () -> {
            check(h, p.getOffhandItem().is(Items.AMETHYST_SHARD), "Replacement input consumed");
            check(h, !p.getInventory().contains(new ItemStack(Items.DIAMOND)), "Transferred progress to replacement input");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 15)
    public static void largerOverlappingBatchWinsAndTapCannotGrind(GameTestHelper h) {
        var p = player(h, new ItemStack(Items.EMERALD, 4));
        start(p); release(p, 2);
        check(h, p.getOffhandItem().getCount() == 4, "Tap selected the wrong overlapping recipe");
        h.runAtTickTime(4, () -> {
            start(p); tick(p, 7);
            check(h, p.getOffhandItem().getCount() == 1, "Largest recipe consumed wrong batch");
            check(h, p.getInventory().contains(new ItemStack(Items.BOOK)), "Largest recipe output missing");
            check(h, !p.getInventory().contains(new ItemStack(Items.PAPER)), "Smaller recipe output produced");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 15)
    public static void handheldStartingCancellationPreservesInput(GameTestHelper h) {
        var p = player(h, new ItemStack(Items.PRISMARINE_SHARD));
        start(p);
        tick(p, 7);
        check(h, !p.isUsingItem(), "Cancelled handheld processing did not stop");
        check(h, p.getPersistentData().getInt("starts") == 1, "Starting callback not fired");
        start(p);
        check(h, p.getOffhandItem().is(Items.PRISMARINE_SHARD), "Cancelled batch consumed");
        check(h, p.getPersistentData().getInt("completions") == 0, "Cancelled batch completed");
        h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 15)
    public static void configurableThresholdIsSampledPerGesture(GameTestHelper h) {
        int original = FirstworksConfig.MORTAR_TAP_TICKS.get();
        try {
            FirstworksConfig.MORTAR_TAP_TICKS.set(6);
            var p = player(h, new ItemStack(Items.EMERALD));
            start(p); release(p, 7);
            check(h, p.getOffhandItem().is(Items.EMERALD), "Seven ticks were a default tap");
            FirstworksConfig.MORTAR_TAP_TICKS.set(10);
            start(p);
            FirstworksConfig.MORTAR_TAP_TICKS.set(6);
            release(p, 10);
            check(h, p.getOffhandItem().isEmpty(), "Configured tap was reinterpreted mid-gesture");
            var grind = player(h, new ItemStack(Items.EMERALD, 3));
            FirstworksConfig.MORTAR_TAP_TICKS.set(10);
            start(grind); tick(grind, 10);
            check(h, grind.getOffhandItem().getCount() == 3, "Grinding advanced at the tap boundary");
            tick(grind, 11);
            check(h, grind.getOffhandItem().isEmpty(), "Grinding did not begin beyond configured boundary");
            h.succeed();
        } finally { FirstworksConfig.MORTAR_TAP_TICKS.set(original); }
    }
    @GameTest(template = "empty")
    public static void personalTimingRespectsServerLimits(GameTestHelper h) {
        int original = FirstworksConfig.MORTAR_TAP_MAX.get();
        try {
            var p = player(h, new ItemStack(Items.EMERALD));
            FirstworksConfig.MORTAR_TAP_MAX.set(9);
            com.nstut.firstworks.Handwork.prefer(p, 15);
            start(p); release(p, 10);
            check(h, !p.getOffhandItem().isEmpty(), "Preference exceeded server maximum");
            start(p); release(p, 9);
            check(h, p.getOffhandItem().isEmpty(), "Allowed personal tap was ignored");
            h.succeed();
        } finally {
            FirstworksConfig.MORTAR_TAP_MAX.set(original);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 15)
    public static void vanillaReleaseItemRoutesToHandheldStrike(GameTestHelper h) {
        var p = player(h, new ItemStack(Items.EMERALD));
        start(p);
        check(h, p.isUsingItem(), "Native item-use lifecycle was not started");
        // Vanilla calls Item#releaseUsing before clearing the active stack/hand.
        p.releaseUsingItem();
        check(h, !p.isUsingItem(), "Vanilla release did not clear activation");
        check(h, p.getOffhandItem().isEmpty() && p.getInventory().contains(new ItemStack(Items.PAPER)),
                "Native release did not complete the crush-only recipe");
        h.succeed();
    }
}
