package com.nstut.firstworks;

import java.io.StringReader;
import org.junit.Test;
import static org.junit.Assert.*;

public class CoolingProfilesTest {
    @Test public void physicalResourceNamesMatchTheRecipeMediumId() {
        CoolingProfiles profiles = new CoolingProfiles();
        profiles.read("pack:firstworks/cooling_profiles/custom/brine.json",
                () -> new StringReader("{'medium':'pack:coolants','multiplier':12}"));
        assertEquals("pack:custom/brine", profiles.fluid(false, true, "pack:coolants"::equals).id);
        assertEquals("firstworks:water", CoolingProfiles.profileId("water.json"));
        assertEquals("firstworks:water", CoolingProfiles.profileId("firstworks:water"));
        assertEquals("firstworks:water", CoolingProfiles.profileId("firstworks:firstworks/cooling_profiles/water.json"));
    }

    @Test public void highestPriorityThenNameWinsAndLavaCannotQuench() {
        CoolingProfiles profiles = new CoolingProfiles();
        profiles.read("a", () -> new StringReader("{\"medium\":\"test:oil\",\"multiplier\":12}"));
        profiles.read("c", () -> new StringReader("{\"medium\":\"test:oil\",\"multiplier\":8,\"priority\":1}"));
        profiles.read("b", () -> new StringReader("{\"medium\":\"test:oil\",\"multiplier\":6,\"priority\":1}"));
        assertEquals("b", profiles.fluid(false, false, "test:oil"::equals).id);
        assertEquals(1, profiles.fluid(true, true, name -> true).multiplier, 0);
        assertEquals(10, profiles.fluid(false, true, name -> false).multiplier, 0);
    }

    @Test public void malformedEntriesCannotSuppressWorkingProfileOrHeatColdItems() {
        CoolingProfiles profiles = new CoolingProfiles();
        profiles.read("working", () -> new StringReader("{\"medium\":\"firstworks:ice\",\"multiplier\":100,\"endpoint\":400}"));
        for (String value : new String[]{"0", "101", "1e400", "null", "\"NaN\""}) {
            profiles.read("broken", () -> new StringReader("{\"medium\":\"firstworks:ice\",\"multiplier\":" + value + "}"));
        }
        CoolingProfiles.Profile ice = profiles.medium(CoolingProfiles.ICE);
        assertEquals(400, ice.cool(410, 0, 1100), 0);
        assertEquals(375, ice.cool(375, 0, 1100), 0);
        assertEquals(470, ice.cool(500, 0, 1100), 0);
    }
}
