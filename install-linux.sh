#!/usr/bin/env bash
# LetoWare Linux installer.
#
# One command. Downloads a portable PrismLauncher, creates an isolated
# "LetoWare" instance on Fabric 1.21.11, puts the mod and Fabric API inside and
# starts the launcher. Prism downloads Minecraft itself on first launch if it is
# not present yet, including a matching Java runtime.
#
# Usage:
#   ./install-linux.sh                     # portable Prism in ~/LetoWare, then launch
#   ./install-linux.sh --no-launch         # set everything up, do not open the launcher
#   ./install-linux.sh --data ~/games/leto # put the portable Prism data somewhere else
#   ./install-linux.sh --vanilla           # install into ~/.minecraft with Fabric's installer
#   ./install-linux.sh --vanilla --dir ~/.local/share/PrismLauncher/instances/larp/.minecraft
#
# Nothing outside the chosen folders is touched, and older letoware-*.jar copies
# in mods are replaced rather than duplicated.

set -euo pipefail

MC_VERSION="1.21.11"
SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"

MODE="prism"
DATA_DIR="${HOME}/LetoWare/prism"
MC_DIR="${HOME}/.minecraft"
LOADER_VERSION=""
JAR=""
LAUNCH=1

usage() {
    sed -n '2,20p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'
    exit "${1:-0}"
}

while [ $# -gt 0 ]; do
    case "$1" in
        --data) DATA_DIR="$2"; shift 2 ;;
        --dir) MC_DIR="$2"; shift 2 ;;
        --loader) LOADER_VERSION="$2"; shift 2 ;;
        --jar) JAR="$2"; shift 2 ;;
        --vanilla) MODE="vanilla"; shift ;;
        --no-launch) LAUNCH=0; shift ;;
        -h|--help) usage 0 ;;
        *) echo "unknown argument: $1" >&2; usage 2 ;;
    esac
done

say() { printf '%s\n' "$*"; }
die() { printf 'error: %s\n' "$*" >&2; exit 1; }

command -v curl >/dev/null || die "curl is required"

command -v python3 >/dev/null || die "python3 is required (pacman -S python)"

# JSON field reader: one expression evaluated against the parsed body as `d`.
json() {
    python3 -c '
import json, sys
expr = sys.argv[1]
data = json.load(sys.stdin)
try:
    value = eval(expr, {"d": data, "data": data, "next": next, "len": len})
except Exception:
    value = None
print("" if value is None else value)
' "$1"
}

# --------------------------------------------------------------- mod + api

if [ -z "$JAR" ]; then
    JAR="$(find "$SCRIPT_DIR" -maxdepth 2 -name 'letoware-*.jar' ! -name '*sources*' \
        -printf '%T@ %p\n' 2>/dev/null | sort -nr | head -1 | cut -d' ' -f2-)"
fi
[ -n "$JAR" ] && [ -f "$JAR" ] || die "no letoware jar found; pass --jar <path> or drop it next to this script"
say "mod:     $(basename "$JAR")"

if [ -z "$LOADER_VERSION" ]; then
    LOADER_VERSION="$(curl -sSL --max-time 30 \
        "https://meta.fabricmc.net/v2/versions/loader/${MC_VERSION}" | json 'd[0]["loader"]["version"]')" ||
        die "could not resolve a Fabric loader version for ${MC_VERSION}"
fi
say "fabric:  loader ${LOADER_VERSION}"

install_mod() {
    local mods="$1"
    mkdir -p "$mods"
    find "$mods" -maxdepth 1 -name 'letoware-*.jar' -delete
    cp -f "$JAR" "$mods/letoware-2.0.0.jar"
    say "jar:     $mods/letoware-2.0.0.jar"

    if find "$mods" -maxdepth 1 -name 'fabric-api-*.jar' | grep -q .; then
        say "api:     already present"
        return
    fi
    local query api url
    query="https://api.modrinth.com/v2/project/fabric-api/version?game_versions=%5B%22${MC_VERSION}%22%5D&loaders=%5B%22fabric%22%5D"
    api="$(curl -sSL --max-time 30 -A "LetoWare-Installer/2.0.0" "$query" | json 'd[0]["version_number"]')" ||
        die "could not resolve Fabric API for ${MC_VERSION}"
    url="$(curl -sSL --max-time 30 -A "LetoWare-Installer/2.0.0" "$query" | json 'd[0]["files"][0]["url"]')" ||
        die "could not resolve the Fabric API download"
    [ -n "$api" ] && [ "$api" != "None" ] || die "could not resolve Fabric API for ${MC_VERSION}"
    curl -sSL --max-time 180 -A "LetoWare-Installer/2.0.0" -o "$mods/fabric-api-${api}.jar" "$url" ||
        die "could not download Fabric API"
    say "api:     fabric-api-${api}.jar"
}

# --------------------------------------------------------------- vanilla mode

java_major() {
    "$1" -version 2>&1 | awk -F'"' '/version/ {print $2}' |
        awk -F. '{ if ($1 == "1") print $2; else print $1 }'
}

find_java() {
    local candidate major
    for candidate in "${JAVA_HOME:-}/bin/java" "$(command -v java 2>/dev/null || true)"; do
        [ -n "$candidate" ] && [ -x "$candidate" ] || continue
        major="$(java_major "$candidate" || true)"
        if [ -n "$major" ] && [ "$major" -ge 21 ]; then
            printf '%s' "$candidate"
            return 0
        fi
    done
    return 1
}

run_vanilla() {
    local java_bin installer_version installer
    java_bin="$(find_java)" || die "java 21+ not found. pacman -S jdk21-openjdk, or use the default Prism mode"
    say "java:    $java_bin ($(java_major "$java_bin"))"

    mkdir -p "$MC_DIR/mods"
    MC_DIR="$(cd "$MC_DIR" && pwd)"
    say "target:  $MC_DIR"

    installer_version="$(curl -sSL --max-time 30 https://meta.fabricmc.net/v2/versions/installer |
        json 'd[0]["version"]')" || die "could not resolve the Fabric installer version"
    installer="$(mktemp -d)/fabric-installer.jar"
    curl -sSL --max-time 180 -o "$installer" \
        "https://maven.fabricmc.net/net/fabricmc/fabric-installer/${installer_version}/fabric-installer-${installer_version}.jar" ||
        die "could not download the Fabric installer"

    # -downloadMinecraft makes the installer pull the vanilla game files when
    # the folder is empty, so a machine with no Minecraft still ends up playable.
    "$java_bin" -jar "$installer" client \
        -dir "$MC_DIR" \
        -mcversion "$MC_VERSION" \
        -loader "$LOADER_VERSION" \
        -downloadMinecraft \
        -noprofile

    install_mod "$MC_DIR/mods"
    say ""
    say "Done. Open your launcher and start the 'fabric-loader-${LOADER_VERSION}-${MC_VERSION}' profile."
    say "Config and skins land in ${MC_DIR}/config/letoware on first run."
}

# --------------------------------------------------------------- prism mode

install_prism() {
    local arch root app data instance api url
    arch="$(uname -m)"
    [ "$arch" = "x86_64" ] || die "portable launcher is x86_64 only; use --vanilla on ${arch}"

    root="${DATA_DIR%/prism}"
    app="${root}/PrismLauncher.AppImage"
    data="${DATA_DIR}"

    mkdir -p "$root" "$data/instances"

    if [ ! -x "$app" ]; then
        say "launcher: downloading PrismLauncher"
        api="https://api.github.com/repos/PrismLauncher/PrismLauncher/releases/latest"
        url="$(curl -sSL --max-time 30 -A "LetoWare-Installer/2.0.0" "$api" |
            json 'next((a["browser_download_url"] for a in d["assets"] if a["name"].endswith(".AppImage") and "x86_64" in a["name"]), None)')"
        [ -n "$url" ] && [ "$url" != "None" ] || die "could not find a PrismLauncher AppImage in the latest release"
        curl -sSL --max-time 300 -A "LetoWare-Installer/2.0.0" -o "$app" "$url" ||
            die "could not download PrismLauncher"
        chmod +x "$app"
    else
        say "launcher: already present"
    fi

    instance="${data}/instances/LetoWare"
    mkdir -p "${instance}/.minecraft"
    cat > "${instance}/mmc-pack.json" <<EOF
{
    "components": [
        { "uid": "net.minecraft", "version": "${MC_VERSION}", "important": true },
        { "uid": "net.fabricmc.fabric-loader", "version": "${LOADER_VERSION}", "important": true }
    ],
    "formatVersion": 1
}
EOF
    cat > "${instance}/instance.cfg" <<EOF
InstanceType=OneSix
name=LetoWare
iconKey=default
EOF
    install_mod "${instance}/.minecraft/mods"

    say ""
    say "Instance: LetoWare ( Fabric ${LOADER_VERSION} / Minecraft ${MC_VERSION} )"
    say "Data:     ${data}"
    say "Prism downloads Minecraft and Java on first start if they are missing."

    if [ "$LAUNCH" = "1" ]; then
        say "Opening PrismLauncher..."
        if ! "$app" --appimage-version >/dev/null 2>&1; then
            say "(no FUSE available, running the AppImage unpacked)"
            APPIMAGE_EXTRACT_AND_RUN=1 exec "$app" --dir "$data" --launch "LetoWare"
        fi
        exec "$app" --dir "$data" --launch "LetoWare"
    fi
}

# --------------------------------------------------------------- main

case "$MODE" in
    vanilla) run_vanilla ;;
    *) install_prism ;;
esac
