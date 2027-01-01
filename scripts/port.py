"""Project the portable materials and crafting recipes into a target build."""
import json
import shutil
import guide
import sys
from pathlib import Path

RESOURCES = Path(__file__).resolve().parents[1] / "src/main/resources"
ASSETS = RESOURCES / "assets/firstworks"
MATERIALS = """
tree_bark raw_fleece clean_wool raw_hide soaked_hide scraped_hide tannin_soaked_hide plant_fibre crude_cordage
unfired_clay_bucket unfired_clay_cup clay_cup unfired_clay_brick mortar retted_fibre twine rope cloth
copper_plate copper_fasteners charcoal_powder washed_iron raw_ochre ground_ochre flour dough resin
hafting_compound grog refractory_clay unfired_refractory_brick refractory_brick
ochred_leather heavy_leather cast_iron_billet cast_gold_billet cast_copper_billet annealed_copper_billet crushed_eggshells lime plaster
""".split()
CERAMICS = ("casting_channel", "pouring_spout", "unfired_crucible", "crucible", "unfired_tuyere", "tuyere", "unfired_casting_mold", "casting_mold")
BUCKETS = ("molten_copper_bucket", "molten_iron_bucket", "molten_gold_bucket", "clay_bucket", "water_clay_bucket", "tannin_clay_bucket", "tannin_solution_bucket")
STATIONS = ("brick_mold", "pottery_wheel", "mortar_and_pestle", "quern")
THERMAL = ("kiln", "crucible_furnace", "stone_anvil", "bellows")
PLASTER_COLORS = "orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black".split()
DYED_PLASTER = tuple(color + "_plaster_block" for color in PLASTER_COLORS)
EXTRA_CRAFTS = (*DYED_PLASTER, "ochred_leather", "ochre_hafting_compound", "casting_channel", "pouring_spout", *STATIONS, *THERMAL, "basket", "plaster_block", "plaster_from_block", "mortar_and_pestle_cobblestone", "mortar_bound_brick_block", "red_dye_from_ochre", "unfired_clay_bucket", "plaster",
                "dough_from_water_bucket", "dough_from_clay_water")
COPPER_GEAR = tuple("copper_" + part for part in (
    "pickaxe", "axe", "shovel", "hoe", "sword", "helmet", "chestplate", "leggings", "boots"))
TIERED = tuple(f"{material}_{tool}" for material in ("bone", "flint")
               for tool in ("axe", "hoe", "pickaxe", "shovel", "sword", "knife"))
TOOLS = ("stone_hammer", "copper_hammer", "copper_spindle", "copper_shears", "copper_tongs", "resin_tap", "fire_starter", "primitive_tongs", *TIERED)
RECIPES = (*TOOLS, "standing_torch", "crude_cordage", "hafting_compound", "refractory_clay", "rope", "hand_spindle")


def read(path):
    return json.loads(path.read_text(encoding="utf8"))


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf8")


def emit(path, obj):
    write(path, json.dumps(obj, ensure_ascii=False, indent=2) + "\n")


def native_copper(target):
    return not target.endswith(("1.12.2", "1.16.5"))


def tool_tags(resources, target, modern):
    tags = "tags/item" if modern else "tags/items"
    for name in ("axes", "hoes", "pickaxes", "shovels", "swords"):
        source = RESOURCES / f"data/minecraft/tags/item/{name}.json"
        spec = read(source)
        if modern:
            spec["values"] = [item for item in spec["values"] if not item.startswith("firstworks:copper_")]
        emit(resources / "data/minecraft" / tags / source.name, spec)
    if modern:
        for name, item in (("bone", "bone"), ("flint", "flint"), ("copper", "copper_ingot")):
            emit(resources / f"data/firstworks/tags/item/repair_{name}.json",
                 {"values": ["minecraft:" + item]})


def native_woods(target):
    woods = ["oak", "spruce", "birch", "jungle", "acacia", "dark_oak"]
    if not target.endswith("1.12.2"):
        woods.extend(["crimson", "warped"])
        if not target.endswith("1.16.5"):
            woods.extend(["bamboo", "cherry", "mangrove"])
    return woods


def woods_for(target):
    return native_woods("1.21.1")


# Finishes for wood families absent from legacy vanilla. Never map these to invalid log metadata.
FINISHES = {
    "crimson": ("purple", 5, (125, 53, 83)), "warped": ("cyan", 6, (42, 125, 117)),
    "bamboo": ("yellow", 11, (199, 174, 88)), "cherry": ("pink", 9, (226, 163, 153)),
    "mangrove": ("red", 1, (144, 65, 55)),
}


def board_ids(target):
    return [f"{wood}_{part}" for wood in woods_for(target) if wood not in native_woods(target)
            for part in ("boards", "slats")]


def wood_texture(path, wood, kind):
    """Draw original 16 px boards, grain and end rings without a new build dependency."""
    base = FINISHES[wood][2]
    pixels = bytearray()
    for y in range(16):
        pixels.append(0)
        for x in range(16):
            grain = (x * 23 + y * 13 + x * y * 7) % 15 - 7
            if kind == "boards":
                shift = [-19, 11, 1, -7][y % 4] + (y // 4 % 2) * 4
                if (x + y // 4 * 7) % 16 == 0:
                    shift -= 22
            elif kind == "edge":
                shift = [-19, -39, -12, -22][x % 4] - (y + x * 3) % 8
            else:
                ring = max(abs(x - 7.5), abs(y - 7.5))
                shift = -36 if ring > 6 else 5 - int(ring) % 3 * 8
            pixels.extend(max(0, min(255, c + grain + shift)) for c in base)

    write_sprite(path, pixels)


def bark_mesh(assets):
    # The shipped 16x16 RGBA mask uses PNG filters None, Sub and Up.
    import zlib
    data = (ASSETS / "textures/item/tree_bark_mask.png").read_bytes()
    raw = zlib.decompress(data[data.index(b"IDAT") + 4:])
    if len(raw) != 16 * 65:
        raise ValueError("Unexpected bark mask size")
    pixels = {}
    for y in range(16):
        mode = raw[y * 65]
        if mode not in (0, 1, 2):
            raise ValueError("Unsupported bark mask filter")
        for x in range(16):
            prior = 0 if not mode else pixels.get((x - (mode == 1), y - (mode == 2)), 0)
            pixels[x, y] = (prior + raw[y * 65 + 4 * (x + 1)]) & 255
    write_sprite(assets / "textures/item/bark_surface.png", (bytes([0]) + bytes([255]) * 48) * 16)
    elements = []
    for (x, y), alpha in pixels.items():
        if alpha < 10:
            continue
        sides = ["north", "south"]
        for side, dx, dy in (("up", 0, -1), ("down", 0, 1), ("west", -1, 0), ("east", 1, 0)):
            if pixels.get((x + dx, y + dy), 0) < 10:
                sides.append(side)
        elements.append({"from": [x, 15 - y, 7.5], "to": [x + 1, 16 - y, 8.5],
                         "faces": {side: {"texture": "#particle", "tintindex": y * 16 + x} for side in sides}})
    return {"textures": {"particle": "firstworks:item/bark_surface"}, "gui_light": "front",
            "elements": elements}


def write_sprite(path, pixels):
    import struct
    import zlib

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))

    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(bytes.fromhex("89504e470d0a1a0a") +
                     chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 2, 0, 0, 0)) +
                     chunk(b"IDAT", zlib.compress(pixels)) + chunk(b"IEND", b""))


def wood_key(wood, legacy):
    if legacy:
        return {key: {"type": "forge:ore_dict", "ore": "firstworks" + wood.title() + part}
                for key, part in (("P", "Planks"), ("S", "Slabs"))}
    return {key: {"tag": f"firstworks:wood/{wood}_{part}"} for key, part in (("P", "planks"), ("S", "slabs"))}


def generate_boards(target, assets, recipes, names):
    legacy = target.endswith("1.12.2")
    for wood in woods_for(target):
        if wood in native_woods(target):
            continue
        color, meta, _ = FINISHES[wood]
        for texture in ("boards", "edge", "end"):
            wood_texture(assets / f"textures/block/{wood}_{texture}.png", wood, texture)
        for part in ("boards", "slats"):
            name = f"{wood}_{part}"
            names["item.firstworks." + name] = f"{wood.title()} Finish {part.title()}"
            emit(assets / f"models/item/{name}.json", {
                "parent": "minecraft:block/cube_all" if part == "boards" else "minecraft:block/half_slab" if legacy else "minecraft:block/slab",
                "textures": {key: f"firstworks:block/{wood}_boards" for key in
                             (("all",) if part == "boards" else ("bottom", "top", "side"))}})
        plank = {"type": "forge:ore_dict", "ore": "plankWood"} if legacy else {"tag": "minecraft:planks"}
        dye = {"item": "minecraft:dye", "data": meta} if legacy else {"item": "minecraft:" + color + "_dye"}
        emit(recipes / f"{wood}_boards.json", {"type": "minecraft:crafting_shaped",
             "pattern": [" P ", "PDP", " P "], "key": {"P": plank, "D": dye},
             "result": {"item": f"firstworks:{wood}_boards", "count": 4}})
        emit(recipes / f"{wood}_slats.json", {"type": "minecraft:crafting_shaped",
             "pattern": ["PPP"], "key": {"P": {"item": f"firstworks:{wood}_boards"}},
             "result": {"item": f"firstworks:{wood}_slats", "count": 6}})
        if not legacy:
            for key, part, material in (("P", "planks", "boards"), ("S", "slab", "slats")):
                tag = wood_key(wood, False)[key]["tag"].split(":")[1]
                values = [f"firstworks:{wood}_{material}"]
                if wood == "cherry":
                    for prefix in ("futurecherry:cherry", "biomesoplenty:cherry", "cherryblossomgrotto:cherry_blossom"):
                        values.append({"id": f"{prefix}_{part}", "required": False})
                emit(recipes.parent / "tags/items" / (tag + ".json"), {"replace": False, "values": values})


def bundled_rule(spec, item, field):
    """The same Java decoder owns defaults and stage validation in fixtures and live recipes."""
    data = {**spec, "ingredient": {"item": item}}
    encoded = json.dumps(json.dumps(data, separators=(",", ":")))
    return f'ProcessSpec.bundled({encoded}).{field}'


def generate_barrels(target, out, names, lang, recipes):
    legacy = target.endswith("1.12.2")
    modern = "neoforge-26." in target
    assets = out / "resources/assets/firstworks"
    data = out / "resources/data/firstworks"
    blocks = []
    for variant in ("open", "sealed"):
        template = f"models/block/barrel_{variant}_template.json"
        emit(assets / template, read(ASSETS / template))
    for index, wood in enumerate(woods_for(target)):
        name = "barrel" if wood == "oak" else wood + "_barrel"
        blocks.append(name)
        names[("tile." if legacy else "block.") + "firstworks." + name] = lang["block.firstworks." + name]
        for file in (f"blockstates/{name}.json", f"models/item/{name}.json",
                     f"models/block/{name}_open.json", f"models/block/{name}_sealed.json"):
            obj = read(ASSETS / file)
            if wood not in native_woods(target) and "textures" in obj:
                for key, suffix in (("wood", "boards"), ("log", "edge"), ("log_top", "end")):
                    if key in obj["textures"]:
                        obj["textures"][key] = f"firstworks:block/{wood}_{suffix}"
            elif legacy and "textures" in obj:
                obj["textures"]["wood"] = "minecraft:blocks/planks_" + wood
                if "log" in obj["textures"]:
                    obj["textures"]["log"] = "minecraft:blocks/log_" + wood
                    obj["textures"]["log_top"] = "minecraft:blocks/log_" + wood + "_top"
            emit(assets / file, obj)
        if modern:
            emit(assets / f"items/{name}.json", {
                "model": {"type": "minecraft:model", "model": f"firstworks:item/{name}"}
            })
        source = read(RESOURCES / f"data/firstworks/recipe/{name}.json")
        if wood not in native_woods(target):
            source["key"].update(wood_key(wood, legacy))
        elif legacy:
            source["key"] = {"S": {"item": "minecraft:wooden_slab", "data": index},
                             "P": {"item": "minecraft:planks", "data": index}}
        if legacy:
            source["key"]["R"] = {"item": "firstworks:crude_cordage"}
        if modern:
            source["key"] = {key: value.get("item") or "#" + value["tag"] for key, value in source["key"].items()}
        else:
            source["result"]["item"] = source["result"].pop("id")
        source.pop("category", None)
        if legacy:
            emit(recipes / f"{name}_from_crude_cordage.json", source)
            source["key"]["R"] = {"item": "firstworks:rope"}
        emit(recipes / f"{name}.json", source)
        if not legacy:
            loot = read(RESOURCES / f"data/firstworks/loot_table/blocks/{name}.json")
            loot.pop("random_sequence", None)
            emit(data / ("loot_table" if modern else "loot_tables") / f"blocks/{name}.json", loot)

    rules = []
    for recipe in ("ret_plant_fibre", "mix_mortar", "recover_raw_hide", "soak_raw_hide", "wash_raw_fleece",
                   "brew_tannin_solution", "tan_scraped_hide", "heavy_leather", "wash_iron"):
        spec = read(RESOURCES / f"data/firstworks/recipe/{recipe}.json")
        if recipe == "wash_iron" and not native_copper(target):
            spec["ingredient"] = {"item": "minecraft:iron_ore"}
        ingredient = spec["ingredient"]
        if "tag" in ingredient:
            ns, tag = ingredient["tag"].split(":")
            items = read(RESOURCES / f"data/{ns}/tags/item/{tag}.json")["values"]
        else:
            items = [ingredient["item"]]
        rules.extend(bundled_rule(spec, item, "barrel") for item in items)
    ids = ", ".join(map(json.dumps, blocks))
    entries = ",\n        ".join(rules)
    write(out / "java/com/nstut/firstworks/BarrelData.java", f"""package com.nstut.firstworks;

final class BarrelData {{
    static final String[] BLOCKS = {{{ids}}};
    static final BarrelRule[] RECIPES = {{
        {entries}
    }};
}}
""")


def generate_simple_blocks(target, out, names, lang):
    legacy = target.endswith("1.12.2")
    modern = "neoforge-26." in target
    assets = out / "resources/assets/firstworks"
    names["container.firstworks.basket"] = lang["container.firstworks.basket"]
    for name in ("plaster_block", *DYED_PLASTER, "basket", "standing_torch"):
        names[("tile." if legacy else "block.") + "firstworks." + name] = lang["block.firstworks." + name]
        for folder in ("models/item", "models/block", "blockstates"):
            path = f"{folder}/{name}.json"
            model = read(ASSETS / path)
            if legacy and folder == "blockstates":
                model["variants"]["normal"] = model["variants"].pop("")
            if name == "basket" and folder == "models/block" and target.endswith(("1.12.2", "1.16.5")):
                planks = "minecraft:blocks/planks_oak" if legacy else "minecraft:block/oak_planks"
                weave = "minecraft:blocks/planks_birch" if legacy else "minecraft:block/birch_planks"
                model["textures"] = {"particle": planks, "frame": planks, "base": planks, "weave": weave}
            emit(assets / path, model)
        if modern:
            emit(assets / f"items/{name}.json", {
                "model": {"type": "minecraft:model", "model": f"firstworks:item/{name}"}})
        if not legacy:
            loot = read(RESOURCES / f"data/firstworks/loot_table/blocks/{name}.json")
            loot.pop("random_sequence", None)
            emit(out / "resources/data/firstworks" / ("loot_table" if modern else "loot_tables")
                 / f"blocks/{name}.json", loot)
    names[("tile." if legacy else "block.") + "firstworks.resin_scar"] = lang["block.firstworks.resin_scar"]
    for file in ("blockstates/resin_scar.json", "models/block/resin_scar.json",
                 *(f"models/block/resin_scar_{n}.json" for n in range(1, 4))):
        model = read(ASSETS / file)
        emit(assets / file, model)
    for file in (ASSETS / "textures/block/standing_torch").glob("*"):
        path = file.relative_to(ASSETS)
        (assets / path).parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(file, assets / path)
    names[("tile." if legacy else "block.") + "firstworks.resin_tap"] = lang["block.firstworks.resin_tap"]
    state = read(ASSETS / "blockstates/resin_tap.json")
    if legacy:
        for part in state["multipart"]:
            part["apply"]["model"] = part["apply"]["model"].replace(":block/", ":")
    else:
        loot = read(RESOURCES / "data/firstworks/loot_table/blocks/resin_tap.json")
        emit(out / "resources/data/firstworks" / ("loot_table" if modern else "loot_tables") / "blocks/resin_tap.json", loot)
    emit(assets / "blockstates/resin_tap.json", state)
    for folder in ("textures/block", "models/block"):
        for file in (ASSETS / folder).glob("resin_tap*"):
            shutil.copyfile(file, assets / folder / file.name)
    path = "textures/block/resin_scar_overlay.png"
    shutil.copyfile(ASSETS / path, assets / path)
    if not legacy:
        path = "data/firstworks/tags/block/resin_trees.json"
        emit(out / "resources" / (path if modern else path.replace("/block/", "/blocks/")), read(RESOURCES / path))
    for name in ("plaster_block", *DYED_PLASTER):
        texture = f"textures/block/{name}.png"
        (assets / texture).parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(ASSETS / texture, assets / texture)
    if not legacy and not target.endswith("1.16.5"):
        available = set(STATIONS) | set(THERMAL) | {"plaster_block", *DYED_PLASTER, "basket", "standing_torch", "resin_tap", "tuyere", "crucible", "casting_mold", "casting_channel", "pouring_spout"}
        for wood in woods_for(target):
            for base in ("barrel", "loom"):
                available.add(base if wood == "oak" else wood + "_" + base)
        for tool in ("pickaxe", "axe"):
            tag = read(RESOURCES / f"data/minecraft/tags/block/mineable/{tool}.json")
            tag["values"] = [v for v in tag["values"] if v.split(":")[1] in available]
            emit(out / "resources/data/minecraft/tags" / ("block" if modern else "blocks")
                 / f"mineable/{tool}.json", tag)


def generate_looms(target, out, names, lang, recipes):
    legacy = target.endswith("1.12.2")
    modern = "neoforge-26." in target
    assets = out / "resources/assets/firstworks"
    template = read(ASSETS / "models/block/loom_frame_template.json")
    last = 3 if legacy else 8
    # Retain the state keys for old saves. The moving assembly is drawn by the renderer.
    emit(assets / "models/block/loom_frame_template.json", template)
    blocks = []
    for index, wood in enumerate(woods_for(target)):
        name = "loom" if wood == "oak" else wood + "_loom"
        blocks.append(name)
        names[("tile." if legacy else "block.") + "firstworks." + name] = lang["block.firstworks." + name]
        model = read(ASSETS / f"models/block/{name}.json")
        if wood not in native_woods(target):
            model["textures"] = {"wood": f"firstworks:block/{wood}_boards", "log": f"firstworks:block/{wood}_edge"}
        elif legacy:
            model["textures"] = {"wood": "minecraft:blocks/planks_" + wood, "log": "minecraft:blocks/log_" + wood}
        emit(assets / f"models/block/{name}.json", model)
        source = read(ASSETS / f"blockstates/{name}.json")["variants"]
        variants = {f"{facing},shuttle={step}": {**variant, "model": f"firstworks:block/{name}"}
                    for step in range(last + 1) for facing, variant in source.items()}
        emit(assets / f"blockstates/{name}.json", {"variants": variants})
        emit(assets / f"models/item/{name}.json", read(ASSETS / f"models/item/{name}.json"))
        if modern:
            emit(assets / f"items/{name}.json", {
                "model": {"type": "minecraft:model", "model": f"firstworks:item/{name}"}})
        if not legacy:
            loot = read(RESOURCES / f"data/firstworks/loot_table/blocks/{name}.json")
            loot.pop("random_sequence", None)
            emit(out / "resources/data/firstworks" / ("loot_table" if modern else "loot_tables")
                 / f"blocks/{name}.json", loot)
        craft = read(RESOURCES / f"data/firstworks/recipe/{name}.json")
        if wood not in native_woods(target):
            craft["key"] = wood_key(wood, legacy)
        elif legacy:
            craft["key"] = {"S": {"item": "minecraft:wooden_slab", "data": index},
                            "P": {"item": "minecraft:planks", "data": index}}
        craft["key"]["R"] = {"item": "firstworks:rope"}
        if modern:
            craft["key"] = {key: value["item"] for key, value in craft["key"].items()}
        else:
            craft["result"]["item"] = craft["result"].pop("id")
        craft.pop("category", None)
        emit(recipes / f"{name}.json", craft)

    spec = read(RESOURCES / "data/firstworks/recipe/weave_cloth_from_string.json")
    if spec["ingredient"] != {"tag": "c:strings"}:
        raise ValueError("Check loom input, pattern and shuttle reset for this recipe")
    ids = ", ".join(map(json.dumps, blocks))
    write(out / "java/com/nstut/firstworks/LoomData.java", f"""package com.nstut.firstworks;

final class LoomData {{
    static final String[] BLOCKS = {{{ids}}};
    static final int COST = {spec["input_count"]};
    static final int PASSES = {spec.get("weaving", {}).get("passes", spec.get("strokes", 16))};
    static final String PATTERN = {json.dumps("".join(spec.get("weaving", {}).get("pattern", "AB")))};
    static final String RESULT = "{spec["result"]["id"]}";
    static final int YIELD = {spec["result"].get("count", 1)};
}}
""")


def loom_parts(legacy):
    texture = "minecraft:blocks/wool_colored_white" if legacy else "minecraft:block/white_wool"

    def model(elements):
        return {"parent": "minecraft:block/block", "textures": {"particle": texture}, "elements": elements}

    def strand(x, y, z, w, h, depth, *, warp=False, cloth=False):
        # Warp and fabric are two-sided sheets. The wraps and moving wood use
        # centered, face-sized texture samples like LoomBlockEntityRenderer.renderBox.
        faces = {}
        for side in ("north", "south", "east", "west", "up", "down"):
            if warp or cloth:
                if side not in ("north", "south"):
                    continue
                uv = [7.75, 7.75, 8.25, 8.25] if warp else [16, 0, 0, 16]
            else:
                du = (depth if side in ("east", "west") else w) / 2
                dv = (depth if side in ("up", "down") else h) / 2
                uv = [8 + du, 8 - dv, 8 - du, 8 + dv] if side not in ("up", "down") else [8 - du, 8 + dv, 8 + du, 8 - dv]
            faces[side] = {"texture": "#particle", "uv": uv}
        return {"from": [x, y, z], "to": [x + w, y + h, z + depth], "faces": faces}

    parts = {"woven_cloth": model([strand(3.75, 5.625, 7.35, 8.5, 4.75, .032, cloth=True)]),
             "loose_weft": model([strand(0, 7.904, 7.2, 16, .192, .2)])}
    # Dimensions in sixteenths from LoomBlockEntityRenderer.renderShuttle.
    parts["shuttle_thread"] = model([strand(x, 8.1, 4.45, w, 1.8, 1.8)
                                      for x, w in ((7.2, .42), (7.78, .44), (8.38, .42))])
    # The client substitutes the placed loom's particle sprite, including pack-defined woods.
    parts["loom_shuttle"] = model([strand(5, 8.35, 4.7, 6, 1.3, 1.3), strand(4.5, 8.7, 5.05, .65, .6, .6),
                                    strand(10.85, 8.7, 5.05, .65, .6, .6)])
    parts["loom_beater"] = model([strand(3, 6.5, 6, 10, .5, .5)])
    for shed in ("a", "b"):
        strands = []
        for index in range(12):
            x = 3.75 + (index + .5) * 8.5 / 12
            lift = .5 if (index % 2 == 0) == (shed == "a") else -.5
            strands.append(strand(x - .11, 6.75 + lift, 7.5 + lift, .22, 4.75, .032, warp=True))
            parts[f"warp_{shed}_{index + 1}"] = model(strands.copy())
    return parts


# NORTH-facing exposed surfaces from StoneAnvilBlock.WORKING_SURFACES. The server hit test and
# the client model use one set of half-open boundaries, including the lower horn.
ANVIL_ZONES = {
    "flatten": [(6, 6, 10, 10, 10.6)],
    "draw": [(2, 3, 6, 13, 10.6), (10, 3, 14, 13, 10.6),
             (6, 3, 10, 6, 10.6), (6, 10, 10, 13, 10.6)],
    "bend": [(6, .5, 10, 1.5, 9.7), (5, 1.5, 11, 3, 9.7)],
}


def anvil_hints(out, assets):
    rows = []
    models = {}
    write_sprite(assets / "textures/block/anvil_hint.png", (bytes([0]) + bytes([230, 184, 115]) * 16) * 16)
    for action, surfaces in ANVIL_ZONES.items():
        edges = []
        for left, front, right, back, height in surfaces:
            rows.append(f'        if (u >= {left} && u < {right} && v >= {front} && v < {back}'
                        f' && Math.abs(y - {height} / 16.0) < .0001) return "{action}";')
            width = .09
            for x0, z0, x1, z1 in ((left, front, right, front + width), (left, back - width, right, back),
                                   (left, front + width, left + width, back - width),
                                   (right - width, front + width, right, back - width)):
                edges.append({"from": [x0, height + .03, z0], "to": [x1, height + .03, z1],
                              "shade": False, "faces": {"up": {"texture": "#particle", "uv": [0, 0, 16, 16]}}})
        models[f"anvil_{action}"] = {"parent": "minecraft:block/block",
                                    "textures": {"particle": "firstworks:block/anvil_hint"}, "elements": edges}
    write(out / "java/com/nstut/firstworks/AnvilZones.java", """package com.nstut.firstworks;

final class AnvilZones {
    static String action(double u, double y, double v) {
""" + "\n".join(rows) + """
        return "none";
    }
}
""")
    return models


def use_cycle(item):
    # All three durations are multiples of eight. UseCycle counts down.
    def model(suffix=""):
        return {"type": "minecraft:model", "model": f"firstworks:item/{item}{suffix}"}
    cycle = {"type": "minecraft:range_dispatch", "property": "minecraft:use_cycle",
            "period": 8, "fallback": model(), "entries": [
                {"threshold": n, "model": model(f"_spin_{8 - n}")} for n in range(1, 8)]}
    if item != "mortar_and_pestle":
        cycle["fallback"] = model("_spin_8")
        return {"type": "minecraft:condition", "property": "minecraft:using_item",
                "on_false": model(), "on_true": cycle}
    return cycle


def generate_stations(target, out, names, lang):
    legacy = target.endswith("1.12.2")
    modern = "neoforge-26." in target
    assets = out / "resources/assets/firstworks"
    textures = {"oak_planks": "planks_oak", "oak_log": "log_oak", "stripped_oak_log": "log_oak",
                "andesite": "stone_andesite", "smooth_stone": "stone_slab_top"}
    textures.update(bricks="brick", mud_bricks="brick", terracotta="hardened_clay", blackstone="coal_block",
                    copper_block="hardened_clay_stained_orange", gray_concrete_powder="concrete_powder_gray",
                    brown_wool="wool_colored_brown", brown_terracotta="hardened_clay_stained_brown")
    for material in ("wood", "stone", "copper", "thread"):
        path = f"textures/block/handwork_{material}.png"
        (assets / path).parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(ASSETS / path, assets / path)
    for item in ("hand_spindle", "copper_spindle", "mortar_and_pestle"):
        for path in (ASSETS / "models/item").glob(f"{item}_*.json"):
            emit(assets / "models/item" / path.name, read(path))
    if not legacy:
        tag = "c/tags/item/tools/shear" if modern else "forge/tags/items/tools/shears"
        emit(out / f"resources/data/{tag}.json", read(RESOURCES / "data/c/tags/item/tools/shear.json"))
    partials = loom_parts(legacy)
    partials.update(anvil_hints(out, assets))
    partials["forge_billet"] = {
        "parent": "minecraft:block/block",
        "textures": {"particle": "minecraft:block/orange_terracotta" if target.endswith("1.16.5")
                     else "minecraft:block/copper_block", "copper": "minecraft:block/copper_block"},
        "elements": [{"from": [0, 8, 0], "to": [16, 16, 16],
                      "faces": {side: {"texture": "#copper"} for side in ("down", "up", "north", "south", "east", "west")}}]}

    for part in (*partials, "barrel_water", "barrel_tannin", "pottery_wheel_head", "pottery_wheel_inventory", "quern_runner", "kiln_embers", "pestle",
                 "bellows_bag", "bellows_top", "bellows_inventory", "crucible_furnace_contents",
                 "furnace_casting_mold", "furnace_casting_metal"):
        if part in partials:
            model = partials[part]
        elif part.startswith("barrel_"):
            # Baked top surface, centered vertically so the renderer can place it at the exact fill level.
            model = {"parent": "minecraft:block/block", "textures": {"particle": "minecraft:block/water_still"},
                     "elements": [{"from": [3.05, 8, 3.05], "to": [12.95, 8, 12.95],
                                   "faces": {"up": {"texture": "#particle", "uv": [0, 0, 16, 16],
                                                    "tintindex": 1 if legacy else 0}}}]}
        else:
            model = read(ASSETS / f"models/block/{part}.json")
        if legacy:
            for key, value in model.get("textures", {}).items():
                if value.startswith("minecraft:block/"):
                    name = value.split("/")[-1]
                    model["textures"][key] = "minecraft:blocks/" + textures.get(name, name)
        if target.endswith("1.16.5") and model["textures"].get("copper") == "minecraft:block/copper_block":
            model["textures"]["copper"] = "minecraft:block/orange_terracotta"
        emit(assets / f"models/block/{part}.json", model)
        if part.endswith("_inventory"):
            continue
        if legacy:
            emit(assets / f"models/item/{part}.json", {"parent": f"firstworks:block/{part}"})
        if modern:
            item_model = {"type": "minecraft:model", "model": f"firstworks:block/{part}"}
            if part.startswith("barrel_"):
                rgb = 0x6B3F22 if part == "barrel_tannin" else 0x3F76E4
                item_model["tints"] = [{"type": "minecraft:constant", "value": rgb}]
            emit(assets / f"items/{part}.json", {"model": item_model})
    for station in (*STATIONS, *THERMAL):
        names[("tile." if legacy else "block.") + "firstworks." + station] = lang["block.firstworks." + station]
        state = read(ASSETS / f"blockstates/{station}.json")
        if station in THERMAL:
            model_id = "firstworks:" + ("" if legacy else "block/") + station
            state = {"variants": {f"facing={side},heat_light={n}": {"model": model_id, "y": i * 90}
                                  for i, side in enumerate(("north", "east", "south", "west"))
                                  for n in range(4 if legacy else 13)}}
        if station == "quern":
            state["variants"] = {f"facing={side}": {"model": "firstworks:block/quern"}
                                 for side in ("north", "east", "south", "west")}
        emit(assets / f"blockstates/{station}.json", state)
        for kind in ("item", "block"):
            model = read(ASSETS / f"models/{kind}/{station}.json")
            if station == "mortar_and_pestle" and kind == "item":
                if modern:
                    model.pop("overrides", None)
                model["textures"]["particle"] = model["textures"]["stone"] if legacy else "#stone"
            if legacy:
                for key, value in model.get("textures", {}).items():
                    if value.startswith("minecraft:block/"):
                        part = value.split("/")[-1]
                        model["textures"][key] = "minecraft:blocks/" + textures.get(part, part)
            emit(assets / f"models/{kind}/{station}.json", model)
        if modern:
            emit(assets / f"items/{station}.json", {
                "model": use_cycle(station) if station == "mortar_and_pestle" else
                {"type": "minecraft:model", "model": f"firstworks:item/{station}"}})
        if not legacy:
            loot = read(RESOURCES / f"data/firstworks/loot_table/blocks/{station}.json")
            if not modern and station == "mortar_and_pestle":
                loot["pools"][0]["entries"][0]["functions"] = [{
                    "function": "minecraft:copy_nbt", "source": "block_entity",
                    "ops": [{"source": "ForgeData.FirstworksWear", "target": "Damage", "op": "replace"}]}]
            loot.pop("random_sequence", None)
            emit(out / "resources/data/firstworks" / ("loot_table" if modern else "loot_tables")
                 / f"blocks/{station}.json", loot)

    rules = []
    for prefix, station in zip(("mold_", "wheel_", "grind_", "quern_"), STATIONS):
        for path in sorted((RESOURCES / "data/firstworks/recipe").glob(prefix + "*.json")):
            spec = read(path)
            ingredient = spec["ingredient"]
            items = [ingredient.get("item")]
            if ingredient == {"tag": "firstworks:lime_sources/eggs"}:
                items = ["minecraft:egg"]
                if modern:
                    items.extend(["minecraft:blue_egg", "minecraft:brown_egg"])
            for item in items:
                if not item or spec.get("station", station) != station:
                    raise ValueError(path)
                rules.append(bundled_rule(spec, item, "manual"))
    ids = ", ".join(map(json.dumps, STATIONS))
    entries = ",\n        ".join(rules)
    write(out / "java/com/nstut/firstworks/ManualData.java", f"""package com.nstut.firstworks;

final class ManualData {{
    static final String[] DYED_PLASTER = {{{", ".join(map(json.dumps, DYED_PLASTER))}}};
    static final String[] BLOCKS = {{{ids}}};
    static final ManualRecipe[] RECIPES = {{
        {entries}
    }};
}}
""")


def generate_campfire(out, assets, recipes, names):
    names["tile.firstworks.smoker"] = "Smoker"
    emit(recipes / "smoker.json", {"type": "minecraft:crafting_shaped", "pattern": [" L ", "LFL", " L "],
         "key": {"L": {"type": "forge:ore_dict", "ore": "logWood"}, "F": {"item": "minecraft:furnace"}},
         "result": {"item": "firstworks:smoker"}})
    variants = {}
    for lit, suffix in (("false", "off"), ("true", "on")):
        for turn, facing in enumerate(("north", "east", "south", "west")):
            variants[f"facing={facing},lit={lit}"] = {"model": f"firstworks:smoker_{suffix}", "y": turn * 90}
        emit(assets / f"models/block/smoker_{suffix}.json", {"parent": "minecraft:block/orientable",
             "textures": {"front": f"minecraft:blocks/furnace_front_{suffix}", "side": "minecraft:blocks/log_spruce",
                          "top": "minecraft:blocks/furnace_top"}})
    emit(assets / "blockstates/smoker.json", {"variants": variants})
    emit(assets / "models/item/smoker.json", {"parent": "firstworks:block/smoker_off"})
    names["tile.firstworks.campfire"] = "Campfire"
    emit(recipes / "campfire.json", {"type": "minecraft:crafting_shaped", "pattern": [" S ", "SCS", "LLL"],
         "key": {"S": {"item": "minecraft:stick"}, "C": {"item": "minecraft:coal", "data": 32767},
                 "L": [{"item": "minecraft:" + log, "data": 32767} for log in ("log", "log2")]},
         "result": {"item": "firstworks:campfire"}})
    emit(assets / "blockstates/campfire.json", {"variants": {"lit=true": {"model": "firstworks:campfire"},
         "lit=false": {"model": "firstworks:campfire_off"}}})
    emit(assets / "models/item/campfire.json", {"parent": "firstworks:block/campfire"})
    def box(start, end, texture):
        return {"from": start, "to": end, "faces": {
            f: {"texture": "#" + texture} for f in ("down", "up", "north", "south", "east", "west")}}
    for lit in (True, False):
        model = {"textures": {"particle": "minecraft:blocks/log_oak", "log": "minecraft:blocks/log_oak",
                              "coal": "minecraft:blocks/" + ("magma" if lit else "coal_block")},
                 "elements": [box([2, 0, 2], [14, 4, 14], "coal"),
                              *(box([i, 0, 0], [i + 3, 4, 16], "log") for i in (1, 12)),
                              *(box([0, 4, i], [16, 7, i + 3], "log") for i in (1, 12))]}
        emit(assets / ("models/block/campfire.json" if lit else "models/block/campfire_off.json"), model)
    cooking = {"minecraft:" + name: ("minecraft:cooked_" + name, 600)
               for name in ("beef", "chicken", "mutton", "porkchop", "rabbit", "fish")}
    cooking["minecraft:potato"] = ("minecraft:baked_potato", 600)
    durations = "\n".join(f'            case "{item}": return {ticks};' for item, (_, ticks) in cooking.items())
    results = "\n".join(f'            case "{item}": return "{output}";' for item, (output, _) in cooking.items())
    write(out / "java/com/nstut/firstworks/CampfireData.java", f"""package com.nstut.firstworks;

final class CampfireData {{
    static int duration(String item) {{
        switch (item) {{
{durations}
            default: return 0;
        }}
    }}

    static String result(String item) {{
        switch (item) {{
{results}
            default: return null;
        }}
    }}
}}
""")


def generate_cooking(target, out, recipes):
    legacy = target.endswith("1.12.2")
    modern = "neoforge-26." in target
    if legacy:
        folder = out / "resources/assets/firstworks/cooking"
        index = []
        for path in sorted((RESOURCES / "data/firstworks/recipe").glob("*.json")):
            source = read(path)
            if source["type"] not in ("minecraft:smelting", "minecraft:campfire_cooking", "minecraft:smoking"):
                continue
            tag = source["ingredient"].get("tag")
            if tag == "c:doughs/wheat":
                source["ingredient"] = {"item": "firstworks:dough"}
            elif tag:
                ore = {"firstworks:lime_sources/mineral": "firstworksLimeMineral",
                       "firstworks:lime_sources/large_shell": "firstworksLargeShell",
                       "firstworks:lime_sources/small_shell": "firstworksSmallShell"}[tag]
                source["ingredient"] = {"ore": ore}
                source.pop("neoforge:conditions", None)
            index.append(path.stem)
            emit(folder / path.name, source)
        emit(folder / "index.json", index)
        return
    for path in sorted((RESOURCES / "data/firstworks/recipe").glob("*.json")):
        source = read(path)
        if source["type"] not in ("minecraft:smelting", "minecraft:smoking", "minecraft:campfire_cooking"):
            continue
        ingredient = source["ingredient"]
        if "tag" in ingredient:
            tag = ingredient["tag"]
            if tag == "c:doughs/wheat":
                item = "#" + tag
            elif tag.startswith("firstworks:lime_sources/"):
                values = read(RESOURCES / ("data/firstworks/tags/item/" + tag.split(":")[1] + ".json"))["values"]
                if target.endswith("1.16.5") and "minecraft:calcite" in values:
                    values = []
                    source["neoforge:conditions"] = [{"type": "neoforge:not",
                            "value": {"type": "neoforge:tag_empty", "tag": tag}}]
                folder = out / "resources/data/firstworks" / ("tags/item" if modern else "tags/items")
                emit(folder / (tag.split(":")[1] + ".json"), {"values": values})
                if not values and "neoforge:conditions" not in source:
                    raise ValueError("Empty lime source needs a tag condition")
                if not modern and "neoforge:conditions" in source:
                    source.pop("neoforge:conditions")
                    source["conditions"] = [{"type": "forge:not", "value": {"type": "forge:tag_empty", "tag": tag}}]
                item = "#" + tag
            else:
                raise ValueError(tag)
        else:
            item = ingredient["item"]
        result = source["result"]
        source["ingredient"] = item if modern else ({"tag": item[1:]} if item.startswith("#") else {"item": item})
        if not modern:
            result["item"] = result.pop("id")
        source.pop("category", None)
        emit(recipes / path.name, source)


def masonry_recipes(target):
    legacy = target.endswith("1.12.2")
    families = ["stone", "end_stone", "nether", "red_nether", "prismarine"]
    if not legacy:
        families.extend(["polished_blackstone", "quartz"])
    if not legacy and not target.endswith("1.16.5"):
        families.extend(["mud", "deepslate"])
    if target.endswith("1.21.1") or "26." in target:
        families.append("tuff")
    if "26." in target:
        families.append("resin")
    if target.endswith("26.2"):
        families.extend(["cinnabar", "sulfur"])
    result = {}
    for family in families:
        name = f"mortar_bound_{family}_bricks"
        if family in ("cinnabar", "sulfur", "resin"):
            template = "brick_block" if family == "resin" else "stone_bricks"
            spec = read(RESOURCES / f"data/firstworks/recipe/mortar_bound_{template}.json")
            spec["key"]["B"]["item"] = "minecraft:" + ("resin_brick" if family == "resin" else "polished_" + family)
            spec["result"]["id"] = f"minecraft:{family}_bricks"
        else:
            spec = read(RESOURCES / f"data/firstworks/recipe/{name}.json")
        if legacy:
            if family in ("nether", "red_nether"):
                spec["key"]["B"]["item"] = "minecraft:netherbrick"
            block = dict(stone="stonebrick", end_stone="end_bricks", nether="nether_brick",
                         red_nether="red_nether_brick", prismarine="prismarine")[family]
            spec["result"]["id"] = "minecraft:" + block
            if family in ("stone", "prismarine"):
                spec["result"]["data"] = int(family == "prismarine")
        result[name] = spec
    return result


def generate_progression(target, out, resources, modern):
    """Default ToolBindingRecipes routes and legacy registry replacements."""
    legacy = target.endswith("1.12.2")
    replacements = {}
    tags = "tags/item" if modern else "tags/items"
    if not legacy:
        for binding in ("primitive_bindings", "strong_bindings"):
            name = binding + ".json"
            emit(resources / "data/firstworks" / tags / name, read(RESOURCES / "data/firstworks/tags/item" / name))
        for kind, item in (("doughs", "dough"), ("flours", "flour")):
            emit(resources / "data/c" / tags / kind / "wheat.json", {"values": ["firstworks:" + item]})

    def old_key(item):
        if item == "#minecraft:planks":
            return {"item": "minecraft:planks", "data": 32767}
        if item in ("#minecraft:stone_tool_materials", "#minecraft:stone_crafting_materials"):
            return {"item": "minecraft:cobblestone"}
        if item.startswith("#firstworks:"):
            path = RESOURCES / "data/firstworks/tags/item" / (item.split(":")[1] + ".json")
            return [{"item": value} for value in read(path)["values"]]
        if item == "minecraft:cocoa_beans":
            return {"item": "minecraft:dye", "data": 3}
        if item == "#c:flours/wheat":
            return {"item": "firstworks:flour"}
        if item == "#c:doughs/wheat":
            return {"item": "firstworks:dough"}
        if item.startswith("#"):
            raise ValueError(item)
        return {"item": item}

    def shaped(name, rows, ingredients, result=None, count=1):
        if len({len(row) for row in rows}) != 1:
            raise ValueError(f"Inconsistent crafting grid width for {name}: {rows}")
        keys = {}
        for symbol, item in ingredients.items():
            if legacy:
                keys[symbol] = old_key(item)
            else:
                keys[symbol] = item if modern else ({"tag": item[1:]} if item.startswith("#") else {"item": item})
        output = {"id" if modern else "item": result or "minecraft:" + name, "count": count}
        replacements[name] = {"type": "minecraft:crafting_shaped", "pattern": rows, "key": keys, "result": output}

    tiers = [("wooden", "#minecraft:planks"), ("stone", "#minecraft:stone_tool_materials"),
                           ("iron", "minecraft:iron_ingot"), ("golden", "minecraft:gold_ingot"),
                           ("diamond", "minecraft:diamond")]
    if modern:
        tiers = [(tier, "#minecraft:" + ("gold" if tier == "golden" else tier) + "_tool_materials")
                 for tier in ("wooden", "stone", "iron", "golden", "diamond", "copper")]
    for tier, material in tiers:
        binding = "primitive" if tier in ("wooden", "stone") else "strong"
        for tool, rows in (("pickaxe", ["MMM", "BS ", " S "]), ("axe", ["MM ", "MSB", " S "]),
                           ("shovel", [" M", "BS", " S"]), ("hoe", ["MM", "BS", " S"]),
                           ("sword", [" M", " M", "BS"])):
            keys = {"M": material, "B": "#firstworks:" + binding + "_bindings", "S": "minecraft:stick"}
            if binding == "strong":
                keys["F"] = "firstworks:copper_fasteners"
                rows = ["BSF" if row.rstrip() == "BS" else row.ljust(3) for row in rows]
                if tool == "axe":
                    rows[2] = " SF"
            shaped(tier + "_" + tool, rows, keys)
    shaped("shears", [" I", "IF"], {"I": "minecraft:iron_ingot", "F": "firstworks:copper_fasteners"})
    shaped("furnace", ["###", "#F#", "###"], {"#": "#minecraft:stone_crafting_materials", "F": "firstworks:copper_fasteners"})
    shaped("leather", ["##", "##"], {"#": "minecraft:rabbit_hide"}, "firstworks:raw_hide")
    shaped("bread", ["###"], {"#": "#c:doughs/wheat"})
    shaped("cookie", ["#X#"], {"#": "#c:doughs/wheat", "X": "minecraft:cocoa_beans"}, count=8)
    shaped("cake", ["AAA", "BCB", "###"], {"A": "minecraft:milk_bucket", "B": "minecraft:sugar",
                                          "C": "#minecraft:eggs" if modern else "minecraft:egg", "#": "#c:flours/wheat"})
    remove = ["string_to_wool" if legacy else "white_wool_from_string"]
    colors = "white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black"
    remove.extend(color + "_bed" for color in colors.split())
    if not legacy:
        for metal in ("iron", "gold"):
            if target.endswith("1.16.5"):
                remove.extend([metal + "_ingot", metal + "_ingot_from_blasting"])
                continue
            ores = [metal + "_ore", "raw_" + metal, "deepslate_" + metal + "_ore"]
            if metal == "gold":
                ores.append("nether_gold_ore")
            remove.extend(f"{metal}_ingot_from_{method}_{ore}" for method in ("smelting", "blasting") for ore in ores)
    if native_copper(target):
        remove.extend(f"copper_ingot_from_{method}_{ore}" for method in ("blasting", "smelting")
                      for ore in ("raw_copper", "copper_ore", "deepslate_copper_ore"))
    if legacy:
        for name, spec in replacements.items():
            emit(resources / f"assets/firstworks/recipes/progression/{name}.json", spec)
    routes = "\n".join(f'        REPLACE.put("{name}", {json.dumps(json.dumps(recipe))});'
                       for name, recipe in replacements.items())
    disabled = ", ".join(map(json.dumps, remove))
    write(out / "java/com/nstut/firstworks/Progression.java", f"""package com.nstut.firstworks;

final class Progression {{
    static final java.util.Map<String, String> REPLACE = new java.util.HashMap<>();
    static final Masonry MASONRY = new Masonry("{target}");
    static final java.util.Set<String> REMOVE = new java.util.HashSet<>(java.util.Arrays.asList({disabled}));
    static {{
        REMOVE.addAll(MASONRY.vanilla);
{routes}
    }}
}}
""")


def generate_animals(target, out, resources, legacy, modern):
    # Registry names from the pinned per-version EntityList, EntityType and EntityTypeIds.
    absent = set()
    if not modern:
        absent.add("armadillo")
    if legacy or target.endswith("1.16.5"):
        absent.update("axolotl camel frog goat sniffer tadpole".split())
    if legacy:
        absent.update("cat cod dolphin fox hoglin panda pufferfish salmon strider trader_llama tropical_fish turtle".split())
    fields = []
    for path in sorted((RESOURCES / "data/firstworks/tags/entity_type").glob("*.json")):
        tag = read(path)
        tag["values"] = [v for v in tag["values"] if v.split(":")[1] not in absent]
        if legacy:
            ids = ", ".join(map(json.dumps, tag["values"]))
            fields.append(f"    static final java.util.List<String> {path.stem.upper()} = java.util.Arrays.asList({ids});")
        else:
            emit(resources / "data/firstworks/tags" / ("entity_type" if modern else "entity_types") / path.name, tag)
    if legacy:
        write(out / "java/com/nstut/firstworks/Animals.java", "package com.nstut.firstworks;\n\nfinal class Animals {\n"
              + "\n".join(fields) + "\n}\n")


def generate_tuyere(assets, resources, names, lang, legacy, modern):
    names[("tile." if legacy else "block.") + "firstworks.tuyere"] = lang["block.firstworks.tuyere"]
    (assets / "textures/block").mkdir(parents=True, exist_ok=True)
    for tile in ("clay", "band", "raw", "raw_band"):
        path = f"textures/block/tuyere_{tile}.png"
        shutil.copyfile(ASSETS / path, assets / path)
    state = read(ASSETS / "blockstates/tuyere.json")
    for part in state["multipart"]:
        ref = part["apply"]["model"]
        name = ref.split("/")[-1]
        model = read(ASSETS / f"models/block/{name}.json")
        if legacy:
            part["apply"]["model"] = "firstworks:" + name
        emit(assets / f"models/block/{name}.json", model)
    emit(assets / "blockstates/tuyere.json", state)
    if not legacy:
        loot = read(RESOURCES / "data/firstworks/loot_table/blocks/tuyere.json")
        emit(resources / "data/firstworks" / ("loot_table" if modern else "loot_tables") / "blocks/tuyere.json", loot)


def generate_mounds(target, assets, resources, names, lang, legacy, modern):
    names[("tile." if legacy else "block.") + "firstworks.charcoal_pile"] = lang["block.firstworks.charcoal_pile"]
    (assets / "textures/block").mkdir(parents=True, exist_ok=True)
    shutil.copyfile(ASSETS / "textures/block/charcoal_pile.png", assets / "textures/block/charcoal_pile.png")
    shutil.copytree(ASSETS / "sounds", assets / "sounds", dirs_exist_ok=True)
    shutil.copyfile(ASSETS / "sounds.json", assets / "sounds.json")
    state = read(ASSETS / "blockstates/charcoal_pile.json")
    for variant in state["variants"].values():
        name = variant["model"].split("/")[-1]
        model = read(ASSETS / f"models/block/{name}.json")
        if legacy:
            variant["model"] = "firstworks:" + name
        emit(assets / f"models/block/{name}.json", model)
    emit(assets / "blockstates/charcoal_pile.json", state)
    emit(assets / "models/item/charcoal_pile.json", read(ASSETS / "models/item/charcoal_pile.json"))
    if legacy:
        return
    if modern:
        emit(assets / "items/charcoal_pile.json", {"model": {"type": "minecraft:model", "model": "firstworks:item/charcoal_pile"}})
    data = resources / "data/firstworks"
    loot = read(RESOURCES / "data/firstworks/loot_table/blocks/charcoal_pile.json")
    loot.pop("random_sequence", None)
    emit(data / ("loot_table" if modern else "loot_tables") / "blocks/charcoal_pile.json", loot)
    for name in ("charcoal_woods", "charcoal_sealants"):
        tag = read(RESOURCES / f"data/firstworks/tags/block/{name}.json")
        if target.endswith("1.16.5"):
            tag["values"] = [v for v in tag["values"] if v not in ("minecraft:rooted_dirt", "minecraft:mud")]
        emit(data / ("tags/block" if modern else "tags/blocks") / f"{name}.json", tag)


def generate_copper(assets, resources, names, legacy):
    # Before vanilla copper, all four stages need independent inventory sprites.
    copper = Path(__file__).resolve().parents[1] / "shared/legacy/textures/item"
    for item in ("raw_copper", "copper_ingot"):
        shutil.copyfile(copper / f"{item}.png", assets / f"textures/item/{item}.png")
        names["item.firstworks." + item] = item.replace("_", " ").title()
        emit(assets / f"models/item/{item}.json", {"parent": "minecraft:item/generated",
             "textures": {"layer0": "firstworks:item/" + item}})
    names[("tile." if legacy else "block.") + "firstworks.copper_ore"] = "Copper Ore"
    emit(assets / "blockstates/copper_ore.json", {"variants": {"normal" if legacy else "": {
        "model": "firstworks:copper_ore" if legacy else "firstworks:block/copper_ore"}}})
    emit(assets / "models/item/copper_ore.json", {"parent": "firstworks:block/copper_ore"})
    textures = {"particle": "minecraft:blocks/stone" if legacy else "minecraft:block/stone",
                "copper": "minecraft:blocks/hardened_clay_stained_orange" if legacy else "minecraft:block/orange_terracotta"}
    faces = ("north", "south", "east", "west", "up", "down")
    cubes = [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {
        face: {"texture": "#particle", "cullface": face} for face in faces}}]
    for i, face in enumerate(faces):
        axis = (2, 2, 0, 0, 1, 1)[i]
        for x, y, size in ((2, 4, 2), (4, 6, 3), (9, 12, 2), (12, 9, 2), (10, 2, 3)):
            start, end = [x, y], [x + size, y + size]
            positive = face in ("south", "east", "up")
            start.insert(axis, 16 if positive else -0.02)
            end.insert(axis, 16.02 if positive else 0)
            cubes.append({"from": start, "to": end, "faces": {face: {"texture": "#copper", "cullface": face}}})
    emit(assets / "models/block/copper_ore.json", {"textures": textures, "elements": cubes})
    if legacy:
        return
    for path, value in (("blocks/ores", "copper_ore"), ("items/ores", "copper_ore"), ("items/ingots", "copper_ingot")):
        emit(resources / f"data/forge/tags/{path}/copper.json", {"values": [{"id": "firstworks:" + value, "required": False}]})
    silk = {"condition": "minecraft:match_tool", "predicate": {"enchantments": [
        {"enchantment": "minecraft:silk_touch", "levels": {"min": 1}}]}}
    raw = {"type": "minecraft:dynamic", "name": "firstworks:raw_copper", "functions": [
        {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 2, "max": 5}},
        {"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"},
        {"function": "minecraft:explosion_decay"}]}
    ore = {"type": "minecraft:dynamic", "name": "firstworks:copper_ore", "conditions": [silk]}
    emit(resources / "data/firstworks/loot_tables/blocks/copper_ore.json", {"type": "minecraft:block", "pools": [
        {"rolls": 1, "entries": [{"type": "minecraft:alternatives", "children": [ore, raw]}]}]})


def generate_heat(target, out):
    package = Path("com/nstut/firstworks")
    for source in ("ResinCycle.java", "ResinDisplay.java", "Handwork.java", "ToolTypes.java", "WorkHud.java", "RecipeSymbol.java", "FoundryDisplay.java", "Airflow.java", "Foundry.java", "Masonry.java"):
        common = package / source
        write(out / "java" / common, (RESOURCES.parent / "java" / common).read_text(encoding="utf8"))
    bank = package / "SoundBank.java"
    sounds = (RESOURCES.parent / "java" / bank).read_text(encoding="utf8")
    if target in ("firstworks-forge-1.12.2", "firstworks-forge-1.16.5"):
        sounds = sounds.replace("minecraft.sounds.SoundEvent", "minecraft.util.SoundEvent")
        sounds = sounds.replace("minecraft.world.level.block.SoundType", "minecraft.block.SoundType")
    write(out / "java" / bank, sounds)
    model = package / "content/workshop/ThermalModel.java"
    write(out / "java" / model, (RESOURCES.parent / "java" / model).read_text(encoding="utf8"))
    recipes = RESOURCES / "data/firstworks/recipe"
    # Only the shared standalone test inventory uses the old combined furnace defaults.
    cast = {"input_count": 3, "work": 240, "required_temperature": 1085}
    ingot = read(recipes / "anvil_work_copper.json")
    plate = read(recipes / "copper_plate.json")
    parts = read(recipes / "copper_fasteners.json")
    if (ingot["ingredient"] != {"item": "firstworks:annealed_copper_billet"}
            or ingot["result"] != {"id": "minecraft:copper_ingot"} or plate["ingredient"] != {"item": "minecraft:copper_ingot"}
            or plate["result"] != {"id": "firstworks:copper_plate"} or parts["ingredient"] != {"item": "minecraft:copper_ingot"}
            or parts["result"]["id"] != "firstworks:copper_fasteners"
            or any(r["forge"]["minimum_temperature"] != 500 or r["forge"]["heat_ticks"] != 3600
                   or r.get("input_count", 1) != 1 for r in (ingot, plate, parts))):
        raise ValueError("Check the default copper processing rules")
    def sequence(recipe):
        return ", ".join(map(json.dumps, recipe["forge"]["actions"]))
    write(out / "java" / package / "HeatData.java", f"""package com.nstut.firstworks;

final class HeatData {{
    static final boolean NATIVE_COPPER = {str(native_copper(target)).lower()};
    static final String RAW = NATIVE_COPPER ? "minecraft:raw_copper" : CopperSupply.active.raw;
    static final String INGOT = NATIVE_COPPER ? "minecraft:copper_ingot" : CopperSupply.active.ingot;
    static final int BATCH = {cast["input_count"]};
    static final int WORK = {cast["work"]};
    static final int MINIMUM = {cast["required_temperature"]};
    static final int FASTENERS = {parts["result"]["count"]};
    static final String[] INGOT_ACTIONS = {{{sequence(ingot)}}};
    static final String[] PLATE_ACTIONS = {{{sequence(plate)}}};
    static final String[] FASTENER_ACTIONS = {{{sequence(parts)}}};
}}
""")


def generate(target, out):
    generate_heat(target, out)
    legacy = target == "firstworks-forge-1.12.2"
    modern = target.startswith("firstworks-neoforge-26.")
    resources = out / "resources"
    assets = resources / "assets/firstworks"
    lang = read(ASSETS / "lang/en_us.json")
    names = {key: lang[key] for key in ("itemGroup.firstworks", "item.firstworks.tree_bark_named",
                                       "block.firstworks.tannin_solution")}
    if legacy:
        dyes = "white orange magenta light_blue yellow lime pink gray light_gray cyan purple blue brown green red black"
        for index, dye in enumerate(dyes.split()):
            names[f"color.firstworks.{index}"] = dye.replace("_", " ").title()
    if not legacy:
        tool_tags(resources, target, modern)
        for name in ("barrels", "looms"):
            tag = read(RESOURCES / f"data/firstworks/tags/block/{name}.json")
            emit(resources / "data/firstworks" / ("tags/block" if modern else "tags/blocks") / f"{name}.json", tag)
        # Preserve reference item tags including the pack extension points for workshop tools.
        for path in sorted((RESOURCES / "data/firstworks/tags/item").glob("*.json")):
            tag = read(path)
            if not native_copper(target):
                tag["values"] = [{"id": "firstworks:copper_ingot", "required": False} if item == "minecraft:copper_ingot" else item
                                 for item in tag["values"]]
            emit(resources / "data/firstworks" / ("tags/item" if modern else "tags/items") / path.name, tag)
    index = []
    recipes = resources / "data/firstworks" / ("recipe" if modern else "recipes")
    for path in sorted((RESOURCES / "data/firstworks/recipe").glob("*.json")):
        spec = read(path)
        if spec["type"] in ("firstworks:barrel_processing", "firstworks:mortar_grinding",
                            "firstworks:brick_molding", "firstworks:quern_grinding", "firstworks:spinning",
                            "firstworks:workshop_processing", "firstworks:loom_weaving"):
            if legacy or target.endswith("1.16.5"):
                if path.stem == "wash_iron":
                    spec["ingredient"] = {"item": "minecraft:iron_ore"}
                for entry in (spec["ingredient"], spec.get("result", {})):
                    for field in ("id", "item"):
                        if entry.get(field) in ("minecraft:raw_copper", "minecraft:copper_ingot"):
                            entry[field] = entry[field].replace("minecraft:", "firstworks:")
            if legacy:
                emit(assets / "processing" / path.name, spec)
                index.append(path.stem)
                continue
            emit(recipes / path.name, spec)
            if spec["ingredient"] == {"tag": "c:strings"}:
                tags = resources / "data/c" / ("tags/item" if modern else "tags/items")
                strings = ["minecraft:string", "firstworks:twine"]
                if not modern:
                    strings.append("#forge:string")
                emit(tags / "strings.json", {"replace": False, "values": strings})
                continue
            if "tag" in spec["ingredient"]:
                name = spec["ingredient"]["tag"].split(":")[1] + ".json"
                tags = resources / "data/firstworks" / ("tags/item" if modern else "tags/items")
                emit(tags / name, read(RESOURCES / "data/firstworks/tags/item" / name))
    if legacy:
        emit(assets / "processing/index.json", index)
    generate_progression(target, out, resources, modern)
    gear = () if modern else COPPER_GEAR
    if gear:
        for layer in ("layer_1", "layer_2", "boots"):
            path = f"textures/models/armor/copper_{layer}.png"
            (assets / path).parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(ASSETS / path, assets / path)
    tool_ids = ", ".join(map(json.dumps, (*TOOLS, *BUCKETS, *gear)))
    extra = () if native_copper(target) else ("raw_copper", "copper_ingot")
    ids = ",\n        ".join(map(json.dumps, (*MATERIALS, *CERAMICS, *extra, *board_ids(target))))
    write(out / "java/com/nstut/firstworks/Materials.java", f"""package com.nstut.firstworks;

final class Materials {{
    static final String[] WOODS = {{{", ".join(map(json.dumps, native_woods(target)))}}};
    static final String[] MODEL_IDS = {{
        {ids}, {tool_ids}
    }};
    static final String[] IDS = {{
        {ids}
    }};
}}
""")
    (assets / "textures/item").mkdir(parents=True, exist_ok=True)
    for item in [*MATERIALS, *CERAMICS, *BUCKETS, *TOOLS, *gear, "copper_knife", "hand_spindle"]:
        key = f"item.firstworks.{item}"
        names[key] = lang[key]
        model = f"models/item/{item}.json"
        if item in ("hand_spindle", "copper_spindle", "copper_hammer", "copper_shears", "copper_tongs"):
            data = read(ASSETS / model)
            if modern:
                data.pop("overrides", None)
        elif item in CERAMICS:
            data = read(ASSETS / model)
        elif item == "tree_bark":
            for layer in ("mask", "shade"):
                name = f"textures/item/tree_bark_{layer}.png"
                shutil.copyfile(ASSETS / name, assets / name)
            data = bark_mesh(assets)
        elif item.startswith("molten_") and item in BUCKETS:
            # Match the vanilla opening on ports without the NeoForge fluid model.
            overlay = item + "_fill"
            texture = f"textures/item/{overlay}.png"
            # The pre-1.14 bucket rim sits a pixel lower and tapers more sharply.
            source = "shared/legacy" if legacy else "shared/ports"
            shutil.copyfile(Path(__file__).resolve().parents[1] / source / texture, assets / texture)
            metal = item.removesuffix("_bucket")
            shutil.copyfile(ASSETS / f"textures/block/{metal}.png.mcmeta", assets / (texture + ".mcmeta"))
            data = {"parent": "minecraft:item/generated", "textures": {
                "layer0": "minecraft:items/bucket_empty" if legacy else "minecraft:item/bucket",
                "layer1": "firstworks:item/" + overlay}}
        elif item in ("water_clay_bucket", "tannin_clay_bucket", "tannin_solution_bucket"):
            mask = "textures/item/clay_bucket_fluid_mask.png"
            shutil.copyfile(ASSETS / mask, assets / mask)
            base = "firstworks:item/clay_bucket"
            if item == "tannin_solution_bucket":
                base = "minecraft:items/bucket_empty" if legacy else "minecraft:item/bucket"
            data = {"parent": "minecraft:item/generated", "textures": {
                "layer0": base, "layer1": "firstworks:item/clay_bucket_fluid_mask"}}
        else:
            sprite = "primitive_tongs_wood" if item == "primitive_tongs" else item
            texture = f"textures/item/{sprite}.png"
            shutil.copyfile(ASSETS / texture, assets / texture)
            data = read(ASSETS / model)
            if modern and item == "primitive_tongs":
                # Modern item model faces must use a single atlas with the wool binding.
                wood = assets / "textures/block/primitive_tongs_wood.png"
                wood.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(ASSETS / texture, wood)
                data["textures"]["wood"] = "firstworks:block/primitive_tongs_wood"
            if legacy and item == "primitive_tongs":
                data["textures"]["binding"] = "minecraft:blocks/wool_colored_brown"
                data["textures"]["particle"] = data["textures"]["wood"]
        emit(assets / model, data)
        if modern:
            client_model = {"type": "minecraft:model", "model": f"firstworks:item/{item}"}
            if item in ("hand_spindle", "copper_spindle"):
                client_model = use_cycle(item)
            elif item == "tree_bark":
                client_model["tints"] = [{"type": "firstworks:bark", "pixel": i} for i in range(256)]
            elif item in ("raw_fleece", "clean_wool"):
                client_model["tints"] = [{"type": "firstworks:fleece"}]
            elif item in ("water_clay_bucket", "tannin_clay_bucket", "tannin_solution_bucket"):
                color = 0x3F76E4 if item == "water_clay_bucket" else 0x6B3F22
                client_model["tints"] = [{"type": "minecraft:constant", "value": rgb}
                                         for rgb in (0xFFFFFF, color)]
            emit(assets / f"items/{item}.json", {"model": client_model})

    names.update({k: v for k, v in lang.items() if k.endswith("compressed_air")})
    if not legacy:
        emit(resources / "data/firstworks/tags" / ("fluid" if modern else "fluids") / "compressed_air.json",
             read(RESOURCES / "data/firstworks/tags/fluid/compressed_air.json"))
    names["fluid.firstworks.tannin_solution"] = lang["fluid.firstworks.tannin_solution"]
    if legacy:
        names["tile.firstworks.tannin_solution"] = lang["block.firstworks.tannin_solution"]
        emit(assets / "blockstates/tannin_solution.json", {
            "forge_marker": 1, "defaults": {"model": "forge:fluid", "custom": {"fluid": "tannin_solution"}},
            "variants": {"normal": [{}]}})
    else:
        emit(assets / "blockstates/tannin_solution.json",
             {"variants": {"": {"model": "minecraft:block/water"}}})
    recipes = assets / "recipes" if legacy else resources / "data/firstworks" / (
        "recipe" if modern else "recipes")
    special = {"dough_from_water_bottle": {"type": "firstworks:bottled_water_dough"}}
    for name in ("wool_block", "fleece_dyeing", "textile_bed", "scraped_hide"):
        special[name] = read(RESOURCES / f"data/firstworks/recipe/{name}.json")
    for name, spec in special.items():
        emit(recipes / f"{name}.json", spec)
    if legacy:
        emit(recipes / "_factories.json", {"ingredients": {
            "copper_ingot": "com.nstut.firstworks.Firstworks$CopperIngredient"
        }, "recipes": {
            spec["type"].split(":")[1]: "com.nstut.firstworks.WorkshopRecipe$Factory"
            for spec in special.values()}})
        for index, wood in enumerate(native_woods(target)):
            block = f"stripped_{wood}_log"
            names[f"tile.firstworks.{block}"] = "Stripped " + wood.replace("_", " ").title() + " Log"
            emit(assets / f"blockstates/{block}.json", {"variants": {
                "axis=y": {"model": f"firstworks:{block}"},
                "axis=x": {"model": f"firstworks:{block}", "x": 90, "y": 90},
                "axis=z": {"model": f"firstworks:{block}", "x": 90}}})
            emit(assets / f"models/block/{block}.json", {"parent": "minecraft:block/cube_column",
                 "textures": {"end": f"minecraft:blocks/log_{wood}_top", "side": f"minecraft:blocks/planks_{wood}"}})
            emit(assets / f"models/item/{block}.json", {"parent": f"firstworks:block/{block}"})
            emit(recipes / f"{block}_to_planks.json", {"type": "minecraft:crafting_shapeless",
                 "ingredients": [{"item": f"firstworks:{block}"}],
                 "result": {"item": "minecraft:planks", "data": index, "count": 4}})
    if not native_copper(target):
        generate_copper(assets, resources, names, legacy)
    generate_animals(target, out, resources, legacy, modern)
    generate_tuyere(assets, resources, names, lang, legacy, modern)
    for metal in ("iron", "gold", "copper"):
        key = "fluid.firstworks.molten_" + metal
        names[key] = lang[key]
    (assets / "textures/gui").mkdir(parents=True, exist_ok=True)
    for tab in ("air_compression", "air_heating"):
        shutil.copyfile(ASSETS / f"textures/gui/{tab}.png", assets / f"textures/gui/{tab}.png")
    for tile in ("work_copper", "compressed_air", "molten_copper", "molten_iron", "molten_gold", "smelter_brick", "refractory_face"):
        path = f"textures/block/{tile}.png"
        shutil.copyfile(ASSETS / path, assets / path)
        if tile.startswith("molten_") or tile == "compressed_air":
            shutil.copyfile(ASSETS / (path + ".mcmeta"), assets / (path + ".mcmeta"))
    for model in (ASSETS / "models/block").glob("foundry_*.json"):
        emit(assets / "models/block" / model.name, read(model))
    for part in ("crucible", "casting_mold", "casting_channel", "pouring_spout"):
        names[("tile." if legacy else "block.") + "firstworks." + part] = lang["block.firstworks." + part]
        state = read(ASSETS / f"blockstates/{part}.json")
        if legacy:
            for entry in state["multipart"]:
                entry["apply"]["model"] = entry["apply"]["model"].replace(":block/", ":")
        else:
            loot = read(RESOURCES / f"data/firstworks/loot_table/blocks/{part}.json")
            emit(resources / "data/firstworks" / ("loot_table" if modern else "loot_tables") / f"blocks/{part}.json", loot)
        emit(assets / f"blockstates/{part}.json", state)
    generate_mounds(target, assets, resources, names, lang, legacy, modern)
    generate_boards(target, assets, recipes, names)
    generate_barrels(target, out, names, lang, recipes)
    if legacy:
        generate_campfire(out, assets, recipes, names)
    generate_cooking(target, out, recipes)
    generate_stations(target, out, names, lang)
    generate_looms(target, out, names, lang, recipes)
    generate_simple_blocks(target, out, names, lang)
    names.update({k: v for k, v in lang.items() if k.startswith(("subtitles.firstworks.", "heat.firstworks.", "tooltip.firstworks.", "message.firstworks.", "hint.firstworks.", "hud.firstworks.", "action.firstworks.")) or k == "jade.firstworks.workshop.empty"})
    for key, text in lang.items():
        if key.startswith("jei.firstworks."):
            # Legacy JEI reads escaped line breaks in single-line .lang entries.
            names[key] = text.replace("\n", "\\n") if legacy else text
    # Wheel placement is also a JEI hover hint on legacy clients without Jade.
    names["jade.firstworks.workshop.batch"] = lang["jade.firstworks.workshop.batch"]
    names["jade.firstworks.workshop.progress"] = lang["jade.firstworks.workshop.progress"]
    if legacy:
        write(assets / "lang/en_us.lang", "".join(f"{k}{'' if k.startswith(('fluid.', 'container.', 'itemGroup.', 'item.firstworks.tree_bark_named', 'color.firstworks.', 'tooltip.', 'message.', 'heat.', 'jade.', 'jei.', 'hint.', 'hud.', 'action.', 'subtitles.')) else '.name'}={v}\n" for k, v in names.items()))
    else:
        names.update({k: v for k, v in lang.items() if k.startswith(("jade.firstworks.", "config.jade.plugin_firstworks."))})
        names["config.jade.plugin_firstworks.station_progress"] = "Station progress"
        names["config.jade.plugin_firstworks.charcoal_mound"] = "Charcoal mound"
        names["config.jade.plugin_firstworks.station_data"] = "Station data"
        if target.endswith("1.16.5"):
            names.update({k.replace("config.jade.", "config.waila."): v
                          for k, v in names.items() if k.startswith("config.jade.")})
        emit(assets / "lang/en_us.json", names)

    masonry = masonry_recipes(target)
    for name in (*RECIPES, *EXTRA_CRAFTS, *gear, *masonry, "copper_knife"):
        source = masonry.get(name) or read(RESOURCES / f"data/firstworks/recipe/{name}.json")
        shaped = source["type"] == "minecraft:crafting_shaped"
        if not shaped and source["type"] != "minecraft:crafting_shapeless":
            raise ValueError(name)
        tag, variants = {
            "dough_from_water_bucket": ("c:flours/wheat", ("firstworks:flour",)),
            "dough_from_clay_water": ("c:flours/wheat", ("firstworks:flour",)),
            **{tool: ("firstworks:primitive_bindings", ("firstworks:rope", "firstworks:crude_cordage"))
               for tool in ("standing_torch", "hand_spindle", "fire_starter", *TIERED)},
        }.get(name, (None, (None,)))
        for index, replacement in enumerate(variants if legacy else (None,)):
            def ingredient(entry):
                key = entry.get("tag")
                if key and key == tag and not legacy:
                    return "#" + key if modern else entry
                if key == "c:strings":
                    if legacy:
                        return {"type": "forge:ore_dict", "ore": "string"}
                    return "#c:strings" if modern else entry
                if key in ("c:stones", "c:cobblestones"):
                    if modern:
                        return "#" + key
                    if not legacy:
                        return {"tag": "forge:" + ("stone" if key == "c:stones" else "cobblestone")}
                    return {"item": "minecraft:stone", "data": 0} if key == "c:stones" else {"item": "minecraft:cobblestone"}
                if key in ("minecraft:planks", "minecraft:wooden_slabs", "minecraft:logs",
                           "minecraft:stone_crafting_materials"):
                    if legacy:
                        if key == "minecraft:logs":
                            return [{"item": "minecraft:" + log, "data": 32767} for log in ("log", "log2")]
                        if key == "minecraft:stone_crafting_materials":
                            return {"item": "minecraft:cobblestone"}
                        return {"item": "minecraft:" + ("planks" if key == "minecraft:planks" else "wooden_slab"),
                                "data": 32767}
                    return "#" + key if modern else entry
                item = replacement if entry == {"tag": tag} else entry["item"]
                if legacy and name in DYED_PLASTER and item.endswith("_dye"):
                    return {"item": "minecraft:dye", "data": 14 - PLASTER_COLORS.index(item[10:-4])}
                if legacy and item == "minecraft:charcoal":
                    return {"item": "minecraft:coal", "data": 1}
                if item == "minecraft:copper_ingot" and not native_copper(target):
                    return {"type": "firstworks:copper_ingot"}
                if not item:
                    raise ValueError(f"Unsupported tag in {name}")
                if legacy and item in ("minecraft:stone", "minecraft:sand"):
                    return {"item": item, "data": 0}
                return item if modern else {"item": item}

            result = source["result"].copy()
            if legacy and result["id"] == "minecraft:bricks":
                result["id"] = "minecraft:brick_block"
            if legacy and result["id"] == "minecraft:red_dye":
                result.update(id="minecraft:dye", data=1)
            if not modern:
                result["item"] = result.pop("id")
            recipe = {"type": source["type"], "result": result}
            if shaped:
                recipe["pattern"] = source["pattern"]
                recipe["key"] = {key: ingredient(value) for key, value in source["key"].items()}
            else:
                recipe["ingredients"] = list(map(ingredient, source["ingredients"]))
            suffix = "_from_" + replacement.split(":")[1] if index else ""
            emit(recipes / f"{name}{suffix}.json", recipe)

    if legacy:
        # The 1.12 variant loader prepends block/ to model paths itself.
        for path in (assets / "blockstates").glob("*.json"):
            write(path, path.read_text(encoding="utf8").replace('"firstworks:block/', '"firstworks:'))
        for path in (assets / "models").rglob("*.json"):
            model = path.read_text(encoding="utf8")
            if "minecraft:blocks/" in model and "dark_oak" in model:
                write(path, model.replace("minecraft:blocks/log_dark_oak", "minecraft:blocks/log_big_oak")
                      .replace("minecraft:blocks/planks_dark_oak", "minecraft:blocks/planks_big_oak"))

    guide.generate(target, RESOURCES, assets, resources, recipes, legacy, modern)


if __name__ == "__main__":
    generate(sys.argv[1], Path(sys.argv[2]))
