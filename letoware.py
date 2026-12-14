#!/usr/bin/env python3
"""LetoWare Linux launcher.

One file, no third-party launcher. Finds the game folder, downloads a private
Java 21 if the machine has none, installs Minecraft 1.21.11 straight from
Mojang (client jar, libraries, natives, assets), layers Fabric Loader on top,
drops the client jar and Fabric API into mods and starts the game with an
offline account - nick only, no Microsoft login, no license check.

Usage:
    ./letoware.py                       # auto-detect folder, nick Player, start
    ./letoware.py --nick Steve
    ./letoware.py --dir ~/.minecraft
    ./letoware.py --no-launch           # install only
    ./letoware.py --ram 4096
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import platform
import re
import shutil
import subprocess
import sys
import tarfile
import tempfile
import time
import urllib.error
import urllib.request
import zipfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

MC_VERSION = "1.21.11"
MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
FABRIC_LOADER_API = f"https://meta.fabricmc.net/v2/versions/loader/{MC_VERSION}"
FABRIC_PROFILE_API = f"https://meta.fabricmc.net/v2/versions/loader/{MC_VERSION}/{{}}/profile/json"
FABRIC_API_PROJECT = (
    "https://api.modrinth.com/v2/project/fabric-api/version"
    "?game_versions=%5B%22" + MC_VERSION + "%22%5D&loaders=%5B%22fabric%22%5D"
)
ADOPTIUM_JRE = (
    "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jre/hotspot/normal/eclipse"
)
UA = "LetoWare-Installer/2.0.0"
CLIENT_JAR_NAME = "letoware-2.0.0.jar"

HERE = Path(__file__).resolve().parent


# ---------------------------------------------------------------- output

def say(msg: str = "") -> None:
    print(msg, flush=True)


def step(msg: str) -> None:
    print(f"-- {msg}", flush=True)


def fail(msg: str) -> "NoReturn":  # type: ignore[valid-type]
    print(f"error: {msg}", file=sys.stderr, flush=True)
    raise SystemExit(1)


# ---------------------------------------------------------------- network

def http_get(url: str, timeout: int = 60) -> bytes:
    request = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(request, timeout=timeout) as response:
        return response.read()


def http_json(url: str):
    return json.loads(http_get(url))


def download(url: str, target: Path, timeout: int = 300, attempts: int = 4) -> None:
    """Fetch url to target. CDNs drop connections and this box has flaky DNS,
    so a partial install from one bad socket is not acceptable: retry, backoff,
    and only then give up."""
    target.parent.mkdir(parents=True, exist_ok=True)
    tmp = target.with_name(target.name + ".part")
    last: Exception | None = None
    for attempt in range(1, attempts + 1):
        try:
            request = urllib.request.Request(url, headers={"User-Agent": UA})
            with urllib.request.urlopen(request, timeout=timeout) as response, open(tmp, "wb") as fh:
                shutil.copyfileobj(response, fh, 1 << 20)
            os.replace(tmp, target)
            return
        except Exception as error:
            last = error
            tmp.unlink(missing_ok=True)
            if attempt < attempts:
                time.sleep(0.5 * attempt)
    raise last  # type: ignore[misc]


def download_parallel(jobs: list[tuple[str, Path]], workers: int = 16, label: str = "") -> int:
    """Fetch every url->path that is not already correct. Returns failures."""
    if not jobs:
        return 0

    total = len(jobs)
    done = 0
    failed = 0
    lock = __import__("threading").Lock()

    def work(job: tuple[str, Path]) -> None:
        nonlocal done, failed
        url, target = job
        try:
            download(url, target)
        except Exception as error:  # a dead asset must not sink the whole install
            with lock:
                failed += 1
            print(f"   failed {target.name}: {error}", file=sys.stderr, flush=True)
        with lock:
            done += 1
            if done % 100 == 0 or done == total:
                say(f"   {label} {done}/{total}")

    with ThreadPoolExecutor(max_workers=workers) as pool:
        list(pool.map(work, jobs))

    # Second pass over whatever the flaky sockets ate. The install is not
    # finished while a file is missing, so retry the leftovers in one batch.
    for _ in range(2):
        if failed == 0:
            break
        retry = [(url, target) for url, target in jobs if not target.is_file()]
        if not retry:
            break
        say(f"   {label}: retrying {len(retry)} failed downloads")
        failed = 0
        done = 0
        total = len(retry)
        with ThreadPoolExecutor(max_workers=max(4, workers // 2)) as pool:
            list(pool.map(work, retry))
    return failed


# ---------------------------------------------------------------- folder hunt

def looks_like_minecraft(path: Path) -> bool:
    return (path / "versions").is_dir() or (path / "assets").is_dir() or (path / "launcher_profiles.json").is_file()


def find_game_dir(explicit: str | None) -> Path:
    """Pick the folder the game lives in. Explicit flag wins, then a real
    .minecraft, then the usual launcher installs, then a fresh one."""
    if explicit:
        folder = Path(explicit).expanduser().resolve()
        folder.mkdir(parents=True, exist_ok=True)
        return folder

    candidates: list[Path] = []
    env_dir = os.environ.get("MC_DIR") or os.environ.get("MINECRAFT_DIR")
    if env_dir:
        candidates.append(Path(env_dir).expanduser())

    home = Path.home()
    candidates += [
        home / ".minecraft",
        home / ".local/share/multimc/instances",
        home / ".local/share/PrismLauncher/instances",
        home / ".var/app/org.prismlauncher.PrismLauncher/data/PrismLauncher/instances",
        home / "snap/prismlauncher/current/.local/share/PrismLauncher/instances",
    ]

    for candidate in candidates:
        if not candidate.exists():
            continue
        if looks_like_minecraft(candidate):
            return candidate
        if candidate.name in {"instances"}:
            # Launcher-managed folders: a sibling .minecraft is the real game dir.
            for instance in sorted(candidate.iterdir()):
                nested = instance / ".minecraft"
                if nested.is_dir():
                    return nested

    fresh = home / ".minecraft"
    fresh.mkdir(parents=True, exist_ok=True)
    return fresh


# ---------------------------------------------------------------- java

def java_major(java: Path) -> int | None:
    try:
        out = subprocess.run(
            [str(java), "-version"], capture_output=True, text=True, timeout=30
        ).stderr
    except Exception:
        return None
    match = re.search(r'version "(\d+)(?:\.(\d+))?', out)
    if not match:
        return None
    major = int(match.group(1))
    return int(match.group(2)) if major == 1 and match.group(2) else major


def java_candidates() -> list[Path]:
    found: list[Path] = []
    for env in ("JAVA_HOME", "JDK_HOME"):
        value = os.environ.get(env)
        if value:
            found.append(Path(value) / "bin" / "java")
    on_path = shutil.which("java")
    if on_path:
        found.append(Path(on_path))
    for root in (
        Path("/usr/lib/jvm"),
        Path.home() / ".local/jdk",
        Path.home() / ".jdks",
        Path.home() / ".sdkman/candidates/java",
    ):
        if not root.is_dir():
            continue
        for entry in sorted(root.iterdir()):
            found.append(entry / "bin" / "java")
    return found


def ensure_java(game_dir: Path) -> Path:
    for candidate in java_candidates():
        if not candidate.is_file() or not os.access(candidate, os.X_OK):
            continue
        major = java_major(candidate)
        if major is not None and major >= 21:
            say(f"java:    {candidate} ({major})")
            return candidate

    runtime_root = game_dir / ".letoware" / "jre"
    local = runtime_root / "bin" / "java"
    if local.is_file() and (java_major(local) or 0) >= 21:
        say(f"java:    {local} (private)")
        return local

    step("java 21 not found - downloading Temurin JRE 21")
    archive = game_dir / ".letoware" / "jre21.tar.gz"
    download(ADOPTIUM_JRE, archive, timeout=900)
    if runtime_root.exists():
        shutil.rmtree(runtime_root)
    runtime_root.mkdir(parents=True, exist_ok=True)
    with tarfile.open(archive, "r:gz") as tar:
        members = tar.getmembers()
        prefix = members[0].name.split("/")[0] if members else ""
        for member in members:
            if not member.name.startswith(prefix + "/"):
                continue
            member.name = member.name[len(prefix) + 1:]
            if not member.name:
                continue
            try:
                tar.extract(member, runtime_root, filter="data")
            except TypeError:  # Python < 3.12 has no extraction filter
                tar.extract(member, runtime_root)
    archive.unlink(missing_ok=True)
    if not local.is_file():
        fail("java extraction failed")
    say(f"java:    {local} (private, downloaded)")
    return local


# ---------------------------------------------------------------- rules

HOST_OS = "linux"
HOST_ARCH = platform.machine().lower()  # x86_64 / aarch64
HOST_BITS = 64 if sys.maxsize > 2**32 else 32


def rule_matches(rule: dict) -> bool:
    # Feature rules describe launcher abilities (demo, quickPlay, custom
    # resolution). None are enabled here, so a feature rule never matches -
    # otherwise the game would boot in demo mode.
    if "features" in rule:
        return False
    os_rule = rule.get("os")
    if not os_rule:
        return True
    name = os_rule.get("name", "")
    if name and name != HOST_OS:
        return False
    arch = os_rule.get("arch")
    if arch == "x86" and HOST_BITS != 32:
        return False
    if arch == "arm64" and HOST_ARCH not in ("aarch64", "arm64"):
        return False
    if arch == "x86_64" and HOST_ARCH not in ("x86_64", "amd64"):
        return False
    return True


def library_allowed(library: dict) -> bool:
    if not native_for_host(library):
        return False
    rules = library.get("rules")
    if not rules:
        return True
    allowed = False
    for rule in rules:
        if not rule_matches(rule):
            continue
        allowed = rule.get("action") == "allow"
    return allowed


def native_for_host(library: dict) -> bool:
    """Native jars come one per architecture under identical 'linux' rules.
    Only the host one may reach the classpath or the natives folder."""
    name = library.get("name", "")
    if ":natives-linux" not in name:
        return True
    arm64 = HOST_ARCH in ("aarch64", "arm64")
    if arm64:
        return name.endswith("natives-linux-arm64")
    return not name.endswith("-arm64")


def maven_path(name: str, base_url: str | None) -> tuple[str, str] | None:
    parts = name.split(":")
    if len(parts) < 3:
        return None
    group = parts[0].replace(".", "/")
    artifact, version = parts[1], parts[2]
    classifier = "-" + parts[3] if len(parts) > 3 else ""
    rel = f"{group}/{artifact}/{version}/{artifact}-{version}{classifier}.jar"
    root = base_url or "https://libraries.minecraft.net/"
    if not root.endswith("/"):
        root += "/"
    return rel, root + rel


def artifact_of(library: dict) -> tuple[str | None, str | None]:
    downloads = library.get("downloads") or {}
    artifact = downloads.get("artifact")
    if artifact:
        return artifact.get("path"), artifact.get("url")
    if library.get("name"):
        maven = maven_path(library["name"], library.get("url"))
        if maven:
            return maven
    return None, None


# ---------------------------------------------------------------- vanilla

def load_vanilla(game_dir: Path) -> dict:
    version_dir = game_dir / "versions" / MC_VERSION
    version_dir.mkdir(parents=True, exist_ok=True)
    version_json = version_dir / f"{MC_VERSION}.json"

    if not version_json.is_file():
        step("resolving Minecraft " + MC_VERSION)
        manifest = http_json(MANIFEST_URL)
        url = next(
            (entry["url"] for entry in manifest["versions"] if entry["id"] == MC_VERSION),
            None,
        )
        if not url:
            fail(f"Minecraft {MC_VERSION} is not in the manifest")
        download(url, version_json)

    return json.loads(version_json.read_text("utf-8"))


def install_client_jar(game_dir: Path, vanilla: dict) -> None:
    target = game_dir / "versions" / MC_VERSION / f"{MC_VERSION}.jar"
    if target.is_file() and target.stat().st_size > 1_000_000:
        return
    step("client jar")
    download(vanilla["downloads"]["client"]["url"], target)


def install_libraries(game_dir: Path, libraries: list[dict]) -> None:
    step("libraries")
    jobs: list[tuple[str, Path]] = []
    for library in libraries:
        if not library_allowed(library):
            continue
        path, url = artifact_of(library)
        if not path or not url:
            continue
        target = game_dir / "libraries" / path
        if target.is_file() and target.stat().st_size > 0:
            continue
        jobs.append((url, target))

        downloads = library.get("downloads") or {}
        classifiers = downloads.get("classifiers") or {}
        for classifier in native_classifiers(library):
            entry = classifiers.get(classifier)
            if entry:
                jobs.append((entry["url"], game_dir / "libraries" / entry["path"]))

    failed = download_parallel(jobs, workers=12, label="libraries")
    say(f"   libraries ok ({failed} failed)")


def native_classifiers(library: dict) -> list[str]:
    natives = library.get("natives") or {}
    classifier = natives.get(HOST_OS)
    return [classifier] if classifier else []


def native_files(library: dict) -> list[str]:
    """Relative jar paths that carry native binaries for this host."""
    files: list[str] = []
    downloads = library.get("downloads") or {}
    classifiers = downloads.get("classifiers") or {}
    for classifier in native_classifiers(library):
        entry = classifiers.get(classifier)
        if entry:
            files.append(entry["path"])
    name = library.get("name", "")
    if ":natives-linux" in name:
        artifact = (downloads.get("artifact") or {})
        if artifact.get("path"):
            files.append(artifact["path"])
    return files


def install_assets(game_dir: Path, vanilla: dict) -> None:
    index_info = vanilla["assetIndex"]
    index_id = index_info["id"]
    index_file = game_dir / "assets" / "indexes" / f"{index_id}.json"
    if not index_file.is_file():
        step("asset index")
        download(index_info["url"], index_file)

    index = json.loads(index_file.read_text("utf-8"))
    objects = index["objects"]
    jobs: list[tuple[str, Path]] = []
    for entry in objects.values():
        digest = entry["hash"]
        target = game_dir / "assets" / "objects" / digest[:2] / digest
        if target.is_file() and target.stat().st_size == entry["size"]:
            continue
        jobs.append((f"https://resources.download.minecraft.net/{digest[:2]}/{digest}", target))

    if not jobs:
        say(f"assets:  {len(objects)} objects, already complete")
        return
    say(f"assets:  {len(jobs)} of {len(objects)} objects to fetch")
    failed = download_parallel(jobs, workers=24, label="assets")
    say(f"assets:  done ({failed} failed)")


# ---------------------------------------------------------------- fabric

def install_fabric(game_dir: Path, loader: str | None) -> tuple[dict, str]:
    if not loader:
        versions = http_json(FABRIC_LOADER_API)
        if not versions:
            fail("Fabric loader list is empty")
        loader = versions[0]["loader"]["version"]
    say(f"fabric:  loader {loader}")

    profile = http_json(FABRIC_PROFILE_API.format(loader))
    version_id = f"fabric-loader-{loader}-{MC_VERSION}"
    version_dir = game_dir / "versions" / version_id
    version_dir.mkdir(parents=True, exist_ok=True)
    (version_dir / f"{version_id}.json").write_text(json.dumps(profile, indent=2), "utf-8")

    install_libraries(game_dir, profile.get("libraries", []))
    return profile, loader


# ---------------------------------------------------------------- mods

def jar_problem(jar: Path) -> str | None:
    """A jar that compiles is not necessarily a jar that boots. Old builds left
    in build/libs are picked up by name globs, and a jar whose mixin config names
    classes it does not contain kills Fabric on startup, so check before installing."""
    try:
        with zipfile.ZipFile(jar) as archive:
            names = set(archive.namelist())
            if "fabric.mod.json" not in names:
                return "no fabric.mod.json"
            meta = json.loads(archive.read("fabric.mod.json"))
            version = str(meta.get("version", ""))
            if "${" in version or not version:
                return f"unresolved version {version!r}"
            if "letoware" not in str(meta.get("id", "letoware")):
                return "not a LetoWare jar"
            for entry in meta.get("mixins", []):
                config = entry if isinstance(entry, str) else entry.get("config")
                if not config or config not in names:
                    continue
                block = json.loads(archive.read(config))
                package = block.get("package", "").replace(".", "/")
                for group in ("mixins", "client", "server"):
                    for mixin in block.get(group, []):
                        path = f"{package}/{mixin.replace('.', '/')}.class"
                        if path not in names:
                            return f"{config} names missing mixin {mixin}"
            return None
    except Exception as error:
        return f"unreadable: {error}"


def find_client_jar(explicit: str | None) -> Path:
    if explicit:
        jar = Path(explicit).expanduser().resolve()
        if not jar.is_file():
            fail(f"client jar not found: {jar}")
        problem = jar_problem(jar)
        if problem:
            fail(f"{jar.name} is not shippable: {problem}")
        return jar

    candidates: list[Path] = []
    for pattern in ("letoware-*.jar", "build/libs/letoware-*.jar", "../build/libs/letoware-*.jar"):
        candidates += [path for path in HERE.glob(pattern) if "sources" not in path.name]
    if not candidates:
        fail("no letoware-*.jar next to the script; pass --jar <path>")

    # Newest wins, but a jar that would crash the client is skipped outright
    # instead of being installed and debugged later.
    for jar in sorted(candidates, key=lambda path: path.stat().st_mtime, reverse=True):
        problem = jar_problem(jar)
        if problem:
            print(f"skip    {jar.name}: {problem}", file=sys.stderr, flush=True)
            continue
        return jar
    fail("no working letoware jar found next to the script")


def install_mods(game_dir: Path, jar: Path) -> None:
    mods = game_dir / "mods"
    mods.mkdir(parents=True, exist_ok=True)
    for stale in mods.glob("letoware-*.jar"):
        stale.unlink(missing_ok=True)
    shutil.copyfile(jar, mods / CLIENT_JAR_NAME)
    say(f"jar:     {mods / CLIENT_JAR_NAME}")

    if list(mods.glob("fabric-api-*.jar")):
        say("api:     already present")
        return
    try:
        versions = http_json(FABRIC_API_PROJECT)
        file = versions[0]["files"][0]
        target = mods / file["filename"]
        download(file["url"], target, timeout=600)
        say(f"api:     {target}")
    except Exception as error:
        fail(f"Fabric API download failed ({error}); the client will not load without it")


# ---------------------------------------------------------------- natives

def extract_natives(game_dir: Path, libraries: list[dict]) -> Path:
    natives = game_dir / "natives"
    natives.mkdir(parents=True, exist_ok=True)
    for library in libraries:
        if not library_allowed(library):
            continue
        exclude = (library.get("extract") or {}).get("exclude") or []
        for relative in native_files(library):
            archive = game_dir / "libraries" / relative
            if not archive.is_file():
                continue
            with zipfile.ZipFile(archive) as jar:
                for entry in jar.infolist():
                    if entry.is_dir():
                        continue
                    name = entry.filename
                    if any(name.startswith(pattern) for pattern in exclude):
                        continue
                    target = natives / name
                    # Larger files only come from natives, so a stale copy is fine
                    # unless it is missing; the game locks loaded ones anyway.
                    if target.exists() and target.stat().st_size == entry.file_size:
                        continue
                    target.parent.mkdir(parents=True, exist_ok=True)
                    if target.exists():
                        continue
                    with jar.open(entry) as source, open(target, "wb") as out:
                        shutil.copyfileobj(source, out)
    return natives


# ---------------------------------------------------------------- classpath + args

def build_classpath(game_dir: Path, vanilla: dict, fabric: dict) -> str:
    parts: list[str] = []
    client = game_dir / "versions" / MC_VERSION / f"{MC_VERSION}.jar"
    if client.is_file():
        parts.append(str(client))
    for library in vanilla.get("libraries", []) + fabric.get("libraries", []):
        if not library_allowed(library):
            continue
        path, _ = artifact_of(library)
        if not path:
            continue
        full = game_dir / "libraries" / path
        if full.is_file():
            parts.append(str(full))
    return ":".join(parts)


def collect_arguments(version: dict, group: str) -> list[str]:
    arguments = (version.get("arguments") or {}).get(group) or []
    out: list[str] = []
    for entry in arguments:
        if isinstance(entry, str):
            out.append(entry)
        elif isinstance(entry, dict) and library_allowed(entry) and "value" in entry:
            value = entry["value"]
            out.extend(value if isinstance(value, list) else [value])
    if not out and group == "game" and version.get("minecraftArguments"):
        out.extend(version["minecraftArguments"].split())
    return out


def substitute(value: str, variables: dict[str, str]) -> str:
    for key, replacement in variables.items():
        value = value.replace("${" + key + "}", replacement)
    return value


def offline_uuid(nick: str) -> str:
    digest = bytearray(hashlib.md5(f"OfflinePlayer:{nick}".encode()).digest())
    digest[6] = (digest[6] & 0x0F) | 0x30
    digest[8] = (digest[8] & 0x3F) | 0x80
    hexed = digest.hex()
    return f"{hexed[0:8]}-{hexed[8:12]}-{hexed[12:16]}-{hexed[16:20]}-{hexed[20:32]}"


def launch(game_dir: Path, java: Path, vanilla: dict, fabric: dict, version_id: str,
           nick: str, ram: int) -> int:
    natives = game_dir / "natives"
    variables = {
        "auth_player_name": nick,
        "version_name": version_id,
        "game_directory": str(game_dir),
        "assets_root": str(game_dir / "assets"),
        "game_assets": str(game_dir / "assets"),
        "assets_index_name": vanilla["assetIndex"]["id"],
        "auth_uuid": offline_uuid(nick),
        "auth_access_token": "0",
        "auth_session": "0",
        "clientid": "letoware",
        "auth_xuid": "0",
        "user_type": "legacy",
        "version_type": vanilla.get("type", "release"),
        "natives_directory": str(natives),
        "launcher_name": "LetoWare",
        "launcher_version": "2.0.0",
        "classpath": build_classpath(game_dir, vanilla, fabric),
        "classpath_separator": ":",
        "library_directory": str(game_dir / "libraries"),
    }

    command = [str(java), f"-Xmx{ram}M", f"-Xms{min(1024, ram)}M"]
    command.append(f"-Djava.library.path={natives}")
    command.append("-Dminecraft.launcher.brand=LetoWare")
    command.append("-Dminecraft.launcher.version=2.0.0")
    for raw in collect_arguments(vanilla, "jvm") + collect_arguments(fabric, "jvm"):
        command.append(substitute(raw, variables))

    command.append(fabric.get("mainClass") or vanilla["mainClass"])
    for raw in collect_arguments(vanilla, "game") + collect_arguments(fabric, "game"):
        command.append(substitute(raw, variables))

    # The client has to write its config next to the jar's game dir, and the
    # working directory is what resource packs and screenshots resolve against.
    say("")
    say(f"Starting Minecraft {MC_VERSION} as {nick} (offline account)")
    say(f"Folder:  {game_dir}")
    try:
        return subprocess.call(command, cwd=str(game_dir))
    except KeyboardInterrupt:
        return 0


# ---------------------------------------------------------------- main

def main() -> int:
    parser = argparse.ArgumentParser(description="LetoWare Linux launcher")
    parser.add_argument("--dir", help="game folder (auto-detected when omitted)")
    parser.add_argument("--nick", default=os.environ.get("LETO_NICK", "Player"),
                        help="offline player name (default: Player)")
    parser.add_argument("--ram", type=int, default=3072, help="max heap in MiB (default: 3072)")
    parser.add_argument("--loader", help="Fabric loader version (default: latest for 1.21.11)")
    parser.add_argument("--jar", help="client jar to install (default: next to this script)")
    parser.add_argument("--no-launch", action="store_true", help="install only")
    args = parser.parse_args()

    game_dir = find_game_dir(args.dir)
    game_dir.mkdir(parents=True, exist_ok=True)
    say(f"folder:  {game_dir}")
    if args.nick and not re.fullmatch(r"[A-Za-z0-9_]{3,16}", args.nick):
        fail("nick must be 3-16 characters, letters/digits/underscore")

    java = ensure_java(game_dir)
    vanilla = load_vanilla(game_dir)
    install_client_jar(game_dir, vanilla)
    install_libraries(game_dir, vanilla.get("libraries", []))
    install_assets(game_dir, vanilla)

    fabric, loader = install_fabric(game_dir, args.loader)
    version_id = f"fabric-loader-{loader}-{MC_VERSION}"

    extract_natives(game_dir, vanilla.get("libraries", []) + fabric.get("libraries", []))
    install_mods(game_dir, find_client_jar(args.jar))

    say("")
    say(f"version: {version_id}")
    if args.no_launch:
        say("install done, not starting the game")
        return 0
    return launch(game_dir, java, vanilla, fabric, version_id, args.nick, args.ram)


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except urllib.error.URLError as error:
        print(f"error: network: {error}", file=sys.stderr)
        raise SystemExit(1)
