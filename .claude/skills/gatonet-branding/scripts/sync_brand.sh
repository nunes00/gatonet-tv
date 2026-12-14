#!/usr/bin/env bash
# Regenerates every GatoNet TV brand asset and copies the Android resources into the app and :ui.
# Run from the project root:
#   .claude/skills/gatonet-branding/scripts/sync_brand.sh          # SVG + XML + board, copy res
#   .claude/skills/gatonet-branding/scripts/sync_brand.sh --png    # + PNG exports (needs Google Chrome)
set -euo pipefail
python3 branding/build_brand.py "$@"
src=branding/android/res
# Launcher assets (icon, banner) belong to the app; the drawings used on screens (brand_*) to the
# shared :ui module's Android resources.
app_res=app/src/main/res
ui_res=ui/src/androidMain/res
# Only the generated files: never touch other resources.
( cd "$src" && find . -type f -name '*.xml' ) | while read -r f; do
  case "$(basename "$f")" in brand_*) dst=$ui_res ;; *) dst=$app_res ;; esac
  mkdir -p "$dst/$(dirname "$f")"
  if ! cmp -s "$src/$f" "$dst/$f"; then cp "$src/$f" "$dst/$f"; echo "updated: $dst/${f#./}"; fi
done
# The desktop draws the same screen vectors as Compose resources.
desk=ui/src/desktopMain/composeResources/drawable
mkdir -p "$desk"
for f in "$src"/drawable/brand_*.xml; do
  if ! cmp -s "$f" "$desk/$(basename "$f")"; then cp "$f" "$desk/"; echo "updated: $desk/$(basename "$f")"; fi
done
# Desktop installer icons (.icns/.ico/.png) from the round icon PNG (macOS tools).
if [ -f branding/png/icon/gatonet_icon_round_512.png ] && command -v iconutil >/dev/null; then
  python3 desktop/icons/make_icons.py
fi
echo "ok — if the name or icon changed, bump versionCode in app/build.gradle.kts"
