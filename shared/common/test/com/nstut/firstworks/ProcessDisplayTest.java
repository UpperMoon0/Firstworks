package com.nstut.firstworks;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class ProcessDisplayTest {
    @Test public void everyReferenceProcessHasAStationAndOutput() throws Exception {
        Gson gson = new Gson();
        Set<String> stations = new HashSet<>();
        int count = 0;
        Path folder = Paths.get("../src/main/resources/data/firstworks/recipe");
        try (java.nio.file.DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*.json")) {
            for (Path file : files) {
                try (Reader reader = Files.newBufferedReader(file)) {
                    JsonObject recipe = gson.fromJson(reader, JsonObject.class);
                    String type = recipe.get("type").getAsString();
                    if (!type.startsWith("firstworks:")) continue;
                    String kind = type.substring("firstworks:".length());
                    if (!Arrays.asList(ProcessSpec.TYPES).contains(kind)) continue;
                    ProcessSpec spec = new ProcessSpec(kind, recipe);
                    ProcessDisplay row = new ProcessDisplay(spec, spec.ingredient);
                    stations.add(row.station);
                    assertTrue(row.count > 0 && row.yieldCount > 0);
                    assertFalse(row.output.isEmpty());
                    assertFalse(row.detail.isEmpty());
                    if (row.station.equals("crucible_furnace")) {
                        assertEquals("firstworks:casting_mold", row.extra);
                        assertTrue(row.instruction.contains("1085"));
                    }
                    count++;
                }
            }
        }
        assertEquals(26, count);
        assertEquals(new HashSet<>(Arrays.asList(ProcessDisplay.STATIONS)), stations);
        assertEquals(11, ProcessDisplay.catalysts("barrel").length);
        assertEquals(11, ProcessDisplay.catalysts("loom").length);
    }
}
