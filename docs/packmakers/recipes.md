# Datapack recipes

[Docs](../README.md) / [Pack maker guide](README.md)

These examples use the NeoForge 1.21.1 data format. See [other loaders](ports.md#custom-processing-recipes) before copying them. For molten fluids and molds use [casting definitions](heat.md#fluid-casting).

## Field Guide

The default Book and Plant Fibre recipe has two IDs. Only one loads at a time.

| Recipe ID | When it loads | Result |
| --- | --- | --- |
| `firstworks:field_guide` | The [reader for this build](../compatibility.md#field-guide) is installed | Illustrated guide |
| `firstworks:field_guide_plain` | The reader is absent | Written guide |

Forge 1.12.2 stores recipes under `assets/firstworks/recipes` and does not load vanilla datapacks. On builds with datapack support, copy both recipes from the target jar and edit the ingredients in each. Preserve the loader conditions and result data so players get the correct book. Test crafting with and without the reader. Existing books keep their original format.

Illustrated recipe pages follow recipe IDs. Keep the original IDs when replacing recipes. If you change progression, review the written guide pages and the illustrated instructions too. Those describe the default pack and do not update automatically.

## Processing recipes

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

Use thread on the loom to load up to one stack in a single action. Empty-hand held Use grabs the visible shuttle; guide your aim horizontally to carry the weft across. The grip survives gaps in the frame and delayed samples; another player can take over a stale grip at the actual shuttle. Each crossing takes at least eight held server samples, followed by six packing ticks; only packing completion credits the row and swaps the shuttle side. Ordinary clicks cannot advance weaving. Release pauses a partial crossing; saves preserve its position and any pending packing. Sneak-use returns thread and resets work. Item insertion is rejected during an active batch. The client option `loomInputAssistance` in `firstworks-client.toml` replaces aim movement with held input at the same maximum speed and with the same outputs. Finished output waits in the loom; release the shuttle and right-click the frame, even with thread in hand, to collect it without resetting the current batch. Item transfer remains automatable; mechanical input still requires a player. Starting/completed KubeJS events remain available, and the starting event fires once per batch. `event.loom.getShed()` and `event.loom.isShuttleRight()` expose the mechanism state.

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

**Overlapping ingredients.** The Quern selects the highest matching `priority` and breaks ties by recipe ID. Set a higher priority for a specific ingredient than for a broad fallback tag. Increasing `quernManualWorkPerCrank` increases progress and rotation per turn.

### 7. Workshop Processing (`firstworks:workshop_processing`)
Stone/Copper workshop stations use one shared recipe type with a station selector. Full interaction and extension details live in [Workshop recipes](workshop.md).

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
| `forge` | Object | Omitted | Stone Anvil only. [Ordered actions](workshop.md#stone-anvil-ordered-forging-and-workability) determine the work count when present. |

Use `catalyst_count: 1` for the Smelter because only one catalyst fits. KubeJS supports `.requiredTemperature(value)`. Use `event.custom` for `result_heat` or `forge`, which the bundled builder schema omits.

### 8. Cooling treatments (`firstworks:cooling_treatment`)

The [treatment schema and example](heat.md#cooling-treatment-recipes) describe temperature thresholds, medium selection and output changes. [Cooling profiles](heat.md#cooling-medium-profiles) are separate datapack resources.

### Special crafting recipes

These four serializers use the crafting grid. The bundled JSON contains only a `type` field. The Java implementation determines the inputs and result. To change those rules, replace the recipe ID with a suitable alternative.

| Recipe ID | Serializer | Bundled behavior |
| --- | --- | --- |
| `firstworks:scraped_hide` | `firstworks:scraping` | One Soaked Hide and a primitive knife yield one Scraped Hide. A damageable knife takes one wear and returns unless it breaks. |
| `firstworks:fleece_dyeing` | `firstworks:fleece_dyeing` | Combine one dye with one to eight slots of Raw Fleece or Clean Wool. Use a single material type. Each occupied material slot contributes one recolored item. |
| `firstworks:wool_block` | `firstworks:wool_block` | Four slots of matching Clean Wool yield one wool block of that color. |
| `firstworks:textile_bed` | `firstworks:textile_bed` | With textile progression enabled, fill the top row with Cloth, the middle with matching Clean Wool and the bottom with planks. The bed takes the wool color. |

## Mortar: crush and held grinding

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
- `crush` requires `count` 1–64 (no duration). Hold the mortar in the main hand and ingredients in the offhand; tap Use (release within `mortarTapTicks` server ticks (default 6)) for one discrete strike. Strikes have a four-tick debounce. A placed mortar accepts empty-hand strikes aimed at the bowl center.
- `grind` requires `duration` 1–72000 (no count). Hold Use beyond the server-configured tap threshold; each validated server use tick earns one work tick. Release to pause, and begin a new gesture at the next stage. Changing either hand, contents, world or recipe resets the handheld batch. A placed mortar accepts sustained empty-hand grinding on its inner bowl/rim.
- Stages may be crush-only, grind-only, or mixed. Wrong actions never advance a stage. The pestle strikes vertically for crushing and moves in a circle during actual grinding. Effects stop when grinding pauses.
- Handheld progress is transient and belongs to the current player, tool and unchanged input stack. It is lost on disconnect or recipe reload, without loss of ingredients. Placed mortars retain their saved stage, progress, and lifecycle state across upgrades, save and reload.
- The handheld result is delivered only when the full batch completes. Sneak-use places the legacy station, where ordinary use collects output even with an ingredient in hand. Sneak-empty-hand use retrieves input. Existing automation on placed mortars can insert/extract but does not supply work; no automation or placement is required by the handheld recipe.
- Starting/completed KubeJS hooks are preserved on supported targets. `event.handheld` distinguishes the handheld operator (`event.player`, `event.mortar == null`) from a placed mortar (`event.mortar`). A cancelled handheld start stays blocked until contents/tool or recipe changes. For placed mortars, `event.mortar.getStageIndex()` (zero-based), `getStageProgress()`, and `getStage()` expose stage state in the reference implementation; the legacy no-player `startGrinding()` remains callable but returns false.

Use `ServerEvents.recipes(event => event.custom({...}))` for these optional metadata objects, including `forge`, `processing`, and loom `weaving`. Existing recipe builders and recipes without metadata remain valid. The examples above can be passed directly to `event.custom`.
