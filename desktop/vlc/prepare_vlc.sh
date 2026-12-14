#!/usr/bin/env bash
# Puts libVLC + its plugins where the desktop installers embed them:
#   desktop/build/vlc-resources/<target>/vlc/…   (Compose's appResourcesRootDir, see desktop/build.gradle.kts)
#   desktop/build/vlc-resources/common/vlc-licenses/…
# At run time BundledVlc (desktop/src/main/kotlin/…/player/BundledVlc.kt) points vlcj at that folder.
#
# Usage: desktop/vlc/prepare_vlc.sh <target> [source]
#   target: macos-arm64 | macos-x64 | windows-x64 | linux-x64 (must match the machine building the installer)
#   source: macOS only, optional: a VLC.app to copy from (e.g. /Applications/VLC.app) instead of downloading
#
# macOS / Windows: VideoLAN's official build, checked against the .sha256 VideoLAN publishes.
# Linux: VideoLAN ships no Linux binaries, so the distribution's packages (apt, run on Ubuntu) plus the
# libraries they need, with their search path set to the bundle (patchelf).
set -euo pipefail

VLC_VERSION=3.0.24 # VideoLAN's builds (Windows, macOS); Linux gets the distribution's own 3.0.x
BASE=https://download.videolan.org/pub/videolan/vlc/$VLC_VERSION

target=${1:?target: macos-arm64 | macos-x64 | windows-x64 | linux-x64}
source=${2:-}
here=$(cd "$(dirname "$0")" && pwd)
root=$here/../build/vlc-resources
out=$root/$target/vlc
work=$here/../build/vlc-work/$target
rm -rf "$out" "$work"
mkdir -p "$out" "$work" "$root/common/vlc-licenses"
cp "$here"/licenses/* "$root/common/vlc-licenses/"

# Downloads $1 from VideoLAN into $work and checks it against VideoLAN's .sha256.
fetch() {
  local rel=$1 file
  file=$work/$(basename "$rel")
  curl -fsSL --retry 3 -o "$file" "$BASE/$rel"
  curl -fsSL --retry 3 -o "$file.sha256" "$BASE/$rel.sha256"
  local want got
  want=$(awk '{print $1}' "$file.sha256")
  got=$( (command -v sha256sum >/dev/null && sha256sum "$file" || shasum -a 256 "$file") | awk '{print $1}')
  [ "$want" = "$got" ] || { echo "checksum mismatch for $rel" >&2; exit 1; }
  echo "$file"
}

case $target in
  macos-arm64 | macos-x64)
    if [ -z "$source" ]; then
      arch=$([ "$target" = macos-arm64 ] && echo arm64 || echo intel64)
      dmg=$(fetch "macosx/vlc-$VLC_VERSION-$arch.dmg")
      mnt=$work/mnt
      mkdir -p "$mnt"
      hdiutil attach -nobrowse -readonly -mountpoint "$mnt" "$dmg" >/dev/null
      trap 'hdiutil detach "$mnt" >/dev/null 2>&1 || true' EXIT
      source=$mnt/VLC.app
    fi
    want_arch=$([ "$target" = macos-arm64 ] && echo arm64 || echo x86_64)
    lipo -archs "$source/Contents/MacOS/lib/libvlc.dylib" | grep -qw "$want_arch" ||
      { echo "$source is not a $want_arch build" >&2; exit 1; }
    # vlcj expects lib/libvlc.dylib + lib/libvlccore.dylib and finds the plugins in lib/../plugins.
    mkdir -p "$out/lib"
    cp -a "$source/Contents/MacOS/lib/"*.dylib "$out/lib/"
    cp -a "$source/Contents/MacOS/plugins" "$out/plugins"
    # VLC's own Cocoa interface: never used by an embedded player.
    rm -f "$out/plugins/libmacosx_plugin.dylib"
    ;;

  windows-x64)
    zip=$(fetch "win64/vlc-$VLC_VERSION-win64.zip")
    # Git Bash on the Windows runners has no unzip; 7-Zip is there.
    if command -v unzip >/dev/null; then unzip -q "$zip" -d "$work/zip"; else 7z x -bd -y -o"$work/zip" "$zip" >/dev/null; fi
    src=$work/zip/vlc-$VLC_VERSION
    # vlcj expects libvlc.dll + libvlccore.dll and finds the plugins in .\plugins.
    cp "$src/libvlc.dll" "$src/libvlccore.dll" "$out/"
    cp -r "$src/plugins" "$out/plugins"
    # VLC's own Qt and skins interfaces: never used by an embedded player (and the largest plugins).
    rm -rf "$out/plugins/gui"
    ;;

  linux-x64)
    sudo apt-get update -qq
    sudo apt-get install -y -qq --no-install-recommends libvlc5 libvlccore9 vlc-plugin-base vlc-plugin-video-output patchelf >/dev/null
    multiarch=/usr/lib/x86_64-linux-gnu
    cp -L "$multiarch"/libvlc.so.5 "$multiarch"/libvlccore.so.9 "$out/"
    cp -rL "$multiarch/vlc/plugins" "$out/plugins"
    rm -rf "$out/plugins/gui"
    dpkg-query -W -f='${Package} ${Version}\n' 'libvlc*' 'vlc-plugin-*' > "$root/common/vlc-licenses/packages.txt"
    # The version actually bundled (Ubuntu 22.04: 3.0.16), for the summary below.
    VLC_VERSION="$(dpkg-query -W -f='${Version}' libvlc5 | sed -E 's/^[0-9]+://; s/[-+~].*//') (Ubuntu)"
    # Libraries the plugins need that a desktop can't be counted on to have. The ones every desktop has
    # (glibc, graphics, audio servers, X11/Wayland, D-Bus…) stay out: bundling those breaks on other systems.
    keep_out='^(ld-linux|libc|libm|libdl|libpthread|librt|libresolv|libutil|libgcc_s|libstdc\+\+|libGL|libEGL|libGLX|libGLdispatch|libOpenGL|libdrm|libgbm|libvulkan|libX|libxcb|libwayland|libasound|libpulse|libdbus|libsystemd|libudev|libfontconfig|libfreetype|libexpat|libz)\.'
    find "$out" -name '*.so*' -type f | while read -r so; do ldd "$so" 2>/dev/null; done |
      awk '/=> \// {print $3}' | sort -u | while read -r dep; do
        name=$(basename "$dep")
        [[ $name =~ $keep_out ]] && continue
        [ -e "$out/$name" ] || cp -L "$dep" "$out/$name"
      done
    # Search path: the top folder holds libvlc + the libraries; plugins sit two levels below it.
    find "$out" -maxdepth 1 -name '*.so*' -type f -exec patchelf --set-rpath '$ORIGIN' {} \;
    find "$out/plugins" -name '*.so' -type f -exec patchelf --set-rpath '$ORIGIN/../..' {} \;
    ;;

  *)
    echo "unknown target: $target" >&2; exit 1 ;;
esac

echo "libVLC $VLC_VERSION for $target: $(du -sh "$out" | awk '{print $1}') in ${out#"$here/../"}"
