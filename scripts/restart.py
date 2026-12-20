"""Start a fresh integrated workshop, stop Minecraft and reopen its save in a second JVM."""
import argparse
import os
import re
import subprocess
import sys
import uuid

from matrix import BASE, ROOT, TARGETS

PORTS = [target for target in TARGETS if target != BASE]


def launch(target, mode, offline, physical=False, capture=False):
    cwd = ROOT / target
    env = os.environ.copy()
    jdk = TARGETS[target][0]
    env["JAVA_HOME"] = env.get(f"JAVA{jdk}_HOME", env.get("JAVA_HOME", ""))
    if not env["JAVA_HOME"]:
        del env["JAVA_HOME"]
    for key in ("FIRSTWORKS_SERVER_PORT", "FIRSTWORKS_RESTART", "FIRSTWORKS_INPUT"):
        env.pop(key, None)
    env.pop("FIRSTWORKS_PHYSICAL", None)
    env.pop("FIRSTWORKS_CAPTURE", None)
    if mode == "input":
        if physical:
            env["FIRSTWORKS_PHYSICAL"] = "true"
        if capture:
            env["FIRSTWORKS_CAPTURE"] = uuid.uuid4().hex[:12]
        env["FIRSTWORKS_INPUT"] = "true"
        env["FIRSTWORKS_RELOAD"] = "true"
    else:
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
    output = log.read_text(encoding="utf-8", errors="replace")
    verify_evidence(output, physical, cwd / "build" / "viewer-run" / "screenshots", env.get("FIRSTWORKS_CAPTURE"),
                    jade=target != "forge-1.12.2")
    return output


def verify_evidence(output, physical, directory, capture, jade=False):
    if physical and output.count("FIRSTWORKS_PHYSICAL_PASS") != 1:
        raise ValueError("Missing mouse button transitions")
    if capture:
        for view in ("mortar", "loom") + (("charcoal", "bellows") if jade else ()):
            file = directory / f"{capture}-{view}.png"
            if not file.is_file() or file.stat().st_size < 1024:
                raise ValueError(f"Missing frame {file}")
            with file.open("rb") as stream:
                if stream.read(8) != b"\x89PNG\r\n\x1a\n":
                    raise ValueError(f"Invalid frame {file}")
            print(file, flush=True)


def verify(output, mode, expected=None):
    phase = "SAVED" if mode == "write" else "PASS"
    worlds = re.findall(r"FIRSTWORKS_RESTART_" + phase + r" (Firstworks-[0-9]+)", output)
    if len(worlds) != 1 or "FIRSTWORKS_VIEWER_PASS" not in output:
        raise ValueError(f"Incomplete restart fixture in {mode}")
    if expected is not None and worlds[0] != expected:
        raise ValueError(f"Reopened {worlds[0]} instead of {expected}")
    return worlds[0]


def verify_input(output, physical=False):
    if not physical and output.count("FIRSTWORKS_SHUTTLE_PASS") != 1:
        raise ValueError("Missing or duplicate shuttle targeting check")
    samples = re.findall(r"FIRSTWORKS_INPUT_PASS grind=(\d+) loom=grip,move,release", output)
    if len(samples) != 1 or int(samples[0]) < 6:
        raise ValueError("Incomplete held-use fixture")
    for check in ("STATION_DISPLAY", "PART_MODELS", "STAGE", "HOPPER", "RELOAD", "TREATMENT_RELOAD",
                    "BARK", "FABRIC", "HEAT_MODEL", "VIEWER"):
        if f"FIRSTWORKS_{check}_PASS" not in output:
            raise ValueError(f"Missing {check} marker")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("target", choices=["all", *PORTS])
    parser.add_argument("--offline", action="store_true")
    parser.add_argument("--input-only", action="store_true", help="Exercise the client Use binding in one fresh world")
    parser.add_argument("--physical", action="store_true", help="Wait for real mouse input in the client")
    parser.add_argument("--capture", action="store_true", help="Save fresh mortar and loom frames")
    args = parser.parse_args()
    for target in PORTS if args.target == "all" else [args.target]:
        if args.input_only or args.physical or args.capture:
            verify_input(launch(target, "input", args.offline, args.physical, args.capture), args.physical)
            print(f"Verified {target} held use and display", flush=True)
            continue
        world = verify(launch(target, "write", args.offline), "write")
        verify(launch(target, "read", args.offline), "read", world)
        print(f"Verified {target} {world}", flush=True)


if __name__ == "__main__":
    main()
