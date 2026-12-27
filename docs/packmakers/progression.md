# Progression and recipe overrides

[Docs](../README.md) / [Pack maker guide](README.md)

## Primitive progression and integration

With `enablePrimitiveCopperProgression` enabled, the server rewrites `minecraft:furnace` at datapack sync. Eight `#minecraft:stone_crafting_materials` surround one `firstworks:copper_fasteners`. The existing recipe ID keeps the recipe book and JEI in sync. Disable this setting and reload to keep the winning pack recipe and vanilla copper cooking routes. Recipes with other IDs remain pack-owned. Furnaces found in structures, recovered from furnace minecarts or carried over from old worlds still work. Looted copper can shorten the route, but still needs forging into fasteners.

The copper switch removes `minecraft:copper_ingot_from_smelting_*` and `minecraft:copper_ingot_from_blasting_*` for exactly `raw_copper`, `copper_ore` and `deepslate_copper_ore`, including datapack overrides at those IDs. The independent masonry switch replaces base brick crafting for clay, Nether, red Nether, stone, End stone, prismarine, polished blackstone, quartz, deepslate, mud, tuff, resin, cinnabar and sulfur where available. It removes direct stonecutter shortcuts from unbound inputs into these families and deepslate tiles. Cutting, weathering and firing finished brickwork remain available.

With `enableMasonryProgression=true`, overrides at the exact vanilla IDs in [Masonry.java](../../src/main/java/com/nstut/firstworks/Masonry.java) are suppressed, including `minecraft:brick` on modern versions. Override `firstworks:mortar_bound_brick_block` for clay or `firstworks:mortar_bound_<block ID>` for other families, such as `firstworks:mortar_bound_stone_bricks`. Set it to `false` to keep winning vanilla IDs and hide only the listed Firstworks replacements. Custom IDs remain untouched. Restart ports after editing `config/firstworks.properties`.

Both settings retain the Brick Mold, campfire and furnace firing, and wet mortar for workshop construction. After changing settings use `/reload` or restart the server to rebuild recipes from the pack. Existing stations and inventories need no conversion.

## Food Recipe Overrides & Interop IDs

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

Because all Firstworks routes match by common tag (`#c:flours/wheat`, `#c:doughs/wheat`), adding your own flour or dough items to those tags is usually enough — no recipe removal required. See [Common NeoForge Tags](tags.md#common-neoforge-tags-datactagsitem).

## Carbonate inputs

| Item tag or item | Default | Lime | Furnace ticks | Campfire ticks |
| --- | --- | ---: | ---: | ---: |
| `#firstworks:lime_sources/mineral` | Calcite | 2 | 180 | 540 |
| `#firstworks:lime_sources/large_shell` | Nautilus Shell | 2 | 360 | 1080 |
| `#firstworks:lime_sources/small_shell` | Empty until populated | 1 | 360 | 1080 |
| `firstworks:crushed_eggshells` | Mortar output | 1 | 360 | 1080 |

The existing `firstworks:smelt_lime` ID stays in place. The mortar recipe `firstworks:grind_eggshells` takes four matching items in `#firstworks:lime_sources/eggs` (chicken eggs, optional blue and brown eggs), one crush and 16 grinding ticks. Keep tags disjoint and reserve them for carbonate sources.

## In-World Charcoal Mound System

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
