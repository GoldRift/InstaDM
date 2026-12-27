#!/usr/bin/env bash
# Captures the README screenshots from the offline screenshot fixtures on the JVM,
# copies light/dark/two-pane into screenshots/, and updates the README gallery.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT="${OUT:-$ROOT/screenshots}"
ROBORAZZI_OUT="$ROOT/app/build/outputs/roborazzi/screenshots"
UPDATE_README="${UPDATE_README:-1}"

rm -rf "$ROBORAZZI_OUT"
"$ROOT/gradlew" -p "$ROOT" :app:testDebugUnitTest --rerun \
  --tests 'com.goldrift.instadm.screenshots.JvmLightScreenshotTest' \
  --tests 'com.goldrift.instadm.screenshots.JvmDarkScreenshotTest' \
  --tests 'com.goldrift.instadm.screenshots.JvmTwoPaneScreenshotTest' \
  -Proborazzi.test.record=true

copy_group() {
  local folder="$1" expected="$2" count
  count="$(find "$ROBORAZZI_OUT/$folder" -maxdepth 1 -name '*.png' -size +0c 2>/dev/null | wc -l | tr -d ' ')"
  if (( count != expected )); then
    echo "Expected $expected $folder screenshots, got $count." >&2
    exit 1
  fi
  rm -rf "$OUT/$folder"
  mkdir -p "$OUT/$folder"
  cp -R "$ROBORAZZI_OUT/$folder/." "$OUT/$folder/"
  echo "$folder: $count images"
}

copy_group light 24
copy_group dark 6
copy_group two-pane 2

if [[ "$UPDATE_README" == "1" ]]; then
  python3 "$ROOT/scripts/update-readme-screenshots.py" "$OUT" "$ROOT/README.md"
fi

echo
echo "Screenshots: $OUT"
if [[ "$UPDATE_README" == "1" ]]; then
  echo "README gallery updated"
fi
