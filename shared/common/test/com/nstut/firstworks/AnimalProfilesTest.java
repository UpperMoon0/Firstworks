package com.nstut.firstworks;

import java.io.StringReader;
import org.junit.Test;
import static org.junit.Assert.*;

public class AnimalProfilesTest {
    @Test public void badProfileDoesNotReplaceValidEntryAndReloadClearsRemovedProfiles() {
        AnimalProfiles profiles = new AnimalProfiles();
        profiles.read("cow", () -> new StringReader("{\"entity\":\"cow\",\"hide\":{\"min\":0,\"max\":0}}"));
        profiles.read("broken", () -> new StringReader("{\"entity\":\"cow\",\"hide\":{\"min\":5,\"max\":2}}"));
        AnimalProfiles.Profile cow = profiles.get("minecraft:cow");
        assertNull(cow.bones);
        assertEquals(0, cow.hide.roll(bound -> bound - 1, 0));
        assertNull(new AnimalProfiles().get("minecraft:cow").hide);
    }

    @Test public void bonusIsIndependentAndBoundsAreInclusive() {
        AnimalProfiles profiles = new AnimalProfiles();
        profiles.read("pig", () -> new StringReader("{\"entity\":\"farm:pig\","
                + "\"hide\":{\"min\":2,\"max\":4,\"looting_bonus\":3},\"bones\":{\"min\":1,\"max\":1}}"));
        AnimalProfiles.Profile pig = profiles.get("farm:pig");
        assertEquals(2, pig.hide.roll(bound -> 0, 5));
        assertEquals(19, pig.hide.roll(bound -> bound - 1, 5));
        assertEquals(6, pig.bones.roll(bound -> bound - 1, 5));
        assertEquals(1, pig.bones.roll(bound -> bound - 1, -1));
    }
}
