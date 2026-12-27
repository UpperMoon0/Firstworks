# Workshop stations

[Docs](../README.md) / [Pack maker guide](README.md)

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
- `forge` is optional and restricted to the Stone Anvil. Its [ordered actions](#stone-anvil-ordered-forging-and-workability) override the numeric work count.
- `required_temperature` sets the minimum crucible temperature in °C, default 1085, range 0–5000.
- `result_heat` defaults to `station`. Eligible crucible outputs inherit the station temperature up to the item maximum. Use `none` to keep the recipe result’s original heat. See [cooling and protection](heat.md).
- `priority`: optional integer, default 0. Higher values win when multiple recipes match the same loaded workshop state.

For Java/API integrations, `WorkshopRecipe` uses `WorkshopRecipeInput`, which carries the station, primary input stack, and catalyst stack. Standard `RecipeManager#getRecipeFor` calls therefore enforce the complete workshop state instead of matching only the primary item. Firstworks' station block entity then applies its deterministic multi-match ordering on top of that contract.

When multiple recipes at one station match the loaded input and catalyst, Firstworks first selects the highest `priority`. At equal priority it selects the largest satisfied `input_count`; at equal batch size, a matching catalyst-specific recipe wins over a catalyst-free fallback. Recipe id is the final deterministic tie-breaker. Packmakers can therefore define explicit override priority while still using distinct batch sizes or catalysts as intentional in-world selectors.

The bundled Pottery Wheel still uses batch size as its data contract: 1 Refractory Clay shapes an air pipe, 2 shapes a casting mold, and 3 shapes a crucible. Players do not have to count repeated insertion clicks, however: while holding a valid wheel ingredient, **sneak-right-click the top plate**. The inner, middle, and outer rings load a 1, 2, or 3 item batch in one physical placement gesture, and the rendered workpiece immediately previews the selected recipe. Normal item insertion remains available for arbitrary pack recipes and batch sizes above three. Adding material resets manual progress, so the intended batch is selected before shaping begins without a GUI.

The Pottery Wheel advances with empty-hand interactions. The Stone Anvil uses ordered center/edge/horn actions with an item in `firstworks:hammers`; heat-requiring workpieces are heated in the Kiln and carried to the anvil. Legacy custom recipes without forge metadata retain simple smashing. Ceramic firing, lime production, and copper annealing use campfires before copper and can use faster furnace recipes later. The Smelter burns native furnace fuels continuously after explicit ignition, consuming one fuel item per burn period. Recipe completion does not extinguish the fire. Its base ceiling is 800°C; copper casting requires 1085°C. Compressed air raises the ceiling to 1150°C until the reserve runs out. Heat then falls gradually toward the base ceiling. A successful survival blow costs one food point and supplies up to 250 mB of air. Fuel insertion preserves processing progress. Input or catalyst top-ups on a heated station also preserve progress and running state when the selected recipe id remains unchanged; if the insertion changes the selected recipe, processing resets before the new recipe begins.

### KubeJS lifecycle events
Workshop processing has the same start/completion extension surface as the older processing APIs:

- `FirstworksEvents.workshopProcessingStarting(event)`: cancellable before the first manual work unit or before the first temperature-qualified casting tick. Cancelling a batch leaves the fire burning and does not refund fuel. The event exposes `level`, `pos`, `workshop`, `station`, `recipeId`, `recipe`, and copies of `input`, `catalyst`, and `result`.
- `FirstworksEvents.workshopProcessingCompleted(event)`: fires after output is produced and exposes the same context using snapshots of the batch that completed.

For ticking Smelters, a cancelled start is latched until workshop state changes or the furnace is explicitly restoked, avoiding per-tick event spam. Manual stations may retry on the next explicit player work action.

## Resin tapping
Cut a horizontal face of a living log with a knife. A chain of tagged logs must reach natural leaves. Right-click a mature amber scar for one Resin. The cut then starts growing again.

Shape one Clay Ball on the Pottery Wheel with four turns and fire it on a campfire or in a furnace. Combine the Fired Clay Cup with a Stick, Twine and Heavy Leather. Use the tap on the cut. A mature cut starts the cup with one Resin. Random ticks add Resin until the cup holds eight.

Right-click to collect any amount. Emptying a full cup always dries the cut. Smaller harvests can also dry it, with a chance of one in eight per unit collected. Use a knife on a dry tap to restart flow. Sneak-right-click to remove the assembly and recover its contents.

## Stone Anvil: ordered forging and workability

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

## Default workshop progression
1. Build a **Smelter** with seven refractory bricks and one Mortar in the top-center slot. Place a fired **Crucible** on top. Load any furnace fuel into the base and light it with an igniter. Each fuel lasts as long as it does in a furnace.
2. Add three Raw Copper or three matching copper ore blocks to the Crucible. After 12 seconds at 750°C or hotter, collect the Crude Copper Billet with tongs.
3. Anneal the billet on a campfire, heat it in a lit Kiln, then hammer it on a Stone Anvil for a Copper Ingot. At 500°C or hotter, a Copper Ingot can become a Copper Plate (Flatten, Draw, Flatten) or eight Copper Fasteners (Draw, Flatten, Bend).
4. Spend two fasteners on **Bellows**. Point them directly at the Smelter or connect them with **Air Pipes**. Pump to raise its ceiling from 800°C to 1150°C. The Kiln stays airless.
5. Put up to four billets into an empty Crucible. They melt at 1085°C. Attach a **Pouring Spout** to its side. Place an **Ingot Mold** or **Casting Channel** directly in front of the open lip at the same height, or one block below the spout. A front connection takes priority. Extend channels sideways or down to one or more molds.
6. Right-click the spout to open or close it. Redstone holds it open. Each pour fills as many empty molds as the liquid allows, nearest first. Any remainder stays in the Crucible. Copper and gold cool in four seconds, iron in five. If copper solidifies below 1030°C, reheat it to 1085°C.

Use **Hafting Compound** for the Stone Hammer, Copper Hammer and Copper Knife. Use **Rope** for the Basket, Loom and Bellows. A Barrel accepts Crude Cordage or Rope, so you can ret fibre before spinning your first Twine.

The Copper Spindle uses one fastener. The Copper Hammer and backported tools and sword use one fastener and Hafting Compound. Backported armor uses plates and fasteners. Vanilla copper, iron, gold and diamond tools and swords each need one fastener alongside Rope or Hafting Compound. Iron shears use a fastener as their pivot.

Rub two Leather with one Ground Ochre, then seal both pieces with 500 mB of Tannin Solution for ten minutes to make one Heavy Leather for the Pottery Wheel, Resin Tap or Bellows. Wash raw iron in a sealed Barrel for a chance of Raw Ochre and grind it into powder.

Grind a Brick, Fired Clay Cup, empty Clay Bucket or Flower Pot for one Grog in a Mortar and Pestle or two in a Quern.

**Gold is casting-only.** Put Raw Gold, Gold Ore, Deepslate Gold Ore or Nether Gold Ore in the Crucible. Supply compressed air to reach 1064°C. Each piece melts directly into 144 mB of molten gold. Pour into an Ingot Mold and collect one Gold Ingot after four seconds.

**Iron** yields one billet per piece. Washed Iron needs 750°C and fuel alone. Raw Iron and iron ore blocks need 850°C and compressed air. Melt the billet at 1125°C and pour 144 mB per ingot. Iron cools in five seconds. These are gameplay temperatures. Direct furnace and blast furnace recipes for these ores are disabled by default. Look up the ore, billet, fluid or ingot in JEI under **Smelting** and **Casting**.

**Moving molten metal** requires an iron bucket. Close the spout and add matching billets or gold ore while the metal is hot. Seven portions make 1008 mB. Filling a bucket takes 1000 mB and leaves 8 mB in the Crucible. Use the filled bucket on another Crucible to empty it. A clay bucket breaks on contact with molten metal.

**Copper equipment** fills the gap between bone or flint and iron. On versions without vanilla copper equipment, craft a copper sword, pickaxe, axe, shovel, hoe and four armor pieces. The tools last 220 uses and mine the same blocks as stone tools. Versions with vanilla copper equipment keep their native set.

The Firstworks copper knife and plates use vanilla copper ingots so packs can gate mature metallurgy later without replacing the primitive mechanics. Copper Knife repair also uses vanilla copper ingots.

`enablePrimitiveCopperProgression=true` by default. While enabled, Firstworks removes the six vanilla smelting/blasting recipe ids for raw copper, copper ore, and deepslate copper ore on datapack sync and replaces the winning `minecraft:furnace` recipe with the fastener recipe. See the [pack integration notes](progression.md#primitive-progression-and-integration) for alternate acquisition paths. When disabled, Firstworks leaves the winning vanilla/datapack recipes for those ids untouched while retaining the Smelter, cast/annealed billets, Stone Anvil recipe, and all other Firstworks mechanics for packs that want to compose their own progression. The mortar and pestle grinds one brick into one grog before copper is available (three crush strikes followed by 40 held grinding ticks). The quern requires copper fasteners and upgrades the yield to two grog per brick. The stone hammer uses a stone head, Hafting Compound, and stick handle.

Kilns and Smelters require player ignition: load fuel, then right-click with Flint and Steel, a four-use Fire Starter, or a Fire Charge. Modded items implementing NeoForge `FIRESTARTER_LIGHT` work automatically; other items can be added to `#firstworks:workstation_igniters`. Successful ignition costs one durability on damageable items or consumes one nondamageable item, except in creative mode. Failed or redundant ignition costs nothing. Both hands are supported. Automation can load fuel but never ignites it.

Both stations draw queued fuel automatically when a burn period ends. After burnout, add fuel and use an igniter. Bellows raise the temperature ceiling and cannot relight a furnace. If the fire goes out or the temperature drops below the threshold, casting pauses. Keep the same batch loaded and restore heat to resume. A burning furnace can start another batch without a new ignition.

## Iron washing, ochre and fluid containers

Seal **Raw Iron** in a Barrel with 250 mB of water per piece for 30 seconds. On 1.12.2 and 1.16.5, use Iron Ore. Each piece yields one **Washed Iron** and has an independent 25% chance of one Raw Ochre. Open the barrel and collect both together. Washing lowers the heat needed to make a billet by 100°C.

Mix one Ground Ochre with Resin and Twine for **three Hafting Compound**. The charcoal powder recipe still makes two. Load eight Ground Ochre together in a Crucible above a lit Smelter to recover one Cast Iron Billet. Washed Iron cannot be washed again.

The Mortar gives **two Ground Ochre per Raw Ochre**, requiring two crushes and 48 held-grind ticks. The copper-gated Quern gives **eight Ground Ochre per four Raw Ochre** in 60 work (12 cranks at the default five work per crank). It has the same material yield with faster batch throughput. Craft each Ground Ochre into **one vanilla Red Dye**, then use the dye for vanilla coloring and recipes. Ground Ochre itself is not a DyeItem and is not advertised as directly dyeing sheep, leather, wool or pottery. JEI and the Field Guide show the recipes.
