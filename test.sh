#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"; mkdir -p build/test
javac -encoding UTF-8 -d build/test app/src/main/java/app/sobrio/launcher/Logic.java tests/LogicTest.java
java -cp build/test app.sobrio.launcher.LogicTest
