# Firstworks build matrix

Choose the exact loader and Minecraft pair below. Forge covers the three versions below 1.21.1. NeoForge covers 1.21.1 and both 26.x releases. There are no Fabric targets.

See [the 0.0.19 audit](validation/PR50.md) for source references, dependency checks and validation results.

Forge 1.12.2 and 1.16.5 use Firstworks copper ore, raw copper and copper ingots. Generate fresh terrain to test the ore. Newer targets use vanilla copper items and textures.

### Copper from another mod

On Forge 1.12.2 and 1.16.5, use [firstworks.properties](firstworks.properties) in the config folder. Restart the client and server with matching settings. No copper mod is required.

- Set `generateCopperOre=false` to stop new Firstworks veins. Existing ore still drops raw copper and all items remain registered.
- Set `copperIngotItem` to the other mod's ingot ID to remove the Firstworks ingot. Plate forging, knife crafting and repair use the selected ingot.
- Set `rawCopperItem` to the other mod's raw copper ID to remove both Firstworks raw copper and ore, including generation. The crucible accepts three of the selected item.

Leave either ID blank to keep that Firstworks item. Use exact registry IDs such as `example:copper_ingot`, replacing the example with the installed mod's ID. The selected item keeps its own model and texture. Forge 1.12.2 items that share an ID across metadata variants are unsupported. A missing or invalid provider stops startup.

Choose providers before creating a world. Changing them removes registrations and can lose stored items and blocks. Back up existing worlds first. Use only the generation switch if you want to preserve everything.

## Building from a checkout

Use Python 3.10+ and point `JAVA8_HOME`, `JAVA17_HOME`, `JAVA21_HOME` and `JAVA25_HOME`
at JDK directories. Only the selected JDK is needed for one target. If the
matching variable is unset, the wrapper uses `JAVA_HOME` or Java on `PATH`.

| Target | Build directory | Gradle | Build JDK | Game Java | Loader |
| --- | --- | --- | --- | --- | --- |
| forge-1.12.2 | forge-1.12.2 | 5.6.4 | 8 | 8 | Forge 14.23.5.2864 |
| forge-1.16.5 | forge-1.16.5 | 8.8 | 17 | 8 | Forge 36.2.42 |
| forge-1.20.1 | forge-1.20.1 | 8.8 | 17 | 17 | Forge 47.4.0 |
| neoforge-1.21.1 | repository root | 9.2.1 | 21 | 21 | NeoForge 21.1.238 |
| neoforge-26.1.2 | neoforge-26.1.2 | 9.5.1 | 25 | 25 | NeoForge 26.1.2.110 |
| neoforge-26.2 | neoforge-26.2 | 9.5.1 | 25 | 25 | NeoForge 26.2.0.93 |

Use the **Build JDK** for Gradle. The Game Java column gives the target Java version. Forge 1.16.5 uses JDK 17 with `--release 8`. NeoForge 1.21.1 also requires Patchouli 1.21.1-93+ at runtime. Its Gradle build resolves the development dependency.

For example, set a wrapper JDK for one PowerShell session with `$env:JAVA17_HOME = 'C:\path\to\jdk-17'` or in a POSIX shell with `export JAVA17_HOME=/path/to/jdk-17`. Use the JDK directory containing `bin`. Start with network access to resolve wrappers, dependencies and Minecraft artifacts. Run from the repository root.

```sh
python scripts/matrix.py forge-1.20.1
python scripts/matrix.py all
python scripts/matrix.py all --verify-only
```

The runner builds sequentially, stops on failure and checks the jar in each
build directory's `build/libs`. Use `--offline` with a warm Gradle cache. For direct
Gradle tasks on the five ports, run the wrapper in that directory and pass
`-Ppython=python` if the Python 3 executable is named python. On machines where
Vineflower exhausts its heap, try `JAVA_TOOL_OPTIONS=-XX:ActiveProcessorCount=2`
for the affected invocation.

### Outputs and checks

| Build | Jar path for 0.0.19 |
| --- | --- |
| Full | `build/libs/firstworks-0.0.19.jar` |
| Other targets | `<target>/build/libs/firstworks-<target>-0.0.19.jar` |

Substitute the complete target name from the table, such as `neoforge-26.2`. The version comes from [gradle.properties](../gradle.properties). The [matrix runner](../scripts/matrix.py) runs each selected wrapper’s `build` task, then reads the jar. `--verify-only` reads existing jars without compiling or running tests. It can pass on stale files. Rebuild after editing code or resources.

The runner checks the entry class Java version, selected metadata, item models and material textures. It checks the root spinning resource, the port spindle class and 14 port recipes, and 26.x item model references. It does not launch Minecraft, fully decode recipes or compare every metadata field. See the [verification record](validation/PR50.md) for the separate version checks.

To run just the Forge regressions, enter `forge-1.12.2`, set `JAVA_HOME` to JDK 8 and run `sh gradlew test -Ppython=python --tests com.nstut.firstworks.HandSpindleTest`. On Windows use `.\gradlew.bat` in place of `sh gradlew`. The matrix-specific JDK environment variables apply only through the Python runner.

For NeoForge 1.21.1, run `sh gradlew runGameTestServer` from the root on JDK 21. Repeat with `-PbucketCompat` for the optional bucket fixtures. These tasks are separate from the matrix.

## Layout and scope

Following [OpenUI-MC](https://github.com/UpperMoon0/OpenUI-MC/tree/17bb72160f4bee3a8647c25abef8aa8e3c7749b0),
keep incompatible Gradle plugins in isolated builds. Firstworks retains its
1.21.1 source tree, test fixtures, artifact name and Jenkins entry point at the
root. All six builds read the same version from the root project.

The five ports register materials, ceramics, water barrels, looms, plaster blocks, four manual stations, a spindle, bone and flint tools, a fire starter and primitive tongs. The two 26.x builds
share Java under `shared/neoforge`. Forge has separate adapters for MCP, the
1.16.5 Forge packages and the 1.20.1 API. The shared Gradle script runs
`scripts/port.py` to generate a Java material list,
English names, models, textures and native recipes under `build/generated/port/`.
Edit the source resources or the allowlist in the script, never the generated files.
Rope and baskets accept mixed string ingredients. Packs can extend `c:strings`
on datapack versions or use the Forge `string` ore dictionary on 1.12.2.
Forge 1.16.5 and 1.20.1 also include `forge:string`. A basket also needs a rope handle. The Hand Spindle accepts rope
or crude cordage. The spinning model advances one frame every two use ticks.

## Testing the ports

Test the first furnace from a fresh world. Fire molded clay bricks on a campfire, grind brick into grog and fire refractory parts. Place a crucible above a lit smelter. Smelt three raw copper into a billet and collect hot output with offhand tongs. Anneal the billet on a campfire, heat it in the kiln and use a stone hammer on the anvil. Flatten at the center, draw on the surrounding face, bend on the horn and flatten again. Flatten, draw and flatten a hot ingot into a plate. For eight fasteners, draw, flatten and bend a hot ingot. Put one in the center of the furnace recipe.

For charcoal, surround four connected logs with dirt except for one face. Use a fire starter on the exposed log. Seal the opening within 1,200 ticks, then wait 6,000 ticks. Check for three charcoal, or one after an early shell breach.


Use a disposable instance and a fresh world. Install only the matching Firstworks jar on both sides with the matching loader. Keep saves separate between targets. All five ports work without Patchouli. The field guide uses Patchouli when installed on the four targets with a verified artifact. The 26.2 port uses a written book. The [validation record](validation/PR50.md) lists tested integrations and limitations. Dedicated server restarts and simultaneous player checks use the [loopback harness](../scripts/dedicated.py). Physical input and visual inspection still need coverage. Existing 1.21.1 scripts and datapacks cannot be reused unchanged.

All five ports share the [material IDs](../scripts/port.py) under the `firstworks` namespace. See the survival routes below, including craftable wood substitutes where the tree is absent. The table below shows the 1.12.2 recipe IDs. From 1.16.5 onward, the base recipe accepts any item in the corresponding binding tag. Separate `_from_crude_cordage` variants only exist on 1.12.2. Both hammers and the Copper Knife require Hafting Compound.

On 26.1.2 and 26.2, the metal binding switch also covers copper axes, hoes, pickaxes, shovels and swords. These recipes retain the vanilla material tags. Spears keep their vanilla recipes. Cake accepts all eggs in `#minecraft:eggs`. From 1.16.5 onward, bottled and bucket dough recipes use `#c:flours/wheat` and bread cooking uses `#c:doughs/wheat`.

| Recipe ID | Inputs | Output |
| --- | --- | --- |
| `crude_cordage` | 3 Plant Fibre | 1 Crude Cordage |
| `rope` | Any 3 string ingredients, including Twine | 1 Rope |
| `hand_spindle` | Flint left of Rope, Stick below Rope | 1 Hand Spindle |
| `hand_spindle_from_crude_cordage` | Flint left of Crude Cordage, Stick below Crude Cordage | 1 Hand Spindle |
| `hafting_compound` | Resin, Charcoal Powder, Twine | 2 Hafting Compound |
| `refractory_clay` | 2 Clay Balls, Grog | 2 Refractory Clay |
| `fire_starter` | Flint, Plant Fibre, Rope | 1 Fire Starter |
| `fire_starter_from_crude_cordage` | Flint, Plant Fibre, Crude Cordage | 1 Fire Starter |
| `bone_knife`, `flint_knife` | Bone or Flint above Rope above Stick | 1 matching Knife |
| `bone_knife_from_crude_cordage`, `flint_knife_from_crude_cordage` | Bone or Flint above Crude Cordage above Stick | 1 matching Knife |
| `primitive_tongs` | Sticks at top left and right, Twine in the center below | 1 Primitive Tongs |

Break short grass or ferns for one fibre, tall grass or large ferns for two. The default chance is 30%. Bone and flint knives guarantee the drop and take one point of damage. Adjust plantFibreHandChance in [firstworks.properties](firstworks.properties). Tools have native combat and repair behavior. All five ports include copper knives and hot-item pickup protection. The fire starter uses vanilla ignition behavior with four uses.

The server selects a spinning recipe from the offhand stack on every use tick. See [spin_twine.json](../src/main/resources/data/firstworks/recipe/spin_twine.json) for the default. Add recipes through datapacks or restart 1.12.2 with a JSON file in `config/firstworks/processing/`. Spinning gives feedback every eight elapsed ticks. Version 1.12.2 uses cloth and pickup sounds because it lacks the loom sounds.

Loom recipes accept an optional `"weaving": {"pattern": ["B", "B", "A"], "passes": 5}` object. This example raises B, B, A, B, B over five passes. The pattern may contain 1 to 16 A or B entries. The default alternates A and B. Passes override `strokes` and both accept 1 to 64. The default is 16 when neither field is set. Shuttle travel still alternates direction.

### Custom processing recipes

The five ports use the same [ingredient matcher](../shared/common/java/com/nstut/firstworks/ProcessIngredient.java) and [recipe decoder](../shared/common/java/com/nstut/firstworks/ProcessSpec.java). Use item or tag objects, an array of alternatives, or nested intersection and difference ingredients. Component predicates use the actual input or catalyst. For example, the following recipe spins either flint or a brick named Pack result.

```json
{
  "type": "firstworks:spinning",
  "ingredient": [
    {"item": "minecraft:flint"},
    {"type": "neoforge:components", "items": "minecraft:brick",
     "components": {"minecraft:custom_name": "Pack result"}}
  ],
  "result": {"id": "minecraft:string", "components": {"minecraft:custom_name": "Spun"}}
}
```

NeoForge 26.x decodes component patches with the recipe registry context. Older Forge uses the same NBT equivalents as cooling treatments. Other ingredient types use the installed loader's native serializers. Use the JSON schema for that exact mod and version. For example, use `{"type":"forge:ore_dict","ore":"string"}` on 1.12.2, `{"type":"forge:nbt","item":"minecraft:flint","nbt":{"Batch":7}}` on 1.16.5 and 1.20.1, or `{"neoforge:ingredient_type":"neoforge:block_tag","tag":"minecraft:logs"}` on 26.x. Install the serializer on both sides. JEI uses loader-provided sample stacks and applies component predicates to the input and catalyst examples. It checks each example against the recipe before displaying it. A custom serializer must supply a matching example for JEI to show it. The furnace, anvil and heat tooltip check the actual stack, so names and custom data can affect eligibility, batch size and duration. Unregistered serializers cannot be emulated on another loader.

| Recipe | Default when omitted |
| --- | --- |
| Barrel | Sealed, 200 ticks |
| Spinning | 32 ticks |
| Mortar | 40 ticks of grinding |
| Brick mold | 1 press |
| Quern | 60 work |
| Workshop | 20 work |
| Loom | 16 passes, alternating A and B |

Mortar `processing` accepts up to 16 ordered stages. Use `{"action":"crush","count":2}` for two strikes or `{"action":"grind","duration":30}` for 30 grinding ticks. The sequence can repeat either action.

### Barrels and hides

Barrel recipes can match a registered fluid ID or a fluid tag with a leading `#`. Set `sealed` to false to run with the lid open. A recipe can produce an item, a fluid, or both. See the [open barrel fixture](../forge-1.20.1/src/test/resources/data/firstworks/recipes/gametest_extended_barrel_processing.json). Both tanks share 4,000 mB. The batch must fit the item slot and leave room for the net volume change. An output tank containing a different fluid blocks processing. Use the bottom fluid handler to drain the output.

Forge 1.12.2 has no native fluid tags. It recognizes `#minecraft:water` and `#minecraft:lava` by identity. Use exact Forge fluid registry IDs for other fluids. To define additional tag memberships on 1.12.2, put a JSON object such as `{"pack:hot":["minecraft:lava","example:molten"]}` in `config/firstworks/fluid_tags.json` and restart. Install the same file on clients for JEI. Missing optional fluids do not add a dependency.

Fluid handlers retain NBT on Forge and component patches on NeoForge. Different stack data prevents mixing, even during rain or hand filling. A recipe consumes the required amount and retains the remaining input data. The generated output is the plain registered fluid declared by the recipe. Open barrels synchronize the visible fluid ID, volume and stack data for the loader's sprite and tint functions. The output takes precedence. Sealing hides the surface. JEI shows fluid alternatives and amounts separately from item outputs, including fluids without buckets.

Craft the barrel with four matching planks in the middle of each edge, matching slabs in the corners and the middle empty. All targets have eleven finishes. Use matching native wood where available.

Use water buckets or rain to fill the open barrel up to 4,000 mB. Insert one ingredient per use. Use an empty hand to seal, then use again to open. Opening resets progress. Collect finished items with an empty hand or sneak with an empty hand to retrieve leftover input. Empty buckets drain 1,000 mB. The barrel processes as many batches as fit at once. Uncollected output blocks the next batch.

| Input | Water per batch | Sealed ticks | Output |
| --- | --- | --- | --- |
| 4 Plant Fibre | 250 mB | 1,200 | 4 Retted Fibre |
| 2 Sand | 250 mB | 1,200 | 4 Mortar |
| 8 Rotten Flesh | 1,000 mB | 6,000 | 1 Raw Fleece | 250 mB | 600 | 1 Clean Wool of the same color |
| 1 Raw Hide |
| 1 Raw Fleece | 250 mB | 600 | 1 Clean Wool of the same color |
| 1 Raw Hide | 250 mB | 2,400 | 1 Soaked Hide |
| 4 matching Tree Bark | 1,000 mB | 6,000 | 1,000 mB Tannin Solution |

Strip oak or other supported logs with an axe. The 1.12.2 port adds stripped logs because vanilla has no stripping interaction. Scrape a Soaked Hide with a primitive knife in the crafting grid. Empty the brewed tannin into a metal or clay bucket, then pour it into a barrel with an empty input tank. Each Scraped Hide uses 250 mB of tannin. Rub two Leather with one Ground Ochre, then use 500 mB of tannin for one Heavy Leather. Both recipes take 12,000 sealed ticks. A plain water bottle adds 250 mB of water and returns glass. The output tank drains first and shares the 4,000 mB limit with the input.

Baskets have nine slots and comparator output. Test them with an item in the final slot before breaking or reloading the world.

These defaults come from the reference recipes. Forge 1.16.5 and later load processing recipes through the native recipe manager. Forge 1.12.2 reads indexed JSON at startup. See [automation and cooking](#port-automation-and-cooking) for sided transfers.

### Manual station checks

- Insert one Clay Ball or Refractory Clay in the Brick Mold. Use twice, then collect the unfired brick with an empty hand. With clay still held, pressing must leave the remaining stack intact.
- Insert one, two or three Refractory Clay in the Pottery Wheel for an unfired air pipe, casting mold or crucible. Use an empty hand six, eight or eight times respectively. Changing the input count resets work. Sneak with an empty hand to withdraw it.
- Insert four Wheat in the Quern and crank it twelve times for four Flour.
- Insert one Bone in the Mortar and Pestle. Use the center twice at least four ticks apart, then the outer top surface 32 times to make three Bone Meal. Check that releasing use stops work. Use the automated input check below to exercise the client binding and packet path.
- Fire an unfired clay bucket, then transfer water to and from an open barrel. Forge 1.12.2 uses the furnace registry and Firstworks campfire and smoker blocks.

### Textile checks

Shear a grown sheep with a primitive knife for one Raw Fleece at eight durability, or with shears for three to five at one durability. Washing preserves color. Dye one to eight slots of the same material with one dye. Four matching Clean Wool craft one wool block. For beds, place Cloth across the top, three matching Clean Wool in the middle and planks below. Textile progression replaces vanilla string-to-wool and bed routes by default. Disable enableTextileProgression to restore vanilla crafting and sheep drops.

### Loom checks

Insert String or Twine, at least four of one type. Start with an empty hand on the shuttle. Repeatedly use the horizontal track toward the far end, then reverse after packing. Each crossing requires at least eight movement samples and six packing ticks. After four crossings, take one Cloth with an empty hand. Sneak with an empty hand to retrieve unused input. Try unloading and reloading during a crossing. The saved fractional position should persist even on 1.12.2, which uses four visual positions instead of nine.

The ports send held-use updates to the server and expose loom inventory automation. Set loomInputAssistance=true in the client’s firstworks.properties to move automatically toward the opposite end after gripping. The client sends its preference with held input. The server still checks reach, aim, permission, ownership and timing. GameTests invoke the guide handler directly. The integrated input fixture drives the Use binding with the player facing the shuttle.

### Manual spindle checks

1. Craft a spindle from the table and ret four Plant Fibre in a barrel.
2. In survival, put the spindle in the main hand and the fibre in the offhand. Release Use early and check that the fibre and tool remain intact. Hold Use for 32 ticks and check that the player receives two Twine, consumes two fibres and loses one point of spindle durability.
3. Repeat in creative. The output should appear without fibre consumption or tool damage.
4. On Forge 1.12.2, use `/give @p firstworks:hand_spindle 1 127` to prepare the last use. Equip it, fill every other main inventory slot with unrelated items, remove any Twine and put two Retted Fibre in the offhand. Spin once. The tool should break and two Twine should drop for pickup. Check the ground and inventory together because the empty hand can accept the drop shortly afterward. Legacy damage breaks above 127, giving 128 uses.

## Source checks

Vanilla reference [MC-Modding-Src at 01087a39](https://github.com/UpperMoon0/MC-Modding-Src/tree/01087a3908d6e14c43de4ecc39cf1d4f5025a8bb)
was inspected per version. No vanilla source is bundled.

- 1.12.2 uses `item/Item` and `item/crafting/ShapelessRecipes`, with onItemRightClick,
  the Forge onUsingTick hook and object ingredients. The Forge recipe directory is under assets.
- 1.16.5 and 1.20.1 use `world/item/Item` and `world/item/crafting/ShapelessRecipe`. Forge 1.16.5
  retains legacy class packages. Some 1.20.1 decompiled method names are obfuscated.
  Check signatures against the mapped Forge classpath when changing adapters.
- 1.21.1 Item takes the user in getUseDuration. The existing datapack recipes
  retain object ingredients and an id result.
- Both 26.x versions use InteractionResult, ItemUseAnimation, ClientItem model
  definitions, Ingredient holder sets and ItemStackTemplate results. The generator
  writes ingredient IDs and items/*.json in addition to models/item/*.json.

## Release checks for each target

- Test a fresh dedicated server and matching client. Check recipe loading, models,
  localization, rejoining and inventory persistence. Use a disposable world.
- Run the [manual spindle checks](#manual-spindle-checks) on each port, including the 1.12.2 final-use case.
- Compare survival inputs, blocks and block entities, fluids, automation,
  thermal processing, tools, networking, rendering, configuration, guide and integrations against 1.21.1.
  Keep existing worlds separate until migration has been tested.
- Expand gameplay tests and qualify CI and publishing separately. The three newer ports run native GameTests. Forge 1.12.2 and 1.16.5 use an integrated survival world for barrel interactions.

### Port automation and cooking

Barrels share 4,000 mB between both tanks. The top exposes input, the bottom exposes output and side faces expose both. Seal the lid to lock item and fluid transfers. On querns, supply ingredients from above and collect products below. Thermal machines and pottery wheels expose input, catalyst, fuel and output in that order. Pottery wheels reject fuel. Sneak with an empty hand to retrieve a wheel catalyst before withdrawing input. See the [test record](validation/PR50.md) for the bucket mod fixtures.

On Forge 1.12.2 surround a furnace with four logs, one on each edge, to craft a smoker. Dough cooks in 100 ticks. Use the four-slot campfire for open-fire cooking. Pack authors can override individual workshop recipes at startup under `config/firstworks/processing/`.

### Legacy wood finishes

Place four planks around a dye in a cross for four Firstworks boards. Cut three matching boards in a row for six slats. Use boards in the plank positions and slats in the slab positions of barrels and looms.

| Finish | Dye | Versions with board recipes |
| --- | --- | --- |
| Cherry | Pink | 1.12.2 and 1.16.5 |
| Mangrove | Red | 1.12.2 and 1.16.5 |
| Bamboo | Yellow | 1.12.2 and 1.16.5 |
| Crimson | Purple | 1.12.2 |
| Warped | Cyan | 1.12.2 |

Pack makers can add compatible planks and slabs to the Forge 1.16.5 item tags `firstworks:wood/cherry_planks` and `firstworks:wood/cherry_slabs`, substituting the relevant wood family. The corresponding 1.12.2 Ore Dictionary names are `firstworksCherryPlanks` and `firstworksCherrySlabs`. The legacy adapter recognizes exact registry paths such as `cherry_planks` and `cherry_slab` plus the Biomes O’ Plenty metadata variants.

### Gameplay settings on the five ports

Copy [firstworks.properties](firstworks.properties) into the instance config directory and restart. Use matching files on server and client. Use `enableBarkDrops=false` to stop stripping drops. Plant Fibre, resin scarring and external air automation each have a separate switch. The ports read this file once on startup. The reference 1.21.1 mod retains its own config format. The two legacy ports validate copper registry settings separately at startup. Invalid gameplay settings log a warning and use gameplay defaults.

The 33 options cover animal leather and bones, tool bindings, textile, masonry, grain and copper progression, barrel rainfall, charcoal mound size and yield, fibre gathering, quern work, furnace temperature and rates, bellows, kiln timing and hot handling. The tool master switch governs both tier switches. Lowering the maximum mound size limits new charges and preserves active charges. The assisted heat ceiling cannot fall below the base temperature.

### Animal material overrides

On 1.16.5 and later, use `data/<namespace>/firstworks/animal_materials/<name>.json` in a data pack. Forge 1.12.2 reads `config/firstworks/animal_materials/<name>.json` at startup. The [test profile](../shared/neoforge/testResources/data/firstworks/firstworks/animal_materials/pig.json) shows both ranges. Either range can be omitted to keep the default tag behavior. Set min and max to zero and looting_bonus to zero to suppress that material from the profile. An omitted looting_bonus defaults to one. Config switches and exclusion tags take precedence. Forge 1.12.2 uses its generated entity lists and matches the Firstworks hide directly.

### Cooling on the five ports

Set defaultMaxHeatCelsius and the comma-separated itemMaxHeatCelsius overrides in firstworks.properties. The last matching entry wins. On older versions, the selected copper ingot uses the vanilla copper entry unless explicitly overridden. A forged product inherits its source metal's maximum. The default cooling time is 3,600 ticks from maximum to ambient.

Dropped workpieces use profiles from `data/<namespace>/firstworks/cooling_profiles/<name>.json`, or `config/firstworks/cooling_profiles/<name>.json` on 1.12.2. Set medium to air, firstworks:snow, firstworks:ice or a fluid tag. The 1.12.2 adapter recognizes minecraft:water directly and lacks arbitrary fluid tags. Multiplier accepts 0.01 through 100 and endpoint accepts 20 through 5,000 degrees Celsius. Higher priority wins, followed by ascending resource ID. Lava always falls back to air. Carried heat uses the air profile and checkpoints temperature before player dimension changes. Live portal transfers still need testing.

Use `firstworks:cooling_treatment` to transform hot items. Set `medium` to the cooling profile ID, such as `firstworks:water`. Supply an ingredient object or list, an optional input_count, minimum_entry_temperature and completion_temperature in Celsius. A treatment starts on entering a matching profile. Higher priority wins, then ascending recipe ID. The selection stays with the stack when it moves to air. Changing or deleting a recipe during cooling can prevent completion.

The optional result scales for whole batches. Omit it to keep the item. Use marker, excluded_marker and block_reheating to record treatment history. A worked batch can change item only with preserve_forge_progress and a matching live anvil recipe for both items. On 26.x the result accepts native item components. Older Forge targets map `minecraft:custom_name`, `minecraft:lore`, integer `minecraft:damage`, `minecraft:unbreakable`, `minecraft:repair_cost`, `minecraft:dyed_color`, `minecraft:enchantments`, `minecraft:stored_enchantments`, `minecraft:hide_additional_tooltip` and object `minecraft:custom_data` to stack NBT. Use namespaced enchantment IDs and levels from 0 to 255. On 1.12.2 those IDs resolve to the installed enchantment registry's numbers. Tooltip flags use the older shared HideFlags bits. Forge 1.16.5 and 1.20.1 normalize formatted names and lore through the vanilla text serializer. Forge 1.12.2 converts them to formatted strings, which cannot retain interactive text or dynamic translations. Integer `minecraft:custom_model_data` is available from 1.16.5.

For `minecraft:attribute_modifiers`, use namespaced modifier IDs, attribute types available on the target, and operations `add_value`, `add_multiplied_base` or `add_multiplied_total`. Modifier IDs give stable UUIDs. The `hand` and `armor` groups expand into legacy equipment slots. For `minecraft:potion_contents`, use a potion ID or an object with `potion`, `custom_color` and `custom_effects`. Custom effects use the installed effect registry and legacy byte limits. The separate effect icon flag starts at 1.16.5. Map colors use the display tag. Map IDs use stack metadata on 1.12.2 (0 through 32767) and a stack tag on 1.16.5 and 1.20.1. Use NBT-compatible values. Custom data cannot overwrite Firstworks state. The `minecraft:max_stack_size` component bounds the treatment quantity only. Unsupported components are rejected. See the [water treatment fixture](../src/test/resources/data/firstworks/recipe/gametest_cooling_priority_a.json). The default pack supplies no treatment recipes.

### Heat display

Set `heatTemperatureUnit` in the client’s firstworks.properties to CELSIUS, FAHRENHEIT or KELVIN. Temperatures round down to one tenth of a degree Celsius before conversion. Workable items show the approximate number of seconds before cooling below their recipe threshold. If the active cooling endpoint keeps the metal workable, the countdown is omitted.

## Scripted wood families

Forge 1.20.1 and NeoForge 26.1.2 support `Firstworks.registerWoodType` in a KubeJS startup script. Use the same script on the server and clients, then restart. The [test script](../shared/startup-tests/wood.js) registers a matching pair with recipes and a second pair without them.

```js
StartupEvents.registry('block', event => {
    Firstworks.registerWoodType(event, 'kubejs:smoked_oak', {
        planks: 'minecraft:oak_planks',
        slab: 'minecraft:spruce_slab',
        log: 'minecraft:oak_log',
        strippedLog: 'minecraft:stripped_oak_log'
    })
})
```

The family above creates `kubejs:smoked_oak_barrel` and `kubejs:smoked_oak_loom`. Supply a displayName to override the generated title. Texture overrides are plankTexture, logTexture, logTopTexture and strippedLogTexture. Set recipes to false to supply your own crafting recipes. A registered log pair identifies the bark family when an axe successfully strips the block. The script does not add axe behavior to a block.

The Forge 1.16.5 [startup example](../forge-1.16.5/src/viewer/wood.js) uses `onEvent('block.registry', ...)`. The Forge 1.12.2 [script example](../forge-1.12.2/src/viewer/firstworks-smoke.js) uses `events.listen('block.registry', ...)`. On 1.12.2 pass the actual legacy texture names, such as minecraft:blocks/log_oak. planksMeta, slabMeta and logMeta default to zero. The log value uses the dropped log's metadata so a horizontal log and a vertical log give the same bark. The 1.12.2 stripping tool currently handles vanilla log blocks.

### Custom families without KubeJS on 26.x

Copy [wood_families.json](../shared/neoforge/wood_families.json) to `config/firstworks/wood_families.json` on both client and server, choose a unique namespace and replace the example ingredients. The object keys are material IDs. The properties match the startup script. Keep each family ID stable for existing worlds. Registration happens at startup. Avoid defining the same family in both a script and JSON. Firstworks supplies the generated models, names, axe tag, loot tables and enabled recipes as built-in packs.

### Station displays

Open barrels show the combined volume of their two tanks. Tannin takes color priority when it is present in the output tank. Sealing hides both items and liquid. Looms show up to twelve warp strands. Each completed pass advances the shed pattern and adds a row to the woven area. The loose thread moves into the cloth over six ticks.

Loom threads use the output sprite and first tint layer. Water and tannin surfaces use Minecraft’s animated still-water sprite and the corresponding fluid tint. Exact visual matching with 1.21.1 remains open. Open barrels synchronize wood identity and fleece color alongside item IDs. Sealing the lid clears both item displays. Arbitrary stack data stays on the server.

Use `python scripts/restart.py all --offline` to test reopening a disposable single-player save on each port. With Jade installed on supported ports, inspect bellows to check the target furnace and air reserve. Look at a charcoal pile for its count or a mound for the phase, time remaining and expected yield. Use matching builds on the server and client. The Forge 1.16.5 and 1.20.1 network protocol changed to include mound information.

### Custom workshop tools

On datapack versions, add items to `firstworks:hammers`, `firstworks:workstation_igniters`, `firstworks:charcoal_igniters`, `firstworks:resin_tapping_tools` or `firstworks:primitive_knives`. The 1.12.2 equivalents are the Forge ore dictionary names `firstworksHammer`, `firstworksWorkstationIgniter`, `firstworksCharcoalIgniter`, `firstworksResinTappingTool` and `firstworksPrimitiveKnife`. These extend the built-in 1.12.2 tool checks. Successful workshop ignition damages a durable tool or uses up one consumable in survival.

### Integrated input check

After staging the optional APIs, run `python scripts/restart.py all --offline --input-only` on a graphical machine. This launches each port in a disposable world. It sets the Use binding during client event handling, then checks hopper transfers, treatment reload, mortar progress, release, shuttle movement and grip ownership on the integrated server. It leaves physical mouse control to the player. Use the default settings for this check.

### Anvil visuals

In a deformable forge recipe, `initial_profile` accepts `billet` or `plate`. Length, width and height default to 0.32, 0.16 and 0.12 blocks. Plates start at half the specified height. Each flattening stroke widens and thins the workpiece. Drawing lengthens and narrows it. Bending lifts one end by 25 degrees, up to 60 degrees. The built-in recipes use this profile. For custom models use `"visual": {"type": "stages", "models": ["pack:forge_workpieces/start", "pack:forge_workpieces/end"]}` inside the forge object. The first model represents zero strikes. After the last stage, later strikes keep showing the final model. Supply at most 65 models. Clients missing a stage show the input item.

- Put the model in `assets/pack/models/forge_workpieces/start.json`.
- For 1.12.2, also provide `assets/pack/models/item/forge_workpieces/start.json` with `{"parent":"pack:forge_workpieces/start"}`. Use the same startup recipes on client and server.
- For 26.x, add `assets/pack/items/forge_workpieces/start.json` with `{"model":{"type":"minecraft:model","model":"pack:forge_workpieces/start"}}`.
- Repeat for each remaining stage.

### Processing events

On versions with KubeJS, event getters expose the level, position, recipe ID, recipe, input, result and catalyst. Workshop events also identify the station. Barrel events return fresh input and output fluid stacks scaled to the batch. An absent fluid returns null on 1.12.2 and an empty stack on later loaders. Forge 1.12.2 returns a copy of the recipe JSON. Newer ports return the native processing recipe object. Use the version's event syntax and avoid relying on the 1.21.1 Java class names.
