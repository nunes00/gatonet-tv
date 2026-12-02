"""Coverage of XMLTV sources against the tvg-ids of an M3U playlist.
Usage: python3 -I coverage.py <playlist.m3u> <dir_with_.bin> <sources.txt>
"id" match = the app's rule (@feed suffix stripped from playlist and guide, exact comparison).
"name" match = normalized name (no resolution/[tags], lowercase, alphanumeric only) — the
potential if the app also matched by name. "now" = matched channel with a programme on air
right now; "24h" = with programming covering the next 24h."""
import calendar, gzip, io, re, sys, time, unicodedata
import xml.etree.ElementTree as ET
from pathlib import Path

def norm_name(s):
    s = re.sub(r'\[.*?\]|\(.*?\)', ' ', s or '')
    s = unicodedata.normalize('NFKD', s).encode('ascii', 'ignore').decode().lower()
    s = re.sub(r'\b(hd|fhd|sd|uhd|4k|tv|canal|br|brasil|brazil)\b', ' ', s)
    return re.sub(r'[^a-z0-9]', '', s)

def playlist(path):
    chans = []
    for line in open(path, encoding='utf-8', errors='replace'):
        if line.startswith('#EXTINF'):
            m = re.search(r'tvg-id="([^"]*)"', line)
            tid = (m.group(1) if m else '').split('@')[0].strip()
            name = line.rsplit(',', 1)[-1].strip()
            chans.append((tid, name))
    return chans

def parse_time(v):
    m = re.match(r'(\d{14})\s*([+-]\d{4})?', v or '')
    if not m: return None
    t = time.strptime(m.group(1), '%Y%m%d%H%M%S')
    secs = calendar.timegm(t)
    if m.group(2):
        off = int(m.group(2)); sign = 1 if off >= 0 else -1; off = abs(off)
        secs -= sign * ((off // 100) * 3600 + (off % 100) * 60)
    return secs

def load(path):
    raw = path.read_bytes()
    if raw[:2] == b'\x1f\x8b': raw = gzip.decompress(raw)
    names, progs = {}, {}
    for _, el in ET.iterparse(io.BytesIO(raw), events=('end',)):
        if el.tag == 'channel':
            names[el.get('id')] = [d.text or '' for d in el.findall('display-name')]
            el.clear()
        elif el.tag == 'programme':
            s, e = parse_time(el.get('start')), parse_time(el.get('stop'))
            if s and e and e > s:
                progs.setdefault(el.get('channel'), []).append((s, e))
            el.clear()
    return names, progs

def main(m3u, d, sources):
    now = time.time()
    chans = playlist(m3u)
    ids = {t for t, _ in chans if t}
    print(f'playlist: {len(chans)} channels, {len(ids)} with tvg-id\n')
    hdr = f"{'source':<20}{'chans':>7}{'progs':>8}{'id':>5}{'id%':>6}{'now':>7}{'24h':>5}{'name':>6}  span (min→max)   id format"
    print(hdr); print('-' * len(hdr))
    for line in open(sources):
        name, _ = line.strip().split('|', 1)
        p = Path(d) / f'{name}.bin'
        try:
            names, progs = load(p)
        except Exception as ex:
            print(f'{name:<20} ERROR: {type(ex).__name__}: {str(ex)[:60]}'); continue
        src_ids = set(names) | set(progs)
        merged = {}  # app rule: strip the "@feed" from the guide id too
        for i in src_ids:
            merged.setdefault(i.split('@')[0], []).extend(progs.get(i, []))
        hit = ids & set(merged)
        on_now = {i for i in hit if any(s <= now < e for s, e in merged[i])}
        day = {i for i in hit if any(e >= now + 86400 for s, e in merged[i])}
        src_names = {norm_name(n) for ns in names.values() for n in ns} - {''}
        by_name = {n for t, n in chans if norm_name(n) in src_names}
        allp = [x for v in progs.values() for x in v]
        span = (time.strftime('%d/%m %Hh', time.gmtime(min(s for s, _ in allp))) + '→' +
                time.strftime('%d/%m %Hh', time.gmtime(max(e for _, e in allp)))) if allp else '-'
        sample = next(iter(sorted(src_ids)), '')
        print(f'{name:<20}{len(src_ids):>7}{len(allp):>8}{len(hit):>5}{100*len(hit)/len(ids):>5.0f}%{len(on_now):>7}{len(day):>5}{len(by_name):>6}  {span:<16} {sample[:28]}')
    print(f'\n(now = {time.strftime("%d/%m %H:%M UTC", time.gmtime(now))})')

main(*sys.argv[1:])
