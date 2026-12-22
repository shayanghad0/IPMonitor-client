#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
base="$(cd ../.. && pwd)"
classes="$(mktemp -d)"
trap 'rm -rf "$classes"' EXIT
CP="$classes:$base/out/classes:$base/vendor/config.jar:$base/vendor/xray.jar:$ANDROID_HOME/platforms/android-35/android.jar"
"$JAVA_HOME/bin/javac" -cp "$CP" -d "$classes" ./*.java
"$JAVA_HOME/bin/java" -ea -cp "$CP" dev.mint.ipmonitor.release.TestDisconnect
