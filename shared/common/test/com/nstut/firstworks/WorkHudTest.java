package com.nstut.firstworks;

import java.io.StringReader;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class WorkHudTest {
    @Test public void toolTypesHaveIndependentStatsAndRejectBadPacks() {
        String spindle = "{\"id\":\"ash_spindle\",\"kind\":\"spindle\",\"durability\":200,\"duration_scale\":0.5}";
        String tongs = "{\"id\":\"brass_tongs\",\"kind\":\"tongs\",\"durability\":300}";
        String hammer = "{\"id\":\"steel_hammer\",\"kind\":\"hammer\",\"durability\":500}";
        Map<String,ToolTypes.Tool> tools = ToolTypes.parse(new StringReader("[" + spindle + "," + tongs + "," + hammer + "]"));
        assertEquals(3, tools.size());
        assertEquals(.5F, tools.get("firstworks:ash_spindle").scale, 0F);
        assertEquals(300, tools.get("firstworks:brass_tongs").durability);
        assertEquals("hammer", tools.get("firstworks:steel_hammer").kind);
        for (String bad : Arrays.asList(spindle + "," + spindle, spindle.replace("0.5", "0"),
                spindle.replace("spindle", "tongs"), spindle.replace("200", "2.5"), tongs.replace("300", "-1"),
                hammer.replace("steel_hammer", "../bad"), hammer.replace("hammer", "axe"))) {
            try {
                ToolTypes.parse(new StringReader("[" + bad + "]"));
                fail("Accepted invalid tool " + bad);
            } catch (IllegalArgumentException | ArithmeticException expected) {}
        }
    }

    @Test public void viewUpdatesOnlyOnChangeRefreshOrClear() {
        WorkHud.Feed<String> feed = new WorkHud.Feed<>();
        WorkHud<String> a = new WorkHud<>("bone", "meal", "crush", 1, 2);
        assertSame(a, feed.update(a, 0, "", String::equals));
        assertNull(feed.update(a, 3, "", String::equals));
        assertSame(a, feed.update(a, 12, "", String::equals));
        assertEquals("done", feed.finish(13).action);
        assertNull(feed.update(a, 18, "", String::equals));
        assertEquals("", feed.update(null, 21, "", String::equals).action);
        assertNull(feed.update(null, 22, "", String::equals));
    }

    @Test public void visualHintsHideRedundantCountersAndShowRemappedControls() {
        List<String> labels = new ArrayList<>();
        WorkHud.Canvas<String> canvas = new WorkHud.Canvas<String>() {
            public void fill(int x, int y, int r, int b, int color) { assertTrue(r > x && b > y); }
            public void icon(String item, int x, int y) { labels.add(item); }
            public int width(String text) { return text.length() * 6; }
            public void text(String text, int x, int y, int color) { labels.add(text); }
            public String translate(String key) { return key.substring(key.lastIndexOf('.') + 1); }
        };
        new WorkHud<>("emerald", "book", "grind", 0, 1).draw(canvas, 320, 240, "Mouse", true, false);
        assertEquals(Arrays.asList("emerald", "book", "grind"), labels);
        labels.clear();
        new WorkHud<>("bone", "meal", "crush", 1, 2, 0, 2).draw(canvas, 320, 240, "R", false, false);
        assertEquals(Arrays.asList("bone", "meal", "crush [R]  1/2"), labels);
    }
}
