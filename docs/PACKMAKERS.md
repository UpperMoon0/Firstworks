# Firstworks — Packmaker & Datapack Developer Guide

This guide covers NeoForge 1.21.1. See [the other builds](MULTIVERSION.md#testing-the-ports) for version-specific recipes, integrations and configuration. Keep saves separate across versions.

The full jar requires NeoForge 21.1.238+ and Patchouli 1.21.1-93+ on both sides. Its optional dependencies are KubeJS 2101.7.2+ and Jade 15.10.5+ on both sides, and JEI 19.43.0+ on clients. Use builds for Minecraft 1.21.1.

---

## Table of Contents
1. [Configuration](#1-configuration)
   - [Custom tool types](#custom-tool-types)
2. [Public Tags Reference](#2-public-tags-reference)
3. [Animal Material Profiles](#3-animal-material-profiles)
4. [Datapack Recipe Types & JSON Schemas](#4-datapack-recipe-types--json-schemas)
   - [Special crafting recipes](#special-crafting-recipes)
   - [Workshop API and copper progression](STONE_COPPER_WORKSHOP.md)
5. [KubeJS Integration](#5-kubejs-integration)
   - [Custom Wood Type Registration](#custom-wood-type-registration)
   - [Custom Recipe Registration via KubeJS](#kubejs-recipe-registration)
   - [Event Handlers & Payload Fields](#kubejs-event-handlers--payload-fields)
6. [Automation Capabilities & Sided Behavior](#6-automation-capabilities--sided-behavior)
7. [Food Recipe Overrides & Interop IDs](#7-food-recipe-overrides--interop-ids)
8. [In-World Charcoal Mound System](#8-in-world-charcoal-mound-system)
9. [Jade & JEI Integration](#9-jade--jei-integration)
10. [Migration Notes (0.0.10 → 0.0.11)](#10-migration-notes-0010--0011)
11. [Migration Notes (0.0.11 → 0.0.12)](#11-migration-notes-0011--0012)
12. [Migration Notes (0.0.12 → 0.0.13)](#12-migration-notes-0012--0013)
13. [Migration Notes (0.0.13 → 0.0.14)](#13-migration-notes-0013--0014)
14. [Workstation interactions](#0015-workstation-interactions)
15. [Iron washing and container compatibility](#iron-washing-and-container-compatibility)
16. [Cooling and hot handling](#cooling-and-hot-handling-0017)
    - [Cooling medium profiles](#cooling-medium-profiles)
    - [Cooling treatment recipes](#cooling-treatment-recipes)
17. [Primitive progression and integration](#primitive-progression-and-integration)
    - [Carbonate inputs](#carbonate-inputs)
    - [Moving equipment and client settings](#moving-equipment-and-client-settings)
18. [Upgrading to 0.0.18](#upgrading-to-0018)

---

## 1. Configuration

Starting in **0.0.11**, Firstworks registers all gameplay options as a **`SERVER`** configuration. This ensures that gameplay-authoritative rules, progression toggles, durations, and yield multipliers are automatically synchronized from dedicated servers to connected clients (and reflected accurately in client guides such as JEI and Jade).

Set `enableBarkDrops=false` to keep log stripping without dropping Tree Bark. Provide another source for tanning if you disable bark, and check early cordage recipes if you disable fibre. These switches leave ingredients and recipes registered.

- Use `config/firstworks-server.toml` in the game or dedicated-server directory for instance-wide settings.
- For a world override, use `saves/<world>/serverconfig/firstworks-server.toml` in singleplayer or `<level-name>/serverconfig/firstworks-server.toml` on a dedicated server.
- Pack defaults in `defaultconfigs/firstworks-server.toml` seed new config files. See [NeoForge configuration types](https://docs.neoforged.net/docs/1.21.1/misc/config/#configuration-types).

### Configuration Options Table

| Option Key | Type | Default | Range | Description |
| :--- | :--- | :--- | :--- | :--- |
| `replaceAnimalLeatherDrops` | Boolean | `true` | `true / false` | Replaces vanilla leather drops with `firstworks:raw_hide` for tagged entities and rewrites 4-rabbit-hide crafting. |
| `addAnimalBoneDrops` | Boolean | `true` | `true / false` | Adds 1–2 bones to vertebrate entities in `#firstworks:drops_bones`. |
| `bindVanillaToolRecipes` | Boolean | `true` | `true / false` | Master toggle requiring bindings for vanilla wooden/stone/metal/diamond tools. |
| `bindPrimitiveVanillaTools` | Boolean | `true` | `true / false` | Requires `#firstworks:primitive_bindings` for wooden and stone tools. |
| `bindMetalVanillaTools` | Boolean | `true` | `true / false` | Requires one Copper Fastener and `#firstworks:strong_bindings` for iron, gold, and diamond tools. Iron shears use a fastener without a binding. |
| `enableTextileProgression` | Boolean | `true` | `true / false` | Replaces wool drops with raw fleece, disables String-to-Wool, and requires Cloth/Clean Wool for beds. |
| `enableMasonryProgression` | Boolean | `true` | `true / false` | Replaces vanilla brick progression with mortar-bound brick blocks. When off, keeps vanilla brick recipes. Molding, firing and wet mortar always remain available. Reload datapacks or restart. |
| `enableGrainProgression` | Boolean | `true` | `true / false` | When enabled, rewrites the winning `minecraft:bread`, `minecraft:cookie`, and `minecraft:cake` recipes to require `#c:doughs/wheat` / `#c:flours/wheat`. When disabled, Firstworks leaves those recipe IDs untouched so vanilla or another datapack/mod can own them. |
| `enablePrimitiveCopperProgression` | Boolean | `true` | `true / false` | Replaces `minecraft:furnace` with the Copper Fastener recipe and removes six vanilla copper cooking IDs. Disable to retain winning pack recipes at those IDs. Independent of masonry. Reload datapacks or restart. |
| `enableAmbientCooling` | Boolean | `true` | `true / false` | Scale air cooling by biome temperature. |
| `requireHeatProtection` | Boolean | `true` | `true / false` | Master switch for hot pickup restrictions and inventory burns. |
| `hotHandlingThresholdCelsius` | Integer | `500` | `21–5000` | First temperature in °C at which manual collection and dropped-item pickup require protection. |
| `rainFillsBarrels` | Boolean | `true` | `true / false` | Allows rain to gradually fill open barrels with water during precipitation events. |
| `rainFillAmount` | Integer | `100` | `1 – 4000` | Millibuckets of water gathered per precipitation event. |
| `charcoalCarbonizeDuration` | Integer | `6000` | `20 – 72000` | Ticks required for a sealed mound to carbonize (default: 5 minutes / 6000 ticks). |
| `charcoalMinLogs` | Integer | `4` | `4 – 64` | Minimum number of connected logs required for a valid charcoal mound (default: 4). |
| `charcoalMaxLogs` | Integer | `64` | `4 – 256` | Maximum connected logs allowed in a single charcoal mound (default: 64). |
| `charcoalSealWindow` | Integer | `1200` | `20 – 6000` | Ticks allowed to seal the opening after ignition before charge fails (default: 60s / 1200 ticks). |
| `charcoalNormalYield` | Double | `0.75` | `0.05 – 1.0` | Charcoal multiplier when mound finishes without breach (default: 75% yield). |
| `charcoalBreachedYield` | Double | `0.25` | `0.0 – 1.0` | Charcoal multiplier if mound is breached during carbonization (default: 25% yield). |
| `plantFibreHandChance` | Double | `0.30` | `0.0 – 1.0` | Chance to gather Plant Fibre with an empty hand or non-knife tool (default: 30%). |
| `requireTongsForPickup` | Boolean | `true` | `true / false` | Disable to permit bare pickup while retaining burns. Equipped empty tongs still collect hot workpieces. |
| `burnDamageMultiplier` | Double | `1.0` | `0–10` | Scale temperature-based damage after the base cap of 8 health points. Zero disables inventory burns. |
| `burnIntervalTicks` | Integer | `20` | `10–1200` | Server ticks between burn checks. Exposure uses the hottest unprotected workpiece. |
| `workHud` | Boolean | `true` | `true / false` | Show icons, work progress, stage and mapped Use control. Client only. |
| `mortarTapPreference` | Integer | `0` | `0–20` | Client preference in ticks. Zero follows the server default. |
| `mortarTapMin` / `mortarTapMax` | Integer | `1` / `20` | `1–20` | Server bounds for tap timing. Set both equal to enforce a fixed duration. |
| `mortarTapTicks` | Integer | `6` | `1–20` | Maximum server-held Use ticks counted as a handheld mortar tap; longer input grinds. Sampled at gesture start. |
| `quernManualWorkPerCrank` | Integer | `5` | `1 – 100` | Work progress added per manual empty-hand crank of the Quern. |
| `defaultMaxHeatCelsius` | Integer | `1000` | 21–5000 | Maximum °C for heatable items without an override. |
| `itemMaxHeatCelsius` | String list | [Five overrides](#unified-temperature-configuration) | `namespace:item=degrees` | Last matching entry wins. An empty list clears the overrides. |
| `crucibleBaseTemperature` | Integer | `800` | 21–5000 | Unassisted ceiling in °C. |
| `crucibleBoostTemperature` | Integer | `1150` | 21–5000 | Assisted ceiling in °C, at least the base. |
| `crucibleHeatingRate` | Double | `1` | 0.01–100 | Degrees Celsius gained per burning tick below the ceiling. |
| `stationCoolingRate` | Double | `0.25` | 0.01–100 | Degrees Celsius lost per idle crucible tick. |
| `kilnHeatingTicks` | Integer | `600` | 20–72000 | Ticks from ambient to maximum for one item. |
| `enableBarkDrops` | Boolean | `true` | true/false | Drop Tree Bark when stripping logs. Stripping and tool wear remain unchanged. |
| `enablePlantFibreDrops` | Boolean | `true` | true/false | Drop Plant Fibre from tagged plants, including knife harvests. |
| `enableResinScarring` | Boolean | `true` | true/false | Allow new knife cuts. Existing resin scars and taps still work. |
| `enableAirAutomation` | Boolean | `true` | true/false | Expose compressed air to external fluid handlers. |
| `bellowsCapacity` | Integer | `500` | 1–10000 | mB per Bellows. |
| `airPipeCapacity` | Integer | `100` | 1–10000 | mB per pipe. |
| `smelterAirCapacity` | Integer | `250` | 1–10000 | mB per Smelter. |
| `bellowsProduction` | Integer | `250` | 1–10000 | Maximum mB per stroke. |
| `airUseLow` | Integer | `4` | 1–10000 | mB/s from the base ceiling to below 950°C. |
| `airUseMedium` | Integer | `6` | 1–10000 | mB/s from 950°C to below 1050°C. |
| `airUseHigh` | Integer | `10` | 1–10000 | mB/s at 1050°C and above. |
| `bellowsCooldownTicks` | Integer | `20` | 1–1200 | Minimum interval between blows on the same Bellows. |
| `bellowsFoodCost` | Integer | `1` | 0–20 | Food points per successful survival blow. |

### Client options

Edit `config/firstworks-client.toml` on each client.

| Key | Default | Effect |
| --- | --- | --- |
| `loomInputAssistance` | `false` | Hold Use without moving the aim across the shuttle. |
| `heatTemperatureUnit` | `CELSIUS` | Also accepts `FAHRENHEIT` and `KELVIN`. Only the display changes. |
| `discoverModdedBark` | `true` | Discover modded wood textures for bark. Reload resources after changing it. |

---

### Air Pipe networks

Air Pipe and Unfired Air Pipe keep their registry IDs `firstworks:tuyere` and `firstworks:unfired_tuyere`. Fire the unfired piece before placing it. Pipes connect on all six faces. The nozzle is the only Bellows connection. Only Smelters receive air.

A stroke shares air across lit Smelters, starting with the lowest reserves. Excess stays in the pipes and then the Bellows. Each scan visits up to 256 loaded pipes. Breaking a pipe vents only its own contents. Individual buffers survive reloads. Old boost timers start with empty buffers after upgrading.

External fluid systems can extract from the nozzle, insert into the Smelter and transfer in either direction through pipes. Pipes expose up to their combined capacity, backed by connected Bellows. Inputs accept firstworks:compressed_air and, on versions with fluid tags, fluids in #firstworks:compressed_air. Extraction always returns Firstworks compressed air. Disable `enableAirAutomation` to keep only the built-in network. Reopen the world or restart the server after changing this switch or the air capacities so external connections are rebuilt.

### Workshop sounds and charcoal

A resource pack can replace one cue by providing a mono Vorbis file at the same path, such as
`assets/firstworks/sounds/spin.ogg` for the spindle. The event list and subtitle keys are in
`assets/firstworks/sounds.json`. Keep repeated tool sounds short so consecutive actions remain distinct.
All four Charcoal Pile heights share `assets/firstworks/textures/block/charcoal_pile.png`, including break particles.

### Custom tool types

All six builds read `config/firstworks/tools.json` at startup. Install the same file on the server and all clients, then restart. Keep IDs stable once a world uses the items. Model, language and recipe changes use the normal resource or data reload workflow.

```json
[
  {"id":"ash_spindle","kind":"spindle","durability":240,"duration_scale":0.8},
  {"id":"slate_hammer","kind":"hammer","durability":360},
  {"id":"smith_tongs","kind":"tongs","durability":256}
]
```

- Use unique, unused paths starting with a lowercase letter, followed by lowercase letters, digits or underscores, up to 63 characters. Firstworks adds its namespace, so the first example is `firstworks:ash_spindle`. Durability is an integer from 2 through 32767.
- Spindles share spinning recipes and hooks. Only spindles accept `duration_scale` (0.1 through 100, default 1). The game rounds to the nearest tick with a minimum of one. At 0.8, a 32-tick recipe takes 26 ticks.
- Registered hammers work directly on the Stone Anvil. For an existing external hammer on modern builds, use the `firstworks:hammers` item tag. Add registered hammers to that tag as well if another mod checks tag membership.
- Tongs use the same single-workpiece storage, heat, transfer, tooltips and durability rules as Primitive Tongs. Custom tongs work in either hand without adding them to `#firstworks:heat_protection`. A carried item renders at the standard jaw position. Use the bundled tongs model as a reference for alignment.
- Provide crafting or acquisition recipes separately. This leaves progression under pack control. Test with `/give @p firstworks:ash_spindle`.

See the [sample files](examples/custom-tools/README.md) for a sprite hammer, animated spindle, modeled tongs and 26.x client definitions. The work HUD switch is in `firstworks-client.toml` on 1.21.1 and `config/firstworks.properties` on the other builds.

## 2. Public Tags Reference

Firstworks exposes data-driven tags for extensible pack integration. Below are the exact shipped default contents for each tag:

### Item Tags (`data/firstworks/tags/item/`)

| Tag | Shipped Default Items | Purpose |
| :--- | :--- | :--- |
| `#firstworks:primitive_knives` | `firstworks:bone_knife`, `firstworks:flint_knife`, `firstworks:copper_knife` | Tools recognized for hide scraping, guaranteed fibre harvesting, and other primitive knife interactions. |
| `#firstworks:primitive_bindings` | `firstworks:crude_cordage`, `firstworks:rope` | Items accepted as bindings for wooden, stone, bone, and flint tools. |
| `#firstworks:strong_bindings` | `firstworks:rope`, `firstworks:hafting_compound` | Used by the existing optional vanilla metal tool rewrite. Firstworks hafted tools require Hafting Compound directly. |
| `#firstworks:resin_tapping_tools` | `firstworks:resin_tap` | Additional tools for cutting and refreshing scars. The built-in tap installs on a scar. Primitive knives are accepted separately. |
| `#firstworks:hammers` | `firstworks:stone_hammer`, `firstworks:copper_hammer` | Hammer-role tools that advance Stone Anvil work. |
| `#firstworks:refractory_materials` | `firstworks:grog`, `firstworks:refractory_clay`, `firstworks:refractory_brick` | Shared refractory-material classification for workshop extension. |
| `#firstworks:primitive_copper` | `firstworks:cast_copper_billet`, `firstworks:annealed_copper_billet`, `minecraft:copper_ingot`, `firstworks:copper_plate`, `firstworks:copper_fasteners`, `firstworks:copper_knife` | Firstworks primitive-copper chain and products that precede mature metallurgy. |
| `#firstworks:workstation_igniters` | `firstworks:fire_starter`, `minecraft:flint_and_steel`, `minecraft:fire_charge` | Ignition fallback for items without NeoForge `FIRESTARTER_LIGHT`. Damageable items cost one durability; other items cost one item on successful ignition. |
| `#firstworks:crucible_furnace_fuels` | `minecraft:coal`, `minecraft:charcoal` | Legacy compatibility tag. Fuel acceptance now follows native furnace burn values. |
| `#firstworks:charcoal_igniters` | `firstworks:fire_starter`, `minecraft:flint_and_steel`, `minecraft:fire_charge` | Extra mound igniters alongside the native fire-starting ability. |
| `#firstworks:raw_hides` | `firstworks:raw_hide` | Raw hide items removed during animal drop normalization before adding `firstworks:raw_hide`. Packs integrating third-party animal mods should add items like `naturalist:hide` here. |
| `#firstworks:tree_bark` | `firstworks:tree_bark` | Stripped bark items used for brewing tannin solution in barrels. |
| `#firstworks:barrels` | All barrel item variants | Item classification for barrel workstations. |
| `#firstworks:looms` | All loom item variants | Item classification for loom workstations. |
| `#firstworks:wooden_looms` | The eleven bundled loom items | Separate item tag with the same shipped members as `#firstworks:looms`. |
| `#firstworks:heat_protection` | `firstworks:primitive_tongs`, `firstworks:copper_tongs` | Offhand protection or tagged armor for [hot handling](#cooling-and-hot-handling-0017). |
| `#firstworks:heatable_items` | Copper billets, the iron billet, `firstworks:copper_plate` and `minecraft:copper_ingot` | Additional items eligible for heating. |
| `#firstworks:lime_sources/mineral` | `minecraft:calcite` | Mineral lime source. |
| `#firstworks:lime_sources/large_shell` | `minecraft:nautilus_shell` | Large shell lime source. |
| `#firstworks:lime_sources/small_shell` | Empty | Add small shells for [lime production](#carbonate-inputs). |
| `#firstworks:lime_sources/eggs` | `minecraft:egg`, optional `minecraft:blue_egg` and `minecraft:brown_egg` | Mortar and Quern ingredients for crushed eggshells. |

### Common NeoForge Tags (`data/c/tags/item/`)

Firstworks participates in the `c` (Common Tags) interoperability namespace so compatible third-party materials plug into Firstworks progression without recipe edits:

| Tag | Shipped Default Items | Purpose |
| :--- | :--- | :--- |
| `#c:flours` | `firstworks:flour` | Any ground-grain flour accepted by flour consumers. |
| `#c:flours/wheat` | `firstworks:flour` | Wheat flour accepted by dough recipes and the runtime Cake progression rewrite. |
| `#c:doughs` | `firstworks:dough` | Any raw dough accepted by dough consumers. |
| `#c:doughs/wheat` | `firstworks:dough` | Wheat dough accepted by Firstworks bread cooking recipes and the runtime Bread/Cookie progression rewrites. |
| `#c:cloths` | `firstworks:cloth` | Cloth classification. |
| `#c:fibers` | `firstworks:plant_fibre`, `firstworks:retted_fibre` | Fibre classification. |
| `#c:ropes` | `firstworks:crude_cordage`, `firstworks:rope` | Cordage classification. |
| `#c:strings` | Firstworks adds `firstworks:twine` alongside vanilla string from NeoForge. | String-compatible materials accepted by the Basket, Rope, and Cloth recipes. Add compatible third-party string materials here. |

**Intended rule:** third-party mods and datapacks that add their own flour or wheat dough should add those items to these common tags rather than hardcoding `firstworks:flour` / `firstworks:dough` into replacement recipes. Firstworks recipes and enabled runtime rewrites match by tag, so tagged foreign items work automatically (e.g. a rice flour mod adds its item to `#c:flours`, a modpack reroutes a mod's wheat dough through `#c:doughs/wheat` to bake with Firstworks bread recipes).

### Block Tags (`data/firstworks/tags/block/`)

| Tag | Shipped Default Blocks | Purpose |
| :--- | :--- | :--- |
| `#firstworks:resin_trees` | `#minecraft:spruce_logs`, `#minecraft:jungle_logs` | Living/log blocks that can receive renewable resin scars. |
| `#firstworks:charcoal_woods` | `#minecraft:logs_that_burn` | Blocks accepted as fuel logs in charcoal mounds. Non-burning woods are excluded. |
| `#firstworks:charcoal_sealants` | `minecraft:dirt`, `minecraft:grass_block`, `minecraft:coarse_dirt`, `minecraft:rooted_dirt`, `minecraft:podzol`, `minecraft:mud`, `minecraft:clay` | Airtight casing blocks required to seal charcoal mounds. |
| `#firstworks:plant_fibre_sources` | `minecraft:short_grass`, `minecraft:fern` | Single-tall vegetation providing plant fibre (30% hand chance, 100% knife chance). |
| `#firstworks:double_plant_fibre_sources` | `minecraft:tall_grass`, `minecraft:large_fern` | Double-tall vegetation providing double plant fibre. |
| `#firstworks:barrels` | All barrel block variants | Block classification for barrel workstations. |
| `#firstworks:looms` | All loom block variants | Block classification for loom workstations. |

### Entity Type Tags (`data/firstworks/tags/entity_type/`)

| Tag | Shipped Default Entities | Purpose |
| :--- | :--- | :--- |
| `#firstworks:drops_bones` | Vertebrate animals (cow, sheep, pig, chicken, horse, donkey, mule, wolf, cat, etc.) | Entities that drop 1–2 bones on death when `addAnimalBoneDrops` is enabled. |
| `#firstworks:no_bone_drops` | `minecraft:squid`, `minecraft:glow_squid`, `minecraft:bee`, `minecraft:allay`, `minecraft:skeleton_horse`, `minecraft:zombie_horse` | Packmaker veto tag excluding specific entities from bone drops regardless of fallback rules. |
| `#firstworks:leather_drops_as_raw_hide` | `minecraft:cow`, `minecraft:mooshroom`, `minecraft:horse`, `minecraft:donkey`, `minecraft:mule`, `minecraft:llama`, `minecraft:trader_llama` | Entities whose vanilla leather drops are replaced with raw hide. |
| `#firstworks:no_raw_hide_drops` | *(Empty by default)* | Packmaker veto tag excluding specific entities from hide replacement. |

---

## 3. Animal Material Profiles

Fine-grained animal drop configurations can be defined under `data/<namespace>/firstworks/animal_materials/<name>.json`.

### Precedence Order
1. **Exclusion Tags (`#firstworks:no_*`)**: Highest priority veto. If an entity is present in `#firstworks:no_bone_drops` or `#firstworks:no_raw_hide_drops`, Firstworks will not modify those drops.
2. **Animal Material Profiles (`animal_materials/*.json`)**: Per-entity configured min/max bone and hide counts with Looting bonus.
3. **Fallback Tags (`#firstworks:drops_bones`, `#firstworks:leather_drops_as_raw_hide`)**: Generic 1–2 drop rules.
4. **Unmodified Vanilla/Modded**: No changes applied.

### Profile Schema Example
`data/examplemod/firstworks/animal_materials/bison.json`:
```json
{
  "entity": "naturalist:bison",
  "bones": {
    "min": 2,
    "max": 5,
    "looting_bonus": 1
  },
  "hide": {
    "min": 2,
    "max": 4,
    "looting_bonus": 1
  }
}
```
*Note: When a profile defines `hide`, Firstworks automatically removes any vanilla `minecraft:leather` or modded raw hides matching `#firstworks:raw_hides` before adding the profile-defined amount, preventing duplicate drops.*

---

## 4. Datapack Recipe Types & JSON Schemas

### 1. Barrel Processing (`firstworks:barrel_processing`)
Processes items and/or fluids over time in a sealed or open barrel.
`data/example/recipe/tan_hide.json`:
```json
{
  "type": "firstworks:barrel_processing",
  "ingredient": { "item": "firstworks:scraped_hide" },
  "input_count": 1,
  "fluid": "firstworks:tannin_solution",
  "fluid_amount": 250,
  "result": { "id": "firstworks:tannin_soaked_hide", "count": 1 },
  "output_fluid": "minecraft:water",
  "output_fluid_amount": 250,
  "duration": 1200,
  "sealed": true
}
```

An item result can have one additional `byproduct` stack alongside an optional fluid output. Use a plain item ID and count for cross-version recipes. Omit `byproduct_chance` for a guaranteed secondary output or use a probability greater than zero and at most one. Each completed recipe unit rolls once. Simulation, loading and cancellation never roll. The barrel limits the batch to fit the maximum possible yield and waits for both item stacks to be removed before starting again.

```json
{
  "type": "firstworks:barrel_processing",
  "ingredient": {
    "item": "minecraft:raw_iron"
  },
  "fluid": "minecraft:water",
  "fluid_amount": 250,
  "result": {
    "id": "firstworks:washed_iron"
  },
  "duration": 600,
  "sealed": true,
  "byproduct": {
    "id": "firstworks:raw_ochre"
  },
  "byproduct_chance": 0.25
}
```

### 2. Loom Weaving (`firstworks:loom_weaving`)
`data/example/recipe/weave_cloth.json`:
```json
{
  "type": "firstworks:loom_weaving",
  "ingredient": { "tag": "c:strings" },
  "input_count": 4,
  "result": { "id": "firstworks:cloth", "count": 1 },
  "strokes": 8,
  "weaving": { "pattern": ["A", "A", "B", "B"], "passes": 8 }
}
```

`weaving` is optional. Its `pattern` accepts 1–16 entries (`"A"` or `"B"`) and repeats for successive successful shuttle passes. `weaving.passes` optionally overrides `strokes` (1–64); without it, the existing `strokes` value is preserved. The pattern controls internal thread animation only; it adds no player action and is not shown in JEI. Recipes without `weaving` use alternating thread positions. Built-in cloth uses four passes.

Use thread on the loom to load up to one stack in a single action. Empty-hand held Use grabs the visible shuttle; guide your aim horizontally to carry the weft across. The grip survives gaps in the frame and delayed samples; another player can take over a stale grip at the actual shuttle. Each crossing takes at least eight held server samples, followed by six packing ticks; only packing completion credits the row and swaps the shuttle side. Ordinary clicks cannot advance weaving. Release pauses a partial crossing; saves preserve its position and any pending packing. Sneak-use returns thread and resets work. Item insertion is rejected during an active batch. The client option `loomInputAssistance` in `firstworks-client.toml` replaces aim movement with held input at the same maximum speed and with the same outputs. Finished output waits in the loom; release the shuttle and right-click the frame, even with thread in hand, to collect it without resetting the current batch. Item transfer remains automatable; mechanical input still requires a player. Starting/completed KubeJS events remain available, and the starting event fires once per batch. `event.loom.getShed()` and `event.loom.isShuttleRight()` expose the mechanism state. The old instantaneous `weave` and manual `changeShed` scripting methods have been removed; recipes retain their existing pattern/pass format.

### 3. Hand Spinning (`firstworks:spinning`)
Hold a Hand Spindle or Copper Spindle in your main hand with input in your offhand. Both use the same recipes and hooks. Base spinning duration is 1 to 72,000 ticks before the spindle speed modifier. Copper rounds 75% of the configured duration to the nearest tick, with a one-tick minimum. Durability is 128 batches for wood and 256 for copper.
The bundled `firstworks:spin_twine` uses two Retted Fibre for two Twine in 32 ticks. To change its duration to 40 ticks, override `data/firstworks/recipe/spin_twine.json` in a higher-priority datapack. A different namespace would add a competing recipe.
```json
{
  "type": "firstworks:spinning",
  "ingredient": { "item": "firstworks:retted_fibre" },
  "input_count": 2,
  "result": { "id": "firstworks:twine", "count": 2 },
  "duration": 40
}
```

### 4. Brick Molding (`firstworks:brick_molding`)
`data/example/recipe/mold_unfired_brick.json`:
```json
{
  "type": "firstworks:brick_molding",
  "ingredient": { "item": "minecraft:clay_ball" },
  "input_count": 1,
  "result": { "id": "firstworks:unfired_clay_brick", "count": 1 },
  "presses": 2
}
```

### 5. Mortar Grinding (`firstworks:mortar_grinding`)
Handheld processing: main-hand mortar, offhand input; tap Use to crush and hold Use to grind. The same recipe stages are used by legacy placed mortars (sneak-use to place). Completion consumes ingredients and one of 128 durability points in survival. Placed operation does not charge handheld durability.
`data/example/recipe/grind_ochre.json`:
```json
{
  "type": "firstworks:mortar_grinding",
  "ingredient": { "item": "firstworks:raw_ochre" },
  "input_count": 1,
  "result": { "id": "firstworks:ground_ochre", "count": 2 },
  "duration": 48
}
```

### 6. Quern Grinding (`firstworks:quern_grinding`)
Hand-operated bulk grinding workstation.
`data/firstworks/recipe/quern_wheat_flour.json`:
```json
{
  "type": "firstworks:quern_grinding",
  "ingredient": { "item": "minecraft:wheat" },
  "input_count": 4,
  "result": { "id": "firstworks:flour", "count": 4 },
  "work": 60
}
```

| Field | Type | Default | Description |
| :--- | :--- | :--- | :--- |
| `ingredient` | Ingredient | *(required)* | Input item matcher, matched independently of batch size. |
| `input_count` | Int `1–64` | `1` | Batch size consumed per completion. Items are inserted one at a time until the batch is full. |
| `result` | Item Stack | *(required)* | Output produced when the batch completes. |
| `work` | Int `1–72000` | `60` | Total processing effort required per batch. |
| `priority` | Int | `0` | When several quern recipes match the same ingredient, the highest `priority` wins. Ties break by recipe id, so overlapping matchers resolve deterministically without requiring mutually exclusive ingredients. |

**Work-based manual model.** Recipe `work` is the hand-labor required for one batch. The global config controls how much work each player crank contributes:

```
recipe.work ÷ quernManualWorkPerCrank = required player cranks
```

For the shipped Wheat recipe, `60 work ÷ 5 work per crank = 12 cranks` at the default config. Packs can change the labor rate without rewriting every recipe.

The bundled quern recipes cover all standard mortar ingredients. Four matching eggs yield two Crushed Eggshells for 25 work, one bone yields four Bone Meal for 30 work, and one charcoal yields three Charcoal Powder for 35 work. Override `firstworks:quern_eggshells`, `firstworks:quern_bone` and `firstworks:quern_charcoal` to rebalance them. Custom mortar recipes need their own `firstworks:quern_grinding` recipes so packs can control progression independently.

The Quern is intentionally player-operated. Item transfer can be automated, but grinding cannot: hoppers and pipes may load a valid batch and extract its finished result, while a player must still turn the crank to provide every unit of processing work.

**Ingredient Exclusivity:** because the quern matches ingredients independently of stack size to allow incremental 1-by-1 loading, recipes historically had to define mutually exclusive ingredient sets. That restriction is lifted: when multiple quern recipes match the same input, the one with the highest `priority` is selected (ties break by recipe id). Packmakers can now intentionally layer quern recipes that share an ingredient (for example a high-`priority` special output over a low-`priority` fallback) without a pack bug.

**Visual speed:** the grinding stone's rotation advances in proportion to the work applied per crank, so a higher `quernManualWorkPerCrank` (more work per turn) visibly spins the quern faster. The balance is unchanged — the `work` field on each recipe is still the single universal labor measure, and there are no per-source `manual_work` / `animal_duration` / `mechanical_duration` fields. (Per-source drive metadata such as a mechanical drive spinning faster than an animal wheel is not part of this release; the rate-to-rotation scaling above is the supported knob.)

### 7. Workshop Processing (`firstworks:workshop_processing`)
Stone/Copper workshop stations use one shared recipe type with a station selector. Full interaction and extension details live in [`STONE_COPPER_WORKSHOP.md`](STONE_COPPER_WORKSHOP.md).

```json
{
  "type": "firstworks:workshop_processing",
  "station": "crucible_furnace",
  "ingredient": { "item": "minecraft:raw_copper" },
  "input_count": 3,
  "catalyst": { "item": "firstworks:casting_mold" },
  "catalyst_count": 1,
  "consume_catalyst": false,
  "result": { "id": "firstworks:cast_copper_billet" },
  "work": 240,
  "priority": 0
}
```

| Field | Type | Default | Description |
| :--- | :--- | :--- | :--- |
| `station` | String | *(required)* | `pottery_wheel`, `stone_anvil`, or `crucible_furnace`. Unknown values fail recipe loading. |
| `ingredient` | Ingredient | *(required)* | Primary input matcher. |
| `input_count` | Int `1–64` | `1` | Required/consumed primary-input count. |
| `catalyst` | Ingredient | *(omitted)* | Optional tool/mold/catalyst. Declared-empty ingredients remain required and therefore match nothing. |
| `catalyst_count` | Int `1–64` | `1` | Required catalyst count. Non-default values require a declared catalyst. |
| `consume_catalyst` | Boolean | `false` | Whether the declared catalyst is consumed. `true` requires a catalyst. |
| `result` | Item Stack | *(required)* | Output produced on completion. |
| `work` | Int `1–72000` | `20` | Manual actions for manual stations or ticks for the Smelter. |
| `priority` | Int | `0` | Explicit overlap priority. Higher values win, followed by larger batches and then catalyst-specific recipes. On the Stone Anvil, distinct opening strikes can select between tied forging recipes. Recipe ID breaks remaining ties. The first successful strike locks the choice. |
| `required_temperature` | Int `0–5000` | `1085` | Crucible processing threshold in °C. |
| `result_heat` | String | `station` | Use capped station heat on eligible crucible results or `none` to preserve the result stack’s own state. |
| `forge` | Object | Omitted | Stone Anvil only. [Ordered actions](#stone-anvil-ordered-forging-and-workability) determine the work count when present. |

Use `catalyst_count: 1` for the Smelter because only one catalyst fits. KubeJS supports `.requiredTemperature(value)`. Use `event.custom` for `result_heat` or `forge`, which the bundled builder schema omits.

### 8. Cooling treatments (`firstworks:cooling_treatment`)

The [treatment schema and example](#cooling-treatment-recipes) describe temperature thresholds, medium selection and output changes. [Cooling profiles](#cooling-medium-profiles) are separate datapack resources.

### Special crafting recipes

These four serializers use the crafting grid. The bundled JSON contains only a `type` field. The Java implementation determines the inputs and result. To change those rules, replace the recipe ID with a suitable alternative.

| Recipe ID | Serializer | Bundled behavior |
| --- | --- | --- |
| `firstworks:scraped_hide` | `firstworks:scraping` | One Soaked Hide and a primitive knife yield one Scraped Hide. A damageable knife takes one wear and returns unless it breaks. |
| `firstworks:fleece_dyeing` | `firstworks:fleece_dyeing` | Combine one dye with one to eight slots of Raw Fleece or Clean Wool. Use a single material type. Each occupied material slot contributes one recolored item. |
| `firstworks:wool_block` | `firstworks:wool_block` | Four slots of matching Clean Wool yield one wool block of that color. |
| `firstworks:textile_bed` | `firstworks:textile_bed` | With textile progression enabled, fill the top row with Cloth, the middle with matching Clean Wool and the bottom with planks. The bed takes the wool color. |

---

## 5. KubeJS Integration

### Custom Wood Type Registration
In a **startup script** (`kubejs/startup_scripts/wood.js`):
```js
StartupEvents.registry('block', event => {
  Firstworks.registerWoodType(event, 'kubejs:redwood', {
    planks: 'examplemod:redwood_planks',
    slab: 'examplemod:redwood_slab',
    log: 'examplemod:redwood_log',
    strippedLog: 'examplemod:stripped_redwood_log',
    displayName: 'Redwood'
  })
})
```
*Automatically registers matching `kubejs:redwood_barrel` and `kubejs:redwood_loom` blocks, items, blockstates, models, loot tables, recipes, and JEI/Jade integration.*

### KubeJS Recipe Registration
In a **server script** (`kubejs/server_scripts/recipes.js`), register Firstworks recipes using standard `event.custom({...})`:

```js
ServerEvents.recipes(event => {
  // 1. Barrel Processing
  event.custom({
    type: 'firstworks:barrel_processing',
    ingredient: { item: 'firstworks:scraped_hide' },
    input_count: 1,
    fluid: 'firstworks:tannin_solution',
    fluid_amount: 250,
    result: { id: 'firstworks:tannin_soaked_hide', count: 1 },
    output_fluid: 'minecraft:water',
    output_fluid_amount: 250,
    duration: 1200,
    sealed: true
  }).id('custom:tan_hide')

  // 2. Loom Weaving
  event.custom({
    type: 'firstworks:loom_weaving',
    ingredient: { item: 'firstworks:twine' },
    input_count: 4,
    result: { id: 'firstworks:cloth', count: 1 },
    strokes: 16
  }).id('custom:weave_cloth')

  // 3. Hand Spinning
  event.custom({
    type: 'firstworks:spinning',
    ingredient: { item: 'firstworks:retted_fibre' },
    input_count: 2,
    result: { id: 'firstworks:twine', count: 2 },
    duration: 40
  }).id('custom:spin_twine')

  // 4. Brick Molding
  event.custom({
    type: 'firstworks:brick_molding',
    ingredient: { item: 'minecraft:clay_ball' },
    input_count: 1,
    result: { id: 'firstworks:unfired_clay_brick', count: 1 },
    presses: 2
  }).id('custom:mold_brick')

  // 5. Mortar Grinding
  event.custom({
    type: 'firstworks:mortar_grinding',
    ingredient: { item: 'firstworks:raw_ochre' },
    input_count: 1,
    result: { id: 'firstworks:ground_ochre', count: 2 },
    duration: 48
  }).id('custom:grind_ochre')

  // 6. Quern Grinding
  event.custom({
    type: 'firstworks:quern_grinding',
    ingredient: { item: 'minecraft:wheat' },
    input_count: 4,
    result: {
      id: 'firstworks:flour',
      count: 4
    },
    work: 60
  }).id('example:wheat_flour')

  // 7. Workshop Processing
  event.custom({
    type: 'firstworks:workshop_processing',
    station: 'stone_anvil',
    ingredient: { item: 'firstworks:annealed_copper_billet' },
    result: { id: 'minecraft:copper_ingot' },
    work: 8,
    priority: 0
  }).id('example:work_copper')
})
```

### KubeJS Event Handlers & Payload Fields

All process events support `event.cancel()` on `*Starting` handlers to dynamically veto an operation.

```js
// 1. Barrel Processing
FirstworksEvents.barrelProcessStarting(event => {
  // Guaranteed properties:
  // event.level        (ServerLevel)
  // event.pos          (BlockPos)
  // event.barrel       (BarrelBlockEntity)
  // event.recipeId     (ResourceLocation)
  // event.recipe       (BarrelRecipe)
  // event.input        (ItemStack copy)
  // event.inputFluid   (FluidStack copy)
  // event.result       (ItemStack copy)
  // event.outputFluid  (FluidStack copy)
  // event.cancel()
})
FirstworksEvents.barrelProcessCompleted(event => {
  console.info(`Barrel completed ${event.recipeId} at ${event.pos}`)
})

// 2. Loom Weaving
FirstworksEvents.loomWeavingStarting(event => {
  // Guaranteed properties:
  // event.level     (ServerLevel)
  // event.pos       (BlockPos)
  // event.loom      (LoomBlockEntity)
  // event.recipeId  (ResourceLocation)
  // event.recipe    (LoomRecipe)
  // event.input     (ItemStack copy)
  // event.result    (ItemStack copy)
  // event.cancel()
})
FirstworksEvents.loomWeavingCompleted(event => {
  console.info(`Wove ${event.result} at ${event.pos}`)
})

// 3. Spindle Spinning
FirstworksEvents.spindleSpinningStarting(event => {
  // Guaranteed properties:
  // event.level     (ServerLevel)
  // event.player    (Player)
  // event.recipeId  (ResourceLocation)
  // event.recipe    (SpinningRecipe)
  // event.input     (ItemStack copy)
  // event.result    (ItemStack copy)
  // event.cancel()
})
FirstworksEvents.spindleSpinningCompleted(event => {
  console.info(`${event.player.name.string} spun ${event.result}`)
})

// 4. Brick Molding
FirstworksEvents.brickMoldingStarting(event => {
  // Guaranteed properties:
  // event.level     (ServerLevel)
  // event.pos       (BlockPos)
  // event.mold      (BrickMoldBlockEntity)
  // event.recipeId  (ResourceLocation)
  // event.recipe    (BrickMoldingRecipe)
  // event.input     (ItemStack copy)
  // event.result    (ItemStack copy)
  // event.cancel()
})
FirstworksEvents.brickMoldingCompleted(event => {
  console.info(`Molded ${event.result} at ${event.pos}`)
})

// 5. Mortar Grinding
FirstworksEvents.mortarGrindingStarting(event => {
  // Both handheld and legacy placed mortar processing use these events:
  // event.level     (ServerLevel)
  // event.pos       (BlockPos of placed mortar or handheld operator)
  // event.handheld  (boolean)
  // event.player    (Player for handheld; null for placed)
  // event.mortar    (MortarBlockEntity for placed; null for handheld)
  // Check event.handheld before accessing event.mortar.
  // event.recipeId  (ResourceLocation)
  // event.recipe    (MortarGrindingRecipe)
  // event.input     (ItemStack copy)
  // event.result    (ItemStack copy)
  // event.cancel()
})
FirstworksEvents.mortarGrindingCompleted(event => {
  console.info(`Mortar ground ${event.result} at ${event.pos}`)
})

// 6. Quern Grinding
FirstworksEvents.quernGrindingStarting(event => {
  // Guaranteed properties:
  // event.level     (ServerLevel)
  // event.pos       (BlockPos)
  // event.quern     (QuernBlockEntity)
  // event.recipeId  (ResourceLocation)
  // event.recipe    (QuernGrindingRecipe)
  // event.input     (ItemStack copy)
  // event.result    (ItemStack copy)
  // event.cancel()
  //
  // Fires on the first manual crank that begins a fresh batch. Cancelling
  // prevents that crank from adding progress.
})
FirstworksEvents.quernGrindingCompleted(event => {
  console.info(`Quern completed ${event.recipeId} at ${event.pos}`)
})

// 7. Workshop Processing
FirstworksEvents.workshopProcessingStarting(event => {
  // Guaranteed properties:
  // event.level      (ServerLevel)
  // event.pos        (BlockPos)
  // event.workshop   (WorkshopBlockEntity)
  // event.station    (String: pottery_wheel / stone_anvil / crucible_furnace)
  // event.recipeId   (ResourceLocation)
  // event.recipe     (WorkshopRecipe)
  // event.input      (ItemStack copy)
  // event.catalyst   (ItemStack copy)
  // event.result     (ItemStack copy)
  // event.cancel()
  //
  // Fires before the first manual work unit or the first temperature-qualified crucible processing tick.
  // Cancellation prevents recipe work; it does not extinguish an independently burning fire.
})
FirstworksEvents.workshopProcessingCompleted(event => {
  console.info(`Workshop ${event.station} completed ${event.recipeId} at ${event.pos}`)
})
```

For ticking Smelters, a cancelled workshop start is latched until relevant workshop state changes or the furnace is restoked, avoiding an event every server tick. Manual stations may retry on the next explicit player work action.

---

## 6. Automation Capabilities & Sided Behavior

- **Barrel (`firstworks:barrel`)**:
  - **Top Face**: Inserts items into input store; fills input fluid store.
  - Bottom automation extracts the main output from slot 1, the byproduct from slot 2 and fluid from the output tank. Slot 0 remains the input. Manual collection takes both item stacks together.
  - **Side Faces**: Bi-directional item transfer (input insertion / output extraction); fluid insertion into input store, output-first fluid drainage.
  - **Lid Lock**: Closing the lid locks all automated item/fluid transfer until opened.
  - **Redstone**: Rising redstone edge toggles the lid state.
- **Loom (`firstworks:loom`)**:
  - Exposes item input/output capabilities.
  - Mechanism operation requires held shuttle input. Generic repeated clicks from a fixed deployer do not complete weaving; Create-specific layouts have not been validated.
- **Brick Mold (`firstworks:brick_mold`)**:
  - All faces expose the same two-slot item handler: slot 0 accepts valid mold ingredients and slot 1 exposes completed output.
  - Create Deployer in empty-hand "Use" mode performs presses.
- **Woven Basket (`firstworks:basket`)**:
  - 9-slot primitive storage container with full automation and hopper support.
- **Mortar & Pestle (`firstworks:mortar_and_pestle`)**:
  - Exposes standard NeoForge `IItemHandler` capability (extracts output only).
- **Quern (`firstworks:quern`)**:
  - **Top Face**: Inserts raw ingredients into input slot.
  - **Bottom Face**: Extracts completed result from output slot (raw input cannot be extracted by automation).
  - **Side Faces / Unsided**: Accepts input insertion and output extraction.
  - **Processing**: Has no powered processing capability. Automated transfer does not advance work; only a player's empty-hand crank does.
- **Workshop stations (`pottery_wheel`, `stone_anvil`, `kiln`, `crucible_furnace`)**:
  - All faces expose the same four-slot handler: slot 0 input, slot 1 catalyst, slot 2 fuel, slot 3 output.
  - The Smelter catalyst slot holds exactly one item; its recipes must use `catalyst_count: 1`. Input and fuel remain stackable. Older saved catalyst stacks keep one installed item and return surplus as dropped items on the next server tick.
  - Automation can insert valid items into slots 0–2 and extract output from slot 3. The Kiln and Stone Anvil also allow workpiece extraction from slot 0. Request the entire stack when it carries forge progress. A partial request returns nothing. Fuel and catalysts cannot be extracted through the handler.
  - Normal player right-click favors recipe input/catalyst roles. On heated stations, sneak-right-click any item with a native furnace burn value forces it into slot 2, so fuel remains reachable even when a pack recipe also uses that item as input or catalyst.
  - Adding recipe input or catalyst preserves active progress and running state when the selected recipe id remains unchanged; if the insertion changes the selected recipe, processing resets before the new recipe begins. Adding reserve fuel preserves progress. The fire consumes queued fuel when its current burn period ends, even during a batch.

---

## 7. Food Recipe Overrides & Interop IDs

Firstworks can rewrite vanilla wheat-food progression at datapack sync time while keeping the recipe IDs interoperable.

**Runtime progression rewrites** (enabled by `enableGrainProgression`, default `true`):
- `minecraft:bread` — 3× `#c:doughs/wheat`
- `minecraft:cookie` — `#c:doughs/wheat` + cocoa beans → 8 cookies
- `minecraft:cake` — 3× `#c:flours/wheat` + milk buckets + sugar + egg

Firstworks **does not ship `data/minecraft/recipe/bread.json`, `cookie.json`, or `cake.json` in the full jar**. Instead, when grain progression is enabled, it replaces the winning recipes for those IDs after datapacks load. When the toggle is disabled and datapacks are reloaded/restarted, Firstworks performs no rewrite, so the vanilla recipe or whichever datapack/mod won that ID remains intact. The Quern, Flour, Dough, and `firstworks:bread_from_*` cooking recipes remain available either way.

**Firstworks dough recipes** (`data/firstworks/recipe/`):
- `firstworks:dough_from_water_bucket` — 3× `#c:flours/wheat` + water bucket → 3 dough
- `firstworks:dough_from_clay_water` — 3× `#c:flours/wheat` + `firstworks:water_clay_bucket` → 3 dough
- `firstworks:dough_from_water_bottle` — `#c:flours/wheat` + `minecraft:potion` whose potion contents are water. `strict: false` permits additional components on that Minecraft potion item; it does not match arbitrary modded water-bottle items.

**Bread cooking recipes** (input is `#c:doughs/wheat`, so tagged foreign wheat dough bakes too):
- `firstworks:bread_from_campfire_dough`
- `firstworks:bread_from_smelting_dough`
- `firstworks:bread_from_smoking_dough`

**Packmaker pattern** — when another mod owns dough production, remove its conflicting route rather than Firstworks' outputs:

```js
ServerEvents.recipes(event => {
    // Example: another mod owns dough production.
    event.remove({ id: 'somefoodmod:wheat_dough_from_water' })
})
```

Because all Firstworks routes match by common tag (`#c:flours/wheat`, `#c:doughs/wheat`), adding your own flour or dough items to those tags is usually enough — no recipe removal required. See [Common NeoForge Tags](#common-neoforge-tags-datactagsitem).

---

## 8. In-World Charcoal Mound System

- **Construction**: `charcoalMinLogs`–`charcoalMaxLogs` connected fuel blocks (`#firstworks:charcoal_woods`; defaults to 4–64 logs), encased in an airtight shell (`#firstworks:charcoal_sealants`; defaults to dirt, grass, mud, clay) leaving 1 exposed face open for ignition.
- **Candidate Detection**: Calculates shell coverage ($\ge 50\%$). Ordinary standing trees ($< 10\%$ coverage) are ignored and pass through to vanilla flint-and-steel behavior.
- **Ignition & Sealing**:
  - Right-click the exposed log with a fire-starting tool or an item in `#firstworks:charcoal_igniters`.
  - Diegetic feedback: flame & smoke burst from opening; no action-bar popup.
  - Place a sealant block into the opening within `charcoalSealWindow` (default: 60s / 1200 ticks).
  - Instant transition with gravel "whumpf" sound (protected by a 1-tick deferred check against claim cancellation races).
- **Carbonization**:
  - Carbonizes for `charcoalCarbonizeDuration` (default: 5 minutes / 6000 ticks).
  - Subtle, capped smoke leaks through exterior sealant blocks (1–3 sources/sec).
- **Materialization**:
  - Consumed logs are replaced bottom-up directly in the world with physical `firstworks:charcoal_pile` blocks storing 1–4 charcoal each.
  - Default normal yield: 75% (`charcoalNormalYield`).
  - Default breached yield: 25% (`charcoalBreachedYield`).

---

## 9. Jade & JEI Integration

- **Jade Tooltips**:
  - **Barrel**: Recipe progress, time remaining, output preview, input/output fluid stores.
  - **Loom**: Loaded threads, stroke progress, output preview.
  - **Brick Mold**: Loaded ingredient, press progress bar.
  - **Mortar & Pestle**: Empty status, loaded materials, grinding progress bar with seconds remaining, output ready alert.
  - **Quern**: Loaded batch, work progress bar, completed output alert.
  - **Charcoal Mound**: Active log count, seal countdown progress bar, carbonization progress bar, remaining time, and expected yield (resolving through the visible sealant shell).
  - **Charcoal Pile**: Stored charcoal count.
  - **Workshop stations and Bellows** show station progress, Kiln heating, Smelter temperature and airflow where relevant.
- **JEI Categories**:
  - Barrel Processing, Hand Spinning, Loom Weaving, Brick Molding, Mortar Grinding, Quern Grinding, **Workshop Processing**, Kiln Heating, Cooling Treatment, and dynamic Charcoal Mound Information guide.
  - Both spindles are catalysts for Hand Spinning, the Quern is a catalyst for Quern Grinding, the Loom block family is discovered for Loom Weaving, and the Pottery Wheel, Stone Anvil, Smelter, and Bellows are catalysts for their Workshop Processing views.
  - Smelter recipe views enumerate items with native furnace burn values, so pack-added fuels appear in JEI without code changes.

---

## 10. Migration Notes (0.0.10 → 0.0.11)

1. **Config Path Changed**: Move customizations from `config/firstworks-common.toml` to `defaultconfigs/firstworks-server.toml` (for modpacks) or `saves/<world>/serverconfig/firstworks-server.toml` (for existing worlds).
2. **Charcoal Piles in World**: Charcoal mounds now materialize physical `firstworks:charcoal_pile` blocks in the world upon completion instead of dropping item entities on uncover.
3. **Legacy Mound Migration**: Existing worlds with completed `"READY"` mounds automatically deserialize as `Phase.LEGACY_READY` and safely convert to physical charcoal piles when chunks load.

---

## 11. Migration Notes (0.0.11 → 0.0.12)

1. **Quern Introduced**: `firstworks:quern` is a new hand-operated bulk workstation, and `firstworks:quern_grinding` recipes use a `work` field (default `60`). Each empty-hand crank contributes `quernManualWorkPerCrank` work (default `5`).
2. **Flour/Dough Common Tags**: `firstworks:flour` is now tagged `#c:flours` + `#c:flours/wheat` and `firstworks:dough` is tagged `#c:doughs` + `#c:doughs/wheat`. Recipe-matching is tag-based, so foreign flour/dough items can join progression by editing tags only.
3. **Vanilla Food Overrides**: 0.0.12 introduced hard datapack overrides for `minecraft:bread`, `minecraft:cookie`, and `minecraft:cake`. In 0.0.14 those files are removed and the same progression is applied at datapack sync time only while `enableGrainProgression=true`; see [Food Recipe Overrides & Interop IDs](#7-food-recipe-overrides--interop-ids).
4. **New Materials and Recipes**: Flour, Wheat Dough, water-container dough recipes, dough cooking recipes, and the Quern recipe category are new in 0.0.12.

## 12. Migration Notes (0.0.12 → 0.0.13)

1. **Common String Inputs**: Basket, Rope, and Cloth now consume `#c:strings`, which includes vanilla String and Firstworks Twine by default. Add compatible third-party string materials to that tag.
2. **Removed Recipe IDs**: `firstworks:rope_from_string` and `firstworks:weave_cloth_from_twine` were removed because their replacements now use `#c:strings`. Datapacks and KubeJS scripts that remove or replace these IDs should be updated.
3. **Knife Behavior**: `firstworks:bone_knife` and `firstworks:flint_knife` are now dedicated knife items rather than sword items. Their registry IDs and durability values remain unchanged; ordinary block breaking no longer applies sword-style durability damage.

---

## 13. Migration Notes (0.0.13 → 0.0.14)

1. **Grain Progression Toggle**: `enableGrainProgression` (default `true`) rewrites the winning Bread/Cookie/Cake recipes to require the Firstworks flour/dough pipeline. Firstworks no longer ships hard `data/minecraft` replacements for those IDs; disabling the toggle leaves the winning datapack/mod recipes untouched after reload/restart. The Quern, Flour, and Dough items remain available either way.
2. **Quern Recipe Priority**: `firstworks:quern_grinding` gains an optional `priority` field (default `0`). When multiple quern recipes match the same ingredient, the highest `priority` wins (ties break by recipe id). The previous requirement that quern ingredient matchers be mutually exclusive is relaxed — overlapping matchers now resolve deterministically.
3. **Quern Visual Speed**: the grinding stone's rotation advances with the work applied per crank (`quernManualWorkPerCrank`); there are still no per-source labor or duration fields on recipes.
4. **Workshop Catalyst Semantics**: `firstworks:workshop_processing` distinguishes an omitted catalyst from a declared catalyst whose ingredient/tag resolves empty. Declared-empty catalysts match nothing instead of becoming catalyst-free recipes.
5. **Workshop Role Routing**: player insertion now resolves recipe roles before fuel; sneak-right-click a native furnace fuel item on a heated workshop station explicitly targets the fuel reserve. Automation retains fixed slots 0=input, 1=catalyst, 2=fuel, 3=output. Same-recipe input/catalyst top-ups preserve heated progress.
6. **Primitive Copper Progression Toggle**: `enablePrimitiveCopperProgression` defaults to `true`. Disable it and reload to retain the winning furnace crafting and copper cooking recipes. See [progression and migration](#primitive-progression-and-integration).
7. **Crucible Fuel Tag**: `#firstworks:crucible_furnace_fuels` remains a legacy compatibility tag. Runtime insertion and JEI use native furnace burn values, including modded fuels.
8. **Workshop Priority and Bounds**: `firstworks:workshop_processing` adds optional integer `priority` (default `0`). `input_count` / `catalyst_count` are `1–64`, `work` is `1–72000`, and the KubeJS schema exposes the same limits.
9. **Workshop KubeJS Lifecycle**: `workshopProcessingStarting` is cancellable before the first work unit (fuel burns independently) and `workshopProcessingCompleted` fires after output production, with level/position/station/recipe/input/catalyst/result context.


## 0.0.15 workstation interactions

### Stone Anvil: ordered forging and workability

Existing `workshop_processing` Stone Anvil recipes without `forge` retain their cold hammer-smashing behavior and `work` count. Adding `forge` replaces the generic work count with an ordered action sequence:

```json
{
  "type": "firstworks:workshop_processing",
  "station": "stone_anvil",
  "ingredient": { "item": "firstworks:annealed_copper_billet" },
  "result": { "id": "minecraft:copper_ingot" },
  "forge": {
    "actions": ["flatten", "draw", "bend", "flatten"],
    "heat_ticks": 1200,
    "visual": {
      "type": "deformable",
      "initial_profile": "billet",
      "length": 0.32,
      "width": 0.16,
      "height": 0.12
    }
  }
}
```

- `actions`: 1–64 entries, each `flatten`, `draw`, or `bend`. The next entry advances only when the matching working-surface zone is struck with an item in `#firstworks:hammers`. A wrong action does not consume work or tool durability.
- The small center pad selects Flatten, the surrounding top edge strips select Draw, and only the exposed projecting horn selects Bend. Coordinates rotate with the block; input item geometry never changes the controls. A subtle outline and contextual hint identify the targeted zone.
- Jade shows the selected recipe's sequence, not a combined sequence for all matching recipes. Multiple matches are labeled as automatic selection using the normal priority/batch/catalyst/id ordering. The first successful forging action stores the recipe id with the workpiece, locking subsequent strikes and reheated work to that recipe.
- `heat_ticks`: the full-to-cold cooling capacity in world ticks, default 3600 (180 seconds), range 0–72000. Work requires the recipe minimum_temperature (default 500°C). Zero enables cold working for custom recipes. This is separate from progress and tool durability.
- For heat-requiring recipes, heat the workpiece in a fueled Kiln and transfer it to the anvil. Heat and recipe-specific completed actions are item data components, preserved during transfer, drops, and saves. Heat cools against world game time even in unloaded storage (not while the world is closed). Only the anvil advances actions. Work requires the recipe minimum_temperature. Kiln fuel uses native furnace fuel durations. The input slot accepts one loose item or one complete, indivisible partly forged batch; the fuel slot remains stackable. One item heats to its configured maximum in about 600 ticks; a worked batch takes proportionally longer according to its material count. `firstworks:heatable_items` additionally enables items without a hot forging recipe (3600-tick capacity). Hot forge ingredients are automatically heatable using their recipe `heat_ticks`; matching recipes use the largest value. The kiln has no workshop-processing recipes and never smelts items. A pending cooling treatment can still transform a workpiece in its slot, including when a cooldown completed in storage before heating starts.
- Multi-item forge recipes can assemble separately heated ingredients on the anvil. The batch takes the lower temperature and shorter cooling capacity in either insertion order. A cold ingredient brings the whole batch to ambient. Pending treatments must match, as must permanent restrictions, markers, names and forging progress. Empty selections and, at ambient, finished selections can be discarded.
- If a pending treatment is overdue after dormant storage, assembly retains the selection at the lower temperature, even at 20°C. The next server observation revalidates the treatment against the combined batch and completes it before clearing expired heat. Simulated insertion changes neither ingredient. Once forging starts, retrieve the complete batch to keep its actions together. Reheat it only if the treatment allows it.
- Ordinary use collects finished output before loading more material. Tongs, ignition and heat protection still apply. Sneak-empty-hand use retrieves stored items and resets work. Adding input/catalysts during partial forging is rejected to preserve progress.
- `visual` is optional. Without it, the original input item/model is rendered until completion. Built-in metalworking uses a solid workpiece; drawing lengthens it, flattening spreads/thins it, and bending raises its profile.
- `visual.type: "deformable"` supports `initial_profile: "billet"` or `"plate"`; dimensions are block units with length 0.05–0.6, width 0.05–0.4, and height 0.02–0.3. The generic solid visual uses copper material.
- `visual.type: "stages"` optionally uses `models`, a list of up to 65 model ids such as `example:forge_workpieces/billet_0`. Put those JSON models under `assets/example/models/forge_workpieces/`. Index zero is the untouched shape, subsequent indices follow progress, and the last model is retained when the list is shorter than the sequence. Author stages in anvil-local block coordinates; the surface is Y=10.6/16. Missing models fall back to the generic deformable workpiece. Completed recipes always display their result item.
- Forge metadata is valid only on Stone Anvil recipes. The existing workshop starting/completed hooks remain intact. `event.workshop.getForgeHeat()` and `getLastForgeAction()` expose the current state.

### Mortar: crush and held grinding

The mortar never completes work on a timer alone. Old recipes without `processing` become a single held-grind stage using their existing `duration`; no new fields are required.

```json
{
  "type": "firstworks:mortar_grinding",
  "ingredient": { "item": "minecraft:brick" },
  "result": { "id": "firstworks:grog" },
  "processing": [
    { "action": "crush", "count": 3 },
    { "action": "grind", "duration": 40 }
  ]
}
```

- `processing`: up to 16 ordered stages; an omitted/empty list uses the legacy-duration grind fallback.
- `crush` requires `count` 1–64 (no duration). Hold the mortar in the main hand and ingredients in the offhand; tap Use (release within `mortarTapTicks` server ticks (default 6)) for one discrete strike. Strikes have a four-tick debounce. A previously placed mortar still accepts empty-hand strikes aimed at the bowl center.
- `grind` requires `duration` 1–72000 (no count). Hold Use beyond the server-configured tap threshold; each validated server use tick earns one work tick. Release to pause, and begin a new gesture at the next stage. Changing either hand, contents, world or recipe resets the handheld batch. A previously placed mortar still accepts sustained empty-hand grinding on its inner bowl/rim.
- Stages may be crush-only, grind-only, or mixed. Wrong actions never advance a stage. The pestle strikes vertically for crushing and moves in a circle during actual grinding. Effects stop when grinding pauses.
- Handheld progress is transient and belongs to the current player, tool and unchanged input stack. It is lost on disconnect or recipe reload, without loss of ingredients. Placed mortars retain their saved stage, progress, and lifecycle state across upgrades, save and reload.
- The handheld result is delivered only when the full batch completes. Sneak-use places the legacy station, where ordinary use collects output even with an ingredient in hand. Sneak-empty-hand use retrieves input. Existing automation on placed mortars can insert/extract but does not supply work; no automation or placement is required by the handheld recipe.
- Starting/completed KubeJS hooks are preserved on supported targets. `event.handheld` distinguishes the handheld operator (`event.player`, `event.mortar == null`) from a placed mortar (`event.mortar`). A cancelled handheld start stays blocked until contents/tool or recipe changes. For placed mortars, `event.mortar.getStageIndex()` (zero-based), `getStageProgress()`, and `getStage()` expose stage state in the reference implementation; the legacy no-player `startGrinding()` remains callable but returns false.

Use `ServerEvents.recipes(event => event.custom({...}))` for these optional metadata objects, including `forge`, `processing`, and loom `weaving`. Existing recipe builders and recipes without metadata remain valid. The examples above can be passed directly to `event.custom`.

### Crucible heat visuals

Fire and sparks reflect remaining fuel burn time, including idle stations and waiting output. Molten crucible contents require an active batch at or above its recipe temperature. They do not appear in an empty lit furnace. Fuel burn time, actual temperature, stored air, and recipe progress persist separately.

### Controls and feedback coverage

Overlapping loom and mortar recipes use the largest matching batch that the input stack can satisfy, with recipe id as the tie-breaker under equal priority. Choose the handheld batch by the offhand stack size; no ingredients are reserved or moved until the full batch completes. Placed stations retain their previous input-capacity and preview rules.

The 0.0.15 changes cover Stone Anvil, Loom, and Mortar controls through contextual hints, item tooltips, Jade, and JEI. Missing input counts, recipe catalysts, hammers, heat, wrong forging action, and ready output have distinct feedback. JEI exposes ordered actions and stages, with complete long sequences in the recipe tooltip.


### Upgrade compatibility and required Field Guide

0.0.15 migrates partial workstation state from 0.0.14 instead of interpreting old progress with the new interaction model:

- Legacy Stone Anvil `Progress` is proportionally mapped from the old recipe `work` count to the new forge action sequence. The migrated workpiece resumes cold and can be reheated normally.
- A legacy Mortar with `Grinding=true` and `FinishGameTime` is converted into equivalent paused staged progress. Input is preserved, the old process-start lifecycle is treated as already fired, and the player resumes manually.
- Recipes without `forge`, `weaving`, or `processing` remain valid and use their documented fallback behavior.

Patchouli 1.21.1-93 or newer is required on client and server. The `firstworks:field_guide` recipe combines a Book and Plant Fibre. Its output is `patchouli:guide_book` with the `patchouli:book` component set to `firstworks:field_guide`. Eight categories cover all features, controls, progression, recovery, settings, and bundled recipes. Crafting/smelting pages resolve live recipes; processing-reference text describes bundled defaults. The custom model uses a transparent 16×16 book texture. Resource-pack content remains replaceable. CurseForge release metadata also declares Patchouli as required.

Kilns and Smelters require player ignition: load fuel, then right-click with Flint and Steel, a four-use Fire Starter, or a Fire Charge. Modded items implementing NeoForge `FIRESTARTER_LIGHT` work automatically; other items can be added to `#firstworks:workstation_igniters`. Successful ignition costs one durability on damageable items or consumes one nondamageable item, except in creative mode. Failed or redundant ignition costs nothing. Both hands are supported. Automation can load fuel but never ignites it.

Both stations burn fuel continuously using native Minecraft furnace durations, independently of recipes. Lit fires consume queued fuel when the timer expires; cold refills require ignition. A burning Smelter heats to 800°C on fuel alone. Compressed air lets it reach 1150°C. It uses 4 mB/s from 800°C, 6 from 950°C and 10 from 1050°C. When the air runs out, it cools gradually toward 800°C. Billets melt at 1085°C. Successful blows cost one food point with a one-second cooldown; creative mode is exempt.

Live temperature displays round down to tenths of a degree Celsius before unit conversion. JEI shows cooling recipe entry and completion temperatures at their configured precision, so 900.09°C and 900.01°C remain distinct in every unit. A workable item shows a countdown only if its current cooling profile can take it below the forging minimum. For example, an 800°C copper ingot cooling at 6°C/s shows `Heat: 800°C - Workable ~50s` until it reaches 500°C. Inventory previews prefer an available recipe without a catalyst. Jade uses the loaded anvil's selected recipe, including its catalyst. Without a hot forging recipe, a hot Crude Copper Billet shows `Annealing required` and other hot items show `Hot`. A permanent restriction adds a separate `Reheating permanently blocked` warning even after the item cools.

Temperature is stored in Celsius with a 20°C ambient baseline. Forge recipes set minimum_temperature; copper defaults to 500°C. heat_ticks controls cooling duration. Item maxima do not rescale already-hot items. Server config `defaultMaxHeatCelsius` supplies the default maximum (1000°C); `itemMaxHeatCelsius` accepts entries such as `minecraft:copper_ingot=1100` or `othermod:metal=1450`. Copper billets and ingots default to 1100°C, iron ingots to 1250°C, and gold ingots to 1000°C. These settings apply only to items that are heatable through a forge recipe or the heatable-item tag.

Client config `heatTemperatureUnit` in `firstworks-client.toml` accepts `CELSIUS` (default), `FAHRENHEIT`, or `KELVIN`. Conversion happens automatically, including the cold baseline; it never changes item heat or forge readiness.

### Unified temperature configuration

The default `itemMaxHeatCelsius` list contains `minecraft:copper_ingot=1100`, `firstworks:cast_copper_billet=1100`, `firstworks:annealed_copper_billet=1100`, `firstworks:cast_iron_billet=1250`, `minecraft:iron_ingot=1250` and `minecraft:gold_ingot=1000`. A maximum alone does not make an item heatable.

All gameplay temperatures use Celsius. Item HEAT components store absolute temperature, the cooling reference maximum, and world timestamp; legacy tick-only components remain readable. Workshop saves store TemperatureCelsius, BurnTicks, and stored air separately. Existing fires survive migration; old saves without temperature begin at ambient without losing recipe progress.

Custom Smelter workshop recipes support `required_temperature` (default 1085°C). Forge data supports `minimum_temperature` (default 500°C when heat is required); `heat_ticks: 0` retains cold forging. KubeJS exposes `.requiredTemperature(value)`; `event.custom` accepts full forge metadata. Item maxima use `defaultMaxHeatCelsius` and `itemMaxHeatCelsius`.

Server settings: `crucibleBaseTemperature=800`, `crucibleBoostTemperature=1150`, `crucibleHeatingRate=1` Celsius/tick, `stationCoolingRate=0.25` Celsius/tick, `bellowsCooldownTicks=20`, and `bellowsFoodCost=1`. Bellows boost cannot raise a configured ceiling below its base. Successful strokes charge hunger once. Scripted stoke calls set the local reserve in mB up to its capacity. Furnace/item heating shares ThermalModel Celsius arithmetic. Fuel timers run while the station ticks, like native furnaces; carried-item cooling follows world time. Client unit conversion never alters gameplay.

`kilnHeatingTicks` sets ambient-to-maximum heating time (default 600 ticks, 30 seconds). New default forge cooling capacity is 3600 ticks; existing hot item components preserve their saved cooling rate until reheated. Existing server configs retain explicit values: use crucibleHeatingRate=1 and stationCoolingRate=0.25 for the slower balance.

### Iron washing and container compatibility

Override `firstworks:wash_iron` to change the source or yield. The knife harvest hook and `ochre_sources` block tag have been retired. There is no world generation. Versions before Raw Iron use Iron Ore as input. Keep `firstworks:washed_iron` out of washing inputs to prevent repeated rolls.

Override `firstworks:grind_ochre`, `firstworks:quern_ochre`, or `firstworks:red_dye_from_ochre` using ordinary datapack recipes / KubeJS recipe overrides. Defaults: one raw → two ground (two crushes, 48 grind ticks); four raw → eight ground (60 Quern work); one ground → one vanilla Red Dye. Ground Ochre has no dye tag/direct DyeItem interaction claim.

Register a NeoForge `Capabilities.FluidHandler.ITEM` provider for custom containers. Manual barrel use delegates to `FluidUtil.interactWithFluidHandler`; no BucketLib hard dependency or item-ID allowlist is needed. Your provider controls fluid eligibility, amount, components, container replacement and durability. Fluid simulation must agree with execution. Manual transfers use the combined output-first handler, while automation faces retain their rules. Firstworks clay buckets and 250 mB water bottles keep their existing dedicated interactions. When a fluid-capable item also matches a `barrel_processing` ingredient, sneak-use on an open barrel to insert one as an item; ordinary use transfers fluid, including after that ingredient has been loaded. Using a sealed barrel opens it without transferring items or fluid. On open barrels, empty or unrelated main-hand use defers to a supported offhand container before attempting lid/output actions. To use ordinary empty-hand retrieval or lid controls, clear the offhand fluid container.

Verification: `sh gradlew build runGameTestServer` tests the mod without BucketLib. `sh gradlew -PbucketCompat build runGameTestServer` additionally loads pinned BucketLib 1.21-4.1.7.2, Wooden Bucket 1.21-4.1.4.0 and Ceramic Bucket 1.21-6.1.1.0 as development-only native fixtures.

For a custom knife, put this in `data/firstworks/tags/item/primitive_knives.json`:

```json
{"replace": false, "values": ["yourmod:custom_knife"]}
```

Jade reports input/output fluid names and individual amounts alongside shared capacity. Containers drain output first, then input; an incompatible or too-small output amount can prevent filling even when total volume is high. Failed manual transfers consume the click to prevent accidental placement, and display a throttled recovery hint. Creative generic extraction retains the held stack and returns one filled container to inventory (or drops it when inventory is full); creative pouring retains its filled container.

## Cooling and hot handling (0.0.17)

Crucible results eligible for hot forging or `#firstworks:heatable_items` receive actual station temperature, capped by the item maximum. `result_heat` defaults to `"station"`; `"none"` preserves the recipe result's original state. `required_temperature` remains a processing threshold. No new annealing or alloy conversion is bundled.

The default handling cutoff is 500°C. Survival players can collect one hot workpiece into empty Primitive Tongs or Copper Tongs held in either hand, including an indivisible forged batch. The tongs retain its item data, forging progress and cooling history. Right-click a compatible station with loaded tongs to insert the workpiece; sneak-right-click in the air to unload into inventory if space permits. A successfully discharged workpiece spends one durability. By default, a hot workpiece outside tongs burns its carrier once per second, with damage increasing at higher temperatures. Tagged heat-protective armor remains an explicit packmaker exemption. Creative players are exempt from protection and damage.

Unload tongs before repairing them. NeoForge rejects a repair pair if either tool holds a workpiece. Forge grid repairs return each workpiece as a crafting remainder. On Forge 1.12.2 anvil repairs keep the left workpiece in the repaired tongs and return the right one to the player or drop it if the inventory is full. Later Forge anvils and grindstones reject loaded pairs.

For custom Forge recipes, avoid copying the stored workpiece into the output when the crafting remainder already returns it. If your recipe preserves the input tongs and their data, override the remainder for that slot to prevent a duplicate.

The default air profile reaches 20°C. Firstworks samples biome temperature for active hot stacks every 20 ticks during ordinary air cooling. It also samples on pickup, on arrival in a new dimension and when switching to air. Colder biomes accelerate air cooling, warmer biomes slow it, bounded to 0.5–2×. `CoolingSystem.setAmbientProvider` accepts a server-side adapter returning a bounded multiplier; Cold Sweat is not bundled. Dormant storage retains the last sampled profile and cools against world game time. No inventory discovery or chunk loading is performed. Player travel checkpoints departure temperature and adopts the destination air profile on arrival, before the next inventory tick.

Dropped items cool at 10× the base rate while in water, on snow layers, snow blocks or ice tagged `#minecraft:ice`, or inside powder snow. Water and powder snow cauldrons cool items touching their contents. Quenching leaves the coolant intact. Items in player inventories and hands use air cooling. Lava falls back to air. Barrels do not imply immersion.

### Cooling medium profiles

Create `data/<namespace>/firstworks/cooling_profiles/<name>.json`. Its resource ID is the stable medium ID referenced by treatments. Profiles select descending priority, then ascending resource ID. Firstworks logs and skips invalid profile definitions during reload. If no valid profile matches a built-in medium, its built-in defaults apply. The built-ins are `firstworks:air`, `firstworks:water`, `firstworks:snow`, and `firstworks:ice`.

```json
{ "medium": "minecraft:water", "multiplier": 10, "endpoint": 20, "priority": 0 }
```

`medium` is `"air"`, the solid selector `"firstworks:snow"` or `"firstworks:ice"`, or a fluid tag ID. `multiplier` must be finite and within 0.01–100; the final multiplier is bounded to that range. `endpoint` is 20–5000°C and cannot raise an item's temperature. Unknown fluids use air. A treatment whose completion threshold is below its medium endpoint is ineligible.

### Cooling treatment recipes

Use the selected profile's resource ID in the recipe's `medium` field. The built-in IDs for snow and ice treatments are `firstworks:snow` and `firstworks:ice`. Powder snow cauldrons use the snow profile. A recipe keyed to `firstworks:water` still requires that profile.

Register recipes under `data/<namespace>/recipe/<name>.json`, or use KubeJS `ServerEvents.recipes(event => event.custom({...}).id('pack:quench'))` with the same JSON. Standard KubeJS removal/reload conventions apply. Media profiles are datapack resources rather than recipes.

```json
{
  "type": "firstworks:cooling_treatment",
  "ingredient": { "item": "minecraft:copper_ingot" },
  "input_count": 1,
  "medium": "firstworks:water",
  "minimum_entry_temperature": 900,
  "completion_temperature": 100,
  "marker": "pack:quenched",
  "block_reheating": false,
  "priority": 0
}
```

To try this recipe in standalone Firstworks, heat a copper ingot to at least 900°C in a lit kiln. Allow some extra heat for the trip to the water. Drop the ingot into water while it is still at or above 900°C. Once the server selects the treatment, continuous immersion is optional. You can pick the ingot up with tongs and let it cool more slowly in air. The next server observation at or below 100°C applies the marker, even outside the water. Reheating before completion clears the pending selection. A kiln resolves an already completed cooldown before it can add heat.

An optional `result` uses the normal ItemStack schema. The input stack must contain an integer number of recipe batches, and the complete output must fit one stack after inheriting input components and applying explicit result components. Firstworks checks the effective stack limit and Minecraft component validity at selection and completion. At completion the result must also fit its current station slot, including the one-item limit for loose kiln inputs and crucible catalysts. Manual collection, automated extraction and block drops check overdue treatments against the full batch and its original slot limit before applying air cooling. For example, a recipe that turns one Casting Mold into two ingots cannot expand a Smelter catalyst, even if the player retrieves it before the next station tick. The same recipe can produce both ingots in an output slot that fits them. Automation splits the resulting batch only after that check. The requested quantity does not change the limit. An invalid result leaves the input intact without applying markers or restrictions.

Material transformations reject partly forged workpieces by default. With `preserve_forge_progress=true`, the original and resulting stacks must each represent exactly one batch of the saved Stone Anvil recipe. Both must match its ingredient, input count and ordered actions. Changing the batch size or action sequence during a reload invalidates the transfer. A result cannot create forging progress. Unrelated input components survive transformation; explicit output components override them, while heat and supported forge progress remain authoritative. `excluded_marker` rejects an already marked item. `block_reheating=true` permanently forbids Firstworks heating; ordinary physical water cooling never adds this restriction.

Selection is deterministic by descending recipe priority, then ascending ID. One selected recipe ID, completion threshold, medium, and finished state remain latched through transfers, splitting, save/load, and recipe reload. A missing ID or a recipe changed to another medium at completion leaves the input unchanged. Neither case selects a replacement midway through cooling. Revalidation prevents changed input/count from being consumed. Completion happens at an observed server boundary, never in tooltips or simulated automation. Reheating starts a new selection unless a persistent restriction forbids it. Chemical coolant/reagent consumption is deferred; infinite world water does not satisfy a finite-fluid recipe.

Legacy tick-only and Celsius heat components remain readable. New saved profile fields default to ordinary air. Existing cold outputs are not retroactively heated. Cold normalization removes only transient thermal bookkeeping; forge progress, names, damage, markers, and restrictions survive.

Tagged shears use NeoForge 1.21.1 `Tags.Items.TOOLS_SHEAR` (`#c:tools/shear`). Vanilla and tagged modded shears preserve fleece color/yield, actual hand, and one durability charge. Primitive knife handling retains its existing eight-point durability cost and takes priority for dual-tag tools. Cancelled interactions and downstream shearing cannot produce a second transaction.

## Primitive progression and integration

With `enablePrimitiveCopperProgression` enabled, the server rewrites `minecraft:furnace` at datapack sync. Eight `#minecraft:stone_crafting_materials` surround one `firstworks:copper_fasteners`. The existing recipe ID keeps the recipe book and JEI in sync. Disable this setting and reload to keep the winning pack recipe and vanilla copper cooking routes. Recipes with other IDs remain pack-owned. Furnaces found in structures, recovered from furnace minecarts or carried over from old worlds still work. Looted copper can shorten the route, but still needs forging into fasteners.

The copper switch removes `minecraft:copper_ingot_from_smelting_*` and `minecraft:copper_ingot_from_blasting_*` for exactly `raw_copper`, `copper_ore` and `deepslate_copper_ore`, including datapack overrides at those IDs. The independent masonry switch replaces base brick crafting for clay, Nether, red Nether, stone, End stone, prismarine, polished blackstone, quartz, deepslate, mud, tuff, resin, cinnabar and sulfur where available. It removes direct stonecutter shortcuts from unbound inputs into these families and deepslate tiles. Cutting, weathering and firing finished brickwork remain available.

With `enableMasonryProgression=true`, overrides at the exact vanilla IDs in [Masonry.java](../src/main/java/com/nstut/firstworks/Masonry.java) are suppressed, including `minecraft:brick` on modern versions. Override `firstworks:mortar_bound_brick_block` for clay or `firstworks:mortar_bound_<block ID>` for other families, such as `firstworks:mortar_bound_stone_bricks`. Set it to `false` to keep winning vanilla IDs and hide only the listed Firstworks replacements. Custom IDs remain untouched. Restart ports after editing `config/firstworks.properties`.

Both settings retain the Brick Mold, campfire and furnace firing, and wet mortar for workshop construction. After changing settings use `/reload` or restart the server to rebuild recipes from the pack. Existing stations and inventories need no conversion.

1. Mine coal or make charcoal in a sealed mound. Craft a campfire with either fuel, sticks and logs. Use a Brick Mold and campfire for bricks, grind one brick into grog in the Mortar and Pestle, then mix grog with clay. Use the mold for refractory bricks and the Pottery Wheel for the crucible, air pipe and casting mold. Fire these parts on the campfire.
2. Fire a clay bucket on the campfire. Mix sand and water in a sealed barrel for Kiln mortar. Lime is available for plaster at this stage. Brew bark and water for tannin. For an alternative to animal hides, seal eight rotten flesh with 1000 mB water for 6000 ticks (`firstworks:recover_raw_hide`). Soak, scrape and tan the resulting Raw Hide. Dry the tanned hide on the campfire, then rub two leather with one ground ochre and seal both in 500 mB of tannin for heavy leather for Bellows.
3. Place a Crucible on a lit Smelter and charge it with three matching copper ores or Raw Copper. Collect the billet, anneal it on a campfire, heat it in a Kiln and forge it into an ingot. Forge an ingot into a plate with the `firstworks:copper_plate` workshop recipe. Alternatively, start with Draw, then Flatten and Bend the ingot into eight fasteners with `firstworks:copper_fasteners` to unlock Bellows and the furnace.

### Fluid casting

The Smelter keeps the save and registry ID `firstworks:crucible_furnace`. Its existing slots remain available to custom `workshop_processing` recipes and for retrieving old items. The bundled combined recipe is gone. Set a separate fired Crucible above the base. Three pieces of copper or one Washed Iron produce a billet at 750°C in 240 processing ticks. Unwashed Raw Iron and iron ore blocks need 850°C. Gold skips the billet stage. Each Raw Gold, Gold Ore, Deepslate Gold Ore or Nether Gold Ore melts directly into 144 mB at 1064°C. Existing gold billets can still melt. Replacing the default `firstworks:molten_gold` recipe replaces these input aliases as well. Set `enableMetalCastingProgression=false` to retain the vanilla iron and gold ore smelting and blasting recipes. This switch is independent of `enablePrimitiveCopperProgression`. Both default to true.

JEI builds **Smelting** and **Casting** from the active foundry definitions. Keep client and server configurations identical. Built-in fluids use 144 mB per billet or gold charge and per ingot. They have dedicated metal buckets for transferring 1000 mB between Crucibles. A hot Crucible can melt additional matching billets or gold charges directly into its liquid. Clay buckets break without draining molten metal. The defaults below use gameplay temperatures chosen for the Smelter's 1150°C limit.

| Fluid in the firstworks namespace | Melt | Freeze | Mold cooling |
| --- | ---: | ---: | ---: |
| `molten_copper` | 1085°C | 1030°C | 80 ticks |
| `molten_iron` | 1125°C | 1070°C | 100 ticks |
| `molten_gold` | 1064°C | 1010°C | 80 ticks |

Melting recipes accept one item per charge. Crucibles store item IDs and reject modified inputs such as damaged, named or enchanted items before consuming them. Firstworks heat is allowed. A selected cooling treatment must finish before insertion. Copper ore and the configured raw copper item, iron ores, raw and washed iron, and Ground Ochre already have fixed smelting steps. Use the resulting billet as your melting input. Firstworks rejects conflicting inputs at startup and reports the item ID.

Put a JSON array in `config/firstworks/foundry.json` and restart the game or server. Each entry defines one fluid and one mold result. Use registered IDs from the target version. The first example works with a water bucket. The second illustrates a modded material and needs those items and fluid installed.

```json
[
  {"fluid":"minecraft:water","amount":1000,"result":"minecraft:ice","coolingTicks":100,"glow":false},
  {"input":"example:tin_billet","fluid":"example:molten_tin","amount":144,"result":"example:tin_ingot","temperature":232,"freeze":220,"coolingTicks":60,"glow":true}
]
```

- `amount` is the mB per item melted and per result cast, from 1 to 4000. The Crucible holds 4000 mB of one fluid or up to four matching solids. A full standard bucket transfers 1000 mB. Only plain fluid IDs are stored. Containers with variant data are unsupported.
- Omit `input` for a bucket-only fluid. `temperature` sets the melting and reheating threshold in °C. `freeze` prevents pouring below the given temperature. Both default to 0. `coolingTicks` accepts 1–72000 and defaults to 80.
- `glow` defaults to false. It renders the fluid at full brightness without lighting nearby blocks. Solidified material loses the glow. Surfaces use the fluid's texture and tint, including local water color.
- Defining any built-in fluid ID replaces its default recipe. For example, consider `firstworks:molten_copper`. Its input is `firstworks:cast_copper_billet`, with 144 mB per ingot, 1085°C melting, 1030°C freezing and glow enabled. Each melting input must be unique.
- A spout feeds the channel or mold facing its open lip. If there is no front connection, it pours into the block beneath it. Molds accept side inlets and terminate a route. A full front mold stops the pour even when a lower mold is empty. The spout checks up to 256 loaded channels and fills ready molds nearest first, stopping when less than one casting remains. Only horizontal and downward paths carry fluid. A blocked path leaves the fluid in the Crucible. The stream is a visual effect after the transfer. A mold retains its pending result while cooling. Picking up a vessel or mold keeps its contents.

### Carbonate inputs

| Item tag or item | Default | Lime | Furnace ticks | Campfire ticks |
| --- | --- | ---: | ---: | ---: |
| `#firstworks:lime_sources/mineral` | Calcite | 2 | 180 | 540 |
| `#firstworks:lime_sources/large_shell` | Nautilus Shell | 2 | 360 | 1080 |
| `#firstworks:lime_sources/small_shell` | Empty until populated | 1 | 360 | 1080 |
| `firstworks:crushed_eggshells` | Mortar output | 1 | 360 | 1080 |

The existing `firstworks:smelt_lime` ID stays in place. The mortar recipe `firstworks:grind_eggshells` takes four matching items in `#firstworks:lime_sources/eggs` (chicken eggs, optional blue and brown eggs), one crush and 16 grinding ticks. Keep tags disjoint and reserve them for carbonate sources.

**Inventors migration after a verified release.** Retain the temporary KubeJS item and recipes until then. Back up a test world, redirect quests and integrations to the new item, disable redundant vanilla routes, and keep the old item registered with a one-way, one-for-one conversion from `kubejs:crushed_eggshells`. Verify stored stacks, quest progress and JEI recipe counts before rollout. Keep limestone, chalk, clams, snails, duck and ostrich egg balance and mechanical coral crushing in the pack.

### Moving equipment and client settings

Use a bone or flint axe for barrels, looms, baskets, bellows and brick molds. Wood can also be recovered by hand. Use a bone or flint pickaxe for the mortar, quern, pottery wheel, stone anvil, kiln, smelter and plaster block. No metal tier is required. Standing torches and resin scars break instantly. Scars have no loot. Mounted `firstworks:resin_tap` blocks drop the tap and stored Resin. The `fill` property runs from 0 to 8, with 9 marking a dry cut and empty cup. Charcoal piles allow shovels or picks and retain layered drops. Drain barrels before moving them. Loose item contents drop separately and stored fluids do not travel with the block.

Right-click a full mold with either hand for one press. Once the brick is ready, the next click collects it without using more clay. The following click loads the next batch. Sneak with an empty hand to retrieve unfinished input. Opening a sealed barrel resets current progress and consumes only the interaction.

Set `discoverModdedBark = false` in `firstworks-client.toml` and reload resources to generate bark only for vanilla and explicitly registered woods. Other species retain their names and use the oak fallback. Heat overlays wrap plain vanilla SimpleBakedModel inventory models only. Custom model classes keep their identity and may omit the overlay.

## Upgrading to 0.0.18

For an existing NeoForge 1.21.1 installation, back up the world, keep Patchouli installed and replace the old Firstworks jar on both sides with `firstworks-0.0.18.jar`. This build-matrix change introduces no new 1.21.1 recipe IDs, config keys or save conversion. Existing pack overrides still apply.

This guide covers NeoForge 1.21.1. See [the other builds](MULTIVERSION.md#testing-the-ports) for version-specific recipes, integrations and configuration. Keep saves separate across versions.
