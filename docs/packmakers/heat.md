# Heat, cooling and casting

[Docs](../README.md) / [Pack maker guide](README.md)

## Fluid casting

The Smelter keeps the save and registry ID `firstworks:crucible_furnace`. Its existing slots remain available to custom `workshop_processing` recipes and for retrieving old items. Set a separate fired Crucible above the base. Three pieces of copper or one Washed Iron produce a billet at 750°C in 240 processing ticks. Unwashed Raw Iron and iron ore blocks need 850°C. Gold skips the billet stage. Each Raw Gold, Gold Ore, Deepslate Gold Ore or Nether Gold Ore melts directly into 144 mB at 1064°C. Existing gold billets can still melt. Replacing the default `firstworks:molten_gold` recipe replaces these input aliases as well. Set `enableMetalCastingProgression=false` to retain the vanilla iron and gold ore smelting and blasting recipes. This switch is independent of `enablePrimitiveCopperProgression`. Both default to true.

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

## Unified temperature configuration

The default `itemMaxHeatCelsius` list contains `firstworks:copper_plate=1100`, `minecraft:copper_ingot=1100`, `firstworks:cast_copper_billet=1100`, `firstworks:annealed_copper_billet=1100`, `firstworks:cast_iron_billet=1250`, `minecraft:iron_ingot=1250` and `minecraft:gold_ingot=1000`. A maximum alone does not make an item heatable.

All gameplay temperatures use Celsius. Item HEAT components store absolute temperature, the cooling reference maximum, and world timestamp; legacy tick-only components remain readable. Workshop saves store TemperatureCelsius, BurnTicks, and stored air separately. Existing fires survive migration; old saves without temperature begin at ambient without losing recipe progress.

Custom Smelter workshop recipes support `required_temperature` (default 1085°C). Forge data supports `minimum_temperature` (default 500°C when heat is required); `heat_ticks: 0` retains cold forging. KubeJS exposes `.requiredTemperature(value)`; `event.custom` accepts full forge metadata. Item maxima use `defaultMaxHeatCelsius` and `itemMaxHeatCelsius`.

Server settings: `crucibleBaseTemperature=800`, `crucibleBoostTemperature=1150`, `crucibleHeatingRate=1` Celsius/tick, `stationCoolingRate=0.25` Celsius/tick, `bellowsCooldownTicks=20`, and `bellowsFoodCost=1`. Bellows boost cannot raise a configured ceiling below its base. Successful strokes charge hunger once. Scripted stoke calls set the local reserve in mB up to its capacity. Furnace/item heating shares ThermalModel Celsius arithmetic. Fuel timers run while the station ticks, like native furnaces; carried-item cooling follows world time. Client unit conversion never alters gameplay.

`kilnHeatingTicks` sets ambient-to-maximum heating time (default 600 ticks, 30 seconds). New default forge cooling capacity is 3600 ticks; existing hot item components preserve their saved cooling rate until reheated. Existing server configs retain explicit values: use crucibleHeatingRate=1 and stationCoolingRate=0.25 for the slower balance.

## Cooling and hot handling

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

## Iron washing and container compatibility

Override `firstworks:wash_iron` to change the source or yield. The knife harvest hook and `ochre_sources` block tag have been retired. There is no world generation. Versions before Raw Iron use Iron Ore as input. Keep `firstworks:washed_iron` out of washing inputs to prevent repeated rolls.

Override `firstworks:grind_ochre`, `firstworks:quern_ochre`, or `firstworks:red_dye_from_ochre` using ordinary datapack recipes / KubeJS recipe overrides. Defaults: one raw → two ground (two crushes, 48 grind ticks); four raw → eight ground (60 Quern work); one ground → one vanilla Red Dye. Ground Ochre has no dye tag/direct DyeItem interaction claim.

Register a NeoForge `Capabilities.FluidHandler.ITEM` provider for custom containers. Manual barrel use delegates to `FluidUtil.interactWithFluidHandler`; no BucketLib hard dependency or item-ID allowlist is needed. Your provider controls fluid eligibility, amount, components, container replacement and durability. Fluid simulation must agree with execution. Manual transfers use the combined output-first handler, while automation faces retain their rules. Firstworks clay buckets and 250 mB water bottles keep their existing dedicated interactions. When a fluid-capable item also matches a `barrel_processing` ingredient, sneak-use on an open barrel to insert one as an item; ordinary use transfers fluid, including after that ingredient has been loaded. Using a sealed barrel opens it without transferring items or fluid. On open barrels, empty or unrelated main-hand use defers to a supported offhand container before attempting lid/output actions. To use ordinary empty-hand retrieval or lid controls, clear the offhand fluid container.

Verification: `sh gradlew build runGameTestServer` tests the mod without BucketLib. `sh gradlew -PbucketCompat build runGameTestServer` additionally loads pinned BucketLib 1.21-4.1.7.2, Wooden Bucket 1.21-4.1.4.0 and Ceramic Bucket 1.21-6.1.1.0 as development-only native fixtures.

For a custom knife, put this in `data/firstworks/tags/item/primitive_knives.json`:

```json
{"replace": false, "values": ["yourmod:custom_knife"]}
```

Jade reports input/output fluid names and individual amounts alongside shared capacity. Containers drain output first, then input; an incompatible or too-small output amount can prevent filling even when total volume is high. Failed manual transfers consume the click to prevent accidental placement, and display a throttled recovery hint. Creative generic extraction retains the held stack and returns one filled container to inventory (or drops it when inventory is full); creative pouring retains its filled container.
