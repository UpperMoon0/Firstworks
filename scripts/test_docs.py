"""Check the published guides against the shipped configuration and recipe registry."""
import json
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DOCS = ROOT / "docs"
PACK = DOCS / "packmakers"
JAVA = ROOT / "src/main/java/com/nstut/firstworks"


def read(path):
    return path.read_text(encoding="utf-8")


class DocumentationTest(unittest.TestCase):
    def test_guide_links_and_examples(self):
        for path in [ROOT / "README.md", ROOT / "CURSEFORGE.md", *DOCS.rglob("*.md")]:
            body = read(path)
            with self.subTest(page=path):
                if path.is_relative_to(DOCS) and path.name != "README.md":
                    self.assertRegex(path.name, r"^[a-z0-9]+(?:-[a-z0-9]+)*\.md$")
                for example in re.findall(r"```json\n(.*?)\n```", body, re.S):
                    json.loads(example)
                for url in re.findall(r"\]\(([^)]+)\)", body):
                    if "://" in url:
                        continue
                    name, _, anchor = url.partition("#")
                    target = (path.parent / name).resolve() if name else path
                    self.assertTrue(target.exists(), url)
                    if anchor and target.suffix == ".md":
                        headings = re.findall(r"^#+ (.+)$", read(target), re.M)
                        ids = {re.sub(r"[^\w -]", "", h.lower()).replace(" ", "-") for h in headings}
                        self.assertIn(anchor, ids, url)

    def test_configuration_tables(self):
        guide = read(PACK / "configuration.md")
        for name in ["FirstworksConfig", "FirstworksClientConfig"]:
            source = read(JAVA / (name + ".java"))
            keys = re.findall(r'\.define\w*\(\s*"(\w+)"', source)
            self.assertTrue(keys)
            for key in keys:
                self.assertRegex(guide, rf"(?m)^\| [^|]*`{key}`")
        settings = read(ROOT / "shared/common/java/com/nstut/firstworks/PortSettings.java")
        keys = set(re.findall(r'(?:(?:flag|integer|decimal)\(p, |p\.getProperty\()"([a-zA-Z]+)"', settings))
        template = read(PACK / "firstworks.properties")
        actual = set(re.findall(r"^(\w+)=", template, re.M))
        self.assertTrue(keys)
        self.assertEqual(keys | {"generateCopperOre", "copperIngotItem", "rawCopperItem"}, actual)

    def test_pack_reference(self):
        registry = read(JAVA / "registry/ModRecipes.java")
        recipes = read(PACK / "recipes.md")
        serializers = re.findall(r'SERIALIZERS\.register\("(\w+)"', registry)
        self.assertTrue(serializers)
        for name in serializers:
            self.assertIn("firstworks:" + name, recipes)
        tags = read(PACK / "tags.md")
        for folder in (ROOT / "src/main/resources/data/firstworks/tags").iterdir():
            for tag in folder.rglob("*.json"):
                self.assertIn("firstworks:" + tag.relative_to(folder).with_suffix("").as_posix(), tags)
