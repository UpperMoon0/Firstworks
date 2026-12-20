"""Stage pinned third-party bucket mods for the optional GameTest runs only."""
import argparse
import json
from pathlib import Path
from urllib.parse import unquote, urlparse
from urllib.request import Request, urlopen

from check_dependencies import ROOT, verify


def stage(version, cache):
    forge = version == "1.20.1"
    target = ("forge-" if forge else "neoforge-") + version
    folder = ROOT / target / "build" / ("bucket-libs" if forge else "bucket-run/mods")
    rows = json.loads((ROOT / "docs/validation/port-dependencies.json").read_text())
    projects = {"bucketlib", "wooden-bucket", "ceramic-bucket"}
    files = {}
    for row in rows:
        if row["minecraft"] != version or row["project"] not in projects:
            continue
        name = Path(unquote(urlparse(row["url"]).path)).name
        if cache:
            data = (cache / version / name).read_bytes()
        else:
            request = Request(row["url"], headers={"User-Agent": "UpperMoon0/Firstworks-GameTests/0.0.19"})
            with urlopen(request, timeout=60) as response:
                data = response.read()
        mods, _ = verify(row, data)
        if row["project"].replace("-", "") not in mods:
            raise ValueError(f"Incorrect mod in {name}")
        projects.remove(row["project"])
        files[name] = data
    if projects:
        raise ValueError(f"Missing bucket fixtures for {version} {projects}")
    folder.mkdir(parents=True, exist_ok=True)
    for name, data in files.items():
        (folder / name).write_bytes(data)
        print(target, name)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("version", choices=["1.20.1", "26.1.2", "26.2"])
    parser.add_argument("--cache", type=Path, help="local directory containing version subfolders")
    args = parser.parse_args()
    stage(args.version, args.cache)
