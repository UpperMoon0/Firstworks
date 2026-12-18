"""Run isolated Gradle wrappers and verify their final, loader-specific jars."""
import argparse
import json
import os
from pathlib import Path
import subprocess
import sys
from zipfile import ZipFile

from port import MATERIALS, RECIPES, TOOLS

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


def check_jar(path, target, release):
    loader, mc = target.split("-")
    old = mc == "1.12.2"
    modern = mc.startswith("26.")
    with ZipFile(path) as jar:
        entry = jar.read("com/nstut/firstworks/Firstworks.class")
        if int.from_bytes(entry[6:8], "big") != release + 44:
            raise ValueError(f"Wrong Java release in {path}")
        if old:
            meta = json.loads(jar.read("mcmod.info"))[0]
            if meta["modid"] != "firstworks" or meta["mcversion"] != mc:
                raise ValueError(meta)
        else:
            file = "mods.toml" if loader == "forge" else "neoforge.mods.toml"
            meta = jar.read("META-INF/" + file).decode()
            for value in ('modId="firstworks"', f'modId="{loader}"', f'versionRange="[{mc}]"'):
                if value not in meta or "${" in meta:
                    raise ValueError(f"Invalid metadata for {target}: expected {value}")
        assets = "assets/firstworks"
        for name in [*MATERIALS, *TOOLS, "hand_spindle"]:
            json.loads(jar.read(f"{assets}/models/item/{name}.json"))
            if name in MATERIALS or name in TOOLS:
                sprite = "primitive_tongs_wood" if name == "primitive_tongs" else name
                jar.getinfo(f"{assets}/textures/item/{sprite}.png")
            if modern:
                item = json.loads(jar.read(f"{assets}/items/{name}.json"))
                if item["model"]["model"] != f"firstworks:item/{name}":
                    raise ValueError(name)
        if target == BASE:
            jar.getinfo("data/firstworks/recipe/spin_twine.json")
            return
        jar.getinfo("com/nstut/firstworks/HandSpindle.class")
        directory = "assets/firstworks/recipes" if old else (
            "data/firstworks/recipe" if modern else "data/firstworks/recipes")
        for name in (*RECIPES, "rope_from_twine", "hand_spindle_from_crude_cordage",
                     "fire_starter_from_crude_cordage", "flint_knife_from_crude_cordage",
                     "bone_knife_from_crude_cordage"):
            recipe = json.loads(jar.read(f"{directory}/{name}.json"))
            output = recipe["result"]["id" if modern else "item"]
            if output != "firstworks:" + name.split("_from_")[0]:
                raise ValueError(output)
            inputs = recipe["key"].values() if "pattern" in recipe else recipe["ingredients"]
            for ingredient in inputs:
                item = ingredient if modern else ingredient["item"]
                if not isinstance(item, str) or (
                    item.startswith("firstworks:") and item.split(":")[1] not in MATERIALS
                ):
                    raise ValueError(ingredient)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("target", choices=["all", *TARGETS])
    parser.add_argument("--offline", action="store_true")
    parser.add_argument("--verify-only", action="store_true")
    args = parser.parse_args()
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
        artifact = f"firstworks-{version}" if target == BASE else f"firstworks-{target}-{version}-experimental"
        path = cwd / "build/libs" / (artifact + ".jar")
        check_jar(path, target, release)
        print(f"Verified {path.relative_to(ROOT)}", flush=True)


if __name__ == "__main__":
    main()
