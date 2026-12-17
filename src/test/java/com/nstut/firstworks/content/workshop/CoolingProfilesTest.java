package com.nstut.firstworks.content.workshop;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CoolingProfilesTest {
    @Test
    void invalidProfilesDoNotAbortReloadOrOverrideValidProfiles() {
        var resources = new LinkedHashMap<ResourceLocation, JsonElement>();
        resources.put(ResourceLocation.parse("test:bad_tag"), JsonParser.parseString("""
                {"medium":"Bad Tag","multiplier":2}
                """));
        resources.put(ResourceLocation.parse("test:bad_rate"), JsonParser.parseString("""
                {"medium":"air","multiplier":0,"priority":99}
                """));
        resources.put(ResourceLocation.parse("test:valid"), JsonParser.parseString("""
                {"medium":"air","multiplier":1.5}
                """));
        try {
            CoolingProfiles.INSTANCE.apply(resources, null, null);
            assertEquals("test:valid", CoolingProfiles.air().id());
            assertEquals(1.5, CoolingProfiles.air().profile().multiplier());
        } finally {
            CoolingProfiles.INSTANCE.apply(Map.of(), null, null);
        }
        assertEquals("firstworks:air", CoolingProfiles.air().id());
    }
}
