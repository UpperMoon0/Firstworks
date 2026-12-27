## 0.0.22

- The Field Guide now explains which iron input to wash, how much water to use and the 25% chance of getting Raw Ochre per piece.
- On NeoForge 26.2, both guides include the Copper Spindle and Copper Tongs in their own chapters. The written guide keeps short recipe endings together and returns you to the relevant contents page.
- Corrected copper equipment, Bellows and optional integration advice across builds. The guide now distinguishes live recipes from bundled instructions and removes unsupported furnace timings on Forge 1.12.2.
- Clarified guide customization and integration support for pack makers.

## 0.0.21

- Firstworks now runs without Patchouli on NeoForge 1.21.1. Craft a Book with Plant Fibre to get a readable Field Guide on every supported build.
- Install GuideME on NeoForge 26.2 for an illustrated Field Guide with linked topics and recipes. Other builds use Patchouli for the illustrated guide.
- The documentation now separates pack customization from technical references.

## 0.0.20

- Mortar now binds all available brick families. Cut finished bricks without extra mortar. Disable `enableMasonryProgression` to restore vanilla crafting and stonecutting.
- Jade shows one shared Barrel capacity and one air reserve per block. Ochre recipe lists and ambient heat labels no longer crowd item tooltips.
- Wash iron to make a billet at 750°C on fuel alone. Raw Iron and iron ores require 850°C and compressed air.
- JEI separates Air Compression and Air-Assisted Heating from Smelting. Jade shows the combined burn time of active and queued furnace fuel.
- Fire Charges can light Charcoal Mounds. Disposable igniters are consumed once on successful ignition.
- Share compressed air across lit Smelters and store excess in Air Pipes and Bellows. Jade shows reserves and heating time. JEI shows production and consumption by heat stage.
- Pack makers can independently disable Tree Bark drops, Plant Fibre drops, new resin scars and external air automation. Existing worlds start with empty air buffers.
- Place a Crucible on a lit Smelter to make your first copper billet without Bellows. Existing Crucible Furnaces become Smelters.
- Forge a hot Copper Ingot directly into a Copper Plate or eight Copper Fasteners. Iron shears and all iron, gold and diamond tools and swords now need one fastener each.
- Rub two Leather with one Ground Ochre before tanning them into Heavy Leather. The Pottery Wheel and Resin Tap each need one Heavy Leather.
- Dye white plaster blocks in batches of eight for all 16 colors.
- Recycle fired clay cups, empty clay buckets and flower pots into Grog in a Mortar and Pestle or Quern.
- Hafting Compound secures hammer heads and copper blades. Rope binds Baskets, Looms and Bellows. Barrels accept Rope or Crude Cordage.
- Copper Spindles, Copper Hammers and backported copper equipment use fasteners.
- Craft Bellows with two Copper Fasteners. Melt billets and pour directly into Ingot Molds or through branching Casting Channels. Control the spout by hand or with redstone.
- Spouts pour over the lip into a channel or mold below. Place a channel or mold directly in front for a level connection. Mold inlets and flowing branches follow the layout.
- Unfired crucibles and molds match their fired shapes and use custom clay textures. Stone placement, impacts, footsteps and breaking have new sounds.
- Pack makers can add fluid casting recipes with custom melting and cooling settings. Fluids use their own texture and tint with optional glow.
- Melt raw gold or gold ore directly in a Crucible at 1064°C and cast it into ingots. Gold skips the billet stage.
- Mount a Resin Tap on a knife cut to collect up to eight Resin. Shape a cup on the Pottery Wheel, fire it, then bind it to a stick with Twine and Heavy Leather. Jade shows the fill level and JEI shows both collection methods.
- Wash iron in sealed Barrels for a chance of Raw Ochre. Knives leave normal block drops intact. Use Ground Ochre to make Hafting Compound, Heavy Leather or red dye. Barrel recipes support an optional second item with a configurable chance.
- Place Air Pipes to branch a line between several Bellows and Smelters, including vertical runs.
- Equipped tongs now pick up hot drops and workshop items in Creative mode without losing durability.
- Hear distinct sounds for grinding, spinning, forging, barrel use and other workshop actions. Charcoal Piles now have their own texture and crunch underfoot.
- See ingredients, output, controls and work progress above the hotbar. The work HUD respects remapped Use controls and can be disabled.
- Craft Copper Tongs for 192 transfers. Both Copper Tongs and Copper Shears require one Copper Fastener. Pale ash handles help distinguish wood from copper.
- Pack makers can register spindles, hammers and tongs in config/firstworks/tools.json and provide 2D sprites or 3D models.
- Spin fibre on a Hand Spindle or Copper Spindle. Both show yarn only while spinning. Copper takes 24 ticks instead of 32 for Twine and lasts 256 batches.
- Work billets with a Copper Hammer that lasts twice as long as stone. Copper Shears give you an earlier pair of shears with 128 uses.
- Watch the pestle move as you work. A Mortar and Pestle lasts 128 handheld batches. Pausing costs nothing, and placing and picking up the mortar keeps its wear.
- Keep clay in hand to load, press and collect bricks. Right-click other workstations with the next ingredient to collect finished items first. Hot items still require protection.
- Use the Mortar and Pestle by hand for small batches: tap to pound and hold to grind, using the same processing recipes. Preview the result and follow each stage above the hotbar. Choose a tap duration within the server's limits.
- Mill every standard mortar ingredient at the Quern. Four eggs give two Crushed Eggshells, a bone gives four Bone Meal, and one charcoal gives three Charcoal Powder.
- See the workpiece between the tong jaws as it cools. The tooltip warns about burns and the action bar explains failed transfers. Packs can tune pickup restrictions, burn damage and the time between burns independently.
- Carry one hot workpiece inside each pair of Primitive Tongs. Hot items carried outside proper protection cause burns based on their temperature.

## 0.0.19

- Firstworks 0.0.19 supports Forge 1.12.2, 1.16.5 and 1.20.1 and NeoForge 1.21.1, 26.1.2 and 26.2. Choose the file matching your loader and Minecraft version.

- Craft a hand spindle in a 2x2 grid with flint beside a binding and a stick below the binding. The vertical flint, binding and stick recipe always makes a knife.
- Sneak with tongs in the offhand to retrieve hot work. Sneak controls also support hammering, pottery batches, fuel selection and barrel ingredients.
- Keep custom loom progress, high furnace temperatures and the selected forging recipe across reloads. Reheat unfinished workpieces without adding the anvil catalyst to the kiln. Switching crucible recipes restarts casting.
- Respect pack-defined binding, flour and dough tags on 1.16.5 and newer. On 26.x, copper tools require strong bindings when enabled and cakes accept all vanilla eggs. On 1.12.2, disabling masonry restores vanilla brick smelting.
- On Forge 1.12.2 and 1.16.5, disable new copper veins or use another mod's raw copper and ingots. Newer versions keep vanilla copper and its textures.
- Distinguish the squat cast copper billet, round annealed billet and flat finished ingot in inventory. Forge 1.12.2 and 1.16.5 also have separate raw copper and ingot sprites.

- Redraw 16 textures on a 16x16 grid, including the Field Guide, copper tools and billets, resin, leather, powders and refractory materials.

- Browse Firstworks materials, wood variants and colored fleece in a dedicated creative tab. See wood names on bark, dye colors on fleece and use instructions on materials and stations.
- Toggle barrel lids with redstone pulses and use offhand containers. Keep finished batches in the workshop when your inventory is full.
- Hold a loom grip across the open frame without using blocks behind it. Watch fabric grow with each stroke and hear workshop actions as you work.
- Find kiln heating, fuel choices, forge steps and cooling effects in JEI. Configure Jade readouts separately for different stations.

- Move the shuttle and loose thread together on all five ports. Highlight the thread when aiming at the shuttle and animate the beater at the end of each stroke.

- Keep querns turning smoothly between batches and animate the pestle continuously while grinding. Show translated item and fluid names in Jade and add progress bars on Forge 1.20.1 and NeoForge 26.x.
- Use Java 8 with the optional Cherry Blossom Grotto 0.4.1 integration on Forge 1.16.5.

- Match furnace heating and anvil batch sizes against the complete item stack. Preserve ingredient and catalyst data in JEI previews. Translate rich text, attributes, potion contents and maps on older Forge versions.
- Support loader-defined ingredient types, stack-specific fluid data, registered fluid surfaces and JEI fluid slots. Configure extra fluid tags on 1.12.2. Preserve dye colors, repair costs, tooltip flags and enchantments on older Forge targets.
- Add open-barrel processing, fluid tags and simultaneous item and fluid outputs. Match alternative ingredients and component requirements, preserve supported result data and follow recipe defaults and ordered mortar steps.

- Mix string, twine and pack-defined fibres in rope and basket recipes. Set loom shed patterns and pass counts per recipe. Add custom spinning recipes on 1.12.2.
- Match spindle timing, feedback and usage statistics across the ports. Render heated items with additive light and preserve supported cooling recipe properties on older Forge versions.

- Animate the hand spindle, shape hot metal with each strike and support custom forge stages. Open barrels show wood-specific bark and dyed fleece. KubeJS events expose the level, position, recipe and batch fluids.

- Highlight the selected hammering surface. Support alternate hammers, resin tools and igniters. Show bellows direction, air reserve, mound progress and pile size on supported Jade versions.

- Show workpieces, moving tools, kiln embers, bellows and the stages of a copper pour on all five ports. Open barrels show liquid levels and items. Looms show loaded strands, the loose thread and woven cloth.

- Register custom barrel and loom families through KubeJS on the four ports with matching builds. Both 26.x versions also support wood families defined in startup JSON.

- Add cooling treatment recipes, permanent reheating locks, JEI treatment displays, steam and quenching sounds to the five ports. Check the destination stack limit and saved forging progress before changing a workpiece.

- Add JEI processing displays to the five ports and Jade readouts and KubeJS events where matching APIs are available. Add gameplay settings and custom animal drops and cooling profiles.

- Work in progress for Forge 1.12.2, 1.16.5 and 1.20.1 and NeoForge 26.1.2 and 26.2. Add plant fibre gathering, bone and flint knives for harvesting, fire starters and the primitive tongs recipe.
- Add water barrels, tiered tools, clay water buckets, cooking, brick molds, pottery wheels, mortars and querns. Load processing recipes through server datapacks or legacy startup JSON.
- Add looms, fleece, baskets, leather processing, tannin buckets, resin tapping, standing torches, copper casting, kilns, bellows and anvil work. Supply copper ore on the two versions without vanilla copper.
- Add charcoal mounds, ochre, animal drops, recipe progression, field guides and a campfire and smoker on Forge 1.12.2.
- Add sided barrel automation, station item handlers, hot pickup protection, dropped-item cooling and survival materials for all eleven barrel and loom finishes.
