# Firstworks

Firstworks 0.0.19 supports Forge 1.12.2, 1.16.5 and 1.20.1 and NeoForge 1.21.1, 26.1.2 and 26.2. See the [build matrix](docs/MULTIVERSION.md) for Java, loader and integration requirements.

Firstworks is a standalone Minecraft mod about primitive, in-world processing. Barrels, hand-operated textile tools, clay and masonry stations, resin tapping, Pottery Wheels, Stone Anvils, Bellows, Smelters, Querns, and Charcoal Mounds turn early-game materials into tangible workshop projects without machine menus or instant conversions.

The mod has no hard dependency on Create or other tech mods. Its recipes, tags, progression switches, automation surfaces, Jade tooltips, JEI categories, and KubeJS lifecycle hooks are designed to be reusable by modpacks and datapacks.

---

Pack makers can [register custom spindles, hammers and tongs](docs/PACKMAKERS.md#custom-tool-types) with 2D sprites or 3D models on all six builds.

## Installing Firstworks

For Minecraft **1.21.1**, use Java **21**, NeoForge **21.1.238 or later for 1.21.1** and **Patchouli 1.21.1-93 or later** on both client and server. Put the matching Firstworks and Patchouli jars in each instance’s `mods` folder. Jade, JEI and KubeJS are optional. Craft the Field Guide with a Book and Plant Fibre.

For the other five versions, install the matching Firstworks JAR on both sides. Patchouli is optional where available. Use separate worlds for different Minecraft versions. See [version-specific instructions](docs/MULTIVERSION.md#testing-the-ports).

## Modpack & Datapack Developers

Looking to configure recipes, progression gates, custom wood types, KubeJS events, animal drop profiles, public material tags, or server settings?

👉 **[Read the Full Packmaker & Datapack Developer Guide](docs/PACKMAKERS.md)**

---

## Core Features & Mechanics

### 🪵 Primitive Barrel Processing
- **In-World Crafting**: Craft Barrels from matching planks and slabs across every vanilla wood family.
- **Dual Fluid Stores**: Separate input and output fluid stores share a 4000 mB capacity, preventing recipe contamination.
- Open barrels accept NeoForge fluid containers, including BucketLib Wooden and Ceramic Buckets and compatible modded fluids. Containers retain their own restrictions and returned items. Manual use fills input and drains output first from any face; sealed lids and automation face rules remain. Firstworks clay buckets remain water/tannin-only; Water Bottles add 250 mB. Jade lists each stored fluid and amount; rejected transfers show a recovery hint. Creative extraction returns a filled container.
- **Container vs ingredient**: Ordinary use transfers fluid even if a container matches a datapack barrel recipe. Sneak-use a matching fluid-capable ingredient to insert it instead; on open barrels an offhand container takes priority over empty-mainhand lid/output actions. Using a sealed barrel opens it without transferring anything.
- **Rain Collection**: Open barrels gradually collect rainwater during precipitation (configurable).
- **Automation Ready**: Top face for input items/fluid, bottom face for output items/fluid, side faces for bi-directional transfer. Sealing the lid locks transfer.
- **Redstone Control**: Rising redstone pulses toggle the lid open and closed.

### 🧵 Textile Crafting & Hand Weaving
- **Hand Spindle**: Hold Use with the spindle in your main hand and two Retted Fibre in your offhand. The default recipe produces two Twine after 32 ticks. A Hand Spindle lasts 128 batches. The **Copper Spindle** lasts 256 batches and spins the same fibre in 24 ticks. Yarn appears only while spinning.
- **Looms**: Load a stack of Twine or String in one action, hold Use on the shuttle, and guide it back and forth. Basic Cloth needs four completed crossings. An optional client assistance setting removes repeated aim movement.
- **Automation**: Loom item insertion/extraction remains supported. Weaving requires held shuttle input; a fixed generic click does not weave automatically.
- **Sheep & Fleece**: Sheep drop color-aware Raw Fleece. Wash fleece in water-filled Barrels to make Clean Wool for textile beds.

### 🌲 Resin, Bindings & Primitive Tools
- **Renewable Resin Tapping**: Use a Resin Tap on supported trees to create harvestable resin scars instead of relying on one-off crafting sources.
- **Pack-Friendly Trees & Tools**: Public resin-tree and tapping-tool tags allow packs to add compatible woods and tools without code.
- **Hafting Compound**: Mix Resin and Twine with Charcoal Powder or Ground Ochre to attach tool heads to handles.
- **Primitive Knives**: Flint, Bone, and Copper Knives support fibre harvesting, hide processing, and early crafting.
- Seal **Raw Iron** in a Barrel with 250 mB of water per piece for 30 seconds. On 1.12.2 and 1.16.5, use Iron Ore. Each piece yields one **Washed Iron** and has an independent 25% chance of one Raw Ochre. Open the barrel and collect both together. Washed Iron smelts like ordinary iron ore in the Crucible. You can still smelt the original ore directly in the Crucible.
- **Cordage & Bindings**: Hand-twist Plant Fibre into Crude Cordage; progressively stronger bindings gate tool construction.

### 🧱 Clay, Refractory & Masonry Work
- **Wooden Brick Mold**: Keep clay in hand and right-click to load, press twice, then collect the unfired brick. The next click loads another piece of clay.
- **Pottery Wheel**: Shape data-driven workshop recipes directly in-world, including refractory crucibles, air pipes, and casting molds. The top plate supports 1/2/3-item primary-input batch placement by hit radius.
- **Campfire firing** — Fire ceramics and refractory parts, dry tanned hides and make lime on a campfire. A furnace speeds up these processes after copper.
- **Refractory Chain**: Produce grog, refractory clay, refractory bricks, fired crucibles, air pipes, and reusable casting molds for primitive metallurgy.
- **Wet Mortar**: Mix sand and water in sealed Barrels to create wet mortar for structural brick construction.

### 🔨 Primitive Copper Workshop
- **Smelter and Crucible** — Make your first billet with ordinary fuel. Anneal and forge it into an ingot.
- **Metal casting** — Use copper-gated Bellows to melt billets. Pour through branching Casting Channels into reusable Ingot Molds.
- **Annealing**: Anneal cast billets on a campfire. Heat the annealed billet in a lit Kiln and forge an ingot. Forge the ingot into a Copper Plate, then forge the plate into eight Copper Fasteners. Surround one fastener with eight stone crafting materials to unlock the vanilla furnace.
- **Stone Anvil**: Manually work annealed billets with a hammer into vanilla Copper Ingots. A Stone Hammer lasts 192 strikes and a Copper Hammer lasts 384.
- **Copper Shears** work like iron shears and last 128 uses. Craft them with two diagonal Copper Ingots and one Copper Fastener.
- **Downstream Copper**: Forge plates for armor and fasteners for joints. A Copper Knife takes an ingot, Hafting Compound and a stick.
- **Pack Control** — By default, `enablePrimitiveCopperProgression` replaces the winning `minecraft:furnace` recipe with the fastener recipe and removes the six vanilla copper smelting and blasting IDs. Switch it off to retain pack recipes at those IDs. Disable `enableMasonryProgression` to retain vanilla brick recipes instead of requiring mortar-bound brick blocks. Molds, firing and wet mortar stay available either way. Reload datapacks or restart after changing either setting. Existing furnaces keep working. [Recipe IDs and migration](docs/PACKMAKERS.md#primitive-progression-and-integration)

### 🪨 Quern Workstation
- **Bulk Milling**: Load grain, minerals, pigments, or pack-defined ingredients into the central feed eye.
- **Manual Cranking**: Right-click with an empty hand to turn the crank; work per crank is configurable.
- **Hand Operated**: Item insertion and output extraction can be automated, but processing itself remains manual.
- **Recipe Priority**: Data-driven Quern recipes support explicit priority for intentional overlap handling.
- **Flour & Dough**: Mill wheat into Flour (`#c:flours/wheat`), knead it into Wheat Dough (`#c:doughs/wheat`), then bake or craft it into early foods.

### 🥣 Mortar & Pestle
- Hold the Mortar and Pestle in your main hand and the ingredient batch in your offhand. Tap use to pound and hold use to grind, following the recipe stages. A mortar lasts 128 completed handheld batches. Sneak-use places the station. Picking it back up preserves its wear.

The Quern accepts all five standard Mortar & Pestle ingredients. It also mills wheat into flour. Turn the crank by hand after loading the batch.

| Ingredient | Mortar & Pestle | Quern | Default cranks |
| --- | --- | --- | --- |
| 4 matching eggs | 1 Crushed Eggshells | 2 Crushed Eggshells | 5 |
| 1 bone | 3 Bone Meal | 4 Bone Meal | 6 |
| 1 charcoal | 2 Charcoal Powder | 3 Charcoal Powder | 7 |
| 1 brick | 1 Grog | 2 Grog | 8 |
| 4 Raw Ochre | 8 Ground Ochre in four batches | 8 Ground Ochre in one batch | 12 |

The work HUD shows the ingredient, result and Use control above the hotbar. Follow the bar for held work and the segments for individual actions. It appears for spindles, handheld and placed mortars, brick molds, querns, pottery wheels and stone anvils. Blocked pickups briefly show the hot item and the tongs you need. If your tongs are full, the prompt suggests swapping or unloading them. Set `workHud=false` in the client configuration to hide the panel and keep short action bar warnings. Set your preferred tap duration with `mortarTapPreference` in the client configuration. Zero uses the server default.

- Grind raw ochre into pigment with the Mortar (one raw → two ground, two crushes and 48 grind ticks) or Quern (four raw → eight ground, 60 work / 12 default cranks). Each Ground Ochre can also be crafted into one Red Dye.
- Mix one Ground Ochre with Resin and Twine for **three Hafting Compound**. The charcoal powder recipe still makes two. Surround one charcoal with eight Ground Ochre to recover one Washed Iron. Washed Iron cannot be washed again.

### 🔥 Earthen Charcoal Mounds
- **Physical Construction**: Stack connected logs and encase them with suitable earthen blocks, leaving one opening.
- **Diegetic Feedback**: Ignite the opening, then seal the mound to begin carbonization with smoke, sound, and visual state changes.
- **Physical Charcoal Piles**: Finished mounds replace logs bottom-up with layered Charcoal Pile blocks storing charcoal directly in-world. Look for the dark chunks of charcoal and listen for the crunch underfoot.

### 🧱 Lime & Plaster Construction
- Fire one Calcite or one Nautilus Shell on a campfire or in a furnace for two Lime. Fire each Crushed Eggshells item for one Lime. Four matching eggs yield one Lime through the mortar or two through the quern.
- Make Plaster with Lime, sand and a Water Clay Bucket. Craft four Plaster into a Plaster Block or break the block down again in the crafting grid.

### 📦 Woven Baskets
- 9-slot primitive storage crafted from woven fibres, with hopper and automation support.

### 🥩 Data-Driven Animal Materials & Hide Tanning
- Vertebrate animals drop bones and raw hide from customizable animal material profiles.
- Seal eight Rotten Flesh with 1000 mB of water in a Barrel for five minutes to recover one Raw Hide.
- Soak Raw Hides, scrape them with primitive knives, brew Tannin Solution from tree bark, tan scraped hides, and dry them into Leather or Heavy Leather progression materials.

### 🕯️ Other Early Survival Pieces
- **Standing Torches**: Floor-supported rustic torch stands.
- **Clay Buckets**: Fire-hardened vessels capable of carrying water and tannin solution.

---

## Workstation controls and heat

- **Stone Anvil:** heat a workpiece in the fueled Kiln, transfer it to the anvil, then follow the recipe's center/edge/horn actions. A cooled piece keeps its progress and can be reheated. Custom smashing recipes retain their simple hammer behavior.
- **Mortar and Pestle:** tap use to pound, hold use to grind while holding ingredients in your offhand. Releasing pauses work; there is no autonomous finish timer. Sneak-use places the legacy station, which retains its center/rim controls.
- **Loom:** hold Use on the shuttle and guide it across for the recipe's required crossings.
- **Smelter** — Fire and sparks follow the fuel timer. The Crucible above holds the charge.

See [packmaker documentation](docs/PACKMAKERS.md#0015-workstation-interactions) for optional recipe metadata and compatibility behavior.

Kilns and Smelters require player ignition: load fuel, then right-click with Flint and Steel, a four-use Fire Starter, or a Fire Charge. Modded items implementing NeoForge `FIRESTARTER_LIGHT` work automatically; other items can be added to `#firstworks:workstation_igniters`. Successful ignition costs one durability on damageable items or consumes one nondamageable item, except in creative mode. Failed or redundant ignition costs nothing. Both hands are supported. Automation can load fuel but never ignites it.

### Smelting and casting

1. Build a **Smelter** with seven refractory bricks. Place a fired **Crucible** on top. Load coal or charcoal into the base and light it.
2. Add three Raw Copper or three matching copper ore blocks to the Crucible. After 12 seconds at 750°C or hotter, collect the Crude Copper Billet with tongs.
3. Anneal the billet on a campfire, heat it in a lit Kiln, then hammer it on a Stone Anvil for a Copper Ingot. At 500°C or hotter, use Flatten, Draw, Flatten to make a Copper Plate. Return it to the anvil with tongs and use Flatten, Draw, Bend for eight Copper Fasteners.
4. Spend two fasteners on **Bellows**. Point them directly at the Smelter or connect them with **Air Pipes**. Pump to raise its ceiling from 800°C to 1150°C. The Kiln stays airless.
5. Put up to four billets into an empty Crucible. They melt at 1085°C. Attach a **Pouring Spout** to its side. Place an **Ingot Mold** or **Casting Channel** directly in front of the open lip at the same height, or one block below the spout. A front connection takes priority. Extend channels sideways or down to one or more molds.
6. Right-click the spout to open or close it. Redstone holds it open. Each pour fills as many empty molds as the liquid allows, nearest first. Any remainder stays in the Crucible. Collect the ingots after four seconds. If copper solidifies below 1030°C, reheat it to 1085°C.

Use **Hafting Compound** for the Stone Hammer, Copper Hammer and Copper Knife. Use **Rope** for the Basket, Loom and Bellows. A Barrel accepts Crude Cordage or Rope, so you can ret fibre before spinning your first Twine.

The Copper Spindle uses a fastener. The Copper Hammer and backported copper tools and sword use both a fastener and Hafting Compound. Backported armor uses plates and fasteners. Versions with native copper equipment keep their existing recipes.

**Gold is casting-only.** Put Raw Gold, Gold Ore, Deepslate Gold Ore or Nether Gold Ore in the Crucible. Use Bellows to reach 1064°C. Each piece melts directly into 144 mB of molten gold. Pour into an Ingot Mold and collect one Gold Ingot after four seconds.

**Iron** makes one billet per piece of raw iron, washed iron or iron ore at 750°C. Melt the billet at 1125°C and pour 144 mB per ingot. Iron cools in five seconds. These are gameplay temperatures. Direct furnace and blast furnace recipes for these ores are disabled by default. Look up the ore, billet, fluid or ingot in JEI under **Smelting and casting**.

**Moving molten metal** requires an iron bucket. Close the spout and add matching billets or gold ore while the metal is hot. Seven portions make 1008 mB. Filling a bucket takes 1000 mB and leaves 8 mB in the Crucible. Use the filled bucket on another Crucible to empty it. A clay bucket breaks on contact with molten metal.

**Copper equipment** fills the gap between bone or flint and iron. On versions without vanilla copper equipment, craft a copper sword, pickaxe, axe, shovel, hoe and four armor pieces. The tools last 220 uses and mine the same blocks as stone tools. Versions with vanilla copper equipment keep their native set.

Point the Bellows nozzle at a Smelter or at an **Air Pipe**. Place more Air Pipes face to face to turn corners, climb walls or split a line. Several Bellows can feed the same line. Sneak while placing a pipe against an interactive block. Break a pipe to disconnect that branch and recover the Air Pipe.

Light the furnaces first. Use the Bellows with an empty hand. One stroke replenishes one eligible furnace, prioritizing the lowest air reserve and then the shortest route. A blocked line costs no food. Only loaded pipes carry air.

Both stations burn fuel continuously using native Minecraft furnace durations, independently of recipes. Lit fires consume queued fuel when the timer expires; cold refills require ignition. Bellows affect the Smelter temperature ceiling only: 30 seconds at 1150°C followed by 15 seconds of decay to 800°C. Current heat is clamped to the falling ceiling. Billets melt at 1085°C. Successful blows cost one food point with a one-second cooldown; creative mode is exempt.

A workable item shows the time until it cools below the forging minimum if its cooling profile can reach that point. Cast billets can show `Annealing required`. A permanent reheating restriction remains visible even when cold. Temperature is stored in Celsius with a 20°C ambient baseline. Forge recipes set minimum_temperature; copper defaults to 500°C. heat_ticks controls cooling duration. Item maxima do not rescale already-hot items. Server config `defaultMaxHeatCelsius` supplies the default maximum (1000°C); `itemMaxHeatCelsius` accepts entries such as `minecraft:copper_ingot=1100` or `othermod:metal=1450`. Copper billets and ingots default to 1100°C, iron ingots to 1250°C, and gold ingots to 1000°C. These settings apply only to items that are heatable through a forge recipe or the heatable-item tag.

Billets removed from a hot Crucible carry heat. Drop hot workpieces into water, onto snow or ice, or into a water or powder snow cauldron to cool them at ten times the base rate. Held workpieces cool in air. By default, use empty Primitive Tongs or Copper Tongs in either hand to collect a hazardous workpiece at 500°C or hotter from a station or the ground. In Creative mode, equipped tongs still collect hot workpieces without wearing out. Cold items go to inventory. Each pair holds one item, and an indivisible unfinished forging batch stays together to preserve its progress. The jaws show the workpiece as it cools. Check its tooltip before unloading. Use loaded tongs on a compatible station to insert the workpiece, or sneak-use in air to unload it if your inventory has space. Primitive Tongs last 64 transfers and Copper Tongs last 192. Both wear on successful unloading or insertion. To craft Copper Tongs, put Copper Ingots in the top corners, a Copper Fastener in the center and sticks in the bottom corners. Hot inventory items carried outside tongs cause burns that increase with temperature; tagged worn heat protection is a packmaker-configurable exemption. See the [Packmaker Guide](docs/PACKMAKERS.md#cooling-and-hot-handling-0017) for cooling settings and datapack or KubeJS treatments.

Client config `heatTemperatureUnit` in `firstworks-client.toml` accepts `CELSIUS` (default), `FAHRENHEIT`, or `KELVIN`. Conversion happens automatically, including the cold baseline; it never changes item heat or forge readiness.

## Workshop API

Pottery Wheels, Stone Anvils, and Smelters share the data-driven `firstworks:workshop_processing` recipe type. Recipes can declare primary input, optional catalyst, result, work requirement, catalyst consumption, and explicit overlap `priority`.

Workshop stations expose separate input, catalyst, fuel, and output roles for automation. Same-recipe input/catalyst top-ups preserve active Smelter progress, and reserve-fuel top-ups do not restart the batch.

For full JSON schemas, supported ranges, public tags, progression toggles, and KubeJS examples, see **[docs/PACKMAKERS.md](docs/PACKMAKERS.md)**.

---

## Integrations

- **Jade**: Live in-world status for Barrels, Looms, Brick Molds, Mortar & Pestle, Querns, Charcoal Mounds/Piles, Pottery Wheels, Stone Anvils, Kilns, Smelters, and Bellows airflow.
- **JEI**: Dedicated categories for Barrel Processing, Hand Spinning, Loom Weaving, Brick Molding, Mortar Grinding, Quern Grinding, Workshop Processing, Kiln Heating, Cooling Treatment, and dynamic Charcoal Mound information. Workshop views include station catalysts, reusable/consumed catalyst state, Bellows requirements, and native furnace fuels.
- **KubeJS**: Custom wood registration, custom recipes, and process start/completion lifecycle hooks, with cancellable start events including `workshopProcessingStarting` and completion events including `workshopProcessingCompleted`.
- **Patchouli (required)**: Install Patchouli 1.21.1-93 or newer on client and server. Craft the **Firstworks Field Guide** from Book + Plant Fibre for detailed feature instructions, controls, progression, recovery, settings, and bundled recipes.
- **Automation**: Stable item/fluid handlers are exposed for pack machinery while manual-only mechanics remain explicitly manual.

---

## Configuration

Firstworks uses **`SERVER`** configuration so gameplay options synchronize to multiplayer clients. Edit `config/firstworks-server.toml` in the game or dedicated-server directory. A file of the same name in the world's `serverconfig` folder overrides it. Packs can seed new config files with `defaultconfigs/firstworks-server.toml`.

Major progression systems can be individually enabled or disabled, including textile, masonry, grain, tool-binding, and primitive-copper progression. See the [Packmaker Guide](docs/PACKMAKERS.md) for configuration options and defaults.

---

## Building from Source

For the full 1.21.1 mod, run `sh gradlew build` or `.\gradlew.bat build` on Windows. The root jar goes to `build/libs/`.

For other targets, follow the [JDK setup and build commands](docs/MULTIVERSION.md). For example, `python scripts/matrix.py forge-1.20.1` writes the release jar to `forge-1.20.1/build/libs/`. Use `python scripts/matrix.py all` to build and check all six jars. See [the current parity audit](docs/validation/PR50.md) for the checks run and remaining gaps.

NsTut-CICD owns the Firstworks Jenkins pipelines. Jenkins runs the standalone and BucketLib GameTests before an approved build can ship to GitHub Releases and CurseForge. Changes to `CURSEFORGE.md` on `main` update the CurseForge project description independently of file releases.

---

## Credits

Inspired by [TerraFirmaCraft](https://www.curseforge.com/minecraft/mc-mods/terrafirmacraft) and its tactile approach to early-game survival progression.
