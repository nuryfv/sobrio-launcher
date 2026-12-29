#!/usr/bin/env bash
# Draws the cards with the app's real drawing code into build/preview-*.png. No device needed.
# Usage: ./preview.sh [en|es]
set -euo pipefail
cd "$(dirname "$0")"; S=app/src/main/java/app/sobrio/launcher; mkdir -p build/pv
javac -encoding UTF-8 -d build/pv tests/preview/android/graphics/*.java $S/{Logic,DotFont,CardData,CardArt,GlassArt}.java tests/preview/Preview.java
java -Djava.awt.headless=true -Dlang="${1:-en}" -Dsans=Inter "-Dsans-serif-light=Inter Light" "-Dsans-serif-medium=Inter Medium" \
  -cp build/pv app.sobrio.launcher.Preview
