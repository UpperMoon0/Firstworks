# Tags and animal drops

[Docs](../README.md) / [Pack maker guide](README.md)

Firstworks exposes data-driven tags for extensible pack integration. Below are the exact shipped default contents for each tag:

## Public tags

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
| `#firstworks:crucible_furnace_fuels` | `minecraft:coal`, `minecraft:charcoal` | Legacy compatibility tag. Fuel acceptance follows native furnace burn values. |
| `#firstworks:charcoal_igniters` | `firstworks:fire_starter`, `minecraft:flint_and_steel`, `minecraft:fire_charge` | Extra mound igniters alongside the native fire-starting ability. |
| `#firstworks:raw_hides` | `firstworks:raw_hide` | Raw hide items removed during animal drop normalization before adding `firstworks:raw_hide`. Packs integrating third-party animal mods should add items like `naturalist:hide` here. |
| `#firstworks:tree_bark` | `firstworks:tree_bark` | Stripped bark items used for brewing tannin solution in barrels. |
| `#firstworks:barrels` | All barrel item variants | Item classification for barrel workstations. |
| `#firstworks:looms` | All loom item variants | Item classification for loom workstations. |
| `#firstworks:wooden_looms` | The eleven bundled loom items | Separate item tag with the same shipped members as `#firstworks:looms`. |
| `#firstworks:heat_protection` | `firstworks:primitive_tongs`, `firstworks:copper_tongs` | Offhand protection or tagged armor for [hot handling](heat.md#cooling-and-hot-handling). |
| `#firstworks:heatable_items` | Copper billets, the iron billet, `firstworks:copper_plate` and `minecraft:copper_ingot` | Additional items eligible for heating. |
| `#firstworks:lime_sources/mineral` | `minecraft:calcite` | Mineral lime source. |
| `#firstworks:lime_sources/large_shell` | `minecraft:nautilus_shell` | Large shell lime source. |
| `#firstworks:lime_sources/small_shell` | Empty | Add small shells for [lime production](progression.md#carbonate-inputs). |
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

### Fluid tags

Add compatible input fluids to `#firstworks:compressed_air` in `data/firstworks/tags/fluid/compressed_air.json`. It includes `firstworks:compressed_air` by default. [Air pipes](automation.md#air-pipe-networks) always export Firstworks compressed air.

## Animal Material Profiles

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
