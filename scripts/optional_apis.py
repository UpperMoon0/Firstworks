"""Resolve pinned compile-only APIs outside the shipped mod. Python 3.10+."""
import argparse
import hashlib
import io
import json
from pathlib import Path
from urllib.request import Request, urlopen
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]


def stage(target, cache=None, offline=False, guide=False):
    version = target.split("-")[-1]
    rows = json.loads((ROOT / "docs/validation/port-dependencies.json").read_text())
    folder = ROOT / target / ".gradle/firstworks-api"
    folder.mkdir(parents=True, exist_ok=True)
    projects = {"kubejs", "rhino", "architectury", "better-advanced-tooltips", "jade", "jei", "mezz_config"}
    if guide:
        if not any(row["minecraft"] == version and row["project"] == "patchouli" for row in rows):
            raise ValueError(f"No pinned Patchouli release for {version}")
        projects.add("patchouli")
    for row in rows:
        if row["minecraft"] != version or row["project"] not in projects:
            continue
        file = folder / (row["project"] + ".jar")
        def valid(data):
            return hashlib.sha256(data).hexdigest() == row["sha256"]
        if file.exists() and valid(file.read_bytes()):
            continue
        if cache:
            data = next(p.read_bytes() for p in (cache / version).glob("*.jar") if valid(p.read_bytes()))
        elif offline:
            raise RuntimeError(f"Missing verified {file}. Run the target once online to populate the API cache.")
        else:
            request = Request(row["url"], headers={"User-Agent": "UpperMoon0/Firstworks-API/0.0.19"})
            with urlopen(request, timeout=60) as response:
                data = response.read()
        if not valid(data):
            raise ValueError(f"Checksum mismatch for {row['url']}")
        with ZipFile(io.BytesIO(data)) as jar:
            jar.getinfo(row.get("nested", row["entry"]))
        file.write_bytes(data)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("target")
    parser.add_argument("--cache", type=Path)
    parser.add_argument("--offline", action="store_true")
    parser.add_argument("--guide", action="store_true")
    args = parser.parse_args()
    stage(args.target, args.cache, args.offline, args.guide)
