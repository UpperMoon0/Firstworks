# Automation and sided access

[Docs](../README.md) / [Pack maker guide](README.md)

## Item and fluid transfer

- **Barrel (`firstworks:barrel`)**:
  - **Top Face**: Inserts items into input store; fills input fluid store.
  - Bottom automation extracts the main output from slot 1, the byproduct from slot 2 and fluid from the output tank. Slot 0 remains the input. Manual collection takes both item stacks together.
  - **Side Faces**: Bi-directional item transfer (input insertion / output extraction); fluid insertion into input store, output-first fluid drainage.
  - **Lid Lock**: Closing the lid locks all automated item/fluid transfer until opened.
  - **Redstone**: Rising redstone edge toggles the lid state.
- **Loom (`firstworks:loom`)**:
  - Exposes item input/output capabilities.
  - Mechanism operation requires held shuttle input. Generic repeated clicks from a fixed deployer do not complete weaving; Create-specific layouts have not been validated.
- **Brick Mold (`firstworks:brick_mold`)**:
  - All faces expose the same two-slot item handler: slot 0 accepts valid mold ingredients and slot 1 exposes completed output.
  - Create Deployer in empty-hand "Use" mode performs presses.
- **Woven Basket (`firstworks:basket`)**:
  - 9-slot primitive storage container with full automation and hopper support.
- **Mortar & Pestle (`firstworks:mortar_and_pestle`)**:
  - Exposes standard NeoForge `IItemHandler` capability (extracts output only).
- **Quern (`firstworks:quern`)**:
  - **Top Face**: Inserts raw ingredients into input slot.
  - **Bottom Face**: Extracts completed result from output slot (raw input cannot be extracted by automation).
  - **Side Faces / Unsided**: Accepts input insertion and output extraction.
  - **Processing**: Has no powered processing capability. Automated transfer does not advance work; only a player's empty-hand crank does.
- **Workshop stations (`pottery_wheel`, `stone_anvil`, `kiln`, `crucible_furnace`)**:
  - All faces expose the same four-slot handler: slot 0 input, slot 1 catalyst, slot 2 fuel, slot 3 output.
  - The Smelter catalyst slot holds exactly one item; its recipes must use `catalyst_count: 1`. Input and fuel remain stackable. Older saved catalyst stacks keep one installed item and return surplus as dropped items on the next server tick.
  - Automation can insert valid items into slots 0–2 and extract output from slot 3. The Kiln and Stone Anvil also allow workpiece extraction from slot 0. Request the entire stack when it carries forge progress. A partial request returns nothing. Fuel and catalysts cannot be extracted through the handler.
  - Normal player right-click favors recipe input/catalyst roles. On heated stations, sneak-right-click any item with a native furnace burn value forces it into slot 2, so fuel remains reachable even when a pack recipe also uses that item as input or catalyst.
  - Adding recipe input or catalyst preserves active progress and running state when the selected recipe id remains unchanged; if the insertion changes the selected recipe, processing resets before the new recipe begins. Adding reserve fuel preserves progress. The fire consumes queued fuel when its current burn period ends, even during a batch.

## Air Pipe networks

Air Pipe and Unfired Air Pipe keep their registry IDs `firstworks:tuyere` and `firstworks:unfired_tuyere`. Fire the unfired piece before placing it. Pipes connect on all six faces. The nozzle is the only Bellows connection. Only Smelters receive air.

A stroke shares air across lit Smelters, starting with the lowest reserves. Excess stays in the pipes and then the Bellows. Each scan visits up to 256 loaded pipes. Breaking a pipe vents only its own contents. Individual buffers survive reloads.

External fluid systems can extract from the nozzle, insert into the Smelter and transfer in either direction through pipes. Pipes expose up to their combined capacity, backed by connected Bellows. Inputs accept firstworks:compressed_air and, on versions with fluid tags, fluids in #firstworks:compressed_air. Extraction always returns Firstworks compressed air. Disable `enableAirAutomation` to keep only the built-in network. Reopen the world or restart the server after changing this switch or the air capacities so external connections are rebuilt.

## Choosing between input and catalyst
Normal right-click insertion favors workshop recipe roles before fuel when an item can serve more than one role. Existing input batches are allowed to grow to a larger matching `input_count` before a same-item catalyst is selected; once the loaded batch satisfies a recipe that needs the held catalyst, the catalyst slot is preferred. On heated stations, **sneak-right-click any native furnace fuel item to force it into the fuel reserve**. Automation remains explicit: item-handler slot 0 is input, slot 1 is catalyst, slot 2 is fuel, and slot 3 is output.
