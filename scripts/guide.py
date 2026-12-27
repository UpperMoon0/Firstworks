"""Package the field guide for the book loader available on each target."""
import json
import textwrap
from pathlib import Path

BOOK = Path("patchouli_books/field_guide")
ID = "firstworks:field_guide"


def read(path):
    return json.loads(path.read_text(encoding="utf8"))


def emit(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf8")


def title(item):
    if isinstance(item, dict):
        item = item.get("id") or item.get("item") or item["tag"]
    name = item.split(":")[-1]
    if name == "tuyere" or name.endswith("_tuyere"):
        name = name[:-len("tuyere")] + "air_pipe"
    return name.replace("_", " ").title()


def describe(recipe):
    result = recipe["result"]
    rows = [f"{result.get('count', 1)} {title(result)}"]
    if "pattern" in recipe:
        rows.extend(" ".join(line.replace(" ", "-")) for line in recipe["pattern"])
        rows.extend(symbol + " = " + title(item) for symbol, item in recipe["key"].items())
    elif "ingredients" in recipe:
        rows.extend(title(item) for item in recipe["ingredients"])
    elif "ingredient" in recipe:
        rows.extend([title(recipe["ingredient"]), f"{recipe['cookingtime']} ticks"])
    return "\\n".join(rows)


def link(text, page):
    return {"text": text, "color": "dark_blue", "underlined": True,
            "click_event": {"action": "change_page", "page": page}}


def native_book(entries, recipes):
    # 26.2 BookViewScreen reserves 114 pixels by 128 pixels for each page.
    # Leave room for the return link and for the font's wider characters.
    pages = []
    index = []
    for entry in entries:
        index.append((entry["name"], len(pages)))
        for page in entry["pages"]:
            text = page.get("text", "")
            heading = page.get("title", entry["name"])
            if "recipe" in page:
                name = page["recipe"].split(":")[-1]
                spec = read(recipes / (name + ".json"))
                heading = title(name)
                text = describe(spec) if "result" in spec else "See the workshop instructions for this recipe."
            lines = []
            for line in (heading + "\\n\\n" + text).splitlines():
                lines.extend(textwrap.wrap(line, width=17) or [""])
            for pos in range(0, len(lines), 11):
                pages.append({"text": "\\n".join(lines[pos:pos + 11]) + "\\n\\n", "extra": [link("Contents", 1)]})
    # Four entries per contents page leave room for long titles.
    contents = []
    count = (len(index) + 3) // 4
    for pos in range(0, len(index), 4):
        extra = [link(name + "\\n", offset + count + 1) for name, offset in index[pos:pos + 4]]
        contents.append({"text": "Firstworks\\n\\n", "extra": extra})
    return {"title": "Firstworks Field Guide", "author": "Firstworks", "resolved": True, "pages": contents + pages}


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
    if not native:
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
    for path in sorted(original.glob("entries/**/*.json")):
        entry = read(path)
        pages = []
        for page in entry["pages"]:
            if "recipe" in page:
                name = page["recipe"].split(":")[-1]
                if legacy and page["type"] == "patchouli:smelting":
                    spec = read(source / f"data/firstworks/recipe/{name}.json")
                    if spec["ingredient"].get("tag", "").startswith("firstworks:lime_sources/"):
                        continue
                    page = {"type": "patchouli:text", "title": "Furnace", "text": describe(spec)}
                elif not (recipes / (name + ".json")).is_file():
                    continue
            if legacy:
                page["type"] = page["type"].split(":")[-1]
            pages.append(page)
        if not pages:
            continue
        entry["pages"] = pages
        entries.append(entry)
        if not native:
            emit(output / path.relative_to(original), entry)
    if native:
        entries.sort(key=lambda e: (e.get("sortnum", 0), e["name"]))
        recipe["result"] = {"id": "minecraft:written_book", "components": {
            "minecraft:written_book_content": native_book(entries, recipes)}}
        emit(recipes / "field_guide.json", recipe)
