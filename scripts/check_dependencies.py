"""Recheck the reference binaries without loading third-party mod code. Python 3.11+."""
import hashlib
import io
import json
from pathlib import Path
import tomllib
from urllib.request import Request, urlopen
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]


def verify(row, data):
    if hashlib.sha256(data).hexdigest() != row["sha256"]:
        raise ValueError(f"Checksum mismatch for {row['url']}")
    version = row["minecraft"]
    if "nested" in row:
        with ZipFile(io.BytesIO(data)) as outer:
            data = outer.read(row["nested"])
    with ZipFile(io.BytesIO(data)) as jar:
        jar.getinfo(row["entry"])
        if version == "1.12.2":
            mods = json.loads(jar.read("mcmod.info"))
            if isinstance(mods, dict):
                mods = mods["modList"]
            return [mod["modid"] for mod in mods], []
        forge = version in ("1.16.5", "1.20.1")
        name = "mods.toml" if forge else "neoforge.mods.toml"
        meta = tomllib.loads(jar.read("META-INF/" + name).decode("utf8"))
        mods = [mod["modId"] for mod in meta["mods"]]
        loaders = [dep["versionRange"] for deps in meta.get("dependencies", {}).values()
                   for dep in deps if dep["modId"] in ("neoforge", "forge")]
        return mods, loaders


def main():
    rows = json.loads((ROOT / "docs/validation/port-dependencies.json").read_text())
    for row in rows:
        request = Request(row["url"], headers={"User-Agent": "UpperMoon0/Firstworks-reference-check/0.0.19"})
        with urlopen(request, timeout=60) as response:
            mods, loaders = verify(row, response.read())
        if row["project"].replace("-", "") not in mods:
            raise ValueError(f"Unexpected mod identity in {row}")
        print(row["minecraft"], row["project"], mods, loaders, flush=True)


if __name__ == "__main__":
    main()
