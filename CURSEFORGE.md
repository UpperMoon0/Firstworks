# Firstworks

Firstworks supports Forge 1.12.2, 1.16.5 and 1.20.1 and NeoForge 1.21.1, 26.1.2 and 26.2. Craft a Book with Plant Fibre for the Field Guide. Install [GuideME](https://modrinth.com/mod/guideme) on NeoForge 26.2 or [Patchouli](https://modrinth.com/mod/patchouli) on the other builds for illustrated pages and live recipes. Without a reader, the same recipe gives a vanilla written guide.

Firstworks brings primitive, hands-on processing into the world through Barrels, hand tools, Looms, clay and masonry stations, resin tapping, Pottery Wheels, Stone Anvils, Bellows, Smelters, Querns, and Charcoal Mounds. Load materials directly into each workstation and watch the work take shape without a machine screen or instant conversion.

Its early-survival chains cover fibre and cloth, leatherworking, resin and tool bindings, masonry, refractory ceramics, primitive copperworking, lime/plaster construction, grain milling, and charcoal production. The systems are data-driven and deliberately reusable by modpacks.

## Barrels and wet processing

![A threaded loom beside an open water barrel and a sealed barrel](https://raw.githubusercontent.com/UpperMoon0/Firstworks/main/docs/images/textiles.png)

- Separate item/fluid input and output stores sharing 4000 mB fluid capacity
- Open/sealed recipe states with visible in-world contents
- Rain collection, redstone lid control, and standard NeoForge item/fluid capabilities
- Every vanilla wood family plus pack-extensible custom wood support
- Datapack and KubeJS recipe support

Open barrels accept NeoForge fluid containers, including BucketLib Wooden and Ceramic Buckets and compatible modded fluids. Containers retain their own restrictions and returned items. Manual use fills input and drains output first from any face; sealed lids and automation face rules remain. Firstworks clay buckets remain water/tannin-only; Water Bottles add 250 mB. Jade lists each stored fluid and amount; rejected transfers show a recovery hint. Creative extraction returns a filled container.

Use either hand to open a sealed barrel. On open barrels a supported offhand container transfers without triggering an empty-mainhand lid/output action. If a fluid-capable item also matches a datapack barrel recipe ingredient, **sneak-use** to insert it; normal use still transfers fluid.

Barrels anchor tanning, fibre retting, mortar mixing, tannin brewing, and other early wet-processing recipes.

## Fibre, weaving, hides, and stronger tools

Gather Plant Fibre, twist Crude Cordage, ret better fibres, and spin Twine with the Hand Spindle. The Copper Spindle takes 24 ticks per batch and lasts twice as long. Copper Shears let you shear sheep before reaching iron and last 128 uses. Wooden Looms turn Twine or String into Cloth through visible manual shuttle work. Sheep provide color-aware Raw Fleece that can be washed into Clean Wool for textile progression.

Animals provide Raw Hide. Seal eight Rotten Flesh with 1000 mB of water in a Barrel for five minutes to recover one Raw Hide. Soak, scrape, tan and dry hides from either source to make Leather.

Primitive Flint, Bone and Copper Knives support fibre gathering and hide work.

- Seal **Raw Iron** in a Barrel with 250 mB of water per piece for 30 seconds. On 1.12.2 and 1.16.5, use Iron Ore. Each piece yields one **Washed Iron** and has an independent 25% chance of one Raw Ochre. Open the barrel and collect both together. Washing lowers the heat needed to make a billet by 100°C.

## Renewable resin tapping

![A ripe scar on the left spruce and a resin tap with a collecting cup on the right](https://raw.githubusercontent.com/UpperMoon0/Firstworks/main/docs/images/resin.png)

Cut the side of a living spruce or jungle tree with a knife. Collect one Resin from a ripe scar, or mount a Resin Tap on the cut to catch up to eight in its built-in cup. Right-click to empty the cup, refresh a dry cut with a knife, or sneak-right-click to take the tap down.

Public resin-tree and tapping-tool tags let modpacks add third-party trees or tools without code. Mix Resin and Twine with Charcoal Powder or Ground Ochre for Hafting Compound.

## Pottery, refractory ceramics, and masonry

![A pottery wheel between a kiln and a wooden brick mold](https://raw.githubusercontent.com/UpperMoon0/Firstworks/main/docs/images/pottery.png)

Keep clay in hand at the Wooden Brick Mold. Right-click to load, press twice, then collect the unfired brick. Repeat without changing slots. The Pottery Wheel provides a broader data-driven workshop for shaping refractory components directly in-world.

The pottery chain includes:

- Grog and Refractory Clay
- Unfired and fired Refractory Bricks
- Crucibles and Air Pipes
- Reusable Casting Molds
- A tactile Pottery Wheel with animated work and 1/2/3-item primary-input placement by top-plate hit radius
- Campfire and furnace firing for ceramic components

Wet Mortar remains the primitive binder for structural brick construction.

## Primitive copperworking

Craft **Primitive Tongs** from two sticks and one Twine before you start. Upgrade to **Copper Tongs** for 192 transfers, three times the life of primitive tongs. Both Copper Tongs and Copper Shears use one Copper Fastener each. Use empty tongs in either hand to collect a hot workpiece (500°C or hotter by default). Each pair carries one item, or an indivisible unfinished forging batch. The jaws show the workpiece as it cools. Check its tooltip before unloading. Use loaded tongs on a compatible station to insert the workpiece, or sneak-use in air to unload it. Hot items carried outside tongs cause temperature-dependent burns unless tagged worn protection applies.

1. Build a **Smelter** with seven refractory bricks and one Mortar in the top-center slot. Place a fired **Crucible** on top. Load any furnace fuel into the base and light it with an igniter. Each fuel lasts as long as it does in a furnace.
2. Add three Raw Copper or three matching copper ore blocks to the Crucible. After 12 seconds at 750°C or hotter, collect the Crude Copper Billet with tongs.
3. Anneal the billet on a campfire, heat it in a lit Kiln, then hammer it on a Stone Anvil for a Copper Ingot. At 500°C or hotter, a Copper Ingot can become a Copper Plate (Flatten, Draw, Flatten) or eight Copper Fasteners (Draw, Flatten, Bend).
4. Spend two fasteners on **Bellows**. Point them directly at the Smelter or connect them with **Air Pipes**. Pump to raise its ceiling from 800°C to 1150°C. The Kiln stays airless.
5. Put up to four copper billets into an empty Crucible. They melt at 1085°C. Attach a **Pouring Spout** to its side. Place an **Ingot Mold** or **Casting Channel** directly in front of the open lip at the same height, or one block below the spout. A front connection takes priority. Extend channels sideways or down to one or more molds.
6. Right-click the spout to open or close it. Redstone holds it open. Each pour fills as many empty molds as the liquid allows, nearest first. Any remainder stays in the Crucible. Copper and gold cool in four seconds, iron in five. If copper solidifies below 1030°C, reheat it to 1085°C.

![Bellows supply a smelter through an air pipe as molten copper pours from the crucible through channels into two molds](https://raw.githubusercontent.com/UpperMoon0/Firstworks/main/docs/images/casting.png)

Use **Hafting Compound** for the Stone Hammer, Copper Hammer and Copper Knife. Use **Rope** for the Basket, Loom and Bellows. A Barrel accepts Crude Cordage or Rope, so you can ret fibre before spinning your first Twine.

The Copper Spindle uses one fastener. The Copper Hammer and backported tools and sword use one fastener and Hafting Compound. Backported armor uses plates and fasteners. Vanilla copper, iron, gold and diamond tools and swords each need one fastener alongside Rope or Hafting Compound. Iron shears use a fastener as their pivot.

Rub two Leather with one Ground Ochre, then seal both pieces with 500 mB of Tannin Solution for ten minutes to make one Heavy Leather for the Pottery Wheel, Resin Tap or Bellows. Wash raw iron in a sealed Barrel for a chance of Raw Ochre and grind it into powder.

Grind a Brick, Fired Clay Cup, empty Clay Bucket or Flower Pot for one Grog in a Mortar and Pestle or two in a Quern.

**Gold is casting-only.** Put Raw Gold, Gold Ore, Deepslate Gold Ore or Nether Gold Ore in the Crucible. Supply compressed air to reach 1064°C. Each piece melts directly into 144 mB of molten gold. Pour into an Ingot Mold and collect one Gold Ingot after four seconds.

**Iron** yields one billet per piece. Washed Iron needs 750°C and fuel alone. Raw Iron and iron ore blocks need 850°C and compressed air. Melt the billet at 1125°C and pour 144 mB per ingot. Iron cools in five seconds. These are gameplay temperatures. Direct furnace and blast furnace recipes for these ores are disabled by default. Look up the ore, billet, fluid or ingot in JEI under **Smelting** and **Casting**.

**Moving molten metal** requires an iron bucket. Close the spout and add matching billets or gold ore while the metal is hot. Seven portions make 1008 mB. Filling a bucket takes 1000 mB and leaves 8 mB in the Crucible. Use the filled bucket on another Crucible to empty it. A clay bucket breaks on contact with molten metal.

**Copper equipment** fills the gap between bone or flint and iron. On versions without vanilla copper equipment, craft a copper sword, pickaxe, axe, shovel, hoe and four armor pieces. The tools last 220 uses and mine the same blocks as stone tools. Versions with vanilla copper equipment keep their native set.

Surround one fastener with eight cobblestone to craft a furnace.

Packs can disable `enablePrimitiveCopperProgression` to retain their furnace crafting and copper smelting recipes.

## Mortar, Quern, grain, and construction materials

The handheld Mortar & Pestle handles small precision grinding jobs: hold the ingredients in your offhand, tap use to pound and hold use to grind. One mortar lasts 128 handheld batches. Sneak-use places it as a workstation. Breaking it returns the mortar with its wear intact. Turn the Quern by hand to mill larger batches. Hoppers can load ingredients and collect the output.

Mill wheat into Flour (`#c:flours/wheat`), knead Wheat Dough (`#c:doughs/wheat`), and use it for early food progression. Quern recipes support explicit overlap priority for pack-defined ingredients.


These recipes show the yield for the same amount of input.

| Ingredient | Mortar & Pestle | Quern | Default cranks |
| --- | --- | --- | --- |
| 4 matching eggs | 1 Crushed Eggshells | 2 Crushed Eggshells | 5 |
| 1 bone | 3 Bone Meal | 4 Bone Meal | 6 |
| 1 charcoal | 2 Charcoal Powder | 3 Charcoal Powder | 7 |
| 1 brick | 1 Grog | 2 Grog | 8 |
| 4 Raw Ochre | 8 Ground Ochre in four batches | 8 Ground Ochre in one batch | 12 |

The work HUD shows the ingredient, result and Use control above the hotbar. Follow the bar for held work and the segments for individual actions. It appears for spindles, handheld and placed mortars, brick molds, querns, pottery wheels and stone anvils. Set `workHud=false` in the client configuration to hide it. Set your preferred tap duration with `mortarTapPreference` in the client configuration. Zero uses the server default.

- Crushing Raw Ochre twice and grinding for 48 ticks produces pigment. Each Ground Ochre makes one Red Dye.
- Mix one Ground Ochre with Resin and Twine for **three Hafting Compound**. The charcoal powder recipe still makes two. Load eight Ground Ochre together in a Crucible above a lit Smelter to recover one Cast Iron Billet. Washed Iron cannot be washed again.

Fire one Calcite or one Nautilus Shell on a campfire or in a furnace for two Lime. Fire each Crushed Eggshells item for one Lime. Four matching eggs yield one Lime through the mortar or two through the quern. Use Lime to make Plaster. Four Plaster make one White Plaster Block. Surround a dye with eight white blocks to color them.

## Earthen charcoal mounds

Build a connected log pile, encase it with suitable earthen blocks, leave an opening, ignite it, then seal the mound. Smoke, sound, and state changes communicate carbonization in-world. Finished mounds produce physical layered Charcoal Pile blocks rather than silently converting inventory items.

## Baskets and other survival pieces

- 9-slot Woven Baskets with hopper/automation support
- Standing Torches for rustic floor-supported lighting
- Fire Starters with four successful ignitions each
- Clay Buckets for water and tannin handling before iron

## Made for survival and modpacks

Firstworks can stand alone as a tactile early-game overhaul or serve as the primitive processing layer of a larger technology pack. Major progression systems have server-configurable switches, while recipes, public tags, workshop overlap priority, fuel acceptance, and KubeJS lifecycle events provide finer packmaker control.

Optional integrations make the systems readable without replacing their in-world character:

Firstworks supports JEI on all builds. Jade integration is unavailable on Forge 1.12.2 and KubeJS integration is unavailable on NeoForge 26.2.

- **Jade** shows live status for Barrels, Looms, Brick Molds, Mortar & Pestle, Querns, Charcoal Mounds/Piles, Pottery Wheels, Stone Anvils, Kilns, Smelters, and Bellows airflow.
- **JEI** adds categories for Barrel Processing, Hand Spinning, Loom Weaving, Brick Molding, Mortar Grinding, Quern Grinding, Workshop Processing, Kiln Heating, Air Compression, Air-Assisted Heating, Smelting, Casting, Cooling Treatment, and Charcoal Mound information. Workshop views include station catalysts, Bellows requirements, and native furnace fuels.
- **KubeJS** supports custom recipes, wood registration, and start/completion lifecycle events, including cancellable workshop starts.

For the full recipe schemas, public tags, configuration options, automation contract, and KubeJS examples, see the [Packmaker Guide](https://github.com/UpperMoon0/Firstworks/blob/main/docs/packmakers/README.md).

## Credits

Firstworks is inspired by [TerraFirmaCraft](https://www.curseforge.com/minecraft/mc-mods/terrafirmacraft) and its hands-on approach to believable survival progression.

Choose the file that matches your Minecraft version and loader. Keep worlds separate across Minecraft versions.
