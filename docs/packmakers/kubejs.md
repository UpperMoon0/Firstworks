# KubeJS scripting

[Docs](../README.md) / [Pack maker guide](README.md)

## Custom Wood Type Registration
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

## KubeJS Recipe Registration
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

## KubeJS Event Handlers & Payload Fields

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
