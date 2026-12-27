# Testing clients and servers

[Docs](../README.md) / [Technical reference](README.md)

## Automated checks

From the repository root, run `python -m unittest discover -s scripts` for the Python checks. For NeoForge 1.21.1 run both Gradle configurations in separate invocations.

```sh
./gradlew clean build runGameTestServer
./gradlew -PbucketCompat clean build runGameTestServer
```

Use `gradlew.bat` on Windows. The second command rebuilds with BucketLib compatibility enabled. See [build prerequisites](build.md) for JDK selection and optional dependencies.

## Release checks for each target

- Test a fresh dedicated server and matching client. Check recipe loading, models,
  localization, rejoining and inventory persistence. Use a disposable world.
- Run the [manual spindle checks](#manual-spindle-checks) on each port, including the 1.12.2 final-use case.
- Compare survival inputs, blocks and block entities, fluids, automation,
  thermal processing, tools, networking, rendering, configuration, guide and integrations against 1.21.1.
  Keep existing worlds separate until migration has been tested.
- The three newer ports run native GameTests. Forge 1.12.2 and 1.16.5 use an integrated survival world for barrel interactions.

## Dedicated and integrated worlds

For a port, use `python scripts/dedicated.py forge-1.20.1` with the desired target name. The harness expects Minecraft EULA acceptance in `<target>/build/dedicated-run/eula.txt` before starting. It connects to a loopback server, places a barrel, restarts the world and checks that a second client session sees the same barrel. Look for `FIRSTWORKS_DEDICATED_RESTART_PASS`. Add `--pair` to test two simultaneous clients as well.

Use a disposable instance and a fresh world. Install only the matching Firstworks jar on both sides with the matching loader. Keep saves separate between targets. All builds work without a guide mod. Dedicated server restarts and simultaneous player checks use the [loopback harness](../../scripts/dedicated.py). Check physical input and rendering in a client. Existing 1.21.1 scripts and datapacks cannot be reused unchanged.

Use `python scripts/restart.py all --offline` to test reopening a disposable single-player save on each port. With Jade installed on supported ports, inspect bellows to check the target furnace and air reserve. Look at a charcoal pile for its count or a mound for the phase, time remaining and expected yield. Use matching builds on the server and client.

### Integrated input check

After staging the optional APIs, run `python scripts/restart.py all --offline --input-only` on a graphical machine. This launches each port in a disposable world. It sets the Use binding during client event handling, then checks hopper transfers, treatment reload, mortar progress, release, shuttle movement and grip ownership on the integrated server. It leaves physical mouse control to the player. Use the default settings for this check.

## Field Guide checks

Run `./gradlew runGameTestServer` at the root with and without `-PtestGuide`. In each port directory, stage the pinned dependencies in a separate invocation first. Forge needs JEI available during project configuration. Run the client once without the reader and once with it.

```sh
./gradlew -PtestGuide prepareFirstworksApis
./gradlew -PtestViewer runClient
./gradlew -PtestViewer -PtestGuide runClient
```

On NeoForge 26.2 the GuideME probe checks all 36 topics and the index.

Craft a Book with Plant Fibre. Verify that only one recipe matches. With the reader installed, open the workshop illustrations and recipe reference. Without it, verify that the written guide has readable pages.

## Workshop checks

Test the first furnace from a fresh world. Fire molded clay bricks on a campfire, grind brick into grog and fire refractory parts. Place a crucible above a lit smelter. Smelt three raw copper into a billet and collect hot output with offhand tongs. Anneal the billet on a campfire, heat it in the kiln and use a stone hammer on the anvil. Flatten at the center, draw on the surrounding face, bend on the horn and flatten again. Flatten, draw and flatten a hot ingot into a plate. For eight fasteners, draw, flatten and bend a hot ingot. Put one in the center of the furnace recipe.

For charcoal, surround four connected logs with dirt except for one face. Use an igniter on the exposed log. Seal the opening within 1,200 ticks, then wait 6,000 ticks. Check for three charcoal, or one after an early shell breach.

### Manual station checks

- Insert one Clay Ball or Refractory Clay in the Brick Mold. Use twice, then collect the unfired brick with an empty hand. With clay still held, pressing must leave the remaining stack intact.
- Insert one, two or three Refractory Clay in the Pottery Wheel for an unfired air pipe, casting mold or crucible. Use an empty hand six, eight or eight times respectively. Changing the input count resets work. Sneak with an empty hand to withdraw it.
- Insert four Wheat in the Quern and crank it twelve times for four Flour.
- Insert one Bone in the Mortar and Pestle. Use the center twice at least four ticks apart, then the outer top surface 32 times to make three Bone Meal. Check that releasing use stops work. Use the automated input check below to exercise the client binding and packet path.
- Fire an unfired clay bucket, then transfer water to and from an open barrel. Forge 1.12.2 uses the furnace registry and Firstworks campfire and smoker blocks.

### Textile checks

Shear a grown sheep with a primitive knife for one Raw Fleece at eight durability, or with shears for three to five at one durability. Washing preserves color. Dye one to eight slots of the same material with one dye. Four matching Clean Wool craft one wool block. For beds, place Cloth across the top, three matching Clean Wool in the middle and planks below. Textile progression replaces vanilla string-to-wool and bed routes by default. Disable enableTextileProgression to restore vanilla crafting and sheep drops.

### Loom checks

Insert String or Twine, at least four of one type. Start with an empty hand on the shuttle. Repeatedly use the horizontal track toward the far end, then reverse after packing. Each crossing requires at least eight movement samples and six packing ticks. After four crossings, take one Cloth with an empty hand. Sneak with an empty hand to retrieve unused input. Try unloading and reloading during a crossing. The saved fractional position should persist even on 1.12.2, which uses four visual positions instead of nine.

The ports send held-use updates to the server and expose loom inventory automation. Set loomInputAssistance=true in the client’s firstworks.properties to move automatically toward the opposite end after gripping. The client sends its preference with held input. The server still checks reach, aim, permission, ownership and timing. GameTests invoke the guide handler directly. The integrated input fixture drives the Use binding with the player facing the shuttle.

### Manual spindle checks

1. Craft a spindle using the [port recipes](../packmakers/ports.md#survival-recipes) and ret four Plant Fibre in a barrel.
2. In survival, put the spindle in the main hand and the fibre in the offhand. Release Use early and check that the fibre and tool remain intact. Hold Use for 32 ticks and check that the player receives two Twine, consumes two fibres and loses one point of spindle durability.
3. Repeat in creative. The output should appear without fibre consumption or tool damage.
4. On Forge 1.12.2, use `/give @p firstworks:hand_spindle 1 127` to prepare the last use. Equip it, fill every other main inventory slot with unrelated items, remove any Twine and put two Retted Fibre in the offhand. Spin once. The tool should break and two Twine should drop for pickup. Check the ground and inventory together because the empty hand can accept the drop shortly afterward. Legacy damage breaks above 127, giving 128 uses.
