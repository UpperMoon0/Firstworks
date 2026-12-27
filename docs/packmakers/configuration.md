# Configuration

[Docs](../README.md) / [Pack maker guide](README.md)

Use these TOML settings on NeoForge 1.21.1. For Forge and NeoForge 26.x use the [properties guide](ports.md#gameplay-settings-on-the-five-ports).

## Server settings

Firstworks registers all gameplay options as a **`SERVER`** configuration. This ensures that gameplay-authoritative rules, progression toggles, durations, and yield multipliers are automatically synchronized from dedicated servers to connected clients (and reflected accurately in client guides such as JEI and Jade).

Set `enableBarkDrops=false` to keep log stripping without dropping Tree Bark. Provide another source for tanning if you disable bark, and check early cordage recipes if you disable fibre. These switches leave ingredients and recipes registered.

- Use `config/firstworks-server.toml` in the game or dedicated-server directory for instance-wide settings.
- For a world override, use `saves/<world>/serverconfig/firstworks-server.toml` in singleplayer or `<level-name>/serverconfig/firstworks-server.toml` on a dedicated server.
- Pack defaults in `defaultconfigs/firstworks-server.toml` seed new config files. See [NeoForge configuration types](https://docs.neoforged.net/docs/1.21.1/misc/config/#configuration-types).

### Server options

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
| `enableMetalCastingProgression` | Boolean | `true` | `true / false` | Disable to retain vanilla iron and gold ore smelting and blasting independently of copper. |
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
| `mortarTapMin` / `mortarTapMax` | Integer | `1` / `20` | `1–20` | Server bounds for tap timing. Set both equal to enforce a fixed duration. |
| `mortarTapTicks` | Integer | `6` | `1–20` | Maximum server-held Use ticks counted as a handheld mortar tap; longer input grinds. Sampled at gesture start. |
| `quernManualWorkPerCrank` | Integer | `5` | `1 – 100` | Work progress added per manual empty-hand crank of the Quern. |
| `defaultMaxHeatCelsius` | Integer | `1000` | 21–5000 | Maximum °C for heatable items without an override. |
| `itemMaxHeatCelsius` | String list | [Default overrides](heat.md#unified-temperature-configuration) | `namespace:item=degrees` | Last matching entry wins. An empty list clears the overrides. |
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

## Client options

Edit `config/firstworks-client.toml` on each client.

| Key | Default | Effect |
| --- | --- | --- |
| `workHud` | `true` | Show work progress and the bound Use key. |
| `mortarTapPreference` | `0` | Request a tap threshold in ticks (0–20). Zero uses the server default. |
| `loomInputAssistance` | `false` | Hold Use without moving the aim across the shuttle. |
| `heatTemperatureUnit` | `CELSIUS` | Also accepts `FAHRENHEIT` and `KELVIN`. Only the display changes. |
| `discoverModdedBark` | `true` | Discover modded wood textures for bark. Reload resources after changing it. |

Set `discoverModdedBark = false` in `firstworks-client.toml` and reload resources to generate bark only for vanilla and explicitly registered woods. Other species retain their names and use the oak fallback. Heat overlays wrap plain vanilla SimpleBakedModel inventory models only. Custom model classes keep their identity and may omit the overlay.

## Custom tool types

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

## Workshop sounds and charcoal

A resource pack can replace one cue by providing a mono Vorbis file at the same path, such as
`assets/firstworks/sounds/spin.ogg` for the spindle. The event list and subtitle keys are in
`assets/firstworks/sounds.json`. Keep repeated tool sounds short so consecutive actions remain distinct.
All four Charcoal Pile heights share `assets/firstworks/textures/block/charcoal_pile.png`, including break particles.
