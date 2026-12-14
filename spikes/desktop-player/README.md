# Desktop player spike (2026-12-14)

Question: can GatoNet TV's video live **inside** a Compose Desktop window with Compose drawn
over it (info bar, spinning ring, PiP in the guide)? That was the single risk deciding whether a
Kotlin Multiplatform desktop target (Windows, Linux, macOS x64/arm64) is worth it.

**Answer: yes.** libVLC (vlcj 4.12.1) decodes; its *callback video surface* hands each frame
as BGRA pixels, which become a Skia bitmap drawn by an ordinary Compose `Canvas` node.
No heavyweight AWT panel, so anything Compose draws can overlap the video.

Standalone build, not part of the Android app:

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
./gradlew -p spikes/desktop-player run --args="https://iptv-org.github.io/iptv/countries/br.m3u --only=GloboNews,RedeVida,TVCultura"
# --auto: 50 s scripted pass · --soak=N: zap every 30 s, toggle PiP every 60 s, quit after N s
```
Keys: ▲▼ zap · G guide (PiP) / fullscreen · F window fullscreen · Esc quit.
Needs VLC 3.x installed (vlcj finds `/Applications/VLC.app`); the shipped app would bundle libVLC.

## Results (MacBook, Apple Silicon, VLC 3.0.24 arm64, JDK 21)

| Metric | Result |
|---|---|
| Video delivered by VLC vs. frames shown by Compose | 30 fps / 30 fps, **0 dropped**, at 1280×720 and 1920×1088 |
| Compose frame rate with video + overlays | 117–120 fps (120 Hz display) |
| CPU (decode + copy + UI), whole process | ~45 % of one core playing; ~25 % while buffering |
| RSS over a 3 min soak with zaps and PiP toggles | 340–420 MB, stable (no leak); JVM heap 15–50 MB |
| Zap / failure | zap re-buffers in ~1–2 s; a dead server (AgroCanal) goes to error and the next zap recovers |

Seen in screenshots: 1080p GloboNews fullscreen with the Compose info bar and HUD over it;
the guide mock with the video as a 224×126 bordered PiP and the Compose spinning ring over the
last frame while the next channel buffers.

**Portability bonus:** the app's own `core/model` + `core/playlist` sources compile unchanged
for the desktop JVM (`build.gradle.kts` points at them); `M3uParser` parsed the 382-channel
playlist as-is.

## Cross-platform probe (CI)
`Probe.kt` is a headless run of the same vlcj callback surface (no window, no display): it decodes
a public HLS test stream (pass/fail control, ≥ 10 fps) plus a few playlist channels
(informational: IPTV servers may refuse datacenter IPs) and writes a table to the job summary.

```bash
./gradlew -p spikes/desktop-player probe -PprobeSeconds=12
```
`.github/workflows/desktop-probe.yml` runs it on Linux x64, Windows x64, macOS arm64 and macOS
Intel, each with VLC from the system package manager (apt, Chocolatey, Homebrew).

## Costs and caveats for the real port
- Two copies per frame (native buffer → `ByteArray` → Skia bitmap). Fine at 1080p30; 4K60 would
  want a direct copy into Skia pixel memory (or the libmpv OpenGL path).
- The UI loop polls on every vsync (`withFrameNanos`), so Compose redraws at display rate even
  when only video changes; the real app should only invalidate on a new frame.
- Hardware decoding through callbacks still copies back to the CPU; CPU on low-end Windows/Linux
  boxes is untested.
- Not tested here: Windows, Linux, Intel macOS, packaging with a bundled libVLC (~60–100 MB),
  audio output, audio-device switching and A/V sync (nobody listened during the run).
- vlcj is GPLv3 — compatible with this project's GPLv3 license.
