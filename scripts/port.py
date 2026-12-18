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
TOOLS = ("fire_starter", "bone_knife", "flint_knife", "primitive_tongs")
RECIPES = (*TOOLS, "crude_cordage", "hafting_compound", "refractory_clay", "rope", "hand_spindle")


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
    tool_ids = ", ".join(map(json.dumps, TOOLS))
    ids = ",\n        ".join(map(json.dumps, MATERIALS))
    write(out / "java/com/nstut/firstworks/Materials.java", f"""package com.nstut.firstworks;

final class Materials {{
    static final int SPIN_TICKS = {spin["duration"]};
    static final int FIBRE_COUNT = {spin["input_count"]};
    static final int TWINE_COUNT = {spin["result"]["count"]};
    static final String[] MODEL_IDS = {{
        {ids}, {tool_ids}
    }};
    static final String[] IDS = {{
        {ids}
    }};
}}
""")
    (assets / "textures/item").mkdir(parents=True, exist_ok=True)
    for item in [*MATERIALS, *TOOLS, "hand_spindle"]:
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
            sprite = "primitive_tongs_wood" if item == "primitive_tongs" else item
            texture = f"textures/item/{sprite}.png"
            shutil.copyfile(ASSETS / texture, assets / texture)
            data = read(ASSETS / model)
            if legacy and item == "primitive_tongs":
                data["textures"]["binding"] = "minecraft:blocks/wool_colored_brown"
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
        shaped = source["type"] == "minecraft:crafting_shaped"
        if not shaped and source["type"] != "minecraft:crafting_shapeless":
            raise ValueError(name)
        tag, variants = {
            "rope": ("c:strings", ("minecraft:string", "firstworks:twine")),
            **{tool: ("firstworks:primitive_bindings", ("firstworks:rope", "firstworks:crude_cordage"))
               for tool in ("hand_spindle", "fire_starter", "bone_knife", "flint_knife")},
        }.get(name, (None, (None,)))
        for index, replacement in enumerate(variants):
            def ingredient(entry):
                item = replacement if entry == {"tag": tag} else entry["item"]
                if not item:
                    raise ValueError(f"Unsupported tag in {name}")
                return item if modern else {"item": item}

            result = source["result"].copy()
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


if __name__ == "__main__":
    generate(sys.argv[1], Path(sys.argv[2]))
