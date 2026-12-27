# Custom tool example

[Pack maker guide](../../README.md) / [Tool registration](../../configuration.md#custom-tool-types)

This example registers Ash Spindle, Slate Hammer and Smith Tongs. It uses the built-in art to keep the example small. The tools have no bundled survival recipes.

1. Merge the three entries in `config/firstworks/tools.json` into the matching file on both server and client. Create the file if needed. Restart both sides.
2. Put `assets` and `pack.mcmeta` in a client resource pack and enable it. The provided metadata targets Minecraft 1.21.1. For other versions, use the metadata of a resource pack for that version.
3. For 26.x, also merge `26.x/assets` into the resource pack's `assets` directory. For 1.12.2, merge `1.12.2/assets` for the legacy language file.
4. Test with `/give @p firstworks:ash_spindle`, `/give @p firstworks:slate_hammer` and `/give @p firstworks:smith_tongs`. Use two Retted Fibre in the offhand to spin. Add your own recipes.

## Make a sprite

Copy the example hammer model for any of the three kinds. Point `layer0` at `firstworks:item/my_tool` and supply `assets/firstworks/textures/item/my_tool.png`. The model filename must match the registered item path. Use `minecraft:item/generated` for a flat item or `minecraft:item/handheld` for the angled grip. For a static sprite on 26.x, use the hammer's simple item definition with the matching model path.

## Make a 3D tool

The sample tongs inherit the Copper Tongs geometry and replace the binding. Replace the parent with your own model or supply a complete JSON model with textures, elements and display transforms. A spindle can use the same static approach. For animation, use the eight overrides from the sample spindle and point them to your own frames. A value of zero is idle. The 26.x example uses the active-use condition and the eight-tick use cycle instead.

The sample IDs and files are optional. Keep registry IDs stable across world upgrades.
