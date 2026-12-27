package com.nstut.firstworks;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ResinDisplayTest {
    @Test void clocksDescribeTheDisplayedYieldAtTheWorldTickSpeed() throws Exception {
        var lang = JsonParser.parseString(Files.readString(Path.of(
                "src/main/resources/assets/firstworks/lang/en_us.json"))).getAsJsonObject();
        ResinDisplay.Translation text = (key, args) -> String.format(Locale.ROOT, lang.get(key).getAsString(), args);
        assertEquals("~10m 14s", ResinDisplay.estimate(false, 3, text));
        assertEquals("~27m 18s", ResinDisplay.estimate(true, 3, text));
        assertEquals("~13m 39s", ResinDisplay.estimate(true, 6, text));
        assertEquals("~18 s", ResinDisplay.estimate(false, 100, text));
        assertEquals("<1 s", ResinDisplay.estimate(true, 10000, text));
        assertEquals("Paused", ResinDisplay.estimate(true, 0, text));
        for (boolean cup : new boolean[]{false, true}) {
            var labels = new java.util.ArrayList<String>();
            ResinDisplay.draw(cup, 3, text, s -> s.length() * 6, (s, x, y) -> {
                labels.add(s);
                assertEquals(cup ? 125 : 99, x + s.length() * 3);
                assertTrue(x >= 0 && x + s.length() * 6 < 168);
                assertTrue(y >= 28 && y + 9 <= ResinDisplay.HEIGHT);
            }, (x, y, right, bottom, color) -> assertTrue(bottom < 28));
            assertEquals(java.util.List.of(ResinDisplay.estimate(cup, 3, text)), labels);
        }
    }
}
