<p align="center">
  <img src="branding/logo/gatonet_tv_stacked_transparent.svg" alt="GatoNet TV" width="200">
</p>

<p align="center">
  A native IPTV player for <b>Android TV / Google TV</b>.<br>
  Remote-first, local-first: no account, no ads, no strings attached.
</p>

---

## What it does
- **Any M3U playlist** and an optional **XMLTV guide** (plain or gzipped), set in Settings.
- **One list, every channel**, each with its own 2.5 h timeline; the focused channel shows what's on and plays in the corner.
- **Opens instantly, even offline**: list and guide are cached on the device and refreshed in the background; a broken download never wipes the previous one.
- **A player that doesn't give up** (Media3/ExoPlayer, HLS and DASH): automatic reconnection, stall watchdog, clear "channel unavailable" errors.
- **Favorites** (hold OK), **categories**, **search** by name or number.
- **English and Portuguese**, following the device language or picked in Settings.

GatoNet TV is a player and **hosts no content**. To get started it suggests [iptv-org](https://github.com/iptv-org/iptv)'s
public list of Brazilian free-to-air channels and the [tv-guia-br](https://github.com/marcelinollima/tv-guia-br) guide:
third-party projects we don't control. Replace them with your own in Settings. Whatever list you use, you're
responsible for having the right to watch what's in it.

## Privacy
No backend, no account, no analytics. The app talks only to the playlist and guide set in Settings (the suggested ones or yours) and to their streams.

## Install
Download `GatoNetTV.apk` from the [latest release](../../releases/latest) and sideload it
(the *Downloader* app on the TV, or `adb install GatoNetTV.apk`). Android 6.0+.

## Build
JDK 17+ and the Android SDK (compileSdk 36):

```bash
./gradlew :app:assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest    # JVM unit tests
```

More in [`RUNNING.md`](RUNNING.md) (emulator, install) and [`CLAUDE.md`](CLAUDE.md) (architecture, decisions, tests).

## Project page
The page lives in [`site/`](site/) and is published to GitHub Pages by
[`.github/workflows/pages.yml`](.github/workflows/pages.yml). Preview it locally with `site/build.sh`
and open `build/site/index.html`.

## Brand
Identity, palette and usage rules: [`branding/BRAND_GUIDE.md`](branding/BRAND_GUIDE.md).

## License
GatoNet TV is free software, released under the [GNU General Public License v3.0](LICENSE): you can use,
study, change and share it, and anyone who distributes a modified version must publish its source under
the same license.

The license covers the code. The **GatoNet TV name and the cat logo** are the project's identity: a modified
version you distribute must use its own name and logo, so nobody mistakes it for the original app.
