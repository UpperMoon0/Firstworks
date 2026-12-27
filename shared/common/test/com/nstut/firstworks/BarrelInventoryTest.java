package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class BarrelInventoryTest {
    @Test public void clayBucketUsesActualOutputAndNeverSkipsPartialOrUnsupportedFluid() {
        slots.process.fillTannin(1000);
        slots.process.brewed = 500;
        slots.process.outputId = BarrelRule.WATER;
        Stack clay = slots.create("firstworks:clay_bucket", 1);
        assertFalse(slots.transferBucket(clay, false, returned::add));
        slots.process.brewed = 1000;
        slots.process.outputId = "example:brine";
        assertFalse(slots.transferBucket(clay, false, returned::add));
        slots.process.outputId = BarrelRule.WATER;
        assertTrue(slots.transferBucket(clay, false, returned::add));
        assertEquals("firstworks:water_clay_bucket", returned.get(0).item);
        assertEquals(0, slots.process.brewed);
        assertEquals(1000, slots.process.tannin);
    }

    @Test public void cancelledBarrelWaitsForCommittedInputChanges() {
        slots.process.cancelled = true;
        assertFalse(slots.process.rain());
        assertFalse(slots.tick(false));
        assertEquals(250, slots.process.transfer(false, false, true, 250, false));
        assertTrue(slots.process.cancelled);
        assertEquals(250, slots.process.transfer(false, false, true, 250, true));
        assertFalse(slots.process.cancelled);
        slots.process.cancelled = true;
        Stack fibre = slots.create("firstworks:plant_fibre", 1);
        assertEquals(1, slots.accept(fibre, 1, true));
        assertTrue(slots.process.cancelled);
        assertEquals(1, slots.accept(fibre, 1, false));
        assertFalse(slots.process.cancelled);
    }

    @Test public void appearanceChangesInvalidateCachedDisplayEvenWithTheSameId() {
        StationView before = new BarrelView(WorkshopCraft.RAW, "firstworks:tree_bark", 1000, false, "e", "oak");
        StationView after = StationView.restore("barrel", WorkshopCraft.RAW, 1000, 4000, 0, 0, 0,
                "firstworks:tree_bark", "e", "birch");
        assertFalse(before.same(after));
        assertEquals("birch", after.appearance(true));
        assertEquals("e", after.appearance(false));
        assertFalse(after.same(new BarrelView(WorkshopCraft.RAW, "firstworks:tree_bark", 1000, false, "a", "birch")));
        assertEquals("", StationView.EMPTY.appearance(true));
    }

    @Test public void openBarrelShowsBothTanksAndBothItemsAtTheirSurface() {
        assertSame(StationView.EMPTY, BarrelView.snapshot(slots, false));
        slots.input = slots.create("example:input", 1);
        StationView dry = BarrelView.snapshot(slots, false);
        assertEquals(.5F, dry.pose(0).x, 0);
        assertEquals(0, dry.parts(0, 0).length);
        slots.process.fill(2000);
        StationView.Part half = BarrelView.snapshot(slots, false).parts(0, 0)[0];
        assertEquals("barrel_water", half.model);
        assertEquals(7.825F / 16, half.y, .0001F);
        slots.process.brewed = 2000;
        slots.output = slots.create("example:output", 1);
        StationView full = BarrelView.snapshot(slots, false);
        assertEquals("barrel_tannin", full.parts(0, 0)[0].model);
        assertEquals(.85F, full.parts(0, 0)[0].y, .0001F);
        assertEquals(.86F, full.pose(0).y, .0001F);
        assertEquals(.37F, full.pose(0).x, .0001F);
        assertEquals(.63F, full.secondaryPose().x, .0001F);
        assertSame(StationView.EMPTY, BarrelView.snapshot(slots, true));
        slots.input.size = 0;
        StationView single = BarrelView.snapshot(slots, false);
        assertEquals("example:output", single.item);
        assertTrue(single.secondary.isEmpty());
        assertEquals(.5F, single.pose(0).x, 0);
    }

    static final class Stack {
        final String item;
        int size;
        final int component;

        Stack(String item, int size, int component) {
            this.item = item;
            this.size = size;
            this.component = component;
        }
    }

    private final List<String> eventPayloads = new ArrayList<>();
    private int rolls;

    @Test public void ironWashingRollsOncePerPieceAndCannotBeRepeated() {
        BarrelRule wash = BarrelRule.find("minecraft:raw_iron");
        if (wash == null) wash = BarrelRule.find("minecraft:iron_ore");
        assertNotNull(wash);
        assertEquals(0.25F, wash.bonusChance, 0);
        assertEquals(250, wash.fluidCost);
        slots.input = slots.create(wash.ingredient, 4);
        assertTrue(slots.process.fill(1000));
        for (int i = 0; i < wash.ticks - 1; i++) slots.tick(true);
        assertEquals(0, rolls);
        slots.tick(true);
        assertEquals(4, rolls);
        assertEquals("firstworks:washed_iron", slots.output.item);
        assertEquals(4, slots.output.size);
        assertEquals("firstworks:raw_ochre", slots.byproduct.item);
        assertEquals(1, slots.byproduct.size);
        assertEquals(0, slots.process.water);
        assertNull(slots.find(slots.output.item));
        assertTrue(slots.collect(false, returned::add));
        assertEquals(2, returned.size());
        assertFalse(slots.collect(false, returned::add));
    }

    @Test public void bonusCapacityLimitsBatchEvenWhenChanceIsLow() {
        BarrelRule rule = new BarrelRule("example:input", 1, 1, BarrelRule.WATER,
                "example:main", 2, 1, true, null, 0, true);
        rule.byproduct = "example:bonus";
        rule.bonusCount = 16;
        rule.bonusChance = .01F;
        slots.process.fill(1000);
        assertEquals(4, slots.process.batches(true, rule, 64, slots.space(rule)));
    }

    private final BarrelInventory<Stack> slots = new BarrelInventory<Stack>(new Stack("", 0, 0)) {
        @Override float roll() { return rolls++ * .25F; }
        @Override boolean event(String action, boolean start, String id, Stack input, Stack result, Stack catalyst) {
            eventPayloads.add(start + "/" + eventFluid + "/" + eventFluidData + "/" + result.component);
            return false;
        }
        Stack wash(Stack stack, int size) { return new Stack(WorkshopCraft.CLEAN, size, stack.component); }
        int count(Stack stack) { return stack.size; }
        int limit(Stack stack) { return 64; }
        String id(Stack stack) { return stack.item; }
        Stack copy(Stack stack, int size) { return new Stack(stack.item, size, stack.component); }
        boolean same(Stack a, Stack b) { return a.item.equals(b.item) && a.component == b.component; }
        Stack create(String item, int size) { return new Stack(item, size, 0); }
        void consume(Stack stack, int amount) { stack.size -= amount; }
    };
    private final List<Stack> returned = new ArrayList<>();

    @Test public void overlayReportsBothEmptyTanksAndStartsTimerBeforeFirstTick() {
        StationReadout view = new StationReadout();
        view.barrel(slots, true);
        assertEquals("jade.firstworks.barrel.waiting", view.lines.get(1)[0]);
        slots.input = slots.create("minecraft:rotten_flesh", 8);
        slots.process.fill(1000);
        view.lines.clear();
        view.barrel(slots, true);
        String[] timer = view.lines.get(view.lines.size() - 1);
        assertEquals("jade.firstworks.barrel.processing", timer[0]);
        assertEquals("5:00", timer[1]);
        assertEquals(0F, StationReadout.progress(timer), 0F);
        slots.process.progress = 6000 - 1180;
        view.lines.clear();
        view.barrel(slots, true);
        assertEquals("59 s", view.lines.get(view.lines.size() - 1)[1]);
    }

    @Test public void overlayReportsTankContentsAndCancellationWithoutChangingState() {
        assertTrue(slots.process.fill(2500));
        slots.process.cancelled = true;
        StationReadout view = new StationReadout();
        view.barrel(slots, true);
        assertArrayEquals(new String[]{"jade.firstworks.barrel.input_tank", "fluid@minecraft:water", "2500", "4000"}, view.lines.get(0));
        assertEquals(0.625f, StationReadout.progress(view.lines.get(0)), 0);
        assertArrayEquals(new String[]{"jade.firstworks.barrel.cancelled"}, view.lines.get(1));
        assertEquals(2, view.lines.size());
        assertEquals(2500, slots.process.water);
        assertTrue(slots.process.cancelled);
    }

    @Test public void jadeLabelsTheSharedBarrelCapacityOnce() {
        StationReadout view = new StationReadout();
        slots.process.fill(300);
        slots.process.brewed = 1000;
        view.barrel(slots, false);
        assertEquals(1, view.lines.stream().filter(line -> StationReadout.storageMeter(line[0])).count());
        assertArrayEquals(new String[]{"jade.firstworks.barrel.fluid_capacity", "1300", "4000"}, view.lines.get(0));
        assertEquals("jade.firstworks.barrel.input_fluid", view.lines.get(1)[0]);
        assertEquals("jade.firstworks.barrel.output_fluid", view.lines.get(2)[0]);
        assertTrue(StationReadout.storageMeter("jade.firstworks.bellows.air_reserve"));
        assertFalse(StationReadout.storageMeter("jade.firstworks.workshop.progress"));
        assertNull(MaterialTips.key("firstworks:ground_ochre"));
        assertNull(MaterialTips.key("firstworks:raw_ochre"));
    }

    @Test public void rejectionDistinguishesDataTypeSpaceAndEmptyStores() {
        assertEquals(BarrelInventory.Use.EMPTY, slots.rejected("", 0, null));
        assertTrue(slots.process.fill(3800));
        assertEquals(BarrelInventory.Use.REFUSED, slots.rejected("", 0, null));
        assertEquals(BarrelInventory.Use.CAPACITY, slots.rejected(BarrelRule.WATER, 250, null));
        assertEquals(BarrelInventory.Use.INCOMPATIBLE, slots.rejected(BarrelRule.WATER, 250, "custom"));
        assertEquals(BarrelInventory.Use.INCOMPATIBLE, slots.rejected(BarrelRule.TANNIN, 250, null));
        Stack bottle = slots.create("minecraft:potion", 1);
        assertEquals(BarrelInventory.Use.CAPACITY, slots.use(bottle, false, false, false, true, false,
                returned::add, () -> { throw new AssertionError(); }));
        assertEquals(1, bottle.size);
        assertTrue(returned.isEmpty());
    }

    @Test public void ordinaryUseCollectsBeforeLoadingMoreFibre() {
        Stack fibre = slots.create("firstworks:plant_fibre", 3);
        slots.output = slots.create("firstworks:retted_fibre", 4);
        assertEquals(BarrelInventory.Use.COLLECT, slots.use(fibre, false, false, false, false, false,
                returned::add, () -> BarrelInventory.Use.IGNORED));
        assertEquals(3, fibre.size);
        assertEquals(0, slots.input.size);
        assertEquals(4, returned.get(0).size);
        assertEquals(BarrelInventory.Use.INSERT, slots.use(fibre, false, false, false, false, false,
                returned::add, () -> BarrelInventory.Use.IGNORED));
        assertEquals(2, fibre.size);
        assertEquals(1, returned.size());
    }

    @Test public void sneakInsertsDualPurposeItemAndOrdinaryUseHonorsRejection() {
        Stack fibre = slots.create("firstworks:plant_fibre", 3);
        assertEquals(BarrelInventory.Use.OPEN, slots.use(fibre, true, true, false, false, false,
                returned::add, () -> { throw new AssertionError(); }));
        assertEquals(BarrelInventory.Use.REFUSED, slots.use(fibre, false, false, false, false, false,
                returned::add, () -> BarrelInventory.Use.REFUSED));
        assertEquals(3, fibre.size);
        assertEquals(BarrelInventory.Use.INSERT, slots.use(fibre, false, true, false, false, false,
                returned::add, () -> { throw new AssertionError(); }));
        assertEquals(2, fibre.size);
    }

    @Test public void fullStackRequiresCompatibleRoomAndHintsUsePerPlayerCooldowns() {
        Stack stack = new Stack("test:hot", 10, 12);
        Stack other = new Stack("test:hot", 54, 13);
        Stack empty = slots.create("", 0);
        assertFalse(PlayerFeedback.fits(slots, stack, i -> other, empty));
        assertTrue(PlayerFeedback.fits(slots, stack, i -> i == 35 ? empty : other, empty));
        assertTrue(PlayerFeedback.fits(slots, stack, i -> other, slots.copy(stack, 54)));
        assertFalse(PlayerFeedback.fits(slots, stack, i -> other, slots.copy(stack, 55)));
        PlayerFeedback cooldown = new PlayerFeedback(40);
        assertTrue(cooldown.due(this, 7));
        assertFalse(cooldown.due(this, 46));
        assertTrue(cooldown.due(other, 46));
        assertTrue(cooldown.due(this, 47));
        assertTrue(cooldown.due(this, 1));
    }

    @Test public void survivalRettingPreservesExcessAndReturnsContainerOnce() {
        Stack bucket = slots.create("minecraft:water_bucket", 1);
        assertTrue(slots.transferBucket(bucket, false, returned::add));
        assertEquals(0, bucket.size);
        assertFalse(slots.transferBucket(bucket, false, returned::add));
        assertEquals("minecraft:bucket", returned.get(0).item);
        Stack fibre = new Stack("firstworks:plant_fibre", 5, 42);
        for (int i = 0; i < 5; i++) assertTrue(slots.insert(fibre, false));
        assertEquals(0, fibre.size);
        for (int i = 0; i < 1200; i++) slots.tick(true);
        assertEquals(750, slots.process.water);
        assertEquals(4, slots.output.size);
        assertEquals("firstworks:retted_fibre", slots.output.item);
        assertTrue(slots.collect(true, returned::add));
        assertEquals(1, returned.get(1).size);
        assertEquals(42, returned.get(1).component);
        assertTrue(slots.collect(false, returned::add));
        assertFalse(slots.collect(false, returned::add));
        assertEquals(3, returned.size());
    }

    @Test public void refusesMixedComponentsAndUnrelatedItems() {
        assertFalse(slots.insert(slots.create("minecraft:stone", 4), false));
        Stack held = new Stack("minecraft:sand", 64, 3);
        assertTrue(slots.insert(held, true));
        assertEquals(64, held.size);
        assertFalse(slots.insert(new Stack("minecraft:sand", 1, 2), false));
        assertFalse(slots.insert(slots.create("firstworks:raw_hide", 1), false));
        for (int i = 1; i < 64; i++) assertTrue(slots.insert(held, false));
        assertFalse(slots.insert(held, false));
        assertEquals(1, held.size);
        assertEquals(64, slots.input.size);
    }

    @Test public void rainClampsAndFailedBucketTransfersDoNotConsume() {
        slots.process.fill(3950);
        assertTrue(slots.process.rain());
        assertFalse(slots.process.rain());
        assertEquals(4000, slots.process.water);
        Stack water = slots.create("minecraft:water_bucket", 1);
        assertFalse(slots.transferBucket(water, false, returned::add));
        assertEquals(1, water.size);
        Stack bucket = slots.create("minecraft:bucket", 5);
        for (int i = 0; i < 4; i++) assertTrue(slots.transferBucket(bucket, false, returned::add));
        assertFalse(slots.transferBucket(bucket, false, returned::add));
        assertEquals(1, bucket.size);
        assertEquals(4, returned.size());
        assertEquals(0, slots.process.water);
    }

    @Test public void clayTransfersNeverReturnMetalBuckets() {
        Stack full = slots.create("firstworks:water_clay_bucket", 1);
        assertTrue(slots.transferBucket(full, false, returned::add));
        assertEquals(1000, slots.process.water);
        assertEquals("firstworks:clay_bucket", returned.get(0).item);
        assertTrue(slots.transferBucket(returned.get(0), false, returned::add));
        assertEquals("firstworks:water_clay_bucket", returned.get(1).item);
        assertEquals(0, slots.process.water);
        assertEquals(0, returned.get(0).size);
        assertEquals(0, full.size);
    }

    @Test public void uncollectedOutputBlocksFurtherConsumption() {
        slots.input = slots.create("minecraft:rotten_flesh", 16);
        slots.process.fill(1000);
        for (int i = 0; i < 6000; i++) slots.tick(true);
        slots.process.fill(1000);
        for (int i = 0; i < 6000; i++) slots.tick(true);
        assertEquals(8, slots.input.size);
        assertEquals(1000, slots.process.water);
        assertEquals(1, slots.output.size);
    }

    @Test public void barrelEventsCaptureInputMetadataAndColoredResultEvenAfterFullDrain() {
        slots.input = new Stack(WorkshopCraft.RAW, 2, 14);
        assertTrue(slots.process.fill(500));
        slots.process.inputData = "custom";
        for (int i = 0; i < 600; i++) slots.tick(true);
        assertNull(slots.process.inputData);
        assertNull(slots.eventFluidData);
        assertEquals(java.util.Arrays.asList("true/minecraft:water/custom/14", "false/minecraft:water/custom/14"), eventPayloads);
    }

    @Test public void washingRetainsFleeceColorAndLimitsBatchesByWater() {
        Stack red = new Stack(WorkshopCraft.RAW, 3, 14);
        assertTrue(slots.process.fill(500));
        for (int i = 0; i < 3; i++) assertTrue(slots.insert(red, false));
        assertFalse(slots.insert(new Stack(WorkshopCraft.RAW, 1, 11), false));
        for (int i = 0; i < 599; i++) slots.tick(true);
        assertEquals(0, slots.output.size);
        slots.tick(true);
        assertEquals(WorkshopCraft.CLEAN, slots.output.item);
        assertEquals(2, slots.output.size);
        assertEquals(14, slots.output.component);
        assertEquals(1, slots.input.size);
        assertEquals(0, slots.process.water);
    }

    @Test public void brewedTanninDrainsBeforeWaterAndMustBeReturnedAsInput() {
        assertTrue(slots.process.fill(4000));
        Stack bark = new Stack("firstworks:tree_bark", 8, 1);
        while (bark.size > 0) assertTrue(slots.insert(bark, false));
        for (int i = 0; i < 5999; i++) slots.tick(true);
        assertEquals(0, slots.process.brewed);
        slots.tick(true);
        assertEquals(2000, slots.process.brewed);
        assertEquals(2000, slots.process.water);
        assertEquals(0, slots.process.freeSpace());
        assertFalse(slots.process.fill(1));
        Stack hides = slots.create("firstworks:scraped_hide", 4);
        while (hides.size > 0) assertTrue(slots.insert(hides, false));
        slots.tick(true);
        assertEquals(0, slots.process.progress);
        assertTrue(slots.transferBucket(slots.create("firstworks:clay_bucket", 1), false, returned::add));
        assertEquals("firstworks:tannin_clay_bucket", returned.get(0).item);
        assertFalse(slots.transferBucket(returned.get(0), false, returned::add));
        assertEquals(1, returned.get(0).size);
        Stack buckets = slots.create("minecraft:bucket", 3);
        for (int i = 0; i < 3; i++) assertTrue(slots.transferBucket(buckets, false, returned::add));
        assertEquals("firstworks:tannin_solution_bucket", returned.get(1).item);
        assertEquals("minecraft:water_bucket", returned.get(2).item);
        assertTrue(slots.transferBucket(returned.get(0), false, returned::add));
        assertEquals("firstworks:clay_bucket", returned.get(4).item);
        assertFalse(slots.process.rain());
        for (int i = 0; i < 11999; i++) slots.tick(true);
        assertEquals(0, slots.output.size);
        slots.tick(true);
        assertEquals("firstworks:tannin_soaked_hide", slots.output.item);
        assertEquals(4, slots.output.size);
        assertEquals(0, slots.process.tannin);
        assertEquals(4000, slots.process.freeSpace());
    }

    @Test public void heavyLeatherUsesTwoLeatherAndHalfABucket() {
        assertTrue(slots.process.fillTannin(1000));
        Stack leather = slots.create("firstworks:ochred_leather", 5);
        while (leather.size > 0) assertTrue(slots.insert(leather, false));
        for (int i = 0; i < 12000; i++) slots.tick(true);
        assertEquals(1, slots.input.size);
        assertEquals(2, slots.output.size);
        assertEquals("firstworks:heavy_leather", slots.output.item);
        assertEquals(0, slots.process.tannin);
    }

    @Test public void restoreClampsCombinedVolumeAndRejectsMixedInputs() {
        slots.process.restore(1500, 0);
        slots.process.restoreTannin(4000, Integer.MAX_VALUE);
        assertEquals(0, slots.process.tannin);
        assertEquals(2500, slots.process.brewed);
        assertEquals(0, slots.process.freeSpace());
    }

    @Test public void lidChangesResetProcessingWithoutDestroyingContents() {
        slots.input = slots.create("minecraft:sand", 2);
        slots.process.fill(1000);
        slots.process.progress = 99;
        slots.process.activeRecipe = "pack:open";
        slots.process.cancelled = true;
        slots.lidChanged();
        assertFalse(slots.process.cancelled);
        assertEquals("", slots.process.activeRecipe);
        assertEquals(0, slots.process.progress);
        assertEquals(1000, slots.process.water);
        assertEquals(2, slots.count(slots.input));
    }

    @Test public void barrelWallsAndLidLeaveARecessAndRaisedHandle() {
        assertTrue(contains(BarrelShape.OPEN, 8, 1, 8));
        assertTrue(contains(BarrelShape.OPEN, 2, 13, 8));
        assertFalse(contains(BarrelShape.OPEN, 8, 13, 8));
        assertFalse(contains(BarrelShape.OPEN, 8, 14, 8));
        assertTrue(contains(BarrelShape.LID, 8, 14, 8));
        assertTrue(contains(BarrelShape.LID, 8, 17, 8));
        assertFalse(contains(BarrelShape.LID, 4, 17, 8));
        assertFalse(contains(BarrelShape.LID, 8, 18, 8));
    }

    private boolean contains(int[][] shape, int x, int y, int z) {
        for (int[] b : shape) {
            if (x >= b[0] && y >= b[1] && z >= b[2] && x < b[3] && y < b[4] && z < b[5]) return true;
        }
        return false;
    }
}
