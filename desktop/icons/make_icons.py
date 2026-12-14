#!/usr/bin/env python3
"""Desktop installer icons from the brand's PNG exports: the macOS squircle
(branding/png/icon/gatonet_icon_macos_1024.png, Apple's icon grid) and the round icon elsewhere
(branding/png/icon/gatonet_icon_round_512.png).

Writes desktop/icons/gatonet.icns (macOS), gatonet.ico (Windows) and gatonet.png (Linux).
macOS only (sips + iconutil); called by the branding skill's sync_brand.sh. Never edit the outputs.
"""
import pathlib
import shutil
import struct
import subprocess
import tempfile

ROOT = pathlib.Path(__file__).resolve().parents[2]
SRC = ROOT / "branding/png/icon/gatonet_icon_round_512.png"
MAC = ROOT / "branding/png/icon/gatonet_icon_macos_1024.png"
OUT = ROOT / "desktop/icons"


def resized(src: pathlib.Path, size: int, dst: pathlib.Path) -> bytes:
    subprocess.run(["sips", "-z", str(size), str(size), str(src), "--out", str(dst)], check=True, capture_output=True)
    return dst.read_bytes()


def main() -> None:
    with tempfile.TemporaryDirectory() as tmp:
        tmp = pathlib.Path(tmp)
        # macOS: an .iconset folder → iconutil.
        iconset = tmp / "gatonet.iconset"
        iconset.mkdir()
        for size in (16, 32, 128, 256, 512):
            resized(MAC, size, iconset / f"icon_{size}x{size}.png")
            resized(MAC, size * 2, iconset / f"icon_{size}x{size}@2x.png")
        subprocess.run(["iconutil", "-c", "icns", str(iconset), "-o", str(OUT / "gatonet.icns")], check=True)
        # Windows: an .ico whose entries are PNGs (supported since Vista); no image library needed.
        sizes = (16, 24, 32, 48, 64, 128, 256)
        images = [resized(SRC, s, tmp / f"ico_{s}.png") for s in sizes]
        header = struct.pack("<HHH", 0, 1, len(images))
        offset = 6 + 16 * len(images)
        entries = b""
        for size, data in zip(sizes, images):
            dim = 0 if size == 256 else size  # 0 means 256 in the ICO directory
            entries += struct.pack("<BBBBHHII", dim, dim, 0, 0, 1, 32, len(data), offset)
            offset += len(data)
        (OUT / "gatonet.ico").write_bytes(header + entries + b"".join(images))
    # Linux: the 512 px PNG as is.
    shutil.copyfile(SRC, OUT / "gatonet.png")
    print("desktop icons:", ", ".join(p.name for p in sorted(OUT.glob("gatonet.*"))))


if __name__ == "__main__":
    main()
