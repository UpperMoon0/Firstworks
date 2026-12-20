var firstworksRetted = false
events.listen('firstworks.barrelProcessCompleted', function (event) {
  if (String(event.getRecipeId()) === 'firstworks:ret_plant_fibre') firstworksRetted = true
})
events.listen('firstworks.barrelProcessStarting', function (event) {
  if (firstworksRetted && String(event.getRecipeId()) === 'firstworks:mix_mortar') event.cancel()
})

events.listen('block.registry', function (event) {
  Firstworks.registerWoodType(event, 'kubejs:smoked_oak', {
    planks: 'minecraft:planks', slab: 'minecraft:wooden_slab', slabMeta: 1, log: 'minecraft:log',
    plankTexture: 'minecraft:blocks/planks_oak', logTexture: 'minecraft:blocks/log_oak'
  })
})
