package com.nstut.firstworks;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import org.junit.Test;
import static org.junit.Assert.*;

public class ProcessParityTest {
    private ProcessSpec recipe(String kind, String fields) {
        return new ProcessSpec(kind, new Gson().fromJson("{ingredient:{item:'test:in'},result:{id:'test:out'}"
                + fields + "}", JsonObject.class));
    }

    @Test public void omittedFieldsFollowReferenceDefaults() {
        assertEquals(32, recipe("spinning", "").manual.work);
        assertEquals(1, recipe("brick_molding", "").manual.work);
        assertEquals(60, recipe("quern_grinding", "").manual.work);
        assertEquals(40, recipe("mortar_grinding", "").manual.work);
        assertEquals(20, recipe("workshop_processing", ",station:'pottery_wheel'").manual.work);
        BarrelRule barrel = recipe("barrel_processing", ",fluid:'minecraft:water',fluid_amount:1").barrel;
        assertTrue(barrel.sealed);
        assertEquals(200, barrel.ticks);
        assertThrows(JsonParseException.class, () -> recipe("brick_molding", ",presses:65"));
        assertThrows(JsonParseException.class, () -> recipe("quern_grinding", ",work:72001"));
    }

    @Test public void stagesRespectOrderAndBounds() {
        ManualRecipe recipe = recipe("mortar_grinding", ",processing:[{action:grind,duration:2},"
                + "{action:crush,count:1},{action:grind,duration:1}]").manual;
        assertEquals(4, recipe.work + recipe.crushes);
        assertFalse(recipe.crushing(1));
        assertTrue(recipe.crushing(2));
        assertFalse(recipe.crushing(3));
        assertThrows(JsonParseException.class, () -> recipe("mortar_grinding", ",processing:[{action:grind,count:1}]"));
    }

    @Test public void mixedAlternativesAndNestedTagsResolveAtUseTime() {
        String expression = "{type:'neoforge:difference',base:[{tag:'test:ores'},'test:clay'],subtracted:'test:tin'}";
        ProcessIngredient input = new ProcessIngredient(new Gson().fromJson(expression, JsonObject.class));
        assertTrue(input.matches("test:clay", (tag, item) -> false));
        assertFalse(input.matches("test:tin", (tag, item) -> true));
        assertTrue(input.matches("test:iron", (tag, item) -> true));
        assertFalse(input.matches("test:iron", (tag, item) -> false));
        ProcessIngredient all = new ProcessIngredient(new Gson().fromJson(
                "{type:'forge:intersection',children:['test:iron','#test:ores']}", JsonObject.class));
        assertTrue(all.matches("test:iron", (tag, item) -> true));
        assertFalse(all.matches("test:iron", (tag, item) -> false));
    }

    @Test public void sharedCapacityRejectsExpansionAndMismatchedOutputWithoutLoss() {
        BarrelProcess process = new BarrelProcess();
        BarrelRule rule = recipe("barrel_processing", ",fluid:'test:juice',fluid_amount:100,"
                + "output_fluid:'test:wine',output_fluid_amount:200,duration:1,sealed:false").barrel;
        assertEquals(4000, process.transfer(false, "test:juice", true, 4000, true));
        assertFalse(process.rain());
        assertEquals(0, process.tick(false, rule, 8, 8));
        assertEquals(200, process.transfer(false, "test:juice", false, 200, true));
        assertEquals(0, process.tick(true, rule, 8, 8));
        assertEquals(2, process.tick(false, rule, 8, 8));
        assertEquals(3600, process.amount(false));
        assertEquals(400, process.amount(true));
        assertEquals("test:wine", process.fluid(true));
        assertEquals(0, process.transfer(true, BarrelRule.TANNIN, false, 100, true));
        BarrelProcess restored = new BarrelProcess();
        restored.restoreTannin(0, process.brewed);
        restored.restoreFluids(process.otherId, process.other, process.outputId, "");
        assertEquals(0, restored.freeSpace());
        assertEquals(300, restored.transfer(false, "test:juice", false, 300, true));
        rule = recipe("barrel_processing", ",fluid:'test:juice',fluid_amount:100,"
                + "output_fluid:'test:other',output_fluid_amount:100,duration:1,sealed:false").barrel;
        assertEquals(0, restored.tick(false, rule, 3, 3));
        assertEquals(3300, restored.amount(false));
        assertEquals(400, restored.amount(true));
    }

    @Test public void fluidSlotsUseTagAlternativesAndNoInventedBucket() {
        ProcessSpec spec = recipe("barrel_processing", ",fluid:'#test:mix',fluid_amount:250,output_fluid:'test:ink',output_fluid_amount:100");
        spec.barrel.fluidTag = (tag, id) -> tag.equals("test:mix") && id.startsWith("test:");
        ProcessDisplay display = new ProcessDisplay(spec, "test:in");
        assertNull(display.extra);
        assertEquals(java.util.Arrays.asList("test:a", "test:b"), display.fluids(
                java.util.Arrays.asList("test:a", "other:c", "test:b"), id -> id));
        assertEquals(100, display.barrel.produced);
        assertFalse(display.fluidOnly());
    }

    @Test public void legacyDyeRepairAndEnchantmentsUseNativeKeys() {
        CoolingPatch patch = new CoolingPatch(new Gson().fromJson("{'minecraft:repair_cost':7,"
                + "'minecraft:dyed_color':{rgb:888},'minecraft:unbreakable':{show_in_tooltip:false},"
                + "'minecraft:enchantments':{levels:{'minecraft:sharpness':3}}}", JsonObject.class));
        JsonObject tag = new Gson().fromJson(patch.nbt(false), JsonObject.class);
        assertEquals(888, tag.getAsJsonObject("display").get("color").getAsInt());
        assertEquals(4, tag.get("HideFlags").getAsInt());
        assertEquals(7, tag.get("RepairCost").getAsInt());
        assertEquals("minecraft:sharpness", tag.getAsJsonArray("Enchantments").get(0).getAsJsonObject().get("id").getAsString());
        tag = new Gson().fromJson(patch.nbt(true, id -> 16), JsonObject.class);
        assertEquals(16, tag.getAsJsonArray("ench").get(0).getAsJsonObject().get("id").getAsInt());
    }

    @Test public void exclusionsRunAgainstTheConstructedPreview() {
        ProcessIngredient condition = new ProcessIngredient(new Gson().fromJson(
                "{type:'neoforge:difference',base:'test:ore',subtracted:{type:'neoforge:components',"
                + "items:'test:ore',components:{'minecraft:custom_name':'Reserved'}}}", JsonObject.class));
        assertTrue(condition.candidate("test:ore", (tag, item) -> false));
        for (String name : new String[]{"Plain", "Reserved"}) {
            java.util.List<String> options = condition.previews("test:ore", (tag, item) -> false, name,
                    unused -> java.util.Collections.emptyList(), (base, patch) -> base,
                    (example, part) -> example.equals("Reserved"));
            assertEquals(name.equals("Plain") ? 1 : 0, options.size());
        }
    }

    @Test public void richTextAndTypedLegacyComponentsKeepTheirFields() {
        Gson gson = new Gson();
        CoolingPatch patch = new CoolingPatch(gson.fromJson("{'minecraft:custom_name':{text:'Blade',italic:false},"
                + "'minecraft:lore':[{text:'Hot',color:'red'}],'minecraft:attribute_modifiers':{modifiers:["
                + "{id:'test:power',type:'minecraft:generic.attack_damage',amount:1.5,operation:'add_multiplied_base',slot:'hand'}]},"
                + "'minecraft:potion_contents':{potion:'minecraft:water',custom_color:42,custom_effects:["
                + "{id:'minecraft:speed',duration:90,amplifier:2,show_particles:false}]}}", JsonObject.class));
        for (boolean old : new boolean[]{false, true}) {
            JsonObject tag = gson.fromJson(patch.nbt(old, null, text -> gson.fromJson(text, JsonObject.class).get("text").getAsString()), JsonObject.class);
            JsonObject display = tag.getAsJsonObject("display");
            String name = display.get("Name").getAsString();
            assertEquals("Blade", old ? name : gson.fromJson(name, JsonObject.class).get("text").getAsString());
            if (!old) assertTrue(display.getAsJsonArray("Lore").get(0).getAsString().contains("red"));
            assertEquals(2, tag.getAsJsonArray("AttributeModifiers").size());
            JsonObject first = tag.getAsJsonArray("AttributeModifiers").get(0).getAsJsonObject();
            assertEquals(old ? "generic.attackDamage" : "minecraft:generic.attack_damage", first.get("AttributeName").getAsString());
            assertEquals(1, first.get("Operation").getAsInt());
            assertEquals(42, tag.get("CustomPotionColor").getAsInt());
            JsonObject effect = tag.getAsJsonArray("CustomPotionEffects").get(0).getAsJsonObject();
            assertEquals(90, effect.get("Duration").getAsInt());
            assertFalse(effect.get("ShowParticles").getAsBoolean());
            assertEquals(!old, effect.has("ShowIcon"));
        }
    }

    @Test public void mapsUseLegacyMetadataOrModernTag() {
        Gson gson = new Gson();
        CoolingPatch map = new CoolingPatch(gson.fromJson("{'minecraft:map_id':34,'minecraft:map_color':42}", JsonObject.class));
        assertEquals(34, map.mapId);
        assertFalse(gson.fromJson(map.nbt(true), JsonObject.class).has("map"));
        JsonObject modern = gson.fromJson(map.nbt(false), JsonObject.class);
        assertEquals(34, modern.get("map").getAsInt());
        assertEquals(42, modern.getAsJsonObject("display").get("MapColor").getAsInt());
        CoolingPatch large = new CoolingPatch(gson.fromJson("{'minecraft:map_id':32768}", JsonObject.class));
        assertThrows(JsonParseException.class, () -> large.nbt(true));
    }
}
