#!/usr/bin/env bash
# LetoWare Linux installer.
#
# The mod jar is universal - Fabric loads the same file on Windows and Linux.
# What is Windows-only is LetoWareLoader.exe, so this script does that job with
# the tools a Linux box already has: the official Fabric installer, one JDK, and
# curl.
#
# Usage:
#   ./install-linux.sh                 # install into ~/.minecraft
#   ./install-linux.sh --dir ~/.local/share/PrismLauncher/instances/larp/.minecraft
#   ./install-linux.sh --dir <mc> --loader 0.16.10
#
# It never deletes anything: the mod jar is replaced, the Fabric profile is
# written by Fabric's own installer, and mods you already have are left alone.

set -euo pipefail

MC_VERSION="1.21.11"
MC_DIR="${HOME}/.minecraft"
LOADER_VERSION=""
JAR=""

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"

usage() {
    sed -n '2,18p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'
    exit "${1:-0}"
}

while [ $# -gt 0 ]; do
    case "$1" in
        --dir) MC_DIR="$2"; shift 2 ;;
        --loader) LOADER_VERSION="$2"; shift 2 ;;
        --jar) JAR="$2"; shift 2 ;;
        -h|--help) usage 0 ;;
        *) echo "unknown argument: $1" >&2; usage 2 ;;
    esac
done

say() { printf '%s\n' "$*"; }
die() { printf 'error: %s\n' "$*" >&2; exit 1; }

command -v curl >/dev/null || die "curl is required"
command -v python3 >/dev/null || die "python3 is required (json parsing)"

# ------------------------------------------------------------------ java

java_major() {
    "$1" -version 2>&1 | awk -F'"' '/version/ {print $2}' |
        awk -F. '{ if ($1 == "1") print $2; else print $1 }'
}

JAVA_BIN=""
for candidate in "${JAVA_HOME:-}/bin/java" "$(command -v java 2>/dev/null || true)"; do
    [ -n "$candidate" ] && [ -x "$candidate" ] || continue
    major="$(java_major "$candidate")"
    if [ -n "$major" ] && [ "$major" -ge 21 ]; then
        JAVA_BIN="$candidate"
        break
    fi
done
[ -n "$JAVA_BIN" ] || die "java 21+ not found. install a JDK (e.g. pacman -S jdk21-openjdk) or set JAVA_HOME"
say "java:   $JAVA_BIN ($(java_major "$JAVA_BIN"))"

# ------------------------------------------------------------------ paths

mkdir -p "$MC_DIR/mods"
MC_DIR="$(cd "$MC_DIR" && pwd)"
say "target: $MC_DIR"

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

# ------------------------------------------------------------------ fabric

if [ -z "$LOADER_VERSION" ]; then
    LOADER_VERSION="$(curl -sSL --max-time 30 \
        "https://meta.fabricmc.net/v2/versions/loader/${MC_VERSION}" |
        python3 -c 'import json,sys; print(json.load(sys.stdin)[0]["loader"]["version"])')" ||
        die "could not resolve a Fabric loader version for ${MC_VERSION}"
fi
say "fabric: loader ${LOADER_VERSION}"

INSTALLER_VERSION="$(curl -sSL --max-time 30 https://meta.fabricmc.net/v2/versions/installer |
    python3 -c 'import json,sys; print(json.load(sys.stdin)[0]["version"])')" ||
    die "could not resolve the Fabric installer version"

INSTALLER="${WORK}/fabric-installer.jar"
curl -sSL --max-time 180 -o "$INSTALLER" \
    "https://maven.fabricmc.net/net/fabricmc/fabric-installer/${INSTALLER_VERSION}/fabric-installer-${INSTALLER_VERSION}.jar" ||
    die "could not download the Fabric installer"

"$JAVA_BIN" -jar "$INSTALLER" client \
    -dir "$MC_DIR" \
    -mcversion "$MC_VERSION" \
    -loader "$LOADER_VERSION" \
    -noprofile

# --------------------------------------------------------------- mod + api

if [ -z "$JAR" ]; then
    # Prefer the jar sitting next to this script, so a release folder installs
    # itself without knowing the build directory layout.
    JAR="$(find "$SCRIPT_DIR" -maxdepth 2 -name 'letoware-*.jar' ! -name '*sources*' \
        -printf '%T@ %p\n' 2>/dev/null | sort -nr | head -1 | cut -d' ' -f2-)"
fi
[ -n "$JAR" ] && [ -f "$JAR" ] || die "no letoware jar found; pass --jar <path> or drop it next to this script"

# A jar already in mods from an older build is replaced, never duplicated: two
# copies of the same mod make Fabric refuse the whole load with a duplicate-id
# crash that reads like a broken install.
find "$MC_DIR/mods" -maxdepth 1 -name 'letoware-*.jar' -delete
cp -f "$JAR" "$MC_DIR/mods/letoware-2.0.0.jar"
say "mod:    $(basename "$JAR") -> mods/letoware-2.0.0.jar"

if ! find "$MC_DIR/mods" -maxdepth 1 -name 'fabric-api-*.jar' | grep -q .; then
    API_VERSION="$(curl -sSL --max-time 30 \
        "https://api.modrinth.com/v2/project/fabric-api/version?game_versions=%5B%22${MC_VERSION}%22%5D&loaders=%5B%22fabric%22%5D" |
        python3 -c 'import json,sys; print(json.load(sys.stdin)[0]["version_number"])')" ||
        die "could not resolve Fabric API for ${MC_VERSION}"
    API_URL="https://cdn.modrinth.com/data/P7dR8mSH/versions/"
    API_FILE="$(curl -sSL --max-time 30 \
        "https://api.modrinth.com/v2/project/fabric-api/version?game_versions=%5B%22${MC_VERSION}%22%5D&loaders=%5B%22fabric%22%5D" |
        python3 -c 'import json,sys; print(json.load(sys.stdin)[0]["files"][0]["url"])')" ||
        die "could not resolve the Fabric API download"
    curl -sSL --max-time 180 -o "$MC_DIR/mods/fabric-api-${API_VERSION}.jar" "$API_URL" ||
        die "could not download Fabric API"
    say "api:    fabric-api-${API_VERSION}.jar"
else
    say "api:    already present"
fi

say ""
say "Done. Start the 'fabric-loader-${LOADER_VERSION}-${MC_VERSION}' profile in your launcher."
say "Config and skins land in ${MC_DIR}/config/letoware on first run."
