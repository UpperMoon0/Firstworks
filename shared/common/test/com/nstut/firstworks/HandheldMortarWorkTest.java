package com.nstut.firstworks;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.nstut.firstworks.HandheldMortarWork.USE_TICKS;

public class HandheldMortarWorkTest {
    static final class Stack { final String id; int count; String component=""; Stack(String id,int count) { this.id=id; this.count=count; } }
    static final class Player { Object level=new Object(); Stack main=new Stack("mortar",1), off=new Stack("bone",3); }
    static final class Fixture extends HandheldMortarWork<Object,Player,Stack> {
        Player player=new Player(); long tick; int starts, finishes, result; boolean cancel, valid=true, mutate;
        ManualRecipe recipe=recipe();
        static ManualRecipe recipe() {
            ManualRecipe r=new ManualRecipe("mortar_and_pestle","bone",2,"meal",4,2,3);
            r.recipeId="test"; r.mortarStages=new int[]{1,-2,1,-1}; return r;
        }
        @Override Object level(Player p) { return p.level; }
        @Override Stack main(Player p) { return p.main; }
        @Override Stack off(Player p) { return p.off; }
        @Override boolean eligible(Player p) { return valid; }
        @Override boolean same(Stack a,Stack b) { return a.id.equals(b.id) && a.component.equals(b.component); }
        @Override Stack snapshot(Stack s,int n) { Stack c=new Stack(s.id,n); c.component=s.component; return c; }
        @Override int count(Stack s) { return s.count; }
        @Override ManualRecipe recipe(Object level,Stack input) { return input.id.equals("bone") && input.count>=2 ? recipe : null; }
        @Override boolean event(Player p,ManualRecipe r,Stack input,boolean before) {
            if (before) { starts++; if (mutate) p.off=new Stack("bone",3); return cancel; }
            finishes++; return false;
        }
        @Override void transfer(Player p,Stack input,ManualRecipe r) { input.count-=r.required; result+=r.yieldCount; }
        @Override long time(Object level) { return tick; }
        @Override void hint(Player p,String key,Object... args) {}
        @Override void cue(Player p,boolean crush,boolean finished) {}
        void begin() { assertTrue(begin(player)); }
        void tap() { tick+=4; release(player,player.main,USE_TICKS-2); }
        boolean grind() { tick++; return tick(player,player.main,USE_TICKS-7); }
    }
    @Test public void personalTimingIsPlayerSpecificAndBounded() {
        Object a = new Object(), b = new Object();
        Handwork.prefer(a, 18);
        assertEquals(10, Handwork.tapTicks(a, 6, 4, 10));
        assertEquals(6, Handwork.tapTicks(b, 6, 4, 10));
        Handwork.prefer(a, 1);
        assertEquals(4, Handwork.tapTicks(a, 6, 4, 10));
        Handwork.prefer(a, 0);
        assertEquals(6, Handwork.tapTicks(a, 6, 4, 10));
        assertEquals("[|||||.....]", Handwork.bar(2, 4));
    }

    @Test public void mixedStagesResumeAndConsumeOnlyAtCompletion() {
        Fixture f=new Fixture(); f.begin(); assertFalse(f.grind()); assertEquals(0,f.starts);
        f.tap(); assertEquals(1,f.starts); assertEquals(3,f.player.off.count);
        f.begin(); assertFalse(f.grind()); f.tap(); assertEquals(0,f.result);
        f.begin(); assertTrue(f.grind()); f.begin(); f.tap(); f.begin(); assertTrue(f.grind());
        assertEquals(1,f.starts); assertEquals(1,f.finishes); assertEquals(4,f.result); assertEquals(1,f.player.off.count);
    }
    @Test public void cancelLatchesUntilHandsChangeAndCallbackMutationCannotConsume() {
        Fixture f=new Fixture(); f.cancel=true; f.begin(); f.tap(); assertFalse(f.begin(f.player));
        assertEquals(1,f.starts); assertEquals(0,f.result); assertEquals(3,f.player.off.count);
        f.player.off=new Stack("bone",3); f.cancel=false; f.mutate=true; f.begin(); f.tap();
        assertEquals(2,f.starts); assertEquals(0,f.result); assertEquals(3,f.player.off.count);
        f.mutate=false; f.begin(); f.tap(); assertEquals(3,f.starts);
    }
    @Test public void handIdentityCountDataAndRecipeReplacementInvalidate() {
        Fixture f=new Fixture(); f.begin(); f.tap();
        f.player.off=new Stack("bone",3); f.validate(f.player); f.begin(); f.tap(); assertEquals(2,f.starts);
        f.player.off.count=2; f.validate(f.player); f.begin(); f.tap(); assertEquals(3,f.starts);
        f.player.off.component="diff"; f.begin(); f.tap(); assertEquals(4,f.starts);
        f.recipe=Fixture.recipe(); f.begin(); f.tap(); assertEquals(5,f.starts);
        f.player.level=new Object(); f.begin(); f.tap(); assertEquals(6,f.starts);
    }
    @Test public void crushRateLimitedAndInvalidHoldDoesNotPound() {
        Fixture f=new Fixture(); f.recipe.mortarStages=new int[]{2}; f.begin();
        f.release(f.player,f.player.main,USE_TICKS-7); assertEquals(0,f.starts);
        f.tap(); f.release(f.player,f.player.main,USE_TICKS-2); assertEquals(0,f.result);
        f.tick++; f.release(f.player,f.player.main,USE_TICKS-2); assertEquals(0,f.result);
        f.tap(); assertEquals(4,f.result);
    }
    @Test public void serverThresholdSampledAtGestureStart() {
        PortSettings original=PortSettings.active;
        try {
            Fixture f=new Fixture(); f.recipe.mortarStages=new int[]{1};
            java.util.Properties values=new java.util.Properties();
            values.setProperty("mortarTapTicks","6");
            PortSettings.active=new PortSettings(values);
            f.begin(); f.release(f.player,f.player.main,USE_TICKS-7); assertEquals(0,f.result);
            values.setProperty("mortarTapTicks","10");
            PortSettings.active=new PortSettings(values);
            f.begin();
            // A reload halfway through the gesture cannot turn a tap into a grind.
            PortSettings.active=new PortSettings(new java.util.Properties());
            f.release(f.player,f.player.main,USE_TICKS-10);
            assertEquals(4,f.result);
            Fixture grind=new Fixture(); grind.recipe.mortarStages=new int[]{-1};
            PortSettings.active=new PortSettings(values);
            grind.begin();
            // Vanilla calls tick before decrementing the remaining duration.
            int remaining = USE_TICKS;
            for (int i = 0; i < 10; i++) {
                grind.tick++;
                assertFalse(grind.tick(grind.player, grind.player.main, remaining--));
            }
            assertEquals(0,grind.result);
            grind.tick++;
            assertTrue(grind.tick(grind.player, grind.player.main, remaining));
            assertEquals(4,grind.result);
        } finally { PortSettings.active=original; }
    }
}
