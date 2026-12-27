# Station behavior and saved data

[Docs](../README.md) / [Technical reference](README.md)

## Saved work

Firstworks preserves unfinished work when loading older saves.

- Legacy Stone Anvil `Progress` is proportionally mapped from the old recipe `work` count to the new forge action sequence. The migrated workpiece resumes cold and can be reheated normally.
- A legacy Mortar with `Grinding=true` and `FinishGameTime` is converted into equivalent paused staged progress. Input is preserved, the old process-start lifecycle is treated as already fired, and the player resumes manually.
- Recipes without `forge`, `weaving`, or `processing` remain valid and use their documented fallback behavior.

## Ignition and temperature

Kilns and Smelters require player ignition: load fuel, then right-click with Flint and Steel, a four-use Fire Starter, or a Fire Charge. Modded items implementing NeoForge `FIRESTARTER_LIGHT` work automatically; other items can be added to `#firstworks:workstation_igniters`. Successful ignition costs one durability on damageable items or consumes one nondamageable item, except in creative mode. Failed or redundant ignition costs nothing. Both hands are supported. Automation can load fuel but never ignites it.

Both stations burn fuel continuously using native Minecraft furnace durations, independently of recipes. Lit fires consume queued fuel when the timer expires; cold refills require ignition. A burning Smelter heats to 800°C on fuel alone. Compressed air lets it reach 1150°C. It uses 4 mB/s from 800°C, 6 from 950°C and 10 from 1050°C. When the air runs out, it cools gradually toward 800°C. Billets melt at 1085°C. Successful blows cost one food point with a one-second cooldown; creative mode is exempt.

Live temperature displays round down to tenths of a degree Celsius before unit conversion. JEI shows cooling recipe entry and completion temperatures at their configured precision, so 900.09°C and 900.01°C remain distinct in every unit. A workable item shows a countdown only if its current cooling profile can take it below the forging minimum. For example, an 800°C copper ingot cooling at 6°C/s shows `Heat: 800°C - Workable ~50s` until it reaches 500°C. Inventory previews prefer an available recipe without a catalyst. Jade uses the loaded anvil's selected recipe, including its catalyst. Without a hot forging recipe, a hot Crude Copper Billet shows `Annealing required` and other hot items show `Hot`. A permanent restriction adds a separate `Reheating permanently blocked` warning even after the item cools.

Temperature is stored in Celsius with a 20°C ambient baseline. Forge recipes set minimum_temperature; copper defaults to 500°C. heat_ticks controls cooling duration. Item maxima do not rescale already-hot items. Server config `defaultMaxHeatCelsius` supplies the default maximum (1000°C); `itemMaxHeatCelsius` accepts entries such as `minecraft:copper_ingot=1100` or `othermod:metal=1450`. Copper billets and ingots default to 1100°C, iron ingots to 1250°C, and gold ingots to 1000°C. These settings apply only to items that are heatable through a forge recipe or the heatable-item tag.

Client config `heatTemperatureUnit` in `firstworks-client.toml` accepts `CELSIUS` (default), `FAHRENHEIT`, or `KELVIN`. Conversion happens automatically, including the cold baseline; it never changes item heat or forge readiness.

### Crucible heat visuals

Fire and sparks reflect remaining fuel burn time, including idle stations and waiting output. Molten crucible contents require an active batch at or above its recipe temperature. They do not appear in an empty lit furnace. Fuel burn time, actual temperature, stored air, and recipe progress persist separately.

### Controls and feedback coverage

Overlapping loom and mortar recipes use the largest matching batch that the input stack can satisfy, with recipe id as the tie-breaker under equal priority. Choose the handheld batch by the offhand stack size; no ingredients are reserved or moved until the full batch completes. Placed stations retain their previous input-capacity and preview rules.

Contextual hints, item tooltips, Jade and JEI explain Stone Anvil, Loom and Mortar controls. Missing input counts, recipe catalysts, hammers, heat, wrong forging action, and ready output have distinct feedback. JEI exposes ordered actions and stages, with complete long sequences in the recipe tooltip.

## Station displays on the five ports

Open barrels show the combined volume of their two tanks. Tannin takes color priority when it is present in the output tank. Sealing hides both items and liquid. Looms show up to twelve warp strands. Each completed pass advances the shed pattern and adds a row to the woven area. The loose thread moves into the cloth over six ticks.

Loom threads use the output sprite and first tint layer. Water and tannin surfaces use Minecraft’s animated still-water sprite and the corresponding fluid tint. Open barrels synchronize wood identity and fleece color alongside item IDs. Sealing the lid clears both item displays. Arbitrary stack data stays on the server.

## Jade & JEI Integration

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
  - Look up barrel processing, spinning, weaving, molding, grinding, pottery, forging, kiln heating and cooling by station. Resin collection and charcoal have their own views.
  - Air compression, air heating, smelting and casting have separate views. Hover a fluid to see its volume.
  - Smelter recipe views enumerate items with native furnace burn values, so pack-added fuels appear in JEI without code changes.

## Field Guide on NeoForge 1.21.1

The `firstworks:field_guide` recipe checks for Patchouli and sets the `patchouli:book` component on `patchouli:guide_book` to `firstworks:field_guide`. The inverse condition enables `firstworks:field_guide_plain` with the same ingredients. This gives a written survival guide. Rich guides use eight categories and 36 topics. Crafting and smelting pages resolve live recipes. Processing text describes the bundled defaults.

## Guide generation on other loaders

[The guide generator](../../scripts/guide.py) adapts recipe conditions and book data for each loader. On NeoForge 26.2 it writes a GuideME definition and Markdown pages under `assets/firstworks/guides/firstworks/field_guide`. The illustrated recipe returns `guideme:guide` with `guideme:guide_id` set to `firstworks:field_guide`. The standalone edition on this target uses a linked table of contents.
