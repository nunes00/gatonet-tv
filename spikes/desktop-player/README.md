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

### First CI run (2026-12-14) — PASS on all four
[Run 49353887725](https://github.com/nunes00/gatonet-tv/actions/runs/49353887725), 12 s per stream, no GPU on the runners:

| Runner | libVLC | Control HLS | GloboNews | Rede Vida | TV Cultura |
|---|---|---|---|---|---|
| Linux x64 (Ubuntu, apt) | 3.0.23 | 32.1 fps · 425 ms | 29.8 fps · 361 ms | 30.0 fps · 220 ms | no video |
| Windows x64 (Server 2025, Chocolatey) | 3.0.24 | 31.7 fps · 733 ms | 30.1 fps · 311 ms | 30.1 fps · 331 ms | no video |
| macOS arm64 (Homebrew) | 3.0.24 | 27.1 fps · 1030 ms | 27.7 fps · 571 ms | 29.4 fps · 417 ms | no video |
| macOS Intel x64 (Homebrew) | 3.0.24 | 28.4 fps · 1112 ms | 27.7 fps · 217 ms | 28.8 fps · 236 ms | no video |

(ms = time to first frame.) TV Cultura gave no video on the M1 as well, so it's the stream, not the platform.
Findings for the real port:
- **Decoder padding:** software decoders report 1920×**1090** / 1280×**738** (hardware on the M1: 1088 / 720).
  The real player must crop to the visible size, or a strip of garbage shows at the bottom edge.
- The Windows console printed `·` as `�` (cp1252): keep log text ASCII or force UTF-8 stdout.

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
