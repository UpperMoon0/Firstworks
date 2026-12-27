# Make and verify a pack change

[Docs](../README.md) / [Pack maker guide](README.md)

Use a disposable world with the same mod list and settings as the pack. Test one change at a time.

## Turn off bark drops

On NeoForge 1.21.1, set `enableBarkDrops=false` in the [active server config](configuration.md#server-settings). Check the world override if changing the instance file has no effect. On Forge and NeoForge 26.x, use [firstworks.properties](firstworks.properties) in the instance’s `config` directory.

Restart the server and reconnect. Strip a fresh log in Survival. The log should change and the tool should wear without dropping bark. Provide another way to make tannin if the pack still requires leather.

## Replace a recipe

On NeoForge 1.21.1, put a datapack in the world’s `datapacks` folder. Give it a `pack.mcmeta` at the root.

```json
{"pack":{"pack_format":48,"description":"Firstworks spinning example"}}
```

Copy the [40-tick spinning example](recipes.md#3-hand-spinning-firstworksspinning) to `data/firstworks/recipe/spin_twine.json` inside that pack. This replaces the [bundled recipe](../../src/main/resources/data/firstworks/recipe/spin_twine.json). Use a new namespace only to add a separate recipe.

Run `/reload` and check `/datapack list enabled`. Hold a wooden spindle in the main hand and two Retted Fibre in the offhand. Hold Use for two seconds at normal tick speed. Expect two Twine. Copper spindles work faster.

## If the change does not appear

- **Pack missing** — check that the pack metadata and `data` directory sit together at the root.
- **Recipe ignored** — check the server log for the recipe ID, ingredient errors and reload failures. Check whether another pack replaces the same ID.
- **Vanilla recipe still changed** — check the [progression switches](progression.md) that rewrite vanilla recipe IDs.
- **Client disagrees with the server** — match startup files on both sides and restart after changing registered tools or wood types. Verify actual output in Survival before relying on a recipe viewer.

For other loaders see [processing formats](ports.md#custom-processing-recipes).
