# EPG (XMLTV) sources for Brazil — evaluation from 2026-11-21

Measured against the default playlist (`iptv-org` BR, **399 channels**, all with a `tvg-id`).
"Matched" = playlist channels with a guide, by the app's rule (tvg-id without the `@feed` suffix,
on **both** sides). "Now" = with a programme on air at measurement time; "24h" = with
programming covering the next 24h. Reproduce with:

```bash
curl -s <playlist> -o br.m3u   # download each source as <name>.bin into a folder
python3 -I .claude/skills/gatonet-smoke-emulator/scripts/epg_coverage.py br.m3u <folder> \
  .claude/skills/gatonet-smoke-emulator/scripts/epg_sources.txt
```

| Source | URL | Channels in guide | Matched | % | Now | 24h | Span |
|---|---|---:|---:|---:|---:|---:|---|
| **tv-guia-br** ⭐ (default since 2026-11-21) | `https://marcelinollima.github.io/tv-guia-br/guia.xml.gz` | 175 | **175** | **44%** | 152 | 85 | ~8 days |
| xmltv.live (default until 2026-11-21) | `https://xmltv.live/epg/br.xml.gz` | 519 | 69 | 17% | 69 | 69 | ~5 days |
| open-epg brazil1 | `https://www.open-epg.com/files/brazil1.xml.gz` | 801 | 12 | 3% | 11 | 3 | ~3 days |
| epgshare01 BR2 | `https://epgshare01.online/epgshare01/epg_ripper_BR2.xml.gz` | 97 | 8 | 2% | 7 | 7 | ~4 days |
| epgshare01 BR1 | `https://epgshare01.online/epgshare01/epg_ripper_BR1.xml.gz` | 266 | 1 | 0% | 1 | 1 | ~4 days |
| limaalef/BrazilTVEPG (epg, claro, vivoplay, globo, plutotv) | `raw.githubusercontent.com/limaalef/BrazilTVEPG/main/*.xml` | 32–166 | 0 | 0% | – | – | IDs by name ("A&E"); plutotv stuck on Oct 12 |
| lichrei vivoplay | `https://lichrei.github.io/epg-br/vivoplay.com.br.xml.gz` | 397 | 0 | 0% | – | – | own IDs ("lch102") |
| epg.pw BR | `https://epg.pw/xmltv/epg_BR.xml.gz` | 331 | 0 | 0% | – | – | numeric IDs |
| iptv-com/epg | `raw.githubusercontent.com/iptv-com/epg/main/guides/brazil.xml` | – | – | – | – | – | 404 (not published) |

- **tv-guia-br** is generated daily with iptv-org's own grabber for the iptv-org BR list —
  the same IDs as the playlist, but with a feed suffix (`AELatinAmerica.us@Brazil`).
  It only matches after the fix in `EpgIndex` (normalizes `@feed` on the guide keys too).
  Validated on the emulator: **164 channels with a guide in the app, 151 with a programme on air**.
- tv-guia-br ∪ xmltv.live = **190 channels (48%)**: 121 only in tv-guia-br, 15 only in xmltv.live, 54 in both.
- **xmltv.live**: the 403 on 2026-11-20 was temporary (on 11/21 it answered 200 for any
  User-Agent). Unstable source → good as a complement, not as the only one.
- Sources with name-based/numeric IDs would only help with name matching (not implemented);
  even so, the potential measured by name was low (≤ 137 channels, on tv-guia-br itself).
- Major channels in tv-guia-br: Record 8/10, Band 3/3, SporTV 2/2, GloboNews, CNN Brasil and
  BandNews ok; Globo 1/2, SBT 1/7, ESPN 1/3, Cultura 0/2 (xmltv.live covers part of these).
- Community sources with no SLA: re-evaluate periodically with the script above.
