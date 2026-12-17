// Add a test armor piece without replacing the built-in tongs tag.
ServerEvents.tags('item', event => {
    event.add('firstworks:heat_protection', 'minecraft:iron_chestplate')
})
