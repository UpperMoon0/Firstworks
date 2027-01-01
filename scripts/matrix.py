"""Run isolated Gradle wrappers and verify their final, loader-specific jars."""
import argparse
import json
import os
from pathlib import Path
import struct
import subprocess
import sys
from zipfile import ZipFile

from port import masonry_recipes, COPPER_GEAR, STATIONS, THERMAL, CERAMICS, BUCKETS, EXTRA_CRAFTS, MATERIALS, RECIPES, TOOLS, TIERED, native_copper, woods_for

ROOT = Path(__file__).resolve().parents[1]
BASE = "neoforge-1.21.1"
# Wrapper JDK and class file Java release (1.16.5 uses javac --release 8).
TARGETS = {
    "forge-1.12.2": (8, 8),
    "forge-1.16.5": (17, 8),
    "forge-1.20.1": (17, 17),
    BASE: (21, 21),
    "neoforge-26.1.2": (25, 25),
    "neoforge-26.2": (25, 25),
}


def check_jar(path, target, release, version):
    expected = version
    loader, mc = target.split("-")
    old = mc == "1.12.2"
    modern = mc.startswith("26.")
    with ZipFile(path) as jar:
        for gear in COPPER_GEAR:
            for asset in (f"models/item/{gear}.json", f"textures/item/{gear}.png"):
                if (f"assets/firstworks/{asset}" in jar.namelist()) == modern:
                    raise ValueError(f"{target}: copper backport mismatch for {asset}")
            if modern and f"data/firstworks/recipe/{gear}.json" in jar.namelist():
                raise ValueError(f"{target}: duplicate vanilla {gear}")
        if not modern:
            for layer in ("layer_1", "layer_2", "boots"):
                jar.getinfo(f"assets/firstworks/textures/models/armor/copper_{layer}.png")
        entry = jar.read("com/nstut/firstworks/Firstworks.class")
        if int.from_bytes(entry[6:8], "big") != release + 44:
            raise ValueError(f"Wrong Java release in {path}")
        if old:
            if jar.read("version.properties").decode().strip() != f"firstworks.version={expected}":
                raise ValueError(f"Inconsistent Forge version in {path}")
            meta = json.loads(jar.read("mcmod.info"))[0]
            if (meta["modid"], meta["mcversion"], meta["version"]) != ("firstworks", mc, expected):
                raise ValueError(meta)
        else:
            file = "mods.toml" if loader == "forge" else "neoforge.mods.toml"
            meta = jar.read("META-INF/" + file).decode()
            for value in (f'version="{expected}"', 'modId="firstworks"', f'modId="{loader}"', f'versionRange="[{mc}]"'):
                if value not in meta or "${" in meta:
                    raise ValueError(f"Invalid metadata for {target}: expected {value}")
        assets = "assets/firstworks"
        for name in [*CERAMICS, *BUCKETS, *MATERIALS, *TOOLS, "copper_knife", "hand_spindle"]:
            item_model = json.loads(jar.read(f"{assets}/models/item/{name}.json"))
            if name.startswith("molten_") and name in BUCKETS:
                if mc == "1.21.1":
                    expected_model = {"parent": "neoforge:item/bucket", "loader": "neoforge:fluid_container",
                                      "fluid": "firstworks:" + name[:-7]}
                else:
                    expected_model = {"parent": "minecraft:item/generated", "textures": {
                        "layer0": "minecraft:items/bucket_empty" if old else "minecraft:item/bucket",
                        "layer1": "firstworks:item/" + name + "_fill"}}
                    fill = f"textures/item/{name}_fill.png"
                    source = ROOT / "shared" / ("legacy" if old else "ports") / fill
                    if jar.read(f"{assets}/{fill}") != source.read_bytes():
                        raise ValueError(f"Wrong bucket overlay for {target}: {name}")
                if item_model != expected_model:
                    raise ValueError(f"Invalid bucket model for {target}: {name}")
            elif name not in (*CERAMICS, "hand_spindle", "copper_spindle", "copper_hammer", "copper_shears", "copper_tongs"):
                sprite = "primitive_tongs_wood" if name == "primitive_tongs" else name
                if name == "tree_bark":
                    sprite = "tree_bark_mask"
                if name in ("water_clay_bucket", "tannin_clay_bucket", "tannin_solution_bucket"):
                    sprite = "clay_bucket_fluid_mask"
                jar.getinfo(f"{assets}/textures/item/{sprite}.png")
            if modern:
                item = json.loads(jar.read(f"{assets}/items/{name}.json"))
                model = item["model"]
                if name in ("hand_spindle", "copper_spindle"):
                    idle = model["on_false"]
                    model = model["on_true"]
                    if (model["property"] != "minecraft:use_cycle" or model["period"] != 8
                            or [(entry["threshold"], entry["model"]["model"]) for entry in model["entries"]]
                            != [(8 - n, f"firstworks:item/{name}_spin_{n}") for n in range(7, 0, -1)]):
                        raise ValueError("Unexpected spindle cycle")
                    model = idle
                if model["model"] != f"firstworks:item/{name}":
                    raise ValueError(name)
        for material in ("wood", "stone", "thread", "copper"):
            jar.getinfo(f"{assets}/textures/block/handwork_{material}.png")
        for tool in ("hand_spindle", "copper_spindle", "mortar_and_pestle"):
            if tool != "mortar_and_pestle":
                jar.getinfo(f"{assets}/models/item/{tool}_base.json")
            for frame in range(1, 9):
                jar.getinfo(f"{assets}/models/item/{tool}_spin_{frame}.json")
        jar.getinfo("com/nstut/firstworks/TuyereBlock.class")
        jar.getinfo("com/nstut/firstworks/Airflow.class")
        for name in ("CastingRenderer", "CastingBlock", "CastingEntity", "Foundry"):
            jar.getinfo(f"com/nstut/firstworks/{name}.class")
        if any(path.endswith("/furnace_cast_copper.json") for path in jar.namelist()):
            raise ValueError(f"Combined furnace recipe still present in {target}")
        for part in ("casting_mold", "crucible", "casting_channel", "pouring_spout"):
            state = json.loads(jar.read(f"{assets}/blockstates/{part}.json"))
            for entry in state["multipart"]:
                model = entry["apply"]["model"].split(":")[-1].split("/")[-1]
                jar.getinfo(f"{assets}/models/block/{model}.json")
        for part in ("unfired_crucible", "unfired_casting_mold", "unfired_tuyere"):
            model = json.loads(jar.read(f"{assets}/models/item/{part}.json"))
            if not model.get("elements") or not all(t.startswith("firstworks:block/") for t in model["textures"].values()):
                raise ValueError(f"Expected custom refractory model for {part} on {target}")
            for texture in model["textures"].values():
                jar.getinfo(f"{assets}/textures/{texture.split(':')[1]}.png")
        for metal in ("iron", "gold", "copper"):
            sheet = f"{assets}/textures/block/molten_{metal}.png"
            animation = json.loads(jar.read(sheet + ".mcmeta"))["animation"]
            width, height = struct.unpack(">II", jar.read(sheet)[16:24])
            if animation["frametime"] < 1 or (width, height) != (16, 16 * 12):
                raise ValueError(f"Invalid molten {metal} animation for {target}")
            overlay = f"{assets}/textures/item/molten_{metal}_bucket_fill.png"
            if overlay in jar.namelist() and (jar.read(overlay)[16:24] != jar.read(sheet)[16:24]
                    or jar.read(overlay + ".mcmeta") != jar.read(sheet + ".mcmeta")):
                raise ValueError(f"Bucket animation does not match molten {metal} for {target}")
        for tile in ("molten_iron", "molten_gold", "molten_copper", "work_copper", "smelter_brick", "refractory_face"):
            jar.getinfo(f"{assets}/textures/block/{tile}.png")
        for part in ("arm", "casting_channel", "drain", "floor", "inventory", "open", "pouring_spout", "spout_bridge", "socket", "wall",
                     "crucible", "casting_mold", "mold_base", "mold_inlet_short", "mold_inlet_long", "mold_wall_short", "mold_wall_long"):
            textures = json.loads(jar.read(f"{assets}/models/block/foundry_{part}.json"))["textures"]
            if any(textures.get(key) != "firstworks:block/refractory_face" for key in ("particle", "clay")):
                raise ValueError(f"{target}: inconsistent refractory brick on {part}")
        pipe = json.loads(jar.read(f"{assets}/blockstates/tuyere.json"))["multipart"]
        sides = {side for part in pipe for side, value in part.get("when", {}).items() if value == "true"}
        if sides != {"north", "east", "south", "west", "up", "down"}:
            raise ValueError(f"Missing Air Pipe connections for {target}")
        models = {"item/tuyere", "item/unfired_tuyere"}
        for part in pipe:
            name = part["apply"]["model"].split(":")[1].split("/")[-1]
            models.add(f"block/{name}")
        for model in models:
            textures = json.loads(jar.read(f"{assets}/models/{model}.json"))["textures"]
            for texture in textures.values():
                if not texture.startswith("firstworks:block/tuyere_"):
                    raise ValueError(f"Unexpected Air Pipe texture in {model}")
                jar.getinfo(f"{assets}/textures/{texture.split(':')[1]}.png")
        if not old:
            folder = "loot_table" if modern or target == BASE else "loot_tables"
            jar.getinfo(f"data/firstworks/{folder}/blocks/tuyere.json")
        if "com/nstut/firstworks/Ochre.class" in jar.namelist() or any(
                path.endswith("/loot_modifiers/ochre.json") for path in jar.namelist()):
            raise ValueError(f"{target}: obsolete ochre harvest hook")
        jar.getinfo(f"{assets}/textures/item/washed_iron.png")
        bank = jar.read("com/nstut/firstworks/SoundBank.class")
        sounds = json.loads(jar.read(f"{assets}/sounds.json"))
        if target == "forge-1.12.2":
            lang = dict(line.split("=", 1) for line in jar.read(f"{assets}/lang/en_us.lang").decode().splitlines() if "=" in line)
        else:
            lang = json.loads(jar.read(f"{assets}/lang/en_us.json"))
        # Jade can name blocks without inventory items, including scars and fluid blocks.
        block_key = "tile.firstworks.{}.name" if old else "block.firstworks.{}"
        required_names = {block_key.format(Path(name).stem) for name in jar.namelist()
                          if name.startswith(f"{assets}/blockstates/") and name.endswith(".json")}
        required_names.update("fluid.firstworks." + fluid for fluid in
                              ("tannin_solution", "molten_copper", "molten_iron", "molten_gold"))
        missing = sorted(key for key in required_names if not lang.get(key, "").strip())
        if missing:
            raise ValueError(f"Missing English names in {target}: {missing}")
        for key, event in sounds.items():
            data = jar.read(f"{assets}/sounds/{key}.ogg")
            header = data.find(b"\x01vorbis")
            if not data.startswith(b"OggS") or header < 0 or data[header + 11] != 1:
                raise ValueError(f"Expected positional mono Vorbis for {key}")
            if key.encode() not in bank or event["sounds"] != [f"firstworks:{key}"] or not lang.get(event["subtitle"]):
                raise ValueError(f"Missing Firstworks sound or subtitle for {key}")
        tap = json.loads(jar.read(f"{assets}/blockstates/resin_tap.json"))["multipart"]
        for face in ("north", "south", "east", "west"):
            for level in range(10):
                models = {part["apply"]["model"].split(":")[-1].split("/")[-1] for part in tap
                          if part["when"]["facing"] == face
                          and str(level) in part["when"].get("fill", str(level)).split("|")}
                expected_parts = {"resin_tap", "resin_tap_cut"}
                if 0 < level <= 8:
                    expected_parts.add(f"resin_tap_{level}")
                if level < 8:
                    expected_parts.add("resin_tap_drip")
                if models != expected_parts:
                    raise ValueError(f"Invalid tap at {face} fill={level} in {target}: {models}")
                for model in models:
                    jar.getinfo(f"{assets}/models/block/{model}.json")
        jar.getinfo(f"{assets}/textures/block/charcoal_pile.png")
        for height in range(1, 5):
            pile = json.loads(jar.read(f"{assets}/models/block/charcoal_pile_{height}.json"))
            if set(pile["textures"].values()) != {"firstworks:block/charcoal_pile"}:
                raise ValueError(f"Unexpected charcoal pile texture at height {height}")
        if target == BASE:
            jar.getinfo("data/firstworks/recipe/spin_twine.json")
            jar.getinfo("com/nstut/firstworks/content/mortar/HandheldMortarItem.class")
            jar.getinfo("com/nstut/firstworks/content/workshop/TongsItem.class")
            return
        jar.getinfo("com/nstut/firstworks/HandSpindle.class")
        jar.getinfo("com/nstut/firstworks/HandheldMortar.class")
        jar.getinfo("com/nstut/firstworks/HandheldMortarWork.class")
        jar.getinfo("com/nstut/firstworks/HotItems.class")
        if any("/gametest_extended_" in name or name.endswith(("/forge_workpieces/test.json", "/gametest_cooling_retain.json"))
               for name in jar.namelist()):
            raise ValueError(f"Viewer or GameTest resources in {path}")
        if target == "forge-1.16.5":
            rules = jar.read("META-INF/accesstransformer.cfg").decode("utf-8")
            if "public net.minecraft.item.crafting.RecipeManager field_199522_d" not in {
                    line.partition("#")[0].strip() for line in rules.splitlines()}:
                raise ValueError("Missing dedicated recipe index access")
        if any(name.startswith(("com/nstut/firstworks/ViewerSmoke", "com/nstut/firstworks/ViewerProbe", "com/nstut/firstworks/GuideProbe",
                                "com/nstut/firstworks/BarrelGameTests"))
               for name in jar.namelist()):
            raise ValueError(f"Test code in {path}")
        if not old:
            jar.getinfo("com/nstut/firstworks/JadePlugin.class")
            if not modern:
                jar.getinfo("com/nstut/firstworks/MoundInfo.class")
        for sprite in ("tree_bark_shade", "bark_surface"):
            jar.getinfo(f"{assets}/textures/item/{sprite}.png")
        parts = ["forge_billet", "quern_runner", "pottery_wheel_head", "pestle", "kiln_embers", "bellows_top", "bellows_bag",
                 "crucible_furnace_contents", "furnace_casting_mold", "furnace_casting_metal", "barrel_water",
                 "barrel_tannin", "woven_cloth", "loose_weft", "loom_shuttle", "loom_beater", "shuttle_thread", "anvil_draw", "anvil_flatten", "anvil_bend"]
        parts.extend(f"warp_{shed}_{n}" for shed in ("a", "b") for n in range(1, 13))
        for part in parts:
            json.loads(jar.read(f"{assets}/models/block/{part}.json"))
            if old:
                jar.getinfo(f"{assets}/models/item/{part}.json")
            if modern:
                jar.getinfo(f"{assets}/items/{part}.json")
        for surface in ("barrel_water", "barrel_tannin"):
            liquid = json.loads(jar.read(f"{assets}/models/block/{surface}.json"))
            if liquid["textures"]["particle"] != ("minecraft:blocks/water_still" if old else "minecraft:block/water_still"):
                raise ValueError(f"Missing animated fluid texture for {surface}")
        directory = "assets/firstworks/recipes" if old else (
            "data/firstworks/recipe" if modern else "data/firstworks/recipes")
        for cls in ("VisibleStation", "StationRenderer", "StationView", "BarrelView", "LoomView",
                    "WorkshopBarrel", "WorkshopBarrelEntity", "BarrelInventory", "BarrelData",
                    "ManualStation", "ManualStationEntity", "ManualInventory", "ManualData",
                    "WeavingLoom", "WeavingLoomEntity", "LoomData", "LoomInventory",
                    "WorkshopRecipe", "WorkshopItems", "WorkshopCraft", "FleeceDrops", "WorkshopColors",
                    "BasketBlock", "BasketEntity", "Tannin", "BarkHarvest",
                    "ResinScar", "StandingTorch", "ResinSupport", "HeatStation", "HeatStationEntity", "HeatInventory",
                    "MoundData", "CharcoalMounds", "CharcoalPile", "AnimalDrops", "Progression"):
            jar.getinfo(f"com/nstut/firstworks/{cls}.class")
        piles = json.loads(jar.read(f"{assets}/blockstates/charcoal_pile.json"))["variants"]
        for amount in range(1, 5):
            model = piles[f"amount={amount}"]["model"]
            if not model.endswith(f"charcoal_pile_{amount}"):
                raise ValueError(model)
            jar.getinfo(f"{assets}/models/block/charcoal_pile_{amount}.json")
        for station in (*STATIONS, *THERMAL, "plaster_block", "basket", "standing_torch"):
            for path in ("blockstates", "models/item", "models/block"):
                json.loads(jar.read(f"{assets}/{path}/{station}.json"))
        for wood in woods_for(target):
            loom = "loom" if wood == "oak" else wood + "_loom"
            jar.getinfo(f"{directory}/{loom}.json")
            jar.getinfo(f"{assets}/models/item/{loom}.json")
            states = json.loads(jar.read(f"{assets}/blockstates/{loom}.json"))["variants"]
            if len(states) != (16 if old else 36):
                raise ValueError(f"Incomplete loom states for {loom}")
            for model in {v["model"].split(":")[1] for v in states.values()}:
                if old:
                    model = "block/" + model
                parent = json.loads(jar.read(f"{assets}/models/{model}.json"))["parent"].split(":")[1]
                jar.getinfo(f"{assets}/models/{parent}.json")
            name = "barrel" if wood == "oak" else wood + "_barrel"
            for resource in (f"{directory}/{name}.json", f"{assets}/blockstates/{name}.json",
                             f"{assets}/models/item/{name}.json", f"{assets}/models/block/{name}_open.json",
                             f"{assets}/models/block/{name}_sealed.json"):
                json.loads(jar.read(resource))
            if modern:
                jar.getinfo(f"{assets}/items/{name}.json")
        for name in EXTRA_CRAFTS:
            json.loads(jar.read(f"{directory}/{name}.json"))
        if old:
            for folder in ("processing", "cooking"):
                base = f"{assets}/{folder}"
                index = json.loads(jar.read(f"{base}/index.json"))
                if len(index) != (29 if folder == "cooking" else 37) or len(set(index)) != len(index):
                    raise ValueError(f"Invalid Firstworks {folder} index")
                for name in index:
                    json.loads(jar.read(f"{base}/{name}.json"))
            for cls in ("LegacyCooking", "Smoker", "SmokerEntity", "LegacyProcesses", "WorkshopRecipe$Factory", "Campfire", "CampfireEntity", "CampfireData"):
                jar.getinfo(f"com/nstut/firstworks/{cls}.class")
            jar.getinfo(f"{directory}/progression/furnace.json")
        else:
            jar.getinfo(f"{directory}/fire_clay_bucket.json")
            jar.getinfo(f"{directory}/fire_clay_bucket_from_smelting.json")
        secondary = [name + "_from_crude_cordage" for name in ("standing_torch", "hand_spindle", "fire_starter", *TIERED)]
        extra = secondary if old else ()
        for name in (*RECIPES, *extra, "copper_knife", "basket"):
            recipe = json.loads(jar.read(f"{directory}/{name}.json"))
            output = recipe["result"]["id" if modern else "item"]
            if output != "firstworks:" + name.split("_from_")[0]:
                raise ValueError(output)
            if name.startswith("copper_") and not native_copper(target):
                if recipe["key"]["C"] != {"type": "firstworks:copper_ingot"}:
                    raise ValueError(f"{target} {name} bypasses the configured copper ingot")
                if old and "copper_ingot" not in json.loads(jar.read(f"{directory}/_factories.json")).get("ingredients", {}):
                    raise ValueError("Missing copper ingredient factory")
            inputs = recipe["key"].values() if "pattern" in recipe else recipe["ingredients"]
            if name in ("rope", "basket"):
                string = ({"type": "forge:ore_dict", "ore": "string"} if target == "forge-1.12.2"
                          else "#c:strings" if modern else {"tag": "c:strings"})
                if name == "rope" and inputs != [string] * 3 or name == "basket" and recipe["key"]["T"] != string:
                    raise ValueError(f"{target} {name} must accept mixed string ingredients")
            for ingredient in inputs:
                if name in ("rope", "basket") and ingredient == string:
                    continue
                if name.startswith("stone_hammer") and ingredient == (
                    "#minecraft:stone_crafting_materials" if modern else {"tag": "minecraft:stone_crafting_materials"}
                ):
                    continue
                if name.startswith("copper_") and not native_copper(target) and ingredient == {"type": "firstworks:copper_ingot"}:
                    continue
                if not old and any(ingredient == ("#" + tag if modern else {"tag": tag})
                                   for tag in ("firstworks:primitive_bindings", "firstworks:strong_bindings")):
                    continue
                item = ingredient if modern else ingredient["item"]
                if not isinstance(item, str) or (
                    item.startswith("firstworks:") and item.split(":")[1] not in MATERIALS
                ):
                    raise ValueError(ingredient)


def missing_resources(path, target):
    """Compare packaged IDs only. Gameplay still needs version-specific runtime tests."""
    directory = "assets/firstworks/recipes" if target == "forge-1.12.2" else (
        "data/firstworks/recipe" if target.startswith("neoforge") else "data/firstworks/recipes")
    folders = {"data/firstworks/recipe": directory,
               "assets/firstworks/blockstates": "assets/firstworks/blockstates"}
    with ZipFile(path) as jar:
        names = set(jar.namelist())
        # 1.12.2 reserves recipes/ for crafting. Check the index used by LegacyProcesses.
        processes = set()
        if target == "forge-1.12.2":
            for folder in ("processing", "cooking"):
                base = f"assets/firstworks/{folder}"
                if f"{base}/index.json" in names:
                    for entry in json.loads(jar.read(f"{base}/index.json")):
                        if f"{base}/{entry}.json" in names:
                            processes.add(entry)
        # Check the exact version inventory, including families newer than the reference game.
        expected = {"mortar_bound_brick_block", *masonry_recipes(target)}
        actual = {Path(n).stem for n in names if n.startswith(directory + "/mortar_bound_") and n.endswith(".json")}
        for name in sorted(expected - actual):
            yield f"{directory}/{name}.json"
        if actual - expected:
            raise ValueError(f"Unsupported masonry families on {target}: {sorted(actual - expected)}")
        for source, destination in folders.items():
            root = ROOT / "src/main/resources" / source
            for file in sorted(root.rglob("*.json")):
                name = file.relative_to(root).as_posix()
                if source == "data/firstworks/recipe" and file.stem.startswith("mortar_bound_"):
                    continue  # Compared against the version-specific inventory above.
                if target.startswith("neoforge-26.") and source == "data/firstworks/recipe" and file.stem in COPPER_GEAR:
                    continue  # Native gear. check_jar rejects duplicate backports on these versions.
                if source == "data/firstworks/recipe" and file.stem in processes:
                    continue
                if f"{destination}/{name}" not in names:
                    yield f"{source}/{name}"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("target", choices=["all", *TARGETS])
    parser.add_argument("--offline", action="store_true")
    parser.add_argument("--verify-only", action="store_true")
    parser.add_argument("--require-resources", action="store_true",
                        help="Fail on missing 1.21.1 recipe or blockstate IDs across selected builds")
    args = parser.parse_args()
    manifest = json.loads((ROOT / "targets.json").read_text(encoding="utf8"))
    expected = {name: dict(loader=name.split("-")[0], minecraft=name.split("-")[1], java=release,
                           experimental=False) for name, (_, release) in TARGETS.items()}
    if manifest != expected:
        raise ValueError("Publisher target manifest and build matrix differ")
    missing = {}
    version = next(line.split("=", 1)[1] for line in (ROOT / "gradle.properties").read_text().splitlines()
                   if line.startswith("mod_version="))
    for target in TARGETS if args.target == "all" else [args.target]:
        jdk, release = TARGETS[target]
        cwd = ROOT if target == BASE else ROOT / target
        if not args.verify_only:
            env = os.environ.copy()
            if f"JAVA{jdk}_HOME" in env:
                env["JAVA_HOME"] = env[f"JAVA{jdk}_HOME"]
            cmd = [str(cwd / "gradlew.bat")] if os.name == "nt" else ["sh", "./gradlew"]
            if args.offline:
                cmd.append("--offline")
            subprocess.run([*cmd, f"-Ppython={sys.executable}", "build"], cwd=cwd, env=env, check=True)
        artifact = f"firstworks-{version}" if target == BASE else f"firstworks-{target}-{version}"
        path = cwd / "build/libs" / (artifact + ".jar")
        check_jar(path, target, release, version)
        print(f"Verified {path.relative_to(ROOT)}", flush=True)
        if args.require_resources:
            gaps = list(missing_resources(path, target))
            if gaps:
                missing[target] = gaps
    if missing:
        print(json.dumps(missing, indent=2), file=sys.stderr)
        raise SystemExit(1)


if __name__ == "__main__":
    main()
