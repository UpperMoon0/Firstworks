"""Project the portable materials and crafting recipes into a target build."""
import json
import shutil
import sys
from pathlib import Path

RESOURCES = Path(__file__).resolve().parents[1] / "src/main/resources"
ASSETS = RESOURCES / "assets/firstworks"
MATERIALS = """
raw_hide soaked_hide scraped_hide tannin_soaked_hide plant_fibre crude_cordage
unfired_clay_bucket unfired_clay_brick mortar retted_fibre twine rope cloth
copper_fasteners charcoal_powder raw_ochre ground_ochre flour dough resin
hafting_compound grog refractory_clay unfired_refractory_brick refractory_brick
heavy_leather cast_copper_billet annealed_copper_billet crushed_eggshells lime plaster
""".split()
RECIPES = ("crude_cordage", "hafting_compound", "refractory_clay", "rope", "hand_spindle")


def read(path):
    return json.loads(path.read_text(encoding="utf8"))


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf8")


def emit(path, obj):
    write(path, json.dumps(obj, ensure_ascii=False, indent=2) + "\n")


def generate(target, out):
    legacy = target == "firstworks-forge-1.12.2"
    modern = target.startswith("firstworks-neoforge-26.")
    resources = out / "resources"
    assets = resources / "assets/firstworks"
    lang = read(ASSETS / "lang/en_us.json")
    names = {}
    spin = read(RESOURCES / "data/firstworks/recipe/spin_twine.json")
    if spin["ingredient"] != {"item": "firstworks:retted_fibre"} or spin["result"]["id"] != "firstworks:twine":
        raise ValueError("Update the hand spindle adapter for this spinning recipe")
    ids = ",\n        ".join(map(json.dumps, MATERIALS))
    write(out / "java/com/nstut/firstworks/Materials.java", f"""package com.nstut.firstworks;

final class Materials {{
    static final int SPIN_TICKS = {spin["duration"]};
    static final int FIBRE_COUNT = {spin["input_count"]};
    static final int TWINE_COUNT = {spin["result"]["count"]};
    static final String[] IDS = {{
        {ids}
    }};
}}
""")
    (assets / "textures/item").mkdir(parents=True, exist_ok=True)
    for item in [*MATERIALS, "hand_spindle"]:
        key = f"item.firstworks.{item}"
        names[key] = lang[key]
        model = f"models/item/{item}.json"
        if item == "hand_spindle":
            data = read(ASSETS / "models/item/hand_spindle_base.json")
            if legacy:
                data["textures"] = {
                    "wood": "minecraft:blocks/log_oak", "stone": "minecraft:blocks/cobblestone",
                    "thread": "minecraft:blocks/wool_colored_white", "particle": "minecraft:blocks/log_oak"
                }
        else:
            texture = f"textures/item/{item}.png"
            shutil.copyfile(ASSETS / texture, assets / texture)
            data = read(ASSETS / model)
        emit(assets / model, data)
        if modern:
            emit(assets / f"items/{item}.json", {
                "model": {"type": "minecraft:model", "model": f"firstworks:item/{item}"}
            })

    if legacy:
        write(assets / "lang/en_us.lang", "".join(f"{k}.name={v}\n" for k, v in names.items()))
    else:
        emit(assets / "lang/en_us.json", names)

    recipes = assets / "recipes" if legacy else resources / "data/firstworks" / (
        "recipe" if modern else "recipes")
    for name in RECIPES:
        source = read(RESOURCES / f"data/firstworks/recipe/{name}.json")
        if source["type"] != "minecraft:crafting_shapeless":
            raise ValueError(name)
        # Expand the two supported tags to fixed alternatives on the ports.
        tag, variants = {
            "rope": ("c:strings", ("minecraft:string", "firstworks:twine")),
            "hand_spindle": ("firstworks:primitive_bindings", ("firstworks:rope", "firstworks:crude_cordage")),
        }.get(name, (None, (None,)))
        for index, replacement in enumerate(variants):
            inputs = [replacement if entry == {"tag": tag} else entry["item"]
                      for entry in source["ingredients"]]
            if None in inputs:
                raise ValueError(f"Unsupported tag in {name}")
            result = source["result"].copy()
            if not modern:
                inputs = [{"item": item} for item in inputs]
                result["item"] = result.pop("id")
            suffix = "_from_" + replacement.split(":")[1] if index else ""
            emit(recipes / f"{name}{suffix}.json", {
                "type": source["type"], "ingredients": inputs, "result": result
            })


if __name__ == "__main__":
    generate(sys.argv[1], Path(sys.argv[2]))
