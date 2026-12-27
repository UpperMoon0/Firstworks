"""Package the field guide for the book loader available on each target."""
import json
import re
import textwrap
from pathlib import Path

BOOK = Path("patchouli_books/field_guide")
ID = "firstworks:field_guide"


def read(path):
    return json.loads(path.read_text(encoding="utf8"))


def emit(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf8")


NAMES = read(Path(__file__).resolve().parents[1] / "src/main/resources/assets/firstworks/lang/en_us.json")


def title(item):
    if isinstance(item, dict):
        item = item.get("id") or item.get("item") or item["tag"]
    name = item.split(":")[-1]
    if item.startswith("firstworks:"):
        for prefix in ("item", "block"):
            label = NAMES.get(f"{prefix}.firstworks.{name}")
            if label:
                return label
    if name == "tuyere" or name.endswith("_tuyere"):
        name = name[:-len("tuyere")] + "air_pipe"
    return name.replace("_", " ").title()


def describe(recipe, *, show_duration=True):
    result = recipe["result"]
    rows = [f"{result.get('count', 1)} {title(result)}"]
    if "pattern" in recipe:
        rows.extend(" ".join(line.replace(" ", "-")) for line in recipe["pattern"])
        rows.extend(symbol + " = " + title(item) for symbol, item in recipe["key"].items())
    elif "ingredients" in recipe:
        rows.extend(title(item) for item in recipe["ingredients"])
    elif "ingredient" in recipe:
        rows.append(title(recipe["ingredient"]))
        if show_duration:
            rows.append(f"{recipe['cookingtime']} ticks")
    return "\n".join(rows)


def link(text, page):
    return {"text": text, "color": "dark_blue", "underlined": True,
            "click_event": {"action": "change_page", "page": page}}


def native_book(entries, recipes):
    # 26.2 BookViewScreen reserves 114 pixels by 128 pixels for each page.
    # Leave room for the return link and for the font's wider characters.
    pages = []
    index = []
    for entry in entries:
        contents_page = len(index) // 4 + 1
        index.append((entry["name"], len(pages)))
        for page in entry["pages"]:
            if "images" in page:
                continue
            text = page.get("text", "").replace("$(br2)", "\n\n")
            if page.get("title") == "Using This Guide":
                text = ("Use visible station parts to work or collect items. Sneak to retrieve unfinished material. "
                        "This book describes bundled recipes. Check JEI and server settings for pack changes.")
            heading = page.get("title", entry["name"])
            if "recipe" in page:
                name = page["recipe"].split(":")[-1]
                spec = read(recipes / (name + ".json"))
                if name == "field_guide":
                    spec["result"] = {"id": ID}
                heading = title(page["recipe"])
                if name == "dough_from_water_bottle":
                    text = "Combine wheat flour and a water bottle to make dough."
                else:
                    text = describe(spec) if "result" in spec else "See the workshop instructions for this recipe."
            lines = []
            for line in (heading + "\n\n" + text).splitlines():
                lines.extend(textwrap.wrap(line, width=17) or [""])
            while lines:
                # Leave two lines for navigation and keep short tails with their context.
                size = len(lines) if len(lines) <= 12 else min(12, len(lines) - 3)
                pages.append({"text": "\n".join(lines[:size]) + "\n\n",
                              "extra": [link("Contents", contents_page)]})
                lines = lines[size:]
    # Four entries per contents page leave room for long titles.
    contents = []
    count = (len(index) + 3) // 4
    for pos in range(0, len(index), 4):
        extra = [link(name + "\n", offset + count + 1) for name, offset in index[pos:pos + 4]]
        contents.append({"text": "Firstworks\n\n", "extra": extra})
    return {"title": "Firstworks Field Guide", "author": "Firstworks", "resolved": True, "pages": contents + pages}


def guideme(assets, original, entries, source_assets):
    emit(assets / "guideme_guides/field_guide.json",
         {"item_settings": {"display_name": {"text": "Firstworks Field Guide"}}})
    root = assets / "guides/firstworks/field_guide"
    root.mkdir(parents=True, exist_ok=True)
    index = ["# Firstworks Field Guide", "Choose a topic to see instructions and recipes."]
    for file in sorted((original / "categories").glob("*.json"), key=lambda f: read(f)["sortnum"]):
        category = read(file)
        index.append("## " + category["name"])
        links = []
        for name, entry in entries:
            if entry["category"] != "firstworks:" + file.stem:
                continue
            heading = entry["name"]
            links.append(f"- [{heading}]({name}.md)")
            body = ["# " + heading, "[Contents](index.md)"]
            for page in entry["pages"]:
                if "title" in page:
                    body.append("## " + page["title"])
                if "text" in page:
                    body.append(page["text"].replace("$(br2)", "\n\n"))
                for image in page.get("images", []):
                    texture = source_assets / image.split(":")[1]
                    (root / texture.name).write_bytes(texture.read_bytes())
                    body.append(f'![{heading}]({texture.name})')
                if page.get("recipe") == "firstworks:dough_from_water_bottle":
                    # This special crafting serializer has no static recipe display.
                    body.append("Combine wheat flour and a water bottle to make dough.")
                elif "recipe" in page:
                    body.append(f'<Recipe id="{page["recipe"]}" />')
            body.append("[Contents](index.md)")
            (root / (name + ".md")).write_text("\n\n".join(body), encoding="utf8")
        index.append("\n".join(links))
    (root / "index.md").write_text("\n\n".join(index), encoding="utf8")


def fallback(recipe, modern, book):
    key = "neoforge:conditions" if modern else "conditions"
    loaded, = recipe[key]
    missing = {"type": ("neoforge:" if modern else "forge:") + "not", "value": loaded}
    if modern:
        result = {"id": "minecraft:written_book", "components": {"minecraft:written_book_content": book}}
    else:
        result = {"item": "minecraft:written_book", "nbt": {
            **book, "pages": [json.dumps(page, ensure_ascii=False) for page in book["pages"]]}}
    return {**recipe, key: [missing], "result": result}


def port_text(page, old, native, legacy, modern):
    heading = page.get("title")
    if heading == "In-World Guidance":
        loader = "GuideME adds illustrated pages and live recipes." if native else "Install optional Patchouli for illustrations and live recipes."
        hud = " Use the work HUD for controls and progress."
        if not legacy:
            hud += " Optional Jade shows station requirements, heat and air reserves."
        return loader + " Craft it with a Book and Plant Fibre." + hud
    if modern and heading == "Tool Families":
        return ("Use Crude Cordage or Rope for bone and flint tools. Use Hafting Compound for hammers "
                "and the Copper Knife. Copper, iron, gold and diamond tools and swords need a fastener "
                "plus Rope or Hafting Compound. Use a fastener for the Copper Hammer, Spindle, Tongs and Shears.")
    if heading == "Server Config":
        return ("Edit config/firstworks.properties on both client and server. "
                "Use matching gameplay settings and restart both sides after changes.")
    if heading == "Client Config":
        return ("In config/firstworks.properties, enable loomInputAssistance for automatic shuttle movement. "
                "Set heatTemperatureUnit to CELSIUS, FAHRENHEIT or KELVIN to change the display.")
    text = page["text"].replace("synchronized server settings", "config/firstworks.properties")
    if modern:
        text = text.replace(" Keep plates for armor.", "")
    if legacy:
        text = text.replace("Crafting and smelting pages resolve live recipes.",
                            "Crafting pages resolve live recipes. Furnace instructions describe bundled defaults.")
        # Forge registers furnace recipes without a per-recipe duration. Campfires retain theirs.
        text = re.sub(r"furnace (?:for (?!200 ticks)\d+ ticks|\(\d+ s\))", "furnace", text)
        text = text.replace(" Jade lists input and output fluid names and mB separately.", "")
        text = text.replace("Jade shows current/max temperature; ", "")
        text = text.replace("Check Jade at the anvil", "Check JEI for the forging recipe")
        text = text.replace("item tooltips, Jade, and JEI", "item tooltips and JEI")
    if old:
        text = text.replace("Seal Raw Iron", "Seal Iron Ore")
        text = text.replace("Raw Gold or gold ore", "gold ore").replace("Raw Iron and iron ores", "Iron ores")
    return text


def generate(target, source, assets, resources, recipes, legacy, modern):
    original = source / "assets/firstworks" / BOOK / "en_us"
    data = resources / "data/firstworks"
    metadata = read(source / "data/firstworks" / BOOK / "book.json")
    metadata.pop("creative_tab", None)
    old = legacy or target.endswith("1.16.5")
    native = target.endswith("26.2")
    if old:
        for field in ("use_resource_pack", "text_overflow_mode", "model"):
            metadata.pop(field, None)
    output = (data if target.endswith("1.16.5") else assets) / BOOK / "en_us"
    recipe = read(source / "data/firstworks/recipe/field_guide.json")
    recipe["ingredients"] = [i["item"] for i in recipe["ingredients"]] if modern else recipe["ingredients"]
    recipe.pop("neoforge:conditions", None)
    if native:
        recipe["neoforge:conditions"] = [{"type": "neoforge:mod_loaded", "modid": "guideme"}]
        recipe["result"] = {"id": "guideme:guide", "components": {"guideme:guide_id": ID}}
    else:
        if modern:
            recipe["neoforge:conditions"] = [{"type": "neoforge:mod_loaded", "modid": "patchouli"}]
        else:
            recipe.pop("category", None)
            recipe["conditions"] = [{"type": "forge:mod_loaded", "modid": "patchouli"}]
            recipe["result"] = {"item": "patchouli:guide_book", "nbt": {"patchouli:book": ID}}
        emit((assets if legacy else data) / BOOK / "book.json", metadata)
        if not old:
            for path in ("models/item/field_guide.json", "textures/item/field_guide.png"):
                (assets / path).write_bytes((source / "assets/firstworks" / path).read_bytes())
        for category in original.glob("categories/*.json"):
            emit(output / category.relative_to(original), read(category))
    # The recipe itself occurs on guide pages. Write its ingredients before resolving links.
    emit(recipes / "field_guide.json", recipe)
    entries = []
    topics = []
    for path in sorted(original.glob("entries/**/*.json")):
        entry = read(path)
        pages = []
        if path.stem == "integrations":
            if native:
                entry["name"] = "Jade and JEI"
            elif legacy:
                entry["name"] = "JEI and KubeJS"
        if legacy and entry.get("icon") == "minecraft:charcoal":
            entry["icon"] = "firstworks:charcoal_pile"
        if path.stem == "crafting_reference":
            for family in ("resin", "cinnabar", "sulfur"):
                entry["pages"].append({"type": "patchouli:crafting", "recipe": f"firstworks:mortar_bound_{family}_bricks"})
        source_pages = entry["pages"]
        if native:
            # Patchouli can stack two recipes. Both 26.2 readers use one per page.
            source_pages = []
            for original_page in entry["pages"]:
                page = original_page.copy()
                second = page.pop("recipe2", None)
                source_pages.append(page)
                if second:
                    source_pages.append({"type": page["type"], "recipe": second})
        for page in source_pages:
            if old:
                # Calcite starts in 1.17. Packs can supply a mineral, but the default
                # empty tag disables its recipe even when a recipe file exists.
                if page.get("recipe") == "firstworks:smelt_lime" or page.get("title") == "Campfire Lime":
                    continue
                if page.get("title") == "Burn Calcite":
                    page["title"] = "Mix Plaster"
                    page["text"] = ("Combine one Lime, one Sand and a Water Clay Bucket for four Plaster. "
                                    "You get the empty bucket back.")
                if page.get("title") == "Renewable Lime":
                    page["text"] = ("Crush four eggs once and grind for 16 ticks in a Mortar and Pestle. "
                                    "Fire the Crushed Eggshells for one Lime in a furnace (18 s) or on a campfire (54 s).")
                    if not legacy:
                        page["text"] += " A Nautilus Shell gives two Lime in the same time."
                if legacy and page.get("title") == "Campfire Shell":
                    continue
            if not native and page["type"] == "patchouli:image":
                for image in page["images"]:
                    texture = image.removeprefix("firstworks:")
                    (assets / texture).parent.mkdir(parents=True, exist_ok=True)
                    (assets / texture).write_bytes((source / "assets/firstworks" / texture).read_bytes())
            if native and page.get("title") == "KubeJS":
                continue
            if "text" in page:
                page["text"] = port_text(page, old, native, legacy, modern)
            if "recipe" in page:
                name = page["recipe"].split(":")[-1]
                if legacy and page["type"] == "patchouli:smelting":
                    spec = read(source / f"data/firstworks/recipe/{name}.json")
                    if spec["ingredient"].get("tag", "").startswith("firstworks:lime_sources/"):
                        continue
                    page = {"type": "patchouli:text", "title": "Furnace", "text": describe(spec, show_duration=False)}
                elif not (recipes / (name + ".json")).is_file():
                    continue
            if legacy:
                page["type"] = page["type"].split(":")[-1]
            pages.append(page)
        if not pages:
            continue
        entry["pages"] = pages
        entries.append(entry)
        topics.append((path.stem, entry))
        if not native:
            emit(output / path.relative_to(original), entry)
    if native:
        entries.sort(key=lambda e: (e.get("sortnum", 0), e["name"]))
        guideme(assets, original, topics, source / "assets/firstworks")
        book = native_book(entries, recipes)
    else:
        plain = read(source / "data/firstworks/recipe/field_guide_plain.json")
        book = plain["result"]["components"]["minecraft:written_book_content"]
        book["pages"] = [json.loads(page) for page in book["pages"]]
        if old:
            for page in book["pages"]:
                page["text"] = page["text"].replace("Seal Raw Iron", "Seal Iron Ore")
        if legacy:
            for page in book["pages"]:
                if page["text"].startswith("Pack settings\n"):
                    page["text"] = ("Pack settings\n\nRecipes and\ncontrols can vary\nby pack. Use the\n"
                                    "work display for\nprogress. Install\nJEI to browse\nrecipes.")
    emit(recipes / "field_guide_plain.json", fallback(recipe, modern, book))
