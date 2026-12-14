#!/usr/bin/env bash
# LetoWare Linux - one command, no third-party launcher.
#
# Finds the Minecraft folder, downloads a private Java 21 if the machine has
# none, installs Minecraft 1.21.11 + Fabric Loader straight from Mojang and
# Fabric, drops the client jar and Fabric API into mods and starts the game with
# an offline account (nick only, no Microsoft login, no license check).
#
# Usage:
#   ./install-linux.sh                  # auto-detect folder, nick Player, start
#   ./install-linux.sh --nick Steve     # own nick
#   ./install-linux.sh --dir ~/mc       # own game folder
#   ./install-linux.sh --no-launch      # install only, do not start
#   ./install-linux.sh --ram 4096       # max heap in MiB
#
# Everything lives in the game folder: mods, libraries, assets, a private JRE in
# <folder>/.letoware/jre. Nothing outside it is touched, and older
# letoware-*.jar copies are replaced rather than duplicated.

set -euo pipefail

ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"

die() { printf 'error: %s\n' "$*" >&2; exit 1; }

command -v python3 >/dev/null || die "python3 is required (pacman -S python / apt install python3)"

PY_MAJOR="$(python3 -c 'import sys; print(sys.version_info[0])')"
PY_MINOR="$(python3 -c 'import sys; print(sys.version_info[1])')"
if [ "$PY_MAJOR" -lt 3 ] || { [ "$PY_MAJOR" -eq 3 ] && [ "$PY_MINOR" -lt 8 ]; }; then
    die "python 3.8+ is required (found ${PY_MAJOR}.${PY_MINOR})"
fi

[ -f "${ROOT}/letoware.py" ] || die "letoware.py is missing next to this script"

exec python3 "${ROOT}/letoware.py" "$@"
