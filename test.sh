#!/usr/bin/env bash
# Run the pure-Java unit tests on the desktop JVM (no Android, no JUnit).
set -euo pipefail
cd "$(dirname "$0")"
JAVA_HOME="${JAVA_HOME:-/home/barc/tools/jdk17}"
SRC=java/com/wastetimeprotector
PURE=()
for f in Zone Situation UrlRules PageTracker Store Budget Budgets GuardBrain Challenge; do
    if [ -f "$SRC/$f.java" ]; then PURE+=("$SRC/$f.java"); fi
done
rm -rf out/test && mkdir -p out/test
"$JAVA_HOME/bin/javac" --release 17 -encoding UTF-8 -d out/test "${PURE[@]}" tests/com/wastetimeprotector/*.java
"$JAVA_HOME/bin/java" -cp out/test com.wastetimeprotector.RunAll
