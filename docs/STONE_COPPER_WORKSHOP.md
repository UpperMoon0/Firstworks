# Stone/Copper Workshop API

This guide covers NeoForge 1.21.1. See [the other builds](MULTIVERSION.md#testing-the-ports) for version-specific recipes, integrations and configuration. Keep saves separate across versions.

## Public tags
- `firstworks:resin_trees` (block): living trees that can receive renewable resin scars.
- `firstworks:resin_tapping_tools` (item): additional cutting tools. The built-in Resin Tap mounts on an existing cut.
- `firstworks:hammers` (item): tools accepted by the Stone Anvil.
- `firstworks:refractory_materials` (item): common refractory inputs/outputs.
- `firstworks:primitive_copper` (item): Firstworks primitive-copper products.
- `firstworks:crucible_furnace_fuels` (item): Legacy compatibility tag; native furnace burn values determine accepted fuels.
- `firstworks:strong_bindings` (item): includes Rope and Hafting Compound by default.

## Workshop recipes
Use `firstworks:workshop_processing` in `data/<namespace>/recipe/<name>.json`. The Kiln heats items and cannot be selected as a processing station.

Fields:
- `station`: `pottery_wheel`, `stone_anvil`, or `crucible_furnace`. Unknown station ids are rejected during recipe loading instead of producing unreachable recipes.
- `ingredient`: primary input ingredient.
- `input_count`: optional primary-input count, default 1, valid range 1–64.
- `catalyst`: optional catalyst/tool/mold ingredient. Field presence is authoritative: an explicitly declared catalyst that resolves to an empty ingredient/tag still remains required and therefore matches nothing. Omit the field entirely for catalyst-free recipes.
- `catalyst_count`: optional catalyst count, default 1, valid range 1–64. Only a count of one fits the Smelter. Values other than one require a declared catalyst.
- `consume_catalyst`: whether the catalyst is consumed, default false. Declaring `consume_catalyst: true` without a catalyst is invalid.
- `result`: result item stack.
- `work`: manual strokes or active casting ticks, default 20, range 1–72000.
- `forge` is optional and restricted to the Stone Anvil. Its [ordered actions](PACKMAKERS.md#stone-anvil-ordered-forging-and-workability) override the numeric work count.
- `required_temperature` sets the minimum crucible temperature in °C, default 1085, range 0–5000.
- `result_heat` defaults to `station`. Eligible crucible outputs inherit the station temperature up to the item maximum. Use `none` to keep the recipe result’s original heat. See [cooling and protection](PACKMAKERS.md#cooling-and-hot-handling-0017).
- `priority`: optional integer, default 0. Higher values win when multiple recipes match the same loaded workshop state.

For Java/API integrations, `WorkshopRecipe` uses `WorkshopRecipeInput`, which carries the station, primary input stack, and catalyst stack. Standard `RecipeManager#getRecipeFor` calls therefore enforce the complete workshop state instead of matching only the primary item. Firstworks' station block entity then applies its deterministic multi-match ordering on top of that contract.

When multiple recipes at one station match the loaded input and catalyst, Firstworks first selects the highest `priority`. At equal priority it selects the largest satisfied `input_count`; at equal batch size, a matching catalyst-specific recipe wins over a catalyst-free fallback. Recipe id is the final deterministic tie-breaker. Packmakers can therefore define explicit override priority while still using distinct batch sizes or catalysts as intentional in-world selectors.

The bundled Pottery Wheel still uses batch size as its data contract: 1 Refractory Clay shapes an air pipe, 2 shapes a casting mold, and 3 shapes a crucible. Players do not have to count repeated insertion clicks, however: while holding a valid wheel ingredient, **sneak-right-click the top plate**. The inner, middle, and outer rings load a 1, 2, or 3 item batch in one physical placement gesture, and the rendered workpiece immediately previews the selected recipe. Normal item insertion remains available for arbitrary pack recipes and batch sizes above three. Adding material resets manual progress, so the intended batch is selected before shaping begins without a GUI.

The Pottery Wheel advances with empty-hand interactions. The Stone Anvil uses ordered center/edge/horn actions with an item in `firstworks:hammers`; heat-requiring workpieces are heated in the Kiln and carried to the anvil. Legacy custom recipes without forge metadata retain simple smashing. Ceramic firing, lime production, and copper annealing use campfires before copper and can use faster furnace recipes later. The Smelter burns native furnace fuels continuously after explicit ignition, consuming one fuel item per burn period. Recipe completion does not extinguish the fire. Its base ceiling is 800°C; copper casting requires 1085°C. Compressed air raises the ceiling to 1150°C until the reserve runs out. Heat then falls gradually toward the base ceiling. A successful survival blow costs one food point and supplies up to 250 mB of air. Fuel insertion preserves processing progress. Input or catalyst top-ups on a heated station also preserve progress and running state when the selected recipe id remains unchanged; if the insertion changes the selected recipe, processing resets before the new recipe begins.

### GUI-free insertion role resolution
Normal right-click insertion favors workshop recipe roles before fuel when an item can serve more than one role. Existing input batches are allowed to grow to a larger matching `input_count` before a same-item catalyst is selected; once the loaded batch satisfies a recipe that needs the held catalyst, the catalyst slot is preferred. On heated stations, **sneak-right-click any native furnace fuel item to force it into the fuel reserve**. Automation remains explicit: item-handler slot 0 is input, slot 1 is catalyst, slot 2 is fuel, and slot 3 is output.

### KubeJS lifecycle events
Workshop processing has the same start/completion extension surface as the older processing APIs:

- `FirstworksEvents.workshopProcessingStarting(event)`: cancellable before the first manual work unit or before the first temperature-qualified casting tick. Cancelling a batch leaves the fire burning and does not refund fuel. The event exposes `level`, `pos`, `workshop`, `station`, `recipeId`, `recipe`, and copies of `input`, `catalyst`, and `result`.
- `FirstworksEvents.workshopProcessingCompleted(event)`: fires after output is produced and exposes the same context using snapshots of the batch that completed.

For ticking Smelters, a cancelled start is latched until workshop state changes or the furnace is explicitly restoked, avoiding per-tick event spam. Manual stations may retry on the next explicit player work action.

## Resin tapping
Cut a horizontal face of a living log with a knife. A chain of tagged logs must reach natural leaves. Right-click a mature amber scar for one Resin. The cut then starts growing again.

Shape one Clay Ball on the Pottery Wheel with four turns and fire it on a campfire or in a furnace. Combine the Fired Clay Cup with a Stick, Twine and Heavy Leather. Use the tap on the cut. A mature cut starts the cup with one Resin. Random ticks add Resin until the cup holds eight.

Right-click to collect any amount. Emptying a full cup always dries the cut. Smaller harvests can also dry it, with a chance of one in eight per unit collected. Use a knife on a dry tap to restart flow. Sneak-right-click to remove the assembly and recover its contents.

## Default primitive-copper contract
1. Build a **Smelter** with seven refractory bricks and one Mortar in the top-center slot. Place a fired **Crucible** on top. Load any furnace fuel into the base and light it with an igniter. Each fuel lasts as long as it does in a furnace.
2. Add three Raw Copper or three matching copper ore blocks to the Crucible. After 12 seconds at 750°C or hotter, collect the Crude Copper Billet with tongs.
3. Anneal the billet on a campfire, heat it in a lit Kiln, then hammer it on a Stone Anvil for a Copper Ingot. At 500°C or hotter, a Copper Ingot can become a Copper Plate (Flatten, Draw, Flatten) or eight Copper Fasteners (Draw, Flatten, Bend).
4. Spend two fasteners on **Bellows**. Point them directly at the Smelter or connect them with **Air Pipes**. Pump to raise its ceiling from 800°C to 1150°C. The Kiln stays airless.
5. Put up to four billets into an empty Crucible. They melt at 1085°C. Attach a **Pouring Spout** to its side. Place an **Ingot Mold** or **Casting Channel** directly in front of the open lip at the same height, or one block below the spout. A front connection takes priority. Extend channels sideways or down to one or more molds.
6. Right-click the spout to open or close it. Redstone holds it open. Each pour fills as many empty molds as the liquid allows, nearest first. Any remainder stays in the Crucible. Collect the ingots after four seconds. If copper solidifies below 1030°C, reheat it to 1085°C.

Use **Hafting Compound** for the Stone Hammer, Copper Hammer and Copper Knife. Use **Rope** for the Basket, Loom and Bellows. A Barrel accepts Crude Cordage or Rope, so you can ret fibre before spinning your first Twine.

The Copper Spindle uses one fastener. The Copper Hammer and backported tools and sword use one fastener and Hafting Compound. Backported armor uses plates and fasteners. Iron, gold and diamond tools and swords each need one fastener alongside Rope or Hafting Compound. Iron shears use a fastener as their pivot.

Rub two Leather with one Ground Ochre, then seal both pieces with 500 mB of Tannin Solution for ten minutes to make one Heavy Leather for the Pottery Wheel, Resin Tap or Bellows. Wash raw iron in a sealed Barrel for a chance of Raw Ochre and grind it into powder.

Grind a Brick, Fired Clay Cup, empty Clay Bucket or Flower Pot for one Grog in a Mortar and Pestle or two in a Quern.

**Gold is casting-only.** Put Raw Gold, Gold Ore, Deepslate Gold Ore or Nether Gold Ore in the Crucible. Supply compressed air to reach 1064°C. Each piece melts directly into 144 mB of molten gold. Pour into an Ingot Mold and collect one Gold Ingot after four seconds.

**Iron** yields one billet per piece. Washed Iron needs 750°C and fuel alone. Raw Iron and iron ore blocks need 850°C and compressed air. Melt the billet at 1125°C and pour 144 mB per ingot. Iron cools in five seconds. These are gameplay temperatures. Direct furnace and blast furnace recipes for these ores are disabled by default. Look up the ore, billet, fluid or ingot in JEI under **Smelting** and **Casting**.

**Moving molten metal** requires an iron bucket. Close the spout and add matching billets or gold ore while the metal is hot. Seven portions make 1008 mB. Filling a bucket takes 1000 mB and leaves 8 mB in the Crucible. Use the filled bucket on another Crucible to empty it. A clay bucket breaks on contact with molten metal.

**Copper equipment** fills the gap between bone or flint and iron. On versions without vanilla copper equipment, craft a copper sword, pickaxe, axe, shovel, hoe and four armor pieces. The tools last 220 uses and mine the same blocks as stone tools. Versions with vanilla copper equipment keep their native set.

The Firstworks copper knife and plates use vanilla copper ingots so packs can gate mature metallurgy later without replacing the primitive mechanics. Copper Knife repair also uses vanilla copper ingots.

`enablePrimitiveCopperProgression=true` by default. While enabled, Firstworks removes the six vanilla smelting/blasting recipe ids for raw copper, copper ore, and deepslate copper ore on datapack sync and replaces the winning `minecraft:furnace` recipe with the fastener recipe. See the [pack integration notes](PACKMAKERS.md#primitive-progression-and-integration) for alternate acquisition paths. When disabled, Firstworks leaves the winning vanilla/datapack recipes for those ids untouched while retaining the Smelter, cast/annealed billets, Stone Anvil recipe, and all other Firstworks mechanics for packs that want to compose their own progression. The mortar and pestle grinds one brick into one grog before copper is available (three crush strikes followed by 40 held grinding ticks). The quern requires copper fasteners and upgrades the yield to two grog per brick. The stone hammer uses a stone head, Hafting Compound, and stick handle.

Kilns and Smelters require player ignition: load fuel, then right-click with Flint and Steel, a four-use Fire Starter, or a Fire Charge. Modded items implementing NeoForge `FIRESTARTER_LIGHT` work automatically; other items can be added to `#firstworks:workstation_igniters`. Successful ignition costs one durability on damageable items or consumes one nondamageable item, except in creative mode. Failed or redundant ignition costs nothing. Both hands are supported. Automation can load fuel but never ignites it.

Both stations draw queued fuel automatically when a burn period ends. After burnout, add fuel and use an igniter. Bellows raise the temperature ceiling and cannot relight a furnace. If the fire goes out or the temperature drops below the threshold, casting pauses. Keep the same batch loaded and restore heat to resume. A burning furnace can start another batch without a new ignition.

## Iron washing, ochre and fluid containers

Seal **Raw Iron** in a Barrel with 250 mB of water per piece for 30 seconds. On 1.12.2 and 1.16.5, use Iron Ore. Each piece yields one **Washed Iron** and has an independent 25% chance of one Raw Ochre. Open the barrel and collect both together. Washing lowers the heat needed to make a billet by 100°C.

Mix one Ground Ochre with Resin and Twine for **three Hafting Compound**. The charcoal powder recipe still makes two. Load eight Ground Ochre together in a Crucible above a lit Smelter to recover one Cast Iron Billet. Washed Iron cannot be washed again.

The Mortar gives **two Ground Ochre per Raw Ochre**, requiring two crushes and 48 held-grind ticks. The copper-gated Quern gives **eight Ground Ochre per four Raw Ochre** in 60 work (12 cranks at the default five work per crank). It has the same material yield with faster batch throughput. Craft each Ground Ochre into **one vanilla Red Dye**, then use the dye for vanilla coloring and recipes. Ground Ochre itself is not a DyeItem and is not advertised as directly dyeing sheep, leather, wool or pottery. Grinding and dye crafting are shown in JEI; pigment tooltips and the Field Guide explain the loop.


For barrel container compatibility and datapack customization, see [PACKMAKERS.md](PACKMAKERS.md).
