#!/usr/bin/env bash
# Cross-build LetoWareLoader.exe on Linux.
#
# The release build on Windows is build-deploy.ps1 (csc.exe from .NET Framework).
# This script produces the same exe from a Linux box: .NET SDK + Roslyn + net48
# reference assemblies from NuGet. net48 keeps the loader runnable on the .NET
# Framework that ships with Windows 10/11.
#
# Usage:
#   ./build-loader-linux.sh
#   DOTNET=/usr/bin/dotnet ./build-loader-linux.sh
#
# Needs: .NET SDK 8+ and the mod jar in build/libs.

set -euo pipefail

ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
DOTNET="${DOTNET:-$HOME/.dotnet/dotnet}"

[ -x "$DOTNET" ] || DOTNET="$(command -v dotnet || true)"
[ -n "$DOTNET" ] && [ -x "$DOTNET" ] || {
    echo "error: dotnet not found; install the .NET SDK or pass DOTNET=<path>" >&2
    exit 1
}

JAR="$(find "$ROOT/build/libs" -maxdepth 1 -name 'letoware-*.jar' ! -name '*sources*' \
    -printf '%T@ %p\n' 2>/dev/null | sort -nr | head -1 | cut -d' ' -f2-)"
[ -n "$JAR" ] || { echo "error: no letoware jar in build/libs - run ./build.sh build first" >&2; exit 1; }

mkdir -p "$ROOT/Loader/payload"
cp -f "$JAR" "$ROOT/Loader/payload/letoware.jar"
echo "payload: $(basename "$JAR")"

export DOTNET_CLI_TELEMETRY_OPTOUT=1 DOTNET_NOLOGO=1
"$DOTNET" build "$ROOT/Loader/linux-build/LetoWareLoader.csproj" -c Release -v minimal

OUT="$ROOT/Loader/linux-build/bin/Release/net48/LetoWareLoader.exe"
[ -f "$OUT" ] || { echo "error: build produced no exe" >&2; exit 1; }
cp -f "$OUT" "$ROOT/LetoWareLoader.exe"
echo "done: LetoWareLoader.exe ($(stat -c%s "$ROOT/LetoWareLoader.exe") bytes)"
