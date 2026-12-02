#!/usr/bin/env bash
# Regenerates every GatoNet TV brand asset and copies the Android resources into the app.
# Run from the project root:
#   .claude/skills/gatonet-branding/scripts/sync_brand.sh          # SVG + XML + board, copy res
#   .claude/skills/gatonet-branding/scripts/sync_brand.sh --png    # + PNG exports (needs Google Chrome)
set -euo pipefail
python3 branding/build_brand.py "$@"
src=branding/android/res
dst=app/src/main/res
# Only the generated files: never touch other resources of the app.
( cd "$src" && find . -type f -name '*.xml' ) | while read -r f; do
  mkdir -p "$dst/$(dirname "$f")"
  if ! cmp -s "$src/$f" "$dst/$f"; then cp "$src/$f" "$dst/$f"; echo "updated: $dst/${f#./}"; fi
done
echo "ok — if the name or icon changed, bump versionCode in app/build.gradle.kts"
