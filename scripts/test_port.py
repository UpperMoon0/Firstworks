"""Test all generated port recipes and assets against the 1.21.1 source data."""
import json
import re
import tempfile
import unittest
from zipfile import ZipFile
from pathlib import Path

import matrix
import port


class PortTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.targets = {}
        for target in matrix.TARGETS:
            if target == matrix.BASE:
                continue
            folder = Path(self.temp.name) / target
            port.generate("firstworks-" + target, folder)
            self.targets[target] = folder / "resources"

    def test_sound_and_pile_parity(self):
        bank = port.RESOURCES.parent / "java/com/nstut/firstworks/SoundBank.java"
        keys = re.findall(r'FirstworksSounds.event\("(\w+)"\)', bank.read_text())
        self.assertTrue(keys)
        self.assertCountEqual(keys, list(port.read(port.ASSETS / "sounds.json")))
        self.assertCountEqual(keys, [p.stem for p in (port.ASSETS / "sounds").glob("*.ogg")])
        for target, folder in self.targets.items():
            with self.subTest(target=target):
                files = ["sounds.json", "textures/block/charcoal_pile.png", *[f"sounds/{k}.ogg" for k in keys]]
                for path in files:
                    self.assertEqual((port.ASSETS / path).read_bytes(), (folder / "assets/firstworks" / path).read_bytes())

    def test_tap_front_animation_and_faces(self):
        item = port.read(port.ASSETS / "models/item/resin_tap.json")
        pitch, yaw, _ = item["display"]["gui"]["rotation"]
        self.assertTrue(0 < pitch < 60 and abs((yaw + 180) % 360 - 180) < 90)
        for folder in self.targets.values():
            for path in ("models/item/resin_tap.json", "models/block/resin_tap.json",
                         "models/block/resin_tap_drip.json", "textures/block/resin_tap_drop.png",
                         "textures/block/resin_tap_drop.png.mcmeta"):
                source, generated = port.ASSETS / path, folder / "assets/firstworks" / path
                if path.endswith(".png"):
                    self.assertEqual(source.read_bytes(), generated.read_bytes())
                else:
                    self.assertEqual(port.read(source), port.read(generated))

        # Check in local space. The other three facings rotate the whole assembly together.
        parts = port.read(port.ASSETS / "blockstates/resin_tap.json")["multipart"]
        for fill in range(10):
            planes = {}
            for part in parts:
                when = part["when"]
                if when["facing"] != "north" or str(fill) not in when.get("fill", str(fill)).split("|"):
                    continue
                model = part["apply"]["model"].split(":")[1]
                for element in port.read(port.ASSETS / f"models/{model}.json")["elements"]:
                    for face in element["faces"]:
                        axis = ("east", "up", "south", "west", "down", "north").index(face)
                        plane = element["to" if axis < 3 else "from"][axis % 3]
                        bounds = [(element["from"][i], element["to"][i]) for i in range(3) if i != axis % 3]
                        prior = planes.setdefault((face, plane), [])
                        for other in prior:
                            self.assertFalse(all(min(b, d) > max(a, c) for (a, b), (c, d) in zip(bounds, other)),
                                             f"Overlapping {face} faces in {model}, fill={fill}, plane={plane}")
                        prior.append(bounds)

    def test_station_tags_cover_every_wood_family(self):
        for target, root in self.targets.items():
            if target.endswith("1.12.2"):
                continue
            for station in ("loom", "barrel"):
                expected = {"firstworks:" + ("" if wood == "oak" else wood + "_") + station
                            for wood in port.woods_for(target)}
                for registry in ("item", "block"):
                    folder = registry if target.startswith("neoforge") else registry + "s"
                    tag = port.read(root / f"data/firstworks/tags/{folder}/{station}s.json")
                    self.assertFalse(tag["replace"])
                    self.assertEqual(expected, set(tag["values"]))

    def test_plaster_and_loom_resources(self):
        for target, root in self.targets.items():
            assets = root / "assets/firstworks"
            self.assertEqual((assets / "textures/block/plaster_block.png").read_bytes(),
                             (port.ASSETS / "textures/block/plaster_block.png").read_bytes())
            legacy = target.endswith("1.12.2")
            plaster = port.read(assets / "blockstates/plaster_block.json")
            self.assertEqual(plaster["variants"]["normal" if legacy else ""]["model"],
                             "firstworks:plaster_block" if legacy else "firstworks:block/plaster_block")
            steps = 4 if legacy else 9
            for wood in port.woods_for(target):
                name = "loom" if wood == "oak" else wood + "_loom"
                variants = port.read(assets / f"blockstates/{name}.json")["variants"]
                self.assertEqual(len(variants), steps * 4)
                for n in range(steps):
                    key = f"facing=north,shuttle={n}"
                    model = variants[key]["model"].split(":")[1]
                    if legacy:
                        model = "block/" + model
                    frame = port.read(assets / f"models/{model}.json")["parent"].split(":")[1]
                    self.assertEqual(frame, "block/loom_frame_template")
            for part, count in (("loom_shuttle", 3), ("loom_beater", 1), ("shuttle_thread", 3)):
                geometry = port.read(assets / f"models/block/{part}.json")
                self.assertEqual(len(geometry["elements"]), count)

    def test_copper_tool_tags_and_textures(self):
        def members(path):
            return port.read(path)["values"]
        self.assertIn("firstworks:copper_shears", members(port.RESOURCES / "data/c/tags/item/tools/shear.json"))
        for target, root in self.targets.items():
            for material in ("wood", "thread", "stone", "copper"):
                path = f"textures/block/handwork_{material}.png"
                self.assertEqual((root / "assets/firstworks" / path).read_bytes(), (port.ASSETS / path).read_bytes())
            if target == "forge-1.12.2":
                continue
            modern = target.startswith("neoforge")
            path = "c/tags/item/tools/shear" if modern else "forge/tags/items/tools/shears"
            self.assertIn("firstworks:copper_shears", members(root / f"data/{path}.json"))
            folder = "item" if modern else "items"
            self.assertIn("firstworks:copper_hammer", members(root / f"data/firstworks/tags/{folder}/hammers.json"))

    def test_spindle_frames_match_use_ticks(self):
        for target, root in self.targets.items():
            assets = root / "assets/firstworks"
            for item in ("hand_spindle", "copper_spindle", "mortar_and_pestle"):
                spindle = item != "mortar_and_pestle"
                idle = port.read(assets / f"models/item/{item}.json")
                if spindle:
                    self.assertNotIn("thread", idle["textures"])
                    self.assertIn("thread", port.read(assets / f"models/item/{item}_base.json")["textures"])
                for frame in range(1, 9):
                    path = f"models/item/{item}_spin_{frame}.json"
                    self.assertEqual(port.read(port.ASSETS / path), port.read(assets / path))
                if target.startswith("neoforge"):
                    model = port.read(assets / f"items/{item}.json")["model"]
                    if spindle:
                        self.assertEqual(model["property"], "minecraft:using_item")
                        self.assertEqual(model["on_false"]["model"], f"firstworks:item/{item}")
                        model = model["on_true"]
                    self.assertEqual(model["property"], "minecraft:use_cycle")
                    for tick in range(16):
                        remaining = (10000000 - tick) % model["period"]
                        selected = model["fallback"]
                        for entry in model["entries"]:
                            if remaining >= entry["threshold"]:
                                selected = entry["model"]
                        frame = tick % 8 or (8 if spindle else 0)
                        self.assertEqual(selected["model"], f"firstworks:item/{item}" + (f"_spin_{frame}" if frame else ""))
                else:
                    self.assertEqual(len(idle["overrides"]), 8)

    def test_bark_mask_and_wood_tints(self):
        for target, root in self.targets.items():
            assets = root / "assets/firstworks"
            model = port.read(assets / "models/item/tree_bark.json")
            pixels = {element["faces"]["south"]["tintindex"] for element in model["elements"]}
            self.assertEqual(len(pixels), len(model["elements"]))
            self.assertIn(119, pixels)
            self.assertNotIn(0, pixels)
            self.assertIn(21, pixels)
            if target.startswith("neoforge"):
                tints = port.read(assets / "items/tree_bark.json")["model"]["tints"]
                for index in pixels:
                    self.assertEqual(tints[index], {"type": "firstworks:bark", "pixel": index})

    def test_tannin_and_legacy_stripped_logs(self):
        for target, root in self.targets.items():
            assets = root / "assets/firstworks"
            for name in ("tannin_solution_bucket", "tannin_clay_bucket", "tree_bark"):
                model = port.read(assets / f"models/item/{name}.json")
                for texture in model["textures"].values():
                    if texture.startswith("firstworks:"):
                        self.assertTrue((assets / f"textures/{texture.split(':')[1]}.png").is_file())
            if target.startswith("neoforge"):
                model = port.read(assets / "items/tannin_solution_bucket.json")["model"]
                self.assertEqual(model["tints"][1]["value"], 0x6B3F22)
            if target == "forge-1.12.2":
                for n, wood in enumerate(port.native_woods(target)):
                    name = f"stripped_{wood}_log"
                    states = port.read(assets / f"blockstates/{name}.json")["variants"]
                    self.assertEqual(set(states), {"axis=x", "axis=y", "axis=z"})
                    result = port.read(assets / f"recipes/{name}_to_planks.json")["result"]
                    self.assertEqual(result, {"item": "minecraft:planks", "data": n, "count": 4})

    def test_thermal_assets_and_copper(self):
        for target, root in self.targets.items():
            assets = root / "assets/firstworks"
            legacy = target == "forge-1.12.2"
            native = target not in ("forge-1.12.2", "forge-1.16.5")
            for station in ("bellows", "kiln", "stone_anvil", "crucible_furnace"):
                states = port.read(assets / f"blockstates/{station}.json")["variants"]
                for i, side in enumerate(("north", "east", "south", "west")):
                    for light in range(4 if legacy else 13):
                        state = states[f"facing={side},heat_light={light}"]
                        self.assertEqual(state["y"], i * 90)
                        self.assertTrue(state["model"].endswith(station))
            for item in ("copper_ingot", "raw_copper", "copper_ore"):
                self.assertEqual((assets / f"models/item/{item}.json").exists(), not native)
            stages = ["cast_copper_billet", "annealed_copper_billet"]
            if not native:
                stages.extend(("raw_copper", "copper_ingot"))
            sprites = set()
            for stage in stages:
                model = port.read(assets / f"models/item/{stage}.json")
                self.assertEqual(model["textures"]["layer0"], f"firstworks:item/{stage}")
                sprites.add((assets / f"textures/item/{stage}.png").read_bytes())
            self.assertEqual(len(sprites), len(stages), target)
            if target == "forge-1.16.5":
                loot = port.read(root / "data/firstworks/loot_tables/blocks/copper_ore.json")
                silk, raw = loot["pools"][0]["entries"][0]["children"]
                self.assertEqual(silk["type"], "minecraft:dynamic")
                self.assertEqual(raw["type"], "minecraft:dynamic")
                self.assertEqual(silk["name"], "firstworks:copper_ore")
                self.assertEqual(raw["name"], "firstworks:raw_copper")
                self.assertEqual(raw["functions"][0]["count"], {"type": "minecraft:uniform", "min": 2, "max": 5})

    def test_guide_layout_and_references(self):
        for target, root in self.targets.items():
            with self.subTest(target=target):
                legacy = target == "forge-1.12.2"
                modern = target.startswith("neoforge")
                assets = root / "assets/firstworks"
                data = root / "data/firstworks"
                recipes = assets / "recipes" if legacy else data / ("recipe" if modern else "recipes")
                recipe = port.read(recipes / "field_guide.json")
                plain = port.read(recipes / "field_guide_plain.json")
                key = "neoforge:conditions" if modern else "conditions"
                reader = "guideme" if target.endswith("26.2") else "patchouli"
                prefix = "neoforge" if modern else "forge"
                self.assertEqual(recipe[key], [{"type": prefix + ":mod_loaded", "modid": reader}])
                self.assertEqual(plain[key], [{"type": prefix + ":not", "value": recipe[key][0]}])
                self.assertEqual(plain["ingredients"], recipe["ingredients"])
                self.assertEqual(plain["result"]["id" if modern else "item"], "minecraft:written_book")
                if not target.endswith("26.2"):
                    contents = (plain["result"]["components"]["minecraft:written_book_content"] if modern
                                else plain["result"]["nbt"])
                    washing = " ".join((page if modern else json.loads(page))["text"]
                                       for page in contents["pages"])
                    ore = "Iron Ore" if legacy or target.endswith("1.16.5") else "Raw Iron"
                    self.assertIn(f"Seal {ore} in", washing)
                    self.assertIn("25% chance", washing)
                if not modern:
                    for page in plain["result"]["nbt"]["pages"]:
                        self.assertTrue(json.loads(page)["text"])
                if target.endswith("26.2"):
                    self.assertEqual(recipe["result"], {"id": "guideme:guide",
                                                       "components": {"guideme:guide_id": "firstworks:field_guide"}})
                    guide = assets / "guides/firstworks/field_guide"
                    self.assertEqual(len(list(guide.glob("*.md"))), 37)
                    self.assertEqual(len(list(guide.glob("*.png"))), 5)
                    index = (guide / "index.md").read_text(encoding="utf8")
                    for path in guide.glob("*.md"):
                        body = path.read_text(encoding="utf8")
                        if path.stem != "index":
                            self.assertIn(f"({path.name})", index)
                            self.assertIn("(index.md)", body)
                        for link in re.findall(r"\]\(([^)]+)\)", body):
                            self.assertTrue((guide / link).is_file(), link)
                        for name in re.findall(r'<Recipe id="firstworks:([^"]+)"', body):
                            spec = port.read(recipes / (name + ".json"))
                            self.assertIn("result", spec, name)
                    recipe = plain
                    pages = recipe["result"]["components"]["minecraft:written_book_content"]["pages"]
                    self.assertGreaterEqual(len(pages), 298)
                    text = "".join(page["text"] for page in pages)
                    self.assertNotIn("Crucible Furnace", text.replace("\n", " "))
                    self.assertIn("Wet Mortar", text.replace("\n", " "))
                    self.assertNotIn("$(br2)", text)
                    self.assertNotIn("Patchouli is required", text)
                    self.assertNotIn("KubeJS", json.dumps(pages))
                    integrations = (guide / "integrations.md").read_text(encoding="utf8")
                    self.assertIn("Optional Jade", integrations)
                    self.assertNotIn("changeShed", integrations)
                    self.assertNotIn("changeShed", text)
                    self.assertNotIn("Keep plates for armor", text.replace("\n", " "))
                    self.assertNotIn("Keep plates for armor", (guide / "copper.md").read_text(encoding="utf8"))
                    self.assertIn("Copper, iron, gold", (guide / "tools.md").read_text(encoding="utf8"))
                    self.assertNotIn("KubeJS", index)
                    for topic, pair in (("hand_spindle", ("hand_spindle", "copper_spindle")),
                                        ("heat", ("primitive_tongs", "copper_tongs"))):
                        body = (guide / (topic + ".md")).read_text(encoding="utf8")
                        for item in pair:
                            self.assertIn(f'<Recipe id="firstworks:{item}" />', body)
                            heading = item.replace("_", " ").title()
                            self.assertGreaterEqual(sum(p["text"].startswith(heading + "\n")
                                                        for p in pages), 2, item)
                    first_steps = (guide / "first_steps.md").read_text(encoding="utf8")
                    self.assertIn("Crafting and smelting pages resolve live recipes", first_steps)
                    self.assertIn("Processing-reference pages describe bundled defaults", first_steps)
                    self.assertIn("This book describes bundled recipes", " ".join(text.split()))
                    self.assertNotIn("resolve live", text)
                    self.assertNotIn(".toml", text)
                    self.assertNotIn(r"\n", text)
                    self.assertIn("firstworks.properties", text.replace("\n", ""))
                    contents = [page for page in pages if page["text"] == "Firstworks\n\n"]
                    starts = {}
                    for number, page in enumerate(contents, 1):
                        for button in page["extra"]:
                            target_page = button["click_event"]["page"]
                            self.assertTrue(len(contents) < target_page <= len(pages))
                            starts[target_page] = number
                    self.assertEqual(len(starts), 36)
                    section = None
                    for number, page in enumerate(pages[len(contents):], len(contents) + 1):
                        section = starts.get(number, section)
                        self.assertEqual(page["extra"][0]["click_event"]["page"], section)
                        self.assertLessEqual(page["text"].count("\n"), 13)
                        self.assertGreater(len(page["text"].strip().splitlines()), 1, page)
                    continue
                folder = "patchouli_books/field_guide"
                book = port.read((assets if legacy else data) / folder / "book.json")
                self.assertEqual(book["name"], "Firstworks Field Guide")
                directory = (data if target.endswith("1.16.5") else assets) / folder / "en_us"
                entries = list(directory.glob("entries/**/*.json"))
                self.assertEqual(len(entries), 36)
                text = " ".join(page.get("text", "") for entry in entries for page in port.read(entry)["pages"])
                if legacy:
                    self.assertIn("Furnace instructions describe bundled defaults.", text)
                    self.assertNotIn("Crafting and smelting pages resolve live", text)
                    self.assertNotRegex(text, r"furnace (?:for (?:140|360|600) ticks|\(18 s\))")
                    for entry in entries:
                        for page in port.read(entry)["pages"]:
                            if page.get("title") == "Furnace":
                                self.assertNotIn("ticks", page["text"])
                    self.assertNotIn("Jade", json.dumps(plain))
                    for entry in entries:
                        self.assertNotIn("Jade", json.dumps(port.read(entry)), entry)
                else:
                    self.assertIn("Optional Jade", text)
                self.assertEqual("Keep plates for armor" in text, not modern)
                self.assertEqual("Copper, iron, gold" in text, modern)
                self.assertNotIn("hold/decay", text)
                self.assertIn("optional Patchouli", text)
                self.assertIn("config/firstworks.properties", text)
                self.assertNotIn(".toml", text)
                if legacy or target.endswith("1.16.5"):
                    self.assertNotIn("Raw Iron", text)
                    self.assertNotIn("Calcite", text)
                    self.assertIn("Crushed Eggshells", text)
                    self.assertEqual("Nautilus Shell" in text, not legacy)
                    self.assertFalse(any(page.get("recipe") == "firstworks:smelt_lime"
                                         for entry in entries for page in port.read(entry)["pages"]))
                    self.assertNotIn("Raw Gold", text)
                self.assertEqual(recipe["result"]["id" if modern else "item"], "patchouli:guide_book")
                self.assertEqual(recipe["result"]["components" if modern else "nbt"]["patchouli:book"],
                                 "firstworks:field_guide")
                for path in entries:
                    entry = port.read(path)
                    category = entry["category"].split(":")[-1]
                    self.assertTrue((directory / f"categories/{category}.json").is_file())
                    for page in entry["pages"]:
                        if page["type"].split(":")[-1] == "image":
                            for image in page["images"]:
                                texture = image.split(":")[-1]
                                self.assertEqual((assets / texture).read_bytes(),
                                                 (port.ASSETS / texture).read_bytes())
                        self.assertEqual(page["type"].startswith("patchouli:"), not legacy)
                        if "recipe" in page:
                            name = page["recipe"].split(":")[-1]
                            self.assertTrue((recipes / f"{name}.json").is_file(), name)

    def test_progression(self):
        for target, root in self.targets.items():
            package = root.parent / "java/com/nstut/firstworks"
            routes = (package / "Progression.java").read_text()
            if target == "forge-1.16.5":
                for metal in ("iron", "gold"):
                    self.assertIn(f'"{metal}_ingot_from_blasting"', routes)
                    self.assertIn(f'"{metal}_ingot"', routes)
            self.assertEqual(routes.count('REPLACE.put("'), 36 if target.startswith('neoforge') else 31)
            if target.startswith('neoforge'):
                self.assertIn('#minecraft:eggs', routes)
                for tier in ("wooden", "stone", "iron", "gold", "diamond", "copper"):
                    self.assertIn(f"#minecraft:{tier}_tool_materials", routes)
            self.assertIn('"black_bed"', routes)
            self.assertIn('"white_bed"', routes)
            self.assertEqual("copper_ingot_from_smelting_raw_copper" in routes, port.native_copper(target))
            if target == "forge-1.12.2":
                folder = root / "assets/firstworks/recipes/progression"
                self.assertIn('"string_to_wool"', routes)
                self.assertEqual(len(list(folder.glob("*.json"))), 31)
                self.assertEqual(port.read(folder / "furnace.json")["key"]["F"], {"item": "firstworks:copper_fasteners"})
                self.assertEqual(port.read(folder / "cookie.json")["key"]["X"], {"item": "minecraft:dye", "data": 3})
                self.assertEqual(port.read(folder / "stone_pickaxe.json")["key"]["B"],
                                 [{"item": "firstworks:crude_cordage"}, {"item": "firstworks:rope"}])
            else:
                self.assertIn("white_wool_from_string", routes)
                self.assertIn("firstworks:primitive_bindings", routes)
                self.assertIn("firstworks:strong_bindings", routes)

    def test_recipes(self):
        for target, root in self.targets.items():
            modern = target.startswith("neoforge-26.")
            path = "assets/firstworks/recipes" if target == "forge-1.12.2" else (
                "data/firstworks/recipe" if modern else "data/firstworks/recipes")
            recipes = {p.stem: port.read(p) for p in (root / path).glob("*.json")}
            gear = () if modern else port.COPPER_GEAR
            for name in port.COPPER_GEAR:
                self.assertEqual(name in recipes, not modern, (target, name))
            metal = ("copper_knife",)
            tools = [m + "_" + kind for m in ("bone", "flint")
                     for kind in ("axe", "pickaxe", "shovel", "hoe", "sword")]
            wash = port.read(root / "assets/firstworks/processing/wash_iron.json") if target == "forge-1.12.2" else recipes["wash_iron"]
            self.assertEqual(wash["ingredient"]["item"], "minecraft:iron_ore" if target in
                             ("forge-1.12.2", "forge-1.16.5") else "minecraft:raw_iron")
            self.assertEqual(wash["byproduct"]["id"], "firstworks:raw_ochre")
            self.assertEqual(wash["byproduct_chance"], 0.25)
            self.assertEqual(wash["result"]["id"], "firstworks:washed_iron")
            legacy = target == "forge-1.12.2"
            def process(name):
                return port.read(root / f"assets/firstworks/processing/{name}.json") if legacy else recipes[name]

            self.assertEqual(process("heavy_leather")["ingredient"]["item"], "firstworks:ochred_leather")
            self.assertEqual(recipes["ochred_leather"]["result"]["count"], 2)
            for station in ("resin_tap", "pottery_wheel"):
                self.assertEqual(recipes[station]["key"]["H"], "firstworks:heavy_leather" if modern
                                 else {"item": "firstworks:heavy_leather"})
            for tool in ("grind", "quern"):
                for part in ("clay_bucket", "clay_cup", "flower_pot"):
                    spec = process(f"{tool}_grog_from_{part}")
                    self.assertEqual(spec["result"]["id"], "firstworks:grog")
                    self.assertEqual(spec["result"]["count"], 1 if tool == "grind" else 2)
            self.assertEqual(len(port.DYED_PLASTER), 15)
            for index, name in enumerate(port.DYED_PLASTER):
                dye = "minecraft:" + name.removesuffix("_plaster_block") + "_dye"
                self.assertEqual(recipes[name]["key"]["D"], {"item": "minecraft:dye", "data": 14 - index}
                                 if legacy else dye if modern else {"item": dye})
                self.assertEqual(recipes[name]["result"]["count"], 8)
                self.assertTrue((root / f"assets/firstworks/textures/block/{name}.png").is_file())
            smelter = recipes["crucible_furnace"]
            self.assertEqual(smelter["pattern"], ["RMR", "R R", "RRR"], target)
            self.assertEqual(smelter["key"]["M"], "firstworks:mortar" if modern else {"item": "firstworks:mortar"}, target)
            self.assertEqual(recipes["ochre_hafting_compound"]["result"]["count"], 3)
            self.assertNotIn("recover_iron_from_ochre", recipes)
            cooking = 0 if target == "forge-1.12.2" else 29
            self.assertEqual(len(recipes), (99 if target == "forge-1.12.2" else 106) + 2 * len(metal) + 2 * len(port.woods_for(target)) + len(port.board_ids(target)) + cooking + len(port.masonry_recipes(target)) + len(gear) + (5 if target == "forge-1.12.2" else 0), target)
            for name in (*tools, *gear, *metal, "copper_spindle", "copper_hammer", "copper_shears", "copper_tongs", "fire_starter", "bone_knife", "flint_knife", "primitive_tongs",
                         "hand_spindle", "crude_cordage", "hafting_compound", "rope", "basket", "refractory_clay"):
                source = port.read(port.RESOURCES / f"data/firstworks/recipe/{name}.json")
                variants = [("", "firstworks:rope")]
                if name in (*tools, "fire_starter", "bone_knife", "flint_knife", "hand_spindle"):
                    variants.append(("_from_crude_cordage", "firstworks:crude_cordage"))
                if target != "forge-1.12.2":
                    variants = [("", None)]
                for suffix, binding in variants:
                    with self.subTest(target=target, recipe=name + suffix):
                        actual = recipes[name + suffix]
                        self.assertEqual(actual["type"], source["type"])
                        result = source["result"].copy()
                        if not modern:
                            result["item"] = result.pop("id")
                        self.assertEqual(actual["result"], result)
                        if "pattern" in source:
                            self.assertEqual(actual["pattern"], source["pattern"])
                            self.assertEqual(set(actual["key"]), set(source["key"]))
                            pairs = [(v, actual["key"][k]) for k, v in source["key"].items()]
                        else:
                            pairs = zip(source["ingredients"], actual["ingredients"], strict=True)
                        for reference, value in pairs:
                            if reference.get("tag") == "c:strings":
                                expected = ({"type": "forge:ore_dict", "ore": "string"}
                                            if target == "forge-1.12.2" else "#c:strings" if modern else reference)
                                self.assertEqual(value, expected)
                                continue
                            if "tag" in reference and binding is None:
                                self.assertEqual(value, "#" + reference["tag"] if modern else reference)
                                continue
                            item = reference.get("item", binding)
                            if item == "minecraft:copper_ingot" and target in ("forge-1.12.2", "forge-1.16.5"):
                                self.assertEqual(value, {"type": "firstworks:copper_ingot"})
                                continue
                            self.assertEqual(value, item if modern else {"item": item})

    def test_cooking_quantities_and_legacy_ids(self):
        for target, root in self.targets.items():
            legacy = target == "forge-1.12.2"
            modern = target.startswith("neoforge")
            folder = root / ("assets/firstworks/recipes" if legacy else
                             "data/firstworks/recipe" if modern else "data/firstworks/recipes")
            families = {p.stem for p in folder.glob("mortar_bound_*.json")}
            expected = {"forge-1.12.2": 6, "forge-1.16.5": 8, "forge-1.20.1": 10,
                        "neoforge-26.1.2": 12, "neoforge-26.2": 14}
            self.assertEqual(len(families), expected[target], target)
            for family in families:
                spec = port.read(folder / (family + ".json"))
                self.assertEqual("".join(spec["pattern"]).count("M"), 1)
                self.assertEqual(spec["key"]["M"] if modern else spec["key"]["M"]["item"], "firstworks:mortar")
            masonry = port.read(folder / "mortar_bound_brick_block.json")
            self.assertEqual(masonry["result"]["id" if modern else "item"],
                             "minecraft:brick_block" if legacy else "minecraft:bricks")
            if legacy:
                cooking = root / "assets/firstworks/cooking"
                index = port.read(cooking / "index.json")
                self.assertEqual(len(index), 29)
                for name in index:
                    legacy_recipe = port.read(cooking / f"{name}.json")
                    source = port.read(port.RESOURCES / f"data/firstworks/recipe/{name}.json")
                    for field in ("result", "type", "cookingtime", "experience"):
                        self.assertEqual(legacy_recipe[field], source[field])
                self.assertEqual(port.read(cooking / "smelt_lime.json")["ingredient"], {"ore": "firstworksLimeMineral"})
                self.assertEqual(port.read(folder / "red_dye_from_ochre.json")["result"]["data"], 1)
                continue
            for name in ("fire_clay_bucket", "fire_clay_bucket_from_smelting", "smelt_lime_from_large_shell",
                         "campfire_lime_from_large_shell", "smelt_crucible", "bread_from_smoking_dough"):
                with self.subTest(target=target, recipe=name):
                    source = port.read(port.RESOURCES / f"data/firstworks/recipe/{name}.json")
                    recipe = port.read(folder / (name + ".json"))
                    self.assertEqual(recipe["result"]["id" if modern else "item"], source["result"]["id"])
                    self.assertEqual(recipe["result"].get("count", 1), source["result"].get("count", 1))
                    for field in ("type", "experience", "cookingtime"):
                        self.assertEqual(recipe[field], source[field])
            for path in folder.glob("bread_from_*dough.json"):
                self.assertEqual(port.read(path)["ingredient"], "#c:doughs/wheat" if modern else {"tag": "c:doughs/wheat"})
            for path in (folder / "dough_from_water_bucket.json", folder / "dough_from_clay_water.json"):
                self.assertIn("#c:flours/wheat" if modern else {"tag": "c:flours/wheat"}, port.read(path)["ingredients"])
            for prefix in ("campfire", "smelt"):
                recipe = port.read(folder / f"{prefix}_lime_from_small_shell.json")
                tag = "firstworks:lime_sources/small_shell"
                self.assertEqual(recipe["ingredient"], "#" + tag if modern else {"tag": tag})
                conditions = recipe["neoforge:conditions" if modern else "conditions"]
                self.assertEqual(conditions[0]["value"]["tag"], tag)
                self.assertEqual(conditions[0]["value"]["type"], ("neoforge" if modern else "forge") + ":tag_empty")
            self.assertTrue((folder / "smelt_lime.json").exists())
            if target == "forge-1.16.5":
                for prefix in ("smelt", "campfire"):
                    recipe = port.read(folder / f"{prefix}_lime.json")
                    self.assertEqual(recipe["conditions"][0]["value"],
                                     {"type": "forge:tag_empty", "tag": "firstworks:lime_sources/mineral"})

    def test_legacy_wood_survival_recipes_and_optional_tags(self):
        for target, missing in (("forge-1.12.2", ["crimson", "warped", "cherry", "mangrove", "bamboo"]),
                                ("forge-1.16.5", ["cherry", "mangrove", "bamboo"])):
            root = self.targets[target]
            legacy = target == "forge-1.12.2"
            assets = root / "assets/firstworks"
            recipes = assets / "recipes" if legacy else root / "data/firstworks/recipes"
            dyes = set()
            for wood in missing:
                boards = port.read(recipes / f"{wood}_boards.json")
                slats = port.read(recipes / f"{wood}_slats.json")
                self.assertEqual(boards["result"], {"item": f"firstworks:{wood}_boards", "count": 4})
                self.assertEqual(slats["key"]["P"]["item"], boards["result"]["item"])
                self.assertEqual(slats["result"], {"item": f"firstworks:{wood}_slats", "count": 6})
                dyes.add(str(boards["key"]["D"]))
                for suffix in ("boards", "edge", "end"):
                    png = (assets / f"textures/block/{wood}_{suffix}.png").read_bytes()
                    self.assertEqual(png[:8], bytes.fromhex("89504e470d0a1a0a"))
                    self.assertEqual(png[16:24], bytes.fromhex("0000001000000010"))
                for station in ("barrel", "loom"):
                    key = port.read(recipes / f"{wood}_{station}.json")["key"]
                    for letter, material, part in (("P", "boards", "Planks"), ("S", "slats", "Slabs")):
                        if legacy:
                            self.assertEqual(key[letter]["ore"], "firstworks" + wood.title() + part)
                        else:
                            tag = key[letter]["tag"].split(":")[1]
                            values = port.read(root / f"data/firstworks/tags/items/{tag}.json")["values"]
                            self.assertEqual(values[0], f"firstworks:{wood}_{material}")
                            if wood == "cherry":
                                self.assertEqual(len(values), 4)
                                self.assertTrue(all(not item["required"] for item in values[1:]))
            self.assertEqual(len(dyes), len(missing))

    def test_barrels_and_native_wood_variants(self):
        for target, root in self.targets.items():
            legacy = target == "forge-1.12.2"
            modern = target.startswith("neoforge")
            assets = root / "assets/firstworks"
            path = assets / "recipes" if legacy else root / ("data/firstworks/recipe" if modern else "data/firstworks/recipes")
            woods = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak",
                     "crimson", "warped", "bamboo", "cherry", "mangrove"]
            for index, wood in enumerate(woods):
                name = "barrel" if wood == "oak" else wood + "_barrel"
                with self.subTest(target=target, wood=wood):
                    recipe = port.read(path / f"{name}.json")
                    self.assertEqual(recipe["pattern"], ["SPS", "PRP", "SPS"])
                    self.assertEqual(recipe["key"]["R"], {"item": "firstworks:rope"} if legacy else
                                     "#firstworks:primitive_bindings" if modern else {"tag": "firstworks:primitive_bindings"})
                    if legacy:
                        alt = port.read(path / f"{name}_from_crude_cordage.json")
                        self.assertEqual(alt["result"], recipe["result"])
                        self.assertEqual(alt["key"]["R"], {"item": "firstworks:crude_cordage"})
                    self.assertEqual(recipe["result"]["id" if modern else "item"], "firstworks:" + name)
                    for key, kind in (("S", "slab"), ("P", "planks")):
                        expected = "minecraft:" + wood + "_" + kind
                        if wood not in port.native_woods(target):
                            self.assertEqual(recipe["key"][key], port.wood_key(wood, legacy)[key])
                        elif legacy:
                            item = "minecraft:wooden_slab" if kind == "slab" else "minecraft:planks"
                            self.assertEqual(recipe["key"][key], {"item": item, "data": index})
                        else:
                            self.assertEqual(recipe["key"][key], expected if modern else {"item": expected})
                    state = port.read(assets / f"blockstates/{name}.json")
                    self.assertEqual({part["when"]["sealed"] for part in state["multipart"]}, {"true", "false"})
                    for part in state["multipart"]:
                        model = part["apply"]["model"].split(":")[1]
                        if legacy:
                            model = "block/" + model
                        parent = port.read(assets / f"models/{model}.json")["parent"].split(":")[1]
                        self.assertTrue((assets / f"models/{parent}.json").exists())
                    if not legacy:
                        folder = "loot_table" if modern else "loot_tables"
                        loot = port.read(root / f"data/firstworks/{folder}/blocks/{name}.json")
                        self.assertEqual(loot["pools"][0]["entries"][0]["name"], "firstworks:" + name)

    def test_legacy_model_paths_and_variant_metadata(self):
        assets = self.targets["forge-1.12.2"] / "assets/firstworks"
        for path in (assets / "blockstates").glob("*.json"):
            self.assertNotIn("firstworks:block/", path.read_text(encoding="utf8"))
        for path in (assets / "models").rglob("*.json"):
            self.assertNotRegex(path.read_text(encoding="utf8"), "minecraft:blocks/(log|planks)_dark_oak")
        for name in ("mortar_and_pestle", "quern", "plaster"):
            recipe = port.read(assets / f"recipes/{name}.json")
            inputs = recipe["key"].values() if "key" in recipe else recipe["ingredients"]
            variants = [entry for entry in inputs if isinstance(entry, dict)
                        and entry.get("item") in ("minecraft:sand", "minecraft:stone")]
            self.assertTrue(variants, name)
            self.assertTrue(all(entry["data"] == 0 for entry in variants))

    def test_station_parts_and_bellows_inventory(self):
        for target, root in self.targets.items():
            assets = root / "assets/firstworks"
            for liquid in ("barrel_water", "barrel_tannin"):
                model = port.read(assets / f"models/block/{liquid}.json")
                old = target.endswith("1.12.2")
                self.assertEqual(model["textures"]["particle"], "minecraft:blocks/water_still" if old else "minecraft:block/water_still")
                surface = model["elements"][0]
                self.assertEqual(surface["faces"]["up"]["tintindex"], 1 if old else 0)
                if target.startswith("neoforge-26"):
                    tint = port.read(assets / f"items/{liquid}.json")["model"]["tints"][0]
                    self.assertEqual(tint["value"], 0x6B3F22 if liquid == "barrel_tannin" else 0x3F76E4)
                self.assertEqual(surface["from"], [3.05, 8, 3.05])
                self.assertEqual(surface["to"], [12.95, 8, 12.95])
            for size in range(1, 13):
                a = port.read(assets / f"models/block/warp_a_{size}.json")["elements"]
                b = port.read(assets / f"models/block/warp_b_{size}.json")["elements"]
                self.assertEqual(len(a), size)
                self.assertEqual(len(b), size)
                for i in range(size):
                    for strand in (a[i], b[i]):
                        for face in strand["faces"].values():
                            self.assertEqual(face["uv"], [7.75, 7.75, 8.25, 8.25])
                    self.assertEqual(a[i]["from"][1] - b[i]["from"][1], 1 if i % 2 == 0 else -1)
            item = port.read(assets / "models/item/bellows.json")
            self.assertEqual(item["parent"], "firstworks:block/bellows_inventory")
            for part in ("bellows_bag", "bellows_top", "bellows_inventory", "furnace_casting_mold",
                         "furnace_casting_metal", "crucible_furnace_contents", "kiln_embers", "quern_runner",
                         "pottery_wheel_head", "pestle", "forge_billet"):
                with self.subTest(target=target, part=part):
                    model = port.read(assets / f"models/block/{part}.json")
                    self.assertTrue(model["elements"])
                    if part in ("furnace_casting_mold", "furnace_casting_metal", "crucible_furnace_contents"):
                        for value in model["textures"].values():
                            self.assertTrue(value.startswith("firstworks:block/"), value)
                            self.assertTrue((assets / "textures" / (value.split(":")[1] + ".png")).is_file(), value)
                    elif target == "forge-1.12.2":
                        self.assertTrue(all(value.startswith(("minecraft:blocks/", "firstworks:block/handwork_", "#"))
                                            for value in model["textures"].values()))
                    if target == "forge-1.16.5":
                        self.assertNotIn("minecraft:block/copper_block", model["textures"].values())
                    if part.endswith("_inventory"):
                        continue
                    if target.startswith("neoforge-26"):
                        self.assertEqual(port.read(assets / f"items/{part}.json")["model"]["model"],
                                         f"firstworks:block/{part}")
                    if target == "forge-1.12.2":
                        self.assertEqual(port.read(assets / f"models/item/{part}.json")["parent"],
                                         f"firstworks:block/{part}")

    def test_reference_item_tags_are_packaged_without_test_extensions(self):
        for target, root in self.targets.items():
            if target == "forge-1.12.2":
                continue
            folder = "item" if target.startswith("neoforge-26") else "items"
            for source in (port.RESOURCES / "data/firstworks/tags/item").glob("*.json"):
                data = port.read(source)
                if target == "forge-1.16.5":
                    data["values"] = [{"id": "firstworks:copper_ingot", "required": False} if item == "minecraft:copper_ingot" else item
                                      for item in data["values"]]
                self.assertEqual(data, port.read(root / "data/firstworks/tags" / folder / source.name))

    def test_anvil_regions_match_reference_and_have_outlines(self):
        source = port.RESOURCES.parent / "java/com/nstut/firstworks/content/workshop/StoneAnvilBlock.java"
        text = source.read_text(encoding="utf8").split("WORKING_SURFACES = Map.of(", 1)[1].split(");", 1)[0]
        for action, zones in port.ANVIL_ZONES.items():
            group = text.split(f'"{action}", List.of(', 1)[1].split('"', 1)[0]
            coords = re.findall(r"new WorkingSurface\(([^)]+)\)", group)
            self.assertEqual(zones, [tuple(map(float, row.split(","))) for row in coords])
            for root in self.targets.values():
                model = port.read(root / f"assets/firstworks/models/block/anvil_{action}.json")
                self.assertEqual(len(zones) * 4, len(model["elements"]))

    def test_station_models_use_existing_particles_and_consistent_atlases(self):
        for target, root in self.targets.items():
            assets = root / "assets/firstworks"
            mortar = port.read(assets / "models/item/mortar_and_pestle.json")["textures"]
            self.assertEqual(mortar["particle"], mortar["stone"] if target == "forge-1.12.2" else "#stone")
            self.assertIn("stone", mortar)
            if target != "forge-1.12.2":
                for stage in range(1, 4):
                    scar = port.read(assets / f"models/block/resin_scar_{stage}.json")
                    self.assertEqual(scar["textures"]["resin"], "firstworks:block/resin_tap_amber")
            if target.startswith("neoforge-26"):
                tongs = port.read(assets / "models/item/primitive_tongs.json")["textures"]
                self.assertTrue(all(":block/" in tongs[key] for key in ("wood", "binding")))

    def test_distinct_information_pages_and_unique_translation_keys(self):
        pairs = json.loads((port.ASSETS / "lang/en_us.json").read_text(encoding="utf8"),
                           object_pairs_hook=list)
        labels = dict(pairs)
        self.assertEqual(len(pairs), len(labels))
        info = [value for key, value in pairs if key.startswith("jei.firstworks.foundry.info.")]
        self.assertEqual(len(set(info)), 8)
        for key in ("jei.firstworks.smelting", "jei.firstworks.casting"):
            self.assertNotIn(labels[key], info)
        self.assertNotIn("jei.firstworks.workshop.station", labels)

    def test_tools_have_localized_models_and_textures(self):
        for target, root in self.targets.items():
            assets = root / "assets/firstworks"
            legacy = target == "forge-1.12.2"
            lang = (dict(line.split("=", 1) for line in (assets / "lang/en_us.lang").read_text(
                encoding="utf8").splitlines()) if legacy else port.read(assets / "lang/en_us.json"))
            for key, value in port.read(port.ASSETS / "lang/en_us.json").items():
                if (key.startswith(("tooltip.firstworks.", "message.firstworks.", "jei.firstworks.foundry.info."))
                        or key in ("itemGroup.firstworks", "item.firstworks.tree_bark_named", "jade.firstworks.workshop.batch")):
                    self.assertEqual(lang[key], value, (target, key))
            for tool in ("bone_knife", "flint_knife", "fire_starter", "primitive_tongs"):
                with self.subTest(target=target, tool=tool):
                    key = "item.firstworks." + tool
                    self.assertEqual(lang[key + (".name" if legacy else "")],
                                     port.read(port.ASSETS / "lang/en_us.json")[key])
                    model = port.read(assets / f"models/item/{tool}.json")
                    for texture in model["textures"].values():
                        if texture.startswith("firstworks:"):
                            self.assertTrue((assets / ("textures/" + texture.split(":")[1] + ".png")).is_file())
                    if tool == "primitive_tongs":
                        self.assertEqual(model["textures"]["binding"], "minecraft:blocks/wool_colored_brown"
                                         if legacy else "minecraft:block/brown_wool")


class ResourceAuditTest(unittest.TestCase):
    def test_loader_paths_and_missing_files(self):
        for target in matrix.TARGETS:
            with self.subTest(target=target), tempfile.TemporaryDirectory() as out:
                path = Path(out) / "partial.jar"
                directory = {
                    "forge-1.12.2": "assets/firstworks/recipes",
                    "forge-1.16.5": "data/firstworks/recipes",
                    "forge-1.20.1": "data/firstworks/recipes",
                }.get(target, "data/firstworks/recipe")
                with ZipFile(path, "w") as jar:
                    jar.writestr(directory + "/rope.json", "{}")
                    jar.writestr("assets/firstworks/blockstates/barrel.json", "{}")
                gaps = set(matrix.missing_resources(path, target))
                self.assertNotIn("data/firstworks/recipe/rope.json", gaps)
                self.assertNotIn("assets/firstworks/blockstates/barrel.json", gaps)
                self.assertIn("data/firstworks/recipe/ret_plant_fibre.json", gaps)
                self.assertIn("assets/firstworks/blockstates/kiln.json", gaps)


if __name__ == "__main__":
    unittest.main()
