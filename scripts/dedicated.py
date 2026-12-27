"""Connect a matching client to a disposable loopback server before and after restart."""
import argparse
import os
import re
import shutil
import socket
import subprocess
import sys
import time
import uuid

from matrix import BASE, ROOT, TARGETS

PORTS = [name for name in TARGETS if name != BASE]


def wait_for(process, log, pattern, timeout=300):
    until = time.monotonic() + timeout
    while time.monotonic() < until:
        if process.poll() is not None:
            raise RuntimeError(f"Exited with {process.returncode} before {pattern}. See {log}")
        if re.search(pattern, log.read_text(encoding="utf-8", errors="replace")):
            return
        time.sleep(1)
    raise TimeoutError(f"Missing {pattern} in {log}")


def verify_client(output, port):
    if not re.search(rf"FIRSTWORKS_DEDICATED_PASS {port}(?![0-9])", output):
        raise ValueError(f"Missing station check on port {port}")


def run(target, offline, pair=False, restart=True):
    cwd = ROOT / target
    folder = cwd / "build" / "dedicated-run"
    folder.mkdir(parents=True, exist_ok=True)
    acceptance = folder / "eula.txt"
    if not acceptance.is_file() or "eula=true" not in acceptance.read_text().splitlines():
        raise RuntimeError(f"Missing acceptance for {folder}")
    env = os.environ.copy()
    env["JAVA_HOME"] = env[f"JAVA{TARGETS[target][0]}_HOME"]
    cmd = [str(cwd / "gradlew.bat")] if os.name == "nt" else ["sh", "./gradlew"]
    if offline:
        cmd.append("--offline")
    cmd.append(f"-Ppython={sys.executable}")
    world = "test-" + uuid.uuid4().hex[:12]
    if target in ("forge-1.16.5", "forge-1.20.1"):
        # Dedicated Forge does not mount test resources. Supply one server-side treatment
        # so the remote JEI probe must see a real synchronized recipe for that category.
        pack = folder / world / "datapacks" / "firstworks-dedicated"
        recipes = pack / "data" / "firstworks" / "recipes"
        recipes.mkdir(parents=True)
        pack_format = 6 if target == "forge-1.16.5" else 15
        (pack / "pack.mcmeta").write_text(
            '{"pack":{"pack_format":%d,"description":"Firstworks dedicated recipe sync"}}' % pack_format,
            encoding="utf-8")
        shutil.copyfile(ROOT / "forge-1.20.1/src/test/resources/data/firstworks/recipes/gametest_cooling_retain.json",
                        recipes / "dedicated_cooling.json")
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    (folder / "server.properties").write_text(
        f"server-ip=127.0.0.1\nserver-port={port}\nlevel-name={world}\n"
        "online-mode=false\nenforce-secure-profile=false\nview-distance=3\nsimulation-distance=3\n"
        "level-seed=101\nspawn-protection=0\ngamemode=survival\ndifficulty=peaceful\n"
        "enable-rcon=false\nenable-query=false\nmax-players=2\n", encoding="ascii")
    for phase in (("write", "read") if restart else ("write",)):
        server_log = folder / f"server-{phase}.log"
        client_log = folder / f"client-{phase}.log"
        print(target, phase, world, port, flush=True)
        with server_log.open("wb") as output:
            server = subprocess.Popen([*cmd, "-PtestDedicated", "runServer"], cwd=cwd, env=env,
                                      stdin=subprocess.PIPE, stdout=output, stderr=subprocess.STDOUT)

            def send(command):
                server.stdin.write((command + "\n").encode("ascii"))
                server.stdin.flush()

            try:
                wait_for(server, server_log, r"Done \(")
                send("list")
                wait_for(server, server_log, r"(?:players online|players out of|players connected|There are 0/)")
                if phase == "write":
                    send("setworldspawn 1 181 0")
                with client_log.open("wb") as client_out:
                    client = subprocess.Popen([*cmd, "-PtestViewer", "runClient"], cwd=cwd,
                                              env=dict(env, FIRSTWORKS_SERVER_PORT=str(port)),
                                              stdout=client_out, stderr=subprocess.STDOUT)
                    wait_for(client, server_log, r"joined the game")
                    if phase == "write":
                        # The world spawn can be underwater. Move the first player onto a dry
                        # platform before another client spends time loading models and joining.
                        send("tp @p 1 200 0")
                        time.sleep(1)
                        send("fill -4 180 -4 4 180 4 minecraft:stone")
                        send("tp @p 1 181 0")
                    peer = None
                    if pair and phase == "write":
                        peer_log = folder / "client-peer.log"
                        with peer_log.open("wb") as peer_out:
                            peer = subprocess.Popen([*cmd, "-PtestViewer", "-PtestPeer", "runClient"], cwd=cwd,
                                                    env=dict(env, FIRSTWORKS_SERVER_PORT=str(port)),
                                                    stdout=peer_out, stderr=subprocess.STDOUT)
                        wait_for(peer, server_log, r"FirstworksPeer joined the game")
                        send("list")
                        wait_for(peer, server_log, r"There are 2(?:/| of | players )")
                    if phase == "write":
                        if peer is not None:
                            send("tp FirstworksPeer 2 181 0")
                        send("setblock 0 181 0 firstworks:cherry_barrel")
                    else:
                        send("tp @p 1 181 0")
                    if peer is not None:
                        if peer.wait(timeout=300):
                            raise RuntimeError(f"Peer failed. See {peer_log}")
                        verify_client(peer_log.read_text(encoding="utf-8", errors="replace"), port)
                    if client.wait(timeout=300):
                        raise RuntimeError(f"Client failed. See {client_log}")
                verify_client(client_log.read_text(encoding="utf-8", errors="replace"), port)
                if pair and phase == "write":
                    print("FIRSTWORKS_PEER_PASS", target, world, flush=True)
                send("save-all")
            finally:
                if server.poll() is None:
                    send("stop")
                    server.stdin.close()
                if server.wait(timeout=120):
                    raise RuntimeError(f"Server failed. See {server_log}")
        if not (folder / world / "level.dat").is_file():
            raise RuntimeError("Missing persisted world")
    if restart:
        print("FIRSTWORKS_DEDICATED_RESTART_PASS", target, world, flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("target", choices=["all", *PORTS])
    parser.add_argument("--offline", action="store_true")
    parser.add_argument("--pair", action="store_true", help="Require two players to see the same newly placed barrel")
    parser.add_argument("--pair-only", action="store_true", help="Run the two-client placement check without restart")
    args = parser.parse_args()
    for name in PORTS if args.target == "all" else [args.target]:
        run(name, args.offline, args.pair or args.pair_only, not args.pair_only)
