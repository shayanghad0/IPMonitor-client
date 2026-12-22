#!/usr/bin/env bash
set -eu
base="$(cd "$(dirname "$0")/../.." && pwd)"
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
apk="${1:-$base/IPMonitor-1.7.1-Release.apk}"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -cp "$base/out/classes" -d "$out" "$base"/tests/startup/*.java
"$JAVA_HOME/bin/java" -ea -cp "$out:$base/out/classes" dev.mint.ipmonitor.release.StartupTest "$apk"
