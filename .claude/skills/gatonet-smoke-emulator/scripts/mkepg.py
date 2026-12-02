"""Generates a test XMLTV with the real tvg-ids of an M3U playlist.

Usage: python3 mkepg.py <playlist.m3u> <output.xml> [channel_count=8]
Creates 16 programmes of 30 min per channel, from 2h ago to 6h ahead (UTC), titled
"Test <Channel> #N" — easy to spot in a screenshot. Serve it with
`python3 -m http.server 8765 --bind 127.0.0.1` and use http://10.0.2.2:8765/<file> on the emulator.
"""
import re, sys, datetime as dt
m3u, out = sys.argv[1], sys.argv[2]
ids = []
for line in open(m3u, encoding='utf-8'):
    m = re.search(r'tvg-id="([^"]+)"', line)
    if m:
        cid = m.group(1).split('@')[0]
        if cid and cid not in ids: ids.append(cid)
ids = ids[:int(sys.argv[3]) if len(sys.argv) > 3 else 8]
now = dt.datetime.now(dt.timezone.utc).replace(minute=0, second=0, microsecond=0)
f = lambda t: t.strftime('%Y%m%d%H%M%S +0000')
with open(out, 'w', encoding='utf-8') as o:
    o.write('<?xml version="1.0" encoding="UTF-8"?>\n<tv>\n')
    for cid in ids:
        o.write(f'  <channel id="{cid}"><display-name>{cid}</display-name></channel>\n')
        t = now - dt.timedelta(hours=2)
        for i in range(16):
            e = t + dt.timedelta(minutes=30)
            o.write(f'  <programme start="{f(t)}" stop="{f(e)}" channel="{cid}"><title>Test {cid.split(".")[0]} #{i+1}</title></programme>\n')
            t = e
    o.write('</tv>\n')
print(ids)
