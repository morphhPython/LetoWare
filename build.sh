#!/usr/bin/env bash
# Local Linux build. The Windows scripts stay untouched - this box has no
# PowerShell and no Mojang mirror, so it runs the wrapper straight.
set -euo pipefail

cd "$(dirname "$0")"

JDK="${JDK_HOME:-$HOME/.local/jdk/jdk-25.0.5.1+2}"
if [ ! -d "$JDK" ]; then
    JDK="$(find "$HOME/.local/jdk" -maxdepth 1 -type d -name 'jdk-*' | head -1)"
fi
if [ ! -x "$JDK/bin/java" ]; then
    echo "no jdk found under ~/.local/jdk" >&2
    exit 1
fi

export JAVA_HOME="$JDK"
export PATH="$JAVA_HOME/bin:$PATH"
export GRADLE_OPTS="${GRADLE_OPTS:-} -Djava.net.preferIPv4Stack=true"

TASK="${1:-compileJava}"
shift || true

exec ./gradlew --console=plain -q "$TASK" "$@"
