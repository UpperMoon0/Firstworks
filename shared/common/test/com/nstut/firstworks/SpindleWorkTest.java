package com.nstut.firstworks;

import org.junit.Test;
import static org.junit.Assert.*;

public class SpindleWorkTest implements SpindleWork<Void, Void, Integer> {
    private final ManualRecipe recipe = new ManualRecipe("hand_spindle", "test:fibre", 2, "test:yarn", 3, 0, 16);
    private final StringBuilder calls = new StringBuilder();
    private boolean cancel;

    public ManualRecipe spinning(Void level, Integer input) { return input < recipe.required ? null : recipe; }
    public Integer snapshot(Integer input, int count) { return count; }
    public boolean event(Void player, ManualRecipe match, Integer input, boolean before) {
        assertSame(recipe, match);
        assertEquals(2, input.intValue());
        calls.append(before ? "begin " : "end ");
        return cancel;
    }
    public void feedback(Void level, Void player, boolean finished) { calls.append(finished ? "finish " : "pulse "); }
    public void transfer(Void level, Void player, Integer input, ManualRecipe match, boolean survival) {
        calls.append(survival ? "consume " : "creative ");
    }
    public void wear(Void player, Integer tool) { calls.append("wear"); }

    private boolean copper;
    @Override public float durationScale() { return copper ? 0.75F : 1F; }

    @Test public void copperSpinsInThreeQuartersOfTheRecipeDuration() {
        copper = true;
        assertTrue(begin(null, null, 2));
        assertFalse(advance(null, null, 1, 2, USE_TICKS - 11, true));
        assertTrue(advance(null, null, 1, 2, USE_TICKS - 12, true));
        assertEquals("begin consume finish end wear", calls.toString());
    }

    @Test public void feedbackAndWearFollowElapsedTicks() {
        assertTrue(begin(null, null, 2));
        for (int elapsed = 0; elapsed < 16; elapsed++) {
            assertFalse(advance(null, null, 1, 3, USE_TICKS - elapsed, true));
            assertEquals(elapsed < 8 ? "begin " : "begin pulse ", calls.toString());
        }
        assertTrue(advance(null, null, 1, 3, USE_TICKS - 16, true));
        assertEquals("begin pulse pulse consume finish end wear", calls.toString());
    }

    @Test public void invalidInputAndCancellationNeverGiveOutput() {
        assertFalse(begin(null, null, 1));
        cancel = true;
        assertFalse(begin(null, null, 2));
        assertTrue(advance(null, null, 1, 1, USE_TICKS - 16, true));
        assertEquals("begin ", calls.toString());
    }

    @Test public void creativeFinishesWithoutWear() {
        assertTrue(advance(null, null, 1, 2, USE_TICKS - 16, false));
        assertEquals("pulse creative finish end ", calls.toString());
    }
}
