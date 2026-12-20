"""Start a fresh integrated workshop, stop Minecraft and reopen its save in a second JVM."""
import argparse
import os
import re
import subprocess
import sys

from matrix import BASE, ROOT, TARGETS

PORTS = [target for target in TARGETS if target != BASE]


def launch(target, mode, offline):
    cwd = ROOT / target
    env = os.environ.copy()
    jdk = TARGETS[target][0]
    env["JAVA_HOME"] = env.get(f"JAVA{jdk}_HOME", env.get("JAVA_HOME", ""))
    if not env["JAVA_HOME"]:
        del env["JAVA_HOME"]
    env["FIRSTWORKS_RESTART"] = mode
    cmd = [str(cwd / "gradlew.bat")] if os.name == "nt" else ["sh", "./gradlew"]
    if offline:
        cmd.append("--offline")
    log = cwd / "build" / f"restart-{mode}.log"
    log.parent.mkdir(parents=True, exist_ok=True)
    print(f"{target} {mode} -> {log}", flush=True)
    with log.open("wb") as output:
        subprocess.run([*cmd, f"-Ppython={sys.executable}", "-PtestViewer", "runClient"],
                       cwd=cwd, env=env, stdout=output, stderr=subprocess.STDOUT, check=True)
    return log.read_text(encoding="utf-8", errors="replace")


def verify(output, mode, expected=None):
    phase = "SAVED" if mode == "write" else "PASS"
    worlds = re.findall(r"FIRSTWORKS_RESTART_" + phase + r" (Firstworks-[0-9]+)", output)
    if len(worlds) != 1 or "FIRSTWORKS_VIEWER_PASS" not in output:
        raise ValueError(f"Incomplete restart fixture in {mode}")
    if expected is not None and worlds[0] != expected:
        raise ValueError(f"Reopened {worlds[0]} instead of {expected}")
    return worlds[0]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("target", choices=["all", *PORTS])
    parser.add_argument("--offline", action="store_true")
    args = parser.parse_args()
    for target in PORTS if args.target == "all" else [args.target]:
        world = verify(launch(target, "write", args.offline), "write")
        verify(launch(target, "read", args.offline), "read", world)
        print(f"Verified {target} {world}", flush=True)


if __name__ == "__main__":
    main()
