package com.nstut.firstworks;

import org.junit.Test;
import static org.junit.Assert.*;

public class LoomTextureTest {
    @Test public void fabricRevealsAnAspectCorrectCropWithoutMovingTheLowerEdge() {
        for (int pass = 1; pass <= 4; pass++) {
            LoomView view = new LoomView(pass, 4, 12, 0, "firstworks:cloth");
            StationView.Part cloth = view.parts(0, 0)[1];
            float bottom = LoomView.textureV(cloth, .999F);
            float top = LoomView.textureV(cloth, .001F);
            assertEquals(.5F + 2.375F / 8.5F, bottom, .00001F);
            assertEquals(cloth.scaleY * 4.75F / 8.5F, bottom - top, .00001F);
            assertEquals(6.75F / 16, cloth.y - 2.375F / 16 * cloth.scaleY, .00001F);
            assertEquals(0, LoomView.textureU(cloth, .001F, false), 0);
            assertEquals(1, LoomView.textureU(cloth, .999F, false), 0);
        }
    }

    @Test public void looseThreadUsesPhysicalWidthAndKeepsTheEndCaps() {
        LoomView view = new LoomView(0, 4, 12, 2048 << 3, "firstworks:cloth");
        StationView.Part thread = view.parts(0, 0)[1];
        assertEquals("loose_weft", thread.model);
        assertEquals(.4F, LoomView.textureU(thread, 0, false), .00001F);
        assertEquals(.6F, LoomView.textureU(thread, 1, false), .00001F);
        assertEquals(.49F, LoomView.textureU(thread, .49F, true), 0);
        assertEquals(.51F, LoomView.textureV(thread, .51F), 0);
        assertEquals(.25F, LoomView.textureU(null, .25F, false), 0);
    }

    @Test public void shuttleUsesFrameWoodWhenThereIsNoFabricRecipe() {
        LoomView view = new LoomView(0, 1, 0, 0, "");
        StationView.Part[] parts = view.render(0, 0, true);
        assertEquals(3, parts.length);
        for (StationView.Part part : parts) assertTrue(LoomView.usesWood(part, true));
        assertFalse(LoomView.usesWood(parts[2], false));
        assertTrue(parts[2].highlighted);
    }
}
