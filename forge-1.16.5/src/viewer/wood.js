onEvent('block.registry', function (event) {
    Firstworks.registerWoodType(event, 'kubejs:smoked_oak', {
        planks: 'minecraft:oak_planks',
        slab: 'minecraft:spruce_slab',
        log: 'minecraft:oak_log',
        strippedLog: 'minecraft:stripped_oak_log'
    })
    Firstworks.registerWoodType(event, 'kubejs:decorative', {
        planks: 'minecraft:oak_planks',
        slab: 'minecraft:spruce_slab',
        log: 'minecraft:birch_log',
        recipes: false
    })
})
