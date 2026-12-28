#!/usr/bin/env bash
# Dibuja en build/preview-*.png las tarjetas con el código real de la app.
set -euo pipefail
cd "$(dirname "$0")"; S=app/src/main/java/app/sobrio/launcher; mkdir -p build/pv
javac -encoding UTF-8 -d build/pv tests/preview/android/graphics/*.java $S/{Logic,DotFont,CardData,CardArt}.java tests/preview/Preview.java
java -Djava.awt.headless=true -cp build/pv app.sobrio.launcher.Preview
