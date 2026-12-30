"""What test_jars.py and client_test.py share: the builds, Gradle, Java, downloads and running a server."""
import hashlib
import json
import os
import re
import shutil
import signal
import subprocess
import threading
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
WORK = ROOT / "build" / "test"
MOD = "buried_delight"
# The branches that are not main, next to this folder
FOLDERS = {"1.21.1": ROOT.parent / "buried-delight-1.21.1", "1.20.1": ROOT.parent / "buried-delight-1.20.1"}
GRADLE_JAVA = "25"
print_lock = threading.Lock()


def say(line):
    with print_lock:
        print(line, flush=True)


def properties(path):
    lines = (line.split("=", 1) for line in Path(path).read_text().splitlines() if "=" in line and not line.startswith("#"))
    return {key.strip(): value.strip() for key, value in lines}


def builds():
    """Every build with the Minecraft versions its jars are for, oldest first."""
    found = {"1.20.1": ["1.20.1"], "1.21.1": ["1.21.1"]}
    # The first line of every file in versions/ names them
    for file in sorted((ROOT / "versions").glob("*.properties")):
        first = file.read_text().splitlines()[0]
        found[file.stem] = re.findall(r"\d+\.\d+(?:\.\d+)?", first.split(":")[0])
    return found


def loaders(build):
    return ["fabric", "forge"] if build == "1.20.1" else ["fabric", "forge", "neoforge"]


def folder(build):
    return FOLDERS.get(build, ROOT)


def java_home(major):
    homes = sorted(Path("/usr/lib/jvm").glob(f"*{major}*/bin/java"))
    if not homes:
        raise SystemExit(f"Java {major} is not installed")
    return homes[0].parents[1]


def java_of(build):
    return {"1.20.1": "17", "1.21.1": "21"}.get(build, "25")


def gradle(where, *arguments, log, timeout=3600):
    """Runs Gradle, up to four times when a download fails."""
    log.parent.mkdir(parents=True, exist_ok=True)
    environment = {**os.environ, "JAVA_HOME": str(java_home(GRADLE_JAVA))}
    for attempt in range(1, 5):
        with open(log, "w") as output:
            result = subprocess.run(["./gradlew", *arguments], cwd=where, env=environment, stdout=output, stderr=subprocess.STDOUT,
                                    timeout=timeout)
        if result.returncode == 0:
            return
        text = log.read_text(errors="replace")
        if attempt == 4 or not re.search(r"Too Many Requests|Could not (GET|HEAD|resolve)|timed out|Connection reset", text):
            raise RuntimeError(f"Gradle failed, see {log}")
        say(f"  a download failed, trying again in 3 minutes ({log.name})")
        time.sleep(180)


def fetch(url, tries=4):
    for attempt in range(1, tries + 1):
        try:
            request = urllib.request.Request(url, headers={"User-Agent": "mod-test"})
            with urllib.request.urlopen(request, timeout=120) as response:
                return response.read()
        except (urllib.error.URLError, OSError) as error:
            if attempt == tries or getattr(error, "code", 0) == 404:
                raise RuntimeError(f"{url}: {error}") from error
            time.sleep(60)


def download(url, to):
    if not to.exists():
        to.parent.mkdir(parents=True, exist_ok=True)
        part = to.with_name(f"{to.name}.{threading.get_ident()}.part")
        part.write_bytes(fetch(url))
        part.rename(to)
    return to


def last_release():
    """The newest published release: its number and the commit of each branch."""
    releases = json.loads((ROOT / "releases.json").read_text())
    number = max((n for n, release in releases.items() if release["status"] == "published"), key=int)
    return number, releases[number]["commits"]


def fingerprint(*paths):
    digest = hashlib.sha256()
    for path in paths:
        path = Path(path)
        for file in sorted(path.rglob("*")) if path.is_dir() else [path]:
            if file.is_file():
                digest.update(str(file).encode() + file.read_bytes())
    return digest.hexdigest()


def stop_process(process):
    """Stops a process that was started in its own group, with everything it started."""
    for sign in (signal.SIGTERM, signal.SIGKILL):
        try:
            os.killpg(process.pid, sign)
        except ProcessLookupError:
            return
        try:
            process.wait(20)
        except subprocess.TimeoutExpired:
            continue


class Server:
    """A running Minecraft server whose console can be read and written."""

    def __init__(self, command, where, log, environment=None):
        self.log = log
        log.parent.mkdir(parents=True, exist_ok=True)
        self.lines = []
        self.changed = threading.Condition()
        self.process = subprocess.Popen(command, cwd=where, env=environment, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                        stderr=subprocess.STDOUT, text=True, errors="replace", start_new_session=True)
        threading.Thread(target=self._read, daemon=True).start()

    def _read(self):
        with open(self.log, "w") as output:
            for line in self.process.stdout:
                output.write(line)
                output.flush()
                with self.changed:
                    self.lines.append(line.rstrip("\n"))
                    self.changed.notify_all()
        with self.changed:
            self.lines.append("[server closed]")
            self.changed.notify_all()

    def send(self, command):
        self.process.stdin.write(command + "\n")
        self.process.stdin.flush()

    def wait(self, pattern, timeout, start=0):
        """The first line from number `start` on that matches, or None when time is up or the server is gone."""
        end = time.monotonic() + timeout
        index = start
        with self.changed:
            while True:
                while index < len(self.lines):
                    if re.search(pattern, self.lines[index]):
                        return self.lines[index]
                    if self.lines[index] == "[server closed]":
                        return None
                    index += 1
                left = end - time.monotonic()
                if left <= 0:
                    return None
                self.changed.wait(left)

    def ask(self, command, pattern, timeout=60):
        """Sends a command and waits for the line that answers it."""
        start = len(self.lines)
        self.send(command)
        return self.wait(pattern, timeout, start)

    def kill(self):
        stop_process(self.process)

    def stop(self):
        try:
            self.send("stop")
            self.process.wait(120)
        except (subprocess.TimeoutExpired, OSError):
            pass
        self.kill()


def server_properties(where, port, **more):
    settings = {"online-mode": "false", "enforce-secure-profile": "false", "white-list": "false", "spawn-protection": "0",
                "pause-when-empty-seconds": "0", "level-type": "minecraft\\:flat", "generate-structures": "false", "spawn-monsters": "false", "spawn-animals": "false",
                "spawn-npcs": "false", "max-tick-time": "-1", "server-port": str(port), "view-distance": "6", "simulation-distance": "6",
                **more}
    where.mkdir(parents=True, exist_ok=True)
    (where / "eula.txt").write_text("eula=true\n")
    (where / "server.properties").write_text("".join(f"{key}={value}\n" for key, value in settings.items()))


def remove(path):
    if path.is_symlink() or path.is_file():
        path.unlink()
    elif path.exists():
        shutil.rmtree(path)
