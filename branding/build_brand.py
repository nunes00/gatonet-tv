#!/usr/bin/env python3
"""GatoNet TV brand generator.

Builds every brand asset (SVG, Android vector drawables, PNG exports and the
HTML brand board) from code, so the geometry stays exact and reproducible.

    python3 branding/build_brand.py           # SVG + board
    python3 branding/build_brand.py --png     # also exports PNGs (needs Google Chrome)

All mascot geometry lives in a 108x108 canvas (the Android adaptive icon
layer). Centre (54,54); the launcher shows a 72-unit circle (r=36) and every
essential feature stays inside the 66-unit safe zone (r=33).
"""
from __future__ import annotations

import math
import pathlib
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parent

# ---------------------------------------------------------------- palette
# Taken from the app theme (ui/theme/Theme.kt) so brand and UI are one system.
BLUE = "#2176E0"      # primary accent (focus, current programme)
BLUE_DEEP = "#1A5FB8"  # pressed / shadow side of the accent
NAVY = "#0F1E33"      # optional depth tone (BlockLive family)
INK = "#08080A"       # the cat (darker than the app background)
BG = "#0E0E10"        # app background
SURFACE = "#17181B"   # app surface
HAIRLINE = "#2A2B30"
LIGHT = "#EDEEF0"     # onBackground: eye, skull, wordmark
MUTED = "#9A9CA3"     # secondary text / mouth / whiskers


def pt(cx, cy, r, deg):
    """Point on a circle; deg measured counter-clockwise from +x (screen y down)."""
    a = math.radians(deg)
    return (round(cx + r * math.cos(a), 2), round(cy - r * math.sin(a), 2))


def tangent(cx, cy, r, tx, ty, outer_left=True):
    """Tangent point on circle (cx,cy,r) seen from external point (tx,ty).
    Picks the tangent on the outer side (left side for a left ear)."""
    dx, dy = tx - cx, ty - cy
    d = math.hypot(dx, dy)
    base = math.atan2(dy, dx)
    off = math.acos(r / d)
    cands = [(cx + r * math.cos(base + k * off), cy + r * math.sin(base + k * off)) for k in (1, -1)]
    pick = min(cands, key=lambda p: p[0]) if outer_left else max(cands, key=lambda p: p[0])
    return (round(pick[0], 2), round(pick[1], 2))


def f(p):
    return f"{p[0]},{p[1]}"


# ------------------------------------------------------------ shared parts
def skull(cx, cy, s=1.0, fg=LIGHT, hole=INK):
    """Tiny skull-and-crossbones centred on (cx,cy); s scales it."""
    def P(x, y):
        return f"{round(cx + x * s, 2)},{round(cy + y * s, 2)}"
    w = round(1.05 * s, 2)
    return f"""
    <g stroke="{fg}" stroke-width="{w}" stroke-linecap="round">
      <line x1="{P(-3.4, 1.4).split(',')[0]}" y1="{P(-3.4, 1.4).split(',')[1]}" x2="{P(3.4, 4.6).split(',')[0]}" y2="{P(3.4, 4.6).split(',')[1]}"/>
      <line x1="{P(3.4, 1.4).split(',')[0]}" y1="{P(3.4, 1.4).split(',')[1]}" x2="{P(-3.4, 4.6).split(',')[0]}" y2="{P(-3.4, 4.6).split(',')[1]}"/>
    </g>
    <circle cx="{cx}" cy="{round(cy - 1.2 * s, 2)}" r="{round(2.7 * s, 2)}" fill="{fg}"/>
    <rect x="{round(cx - 1.55 * s, 2)}" y="{round(cy + 0.6 * s, 2)}" width="{round(3.1 * s, 2)}" height="{round(1.9 * s, 2)}" rx="{round(0.5 * s, 2)}" fill="{fg}"/>
    <circle cx="{round(cx - 1.0 * s, 2)}" cy="{round(cy - 1.1 * s, 2)}" r="{round(0.8 * s, 2)}" fill="{hole}"/>
    <circle cx="{round(cx + 1.0 * s, 2)}" cy="{round(cy - 1.1 * s, 2)}" r="{round(0.8 * s, 2)}" fill="{hole}"/>"""


def eye(cx, cy, r, lid_in, lid_out, look=-0.7, side=1, ink=INK, white=LIGHT, iris=BLUE):
    """Visible eye: white disc, blue iris, slit pupil, flat lid cutting the top.

    lid_in / lid_out are the lid heights (y) at the inner (nose) and outer edge.
    side = +1 when the eye is right of the nose.
    """
    xi, xo = cx - side * (r + 1), cx + side * (r + 1)
    ix = round(cx + look * side, 2)
    return f"""
    <circle cx="{cx}" cy="{cy}" r="{r}" fill="{white}"/>
    <circle cx="{ix}" cy="{round(cy + 0.5, 2)}" r="{round(r * 0.7, 2)}" fill="{iris}"/>
    <ellipse cx="{ix}" cy="{round(cy + 0.5, 2)}" rx="{round(r * 0.2, 2)}" ry="{round(r * 0.55, 2)}" fill="{ink}"/>
    <polygon points="{xi},{cy - r - 2} {xo},{cy - r - 2} {xo},{lid_out} {xi},{lid_in}" fill="{ink}"/>"""


# ------------------------------------------------------- direction A: Emblema
def dir_a(bg=BLUE, ink=INK, light=LIGHT, accent=BLUE, muted=MUTED, detail=True):
    """Round head (one circle) + ears raised from the circle; round eyepatch."""
    cx, cy, r = 54, 60, 25
    # same ear construction as the other directions: base on the head circle
    # at 150/104 degrees, tip at (-0.65r, -1.11r) from the centre
    Lt, Rt = (54 - 0.65 * r, 60 - 1.11 * r), (54 + 0.65 * r, 60 - 1.11 * r)
    L1, L2 = pt(cx, cy, r, 150), pt(cx, cy, r, 104)
    R1, R2 = pt(cx, cy, r, 30), pt(cx, cy, r, 76)
    strap0, strap1 = pt(cx, cy, r - 0.6, 57), pt(cx, cy, r - 0.6, 197)
    out = [f'<rect width="108" height="108" fill="{bg}"/>' if bg else ""]
    out.append(f"""
    <g fill="{ink}" stroke="{ink}" stroke-width="2.4" stroke-linejoin="round">
      <polygon points="{f(L1)} {f(Lt)} {f(L2)}"/>
      <polygon points="{f(R1)} {f(Rt)} {f(R2)}"/>
    </g>
    <circle cx="{cx}" cy="{cy}" r="{r}" fill="{ink}"/>""")
    if detail:
        out.append(f"""
    <path d="M{f(strap0)} Q52,47 {f(strap1)}" fill="none" stroke="{accent}" stroke-width="2.4"/>""")
    out.append(f"""
    <circle cx="43.5" cy="59" r="8.8" fill="{accent}"/>""")
    if detail:
        out.append(skull(43.5, 58.8, 1.0, ink, accent))
    out.append(eye(64.5, 59, 6.4, 57.3, 55.6, ink=ink, white=light, iris=accent))
    out.append(f"""
    <path d="M51.8,67.2 h4.4 l-2.2,2.5 z" fill="{light}" stroke="{light}" stroke-width="1" stroke-linejoin="round"/>
    <path d="M54,70.4 v1 M54,71.4 q-2.1,2 -4.2,0.3 M54,71.4 q2.6,1.8 5.2,-1.1" fill="none" stroke="{muted}" stroke-width="1.1" stroke-linecap="round"/>""")
    return "".join(out)


# ------------------------------------------------------ direction B: Outlaw
def dir_b(bg=SURFACE, ink=INK, light=LIGHT, accent=BLUE, muted=MUTED, detail=True):
    """The head is a ring + diagonal band: the eyepatch strap turns the whole
    face into a 'no entry' sign. Circle, diagonal, ears — one symbol."""
    cx, cy, r = 54, 58, 27
    ring = 3.0
    L1, L2, Lt = pt(cx, cy, r, 150), pt(cx, cy, r, 104), (36.5, 28.0)
    R1, R2, Rt = pt(cx, cy, r, 30), pt(cx, cy, r, 76), (71.5, 28.0)
    out = [f'<rect width="108" height="108" fill="{bg}"/>' if bg else ""]
    out.append(f"""
    <g fill="{ink}" stroke="{accent}" stroke-width="{ring}" stroke-linejoin="round">
      <polygon points="{f(L1)} {f(Lt)} {f(L2)}"/>
      <polygon points="{f(R1)} {f(Rt)} {f(R2)}"/>
    </g>
    <circle cx="{cx}" cy="{cy}" r="{r}" fill="{ink}" stroke="{accent}" stroke-width="{ring}"/>
    <circle cx="{cx}" cy="{cy}" r="{r - ring / 2}" fill="{ink}"/>""")
    # strap: a chord of the head circle, top-right -> left, through the patch
    s0, s1 = pt(cx, cy, r - 1, 52), pt(cx, cy, r - 1, 200)
    out.append(f"""
    <line x1="{s0[0]}" y1="{s0[1]}" x2="{s1[0]}" y2="{s1[1]}" stroke="{accent}" stroke-width="3.2"/>
    <circle cx="42.5" cy="58.5" r="9.2" fill="{accent}"/>""")
    if detail:
        out.append(skull(42.5, 58.2, 1.05, ink, accent))
    out.append(eye(65, 58, 6.8, 55.4, 55.4, look=-1.2, ink=ink, white=light, iris=accent))
    out.append(f"""
    <path d="M52,67.5 h4 l-2,2.3 z" fill="{light}" stroke="{light}" stroke-width=".9" stroke-linejoin="round"/>
    <path d="M54,70 v1.2 M54,71.2 q-2,1.6 -3.8,0 M54,71.2 q2.4,1.4 4.6,-1.4" fill="none" stroke="{muted}" stroke-width="1.1" stroke-linecap="round"/>""")
    return "".join(out)


# ---------------------------------------------------- direction C: Tough guy
def dir_c(bg=BLUE, ink=INK, light=LIGHT, accent=BLUE, muted=MUTED, detail=True):
    """Tomcat built from three circles: cranium + two jowls. Wide, heavy,
    street-smart; a bitten ear instead of pirate props."""
    out = [f'<rect width="108" height="108" fill="{bg}"/>' if bg else ""]
    cc, cr = (54, 53), 20
    L1, L2, Lt = pt(*cc, cr, 160), pt(*cc, cr, 112), (31.5, 30.0)
    R1, R2, Rt = pt(*cc, cr, 20), pt(*cc, cr, 68), (76.5, 30.0)
    out.append(f"""
    <g fill="{ink}" stroke="{ink}" stroke-width="2.6" stroke-linejoin="round">
      <polygon points="{f(L1)} {f(Lt)} {f(L2)}"/>
      <polygon points="{f(R1)} {f(Rt)} {f(R2)}"/>
    </g>
    <circle cx="{cc[0]}" cy="{cc[1]}" r="{cr}" fill="{ink}"/>
    <circle cx="43" cy="64.5" r="14.5" fill="{ink}"/>
    <circle cx="65" cy="64.5" r="14.5" fill="{ink}"/>
    <rect x="43" y="50" width="22" height="29" fill="{ink}"/>
    <polygon points="77.6,35 72.6,37.4 76.6,40.6" fill="{bg or BLUE}"/>""")
    out.append(f"""
    <path d="M30,52 L44,56.5 L71,39.5" fill="none" stroke="#1E2026" stroke-width="2.6" stroke-linejoin="round" stroke-linecap="round"/>
    <circle cx="44" cy="57" r="8.4" fill="#1E2026"/>""")
    if detail:
        out.append(skull(44, 57, 0.95, light, ink))
    out.append(eye(64.5, 57, 6.1, 56.2, 56.2, look=-0.4, ink=ink, white=light, iris=accent))
    out.append(f"""
    <path d="M51.8,64.8 h4.4 l-2.2,2.5 z" fill="{accent}" stroke="{accent}" stroke-width="1" stroke-linejoin="round"/>
    <path d="M49.5,70 q4.5,1.3 9.5,-1.6" fill="none" stroke="{muted}" stroke-width="1.2" stroke-linecap="round"/>""")
    if detail:
        dots = "".join(f'<circle cx="{x}" cy="{y}" r=".75" fill="{muted}"/>'
                       for x, y in [(43, 67), (45.5, 69.3), (42.6, 70.6), (65, 67), (62.5, 69.3), (65.4, 70.6)])
        out.append(dots)
    return "".join(out)




# =========================================================== FINAL: the cat
# Direction A ("Emblema") chosen. Every element hangs off one circle:
#   head   c=(54,60) r=25         ears  base on the head circle at 150/104 deg
#   patch  c=(43.5,59) r=8.8      eye   c=(64.5,59) r=6.4 (same row as patch)
#   strap  chord of the head circle (57 deg -> 197 deg), bent towards the crown
HEAD = (54, 60, 25)
PATCH = (43.5, 59, 8.8)
EYE = (64.5, 59, 6.4)
LEVELS = ("micro", "minimal", "standard", "expressive")


def ears(cx, cy, r):
    Lt, Rt = (cx - 0.65 * r, cy - 1.11 * r), (cx + 0.65 * r, cy - 1.11 * r)
    return ((pt(cx, cy, r, 150), Lt, pt(cx, cy, r, 104)),
            (pt(cx, cy, r, 30), Rt, pt(cx, cy, r, 76)))


PATCH_INK = "#1F2127"   # eyepatch: graphite, a step above the cat
STRAP_INK = "#2B2E36"
NOSE = "#8C909A"


NOSE_HI = NOSE        # no-mouth version: same grey as v1, larger nose
WHISKERS_L = "M45.5,67.2 Q37,64.8 27.5,65.6 M45.5,69.4 Q37,69 28.5,71.4"
WHISKERS_R = "M62.5,67.2 Q71,64.8 80.5,65.6 M62.5,69.4 Q71,69 79.5,71.4"
NOSE_D = "M50.98,66.9 h6.05 l-3.025,3.43 z"   # v1 nose (4.4 x 2.5) scaled 1.375x (1.25 x 1.1) about its centroid


def cat(level="standard", bg=BG, ink=INK, light=LIGHT, accent=BLUE, muted=MUTED, rim=2.6, mouth=False):
    """The GatoNet cat on the 108x108 adaptive-icon canvas (final direction).

    Black cat, blue rim light (the outline is the head circle + ears, drawn as
    one stroked silhouette), graphite eyepatch with a white skull, one white
    half-closed eye looking sideways.

    level: micro (<=32px), minimal (geometric, no skull/whiskers), standard (the
    icon), expressive (+ raised brow — mascot use). mouth=True draws the v1 smirk.
    bg=None -> transparent (adaptive foreground layer).
    """
    cx, cy, r = HEAD
    (L1, Lt, L2), (R1, Rt, R2) = ears(cx, cy, r)
    micro = level == "micro"
    rimw = (rim + 0.8) if micro else rim
    sil = (f'<polygon points="{f(L1)} {f(Lt)} {f(L2)}"/><polygon points="{f(R1)} {f(Rt)} {f(R2)}"/>'
           f'<circle cx="{cx}" cy="{cy}" r="{r}"/>')
    out = [f'<rect width="108" height="108" fill="{bg}"/>' if bg else ""]
    # rim: stroke the whole silhouette at 2x, then fill it — only the outer half survives
    out.append(f'<g fill="{accent}" stroke="{accent}" stroke-width="{2.4 + 2 * rimw}" stroke-linejoin="round">{sil}</g>')
    out.append(f'<g fill="{ink}" stroke="{ink}" stroke-width="2.4" stroke-linejoin="round">{sil}</g>')
    if level != "micro":
        # inner ears: the ear triangle shrunk towards its centroid, in blue
        for a, t, b in ((L1, Lt, L2), (R1, Rt, R2)):
            g = ((a[0] + t[0] + b[0]) / 3, (a[1] + t[1] + b[1]) / 3)
            sh = [(round(g[0] + (q[0] - g[0]) * .62, 2), round(g[1] + (q[1] - g[1]) * .62 + 1.5, 2)) for q in (a, t, b)]
            out.append(f'<polygon points="{" ".join(f(q) for q in sh)}" fill="{BLUE_DEEP}" '
                       f'stroke="{BLUE_DEEP}" stroke-width="1.2" stroke-linejoin="round"/>')
    px, py, pr = PATCH
    ex, ey, er = EYE
    if micro:
        pr, er = 9.8, 7.2
    # strap: chord of the head circle bent towards the crown
    s0, s1 = pt(cx, cy, r - 0.4, 57), pt(cx, cy, r - 0.4, 197)
    out.append(f'<path d="M{f(s0)} Q52,47 {f(s1)}" fill="none" stroke="{STRAP_INK}" stroke-width="{3.2 if micro else 2.4}"/>')
    # patch: a circle flattened on top, following the brow line
    out.append(f'<circle cx="{px}" cy="{py}" r="{pr}" fill="{PATCH_INK}"/>'
               f'<path d="M{px - pr * .72},{py - pr * .69} A{pr},{pr} 0 0 1 {px + pr * .72},{py - pr * .69}" '
               f'fill="none" stroke="{STRAP_INK}" stroke-width=".9" opacity=".9"/>')
    if micro:
        out.append(f'<circle cx="{px}" cy="{py - 0.6}" r="3.4" fill="{light}"/>'
                   f'<circle cx="{px - 1.25}" cy="{py - 0.9}" r="1.05" fill="{PATCH_INK}"/>'
                   f'<circle cx="{px + 1.25}" cy="{py - 0.9}" r="1.05" fill="{PATCH_INK}"/>')
    else:
        out.append(skull(px, py - 0.4, 1.0, light, PATCH_INK))
    # eye: white disc, slit pupil looking towards the nose, flat lazy lid
    lid_in, lid_out = (ey - 1.2, ey - 3.0)
    out.append(f'<circle cx="{ex}" cy="{ey}" r="{er}" fill="{light}"/>'
               f'<ellipse cx="{ex - er * .32:.2f}" cy="{ey + 0.9}" rx="{er * .24:.2f}" ry="{er * .5:.2f}" fill="{ink}"/>'
               f'<polygon points="{ex - er - 1},{ey - er - 2} {ex + er + 1},{ey - er - 2} {ex + er + 1},{lid_out} {ex - er - 1},{lid_in}" fill="{ink}"/>')
    if level == "micro":
        return "".join(out)
    out.append(f'<path d="M{ex - er + 0.4},{lid_in + 0.1} L{ex + er - 0.2},{lid_out + 0.15}" stroke="{muted}" stroke-width=".7" stroke-linecap="round" opacity=".8"/>')
    if mouth:   # v1 (kept for comparison): small nose + smirk + thin whiskers
        out.append(f'<path d="M51.8,67.2 h4.4 l-2.2,2.5 z" fill="{NOSE}" stroke="{NOSE}" stroke-width="1" stroke-linejoin="round"/>')
    else:       # v2: no mouth — the muzzle is the nose + whiskers
        out.append(f'<path d="{NOSE_D}" fill="{NOSE_HI}" stroke="{NOSE_HI}" stroke-width="1.375" stroke-linejoin="round"/>')
    if level in ("standard", "expressive"):
        if mouth:
            out.append(f'<path d="M54,70.4 v1 M54,71.4 q-2.1,2 -4.2,0.3 M54,71.4 q2.8,1.9 5.8,-1.3" fill="none" stroke="{NOSE}" stroke-width="1.1" stroke-linecap="round"/>'
                       f'<g stroke="{light}" stroke-width=".75" stroke-linecap="round" opacity=".85">'
                       f'<path d="M45.5,67.2 Q37,64.8 27.5,65.6 M45.5,69.4 Q37,69 28.5,71.4"/>'
                       f'<path d="M62.5,67.2 Q71,64.8 80.5,65.6 M62.5,69.4 Q71,69 79.5,71.4"/></g>')
        else:
            # whiskers: two per side, solid white at .9, crossing the rim onto the background
            out.append(f'<g stroke="{light}" stroke-width=".9" stroke-linecap="round" fill="none">'
                       f'<path d="{WHISKERS_L}"/><path d="{WHISKERS_R}"/></g>')
    if level == "expressive":
        out.append(f'<path d="M57.6,50.6 Q64.5,47 71.6,49.6" fill="none" stroke="{muted}" stroke-width="1.2" stroke-linecap="round"/>')
        if mouth:
            out.append(f'<path d="M57.9,72.4 l1.7,-0.6 l-0.2,2.1 z" fill="{light}"/>')
    return "".join(out)


def cat_mono(color=LIGHT, uid="m"):
    """Single-colour cat on transparent: features are cut out of the
    silhouette (SVG mask), so it works on any background."""
    cx, cy, r = HEAD
    (L1, Lt, L2), (R1, Rt, R2) = ears(cx, cy, r)
    px, py, pr = PATCH
    ex, ey, er = EYE
    s0, s1 = pt(cx, cy, r - 0.6, 57), pt(cx, cy, r - 0.6, 197)
    mask = (f'<mask id="{uid}" maskUnits="userSpaceOnUse" x="0" y="0" width="108" height="108">'
            f'<g fill="#fff" stroke="#fff" stroke-width="2.4" stroke-linejoin="round">'
            f'<polygon points="{f(L1)} {f(Lt)} {f(L2)}"/><polygon points="{f(R1)} {f(Rt)} {f(R2)}"/></g>'
            f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="#fff"/>'
            # strap = two hairline cuts, patch = gap ring + solid disc + cut skull
            f'<path d="M{f(s0)} Q52,47 {f(s1)}" fill="none" stroke="#000" stroke-width="4.4"/>'
            f'<path d="M{f(s0)} Q52,47 {f(s1)}" fill="none" stroke="#fff" stroke-width="1.8"/>'
            f'<circle cx="{px}" cy="{py}" r="{pr + 1.4}" fill="#000"/>'
            f'<circle cx="{px}" cy="{py}" r="{pr}" fill="#fff"/>'
            + skull(px, py - 0.2, 1.0, "#000", "#fff") +
            f'<circle cx="{ex}" cy="{ey}" r="{er}" fill="#000"/>'
            f'<ellipse cx="{ex - 0.7}" cy="{ey + 0.5}" rx="{er * .2}" ry="{er * .55}" fill="#fff"/>'
            f'<polygon points="{ex - er - 1},{ey - er - 2} {ex + er + 1},{ey - er - 2} {ex + er + 1},{ey - 3.4} {ex - er - 1},{ey - 1.7}" fill="#fff"/>'
            f'<path d="{NOSE_D}" fill="#000" stroke="#000" stroke-width="1.375" stroke-linejoin="round"/>'
            f'<g stroke="#000" stroke-width=".9" stroke-linecap="round" fill="none"><path d="{WHISKERS_L}"/><path d="{WHISKERS_R}"/></g>'
            f'</mask>')
    return f'<defs>{mask}</defs><rect width="108" height="108" fill="{color}" mask="url(#{uid})"/>'


def emblem(body, uid, x=0, y=0, d=72, disc=BG):
    """Round emblem: the 72-unit visible circle of the icon, placed at (x,y)
    with diameter d. Used inside lockups, banner and mockups."""
    s = d / 72
    return (f'<g transform="translate({x},{y}) scale({s:.4f}) translate(-18,-18)">'
            f'<clipPath id="{uid}"><circle cx="54" cy="54" r="36"/></clipPath>'
            f'<g clip-path="url(#{uid})"><circle cx="54" cy="54" r="36" fill="{disc}"/>{body}</g></g>')


# ======================================================= FINAL: the wordmark
# Custom geometric lettering, built from the same circle + bar logic as the
# cat (no font dependency). Cap height 34, x-height 25, stroke 6.
W = 7.6
CAP, XH = 34.0, 26.0


def _arc(cx, cy, r, a0, a1):
    """Arc path from angle a0 to a1 (deg, ccw on screen = decreasing y)."""
    p0, p1 = pt(cx, cy, r, a0), pt(cx, cy, r, a1)
    sweep = (a1 - a0) % 360
    large = 1 if sweep > 180 else 0
    return f"M{f(p0)} A{r},{r} 0 {large} 0 {f(p1)}"


def glyph(ch, x):
    """Return (svg, advance) for one glyph whose left edge is at x."""
    h = W / 2
    ro = 0.7  # round overshoot
    if ch == "G":
        rr = CAP / 2 + ro - h
        cx, cy = x + CAP / 2 + ro, CAP / 2
        d = _arc(cx, cy, rr, 42, 360) + f" L{round(cx + 1.5, 2)},{cy}"
        return f'<path d="{d}" fill="none" stroke-width="{W}" stroke-linejoin="miter"/>', CAP + 2 * ro
    if ch in "aoe":
        rr = XH / 2 + ro - h
        cx, cy = x + XH / 2 + ro, CAP - XH / 2
        if ch == "o":
            return f'<circle cx="{cx}" cy="{cy}" r="{rr}" fill="none" stroke-width="{W}"/>', XH + 2 * ro
        if ch == "a":
            sx = round(cx + rr, 2)
            return (f'<circle cx="{cx}" cy="{cy}" r="{rr}" fill="none" stroke-width="{W}"/>'
                    f'<rect x="{sx - h + 0.0}" y="{CAP - XH}" width="{W}" height="{XH}" stroke="none"/>'), XH + 2 * ro - 0.2
        # e
        d = _arc(cx, cy, rr, 0, 322)
        return (f'<path d="{d}" fill="none" stroke-width="{W}"/>'
                f'<rect x="{round(cx - rr - h, 2)}" y="{cy - h}" width="{round(2 * rr + W, 2)}" height="{W}" stroke="none"/>'), XH + 2 * ro
    if ch == "t":
        sx = x + 4.5
        return (f'<rect x="{sx}" y="{CAP - XH - 7}" width="{W}" height="{XH + 7}" stroke="none"/>'
                f'<rect x="{x}" y="{CAP - XH}" width="{W + 10.5}" height="{W}" stroke="none"/>'), W + 10.5
    if ch == "N":
        w = 26
        return (f'<polygon points="{x},0 {x + W},0 {x + W},{CAP} {x},{CAP}" stroke="none"/>'
                f'<polygon points="{x + w - W},0 {x + w},0 {x + w},{CAP} {x + w - W},{CAP}" stroke="none"/>'
                f'<polygon points="{x},0 {x + W + 1.6},0 {x + w},{CAP} {x + w - W - 1.6},{CAP}" stroke="none"/>'), w
    if ch == "T":
        w = 26
        return (f'<rect x="{x}" y="0" width="{w}" height="{W}" stroke="none"/>'
                f'<rect x="{x + w / 2 - h}" y="0" width="{W}" height="{CAP}" stroke="none"/>'), w
    if ch == "V":
        w = 28
        return (f'<polygon points="{x},0 {x + W + 1},0 {x + w / 2},{CAP - 9.5} {x + w - W - 1},0 {x + w},0 '
                f'{x + w / 2 + 4},{CAP} {x + w / 2 - 4},{CAP}" stroke="none"/>'), w
    raise ValueError(ch)


KERN = {("G", "a"): 2.4, ("a", "t"): 2.2, ("t", "o"): 1.6, ("o", "N"): 4.2,
        ("N", "e"): 3.4, ("e", "t"): 2.2, ("T", "V"): 7.0}
TRACK = 0.0


def word(text, x0=0.0):
    parts, x, prev = [], x0, None
    for ch in text:
        if prev:
            x += KERN.get((prev, ch), 2.6) + TRACK
        g, adv = glyph(ch, x)
        parts.append(g)
        x += adv
        prev = ch
    return "".join(parts), x - x0


SUB = "#C5C8CF"   # subtitle grey (between LIGHT and MUTED)


def wordmark(main=LIGHT, accent=BLUE, sub=SUB, rule=MUTED, subtitle=True):
    """'Gato' (white) + 'Net' (blue) over a spaced 'T V' line between rules.
    Returns (svg_body, width, height)."""
    g1, w1 = word("Gato")
    x2 = w1 + KERN[("o", "N")]
    g2, w2 = word("Net", x2)
    ww = x2 + w2
    body = f'<g fill="{main}" stroke="{main}">{g1}</g><g fill="{accent}" stroke="{accent}">{g2}</g>'
    if not subtitle:
        return body, ww, CAP
    s = 0.36
    gt, wt = word("TV")
    tw = wt * s
    y = CAP + 11
    ch = CAP * s
    gap = 9
    lx1, lx2 = (ww - tw) / 2 - gap, (ww + tw) / 2 + gap
    ly = y + ch / 2
    body += (f'<g transform="translate({(ww - tw) / 2:.2f},{y}) scale({s})" fill="{sub}" stroke="{sub}">{gt}</g>'
             f'<path d="M{ww * .1:.2f},{ly:.2f} H{lx1:.2f} M{lx2:.2f},{ly:.2f} H{ww * .9:.2f}" stroke="{rule}" stroke-width="1.1"/>')
    return body, ww, y + ch


def hero(level="standard", uid="h", mono=None):
    """The full mascot for the main logo: the cat leaning over a ledge with
    both paws on it — the top edge of the TV it owns. Canvas 0..108 x 0..92."""
    ledge = 84.0
    cat_svg = cat(level, bg=None) if not mono else cat_mono(mono, uid + "m")
    col = BLUE if not mono else mono
    ink = INK
    paws = ""
    for x in (40.5, 67.5):
        d = f"M{x - 6.6},{ledge} A6.6,6.6 0 0 1 {x + 6.6},{ledge} Z"
        if mono:
            paws += f'<path d="{d}" fill="{mono}"/>'
            paws += f'<path d="M{x - 1.8},{ledge - 0.2} v-3.2 M{x + 1.8},{ledge - 0.2} v-3.2" stroke="#000" stroke-width="1" stroke-linecap="round" opacity="0"/>'
        else:
            paws += (f'<path d="{d}" fill="{col}" stroke="{col}" stroke-width="5.2" stroke-linejoin="round"/>'
                     f'<path d="{d}" fill="{ink}"/>'
                     f'<path d="M{x - 1.9},{ledge - 0.4} v-2.6 M{x + 1.9},{ledge - 0.4} v-2.6" stroke="{HAIRLINE}" stroke-width="1.1" stroke-linecap="round"/>')
    tail = (f'<path d="M84,{ledge - 1.3} C95,{ledge - 2} 99,73 95,66 C92,61 96,56.5 101,58.5" fill="none" '
            f'stroke="{col}" stroke-width="2.6" stroke-linecap="round"/>')
    return (f'<clipPath id="{uid}"><rect x="-20" y="-20" width="148" height="{ledge + 20}"/></clipPath>'
            f'<g clip-path="url(#{uid})">{cat_svg}</g>{tail}'
            f'<path d="M6,{ledge} H102" stroke="{col}" stroke-width="1.6" stroke-linecap="round"/>{paws}')


def lockup(kind="horizontal", main=LIGHT, accent=BLUE, bg=None, level="standard", mono=None):
    """kind: horizontal (round emblem + wordmark) | stacked (hero cat on the
    ledge over the wordmark). Returns full SVG text (transparent unless bg)."""
    if mono:
        wm, ww, wh = wordmark(mono, mono, mono, mono)
    elif main == INK:   # light backgrounds: darker subtitle for contrast
        wm, ww, wh = wordmark(main, accent, "#4A4D55", "#B5B8BF")
    else:
        wm, ww, wh = wordmark(main, accent)
    pad = 14
    if kind == "horizontal":
        d = 64
        W_, H_ = pad + d + 18 + ww + pad, pad + d + pad
        if mono:
            mark = (f'<g transform="translate({pad},{pad}) scale({d / 72:.4f}) translate(-18,-18)">{cat_mono(mono, "lkm")}</g>')
        else:
            mark = emblem(cat(level, bg=None), "lk", pad, pad, d)
        body = mark + f'<g transform="translate({pad + d + 18},{pad + (d - wh) / 2:.2f})">{wm}</g>'
    else:
        hs = 1.9
        hw = 108 * hs
        W_ = max(hw, ww * 1.0) + 2 * pad
        H_ = pad + 92 * hs + 16 + wh + pad
        body = (f'<g transform="translate({(W_ - hw) / 2:.2f},{pad}) scale({hs})">{hero(level, "hs", mono)}</g>'
                f'<g transform="translate({(W_ - ww) / 2:.2f},{pad + 92 * hs + 16:.2f})">{wm}</g>')
    bgr = f'<rect width="{W_:.2f}" height="{H_:.2f}" fill="{bg}"/>' if bg else ""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W_:.2f} {H_:.2f}" '
            f'width="{W_ * 4:.0f}" height="{H_ * 4:.0f}">{bgr}{body}</svg>')


def _banner_layout():
    wm, ww, wh = wordmark()
    d, gap, side = 100, 16, 18
    sc = (320 - 2 * side - d - gap) / ww
    x0 = side
    ey = (180 - d) / 2 - 2
    wx, wy = x0 + d + gap, 90 - 2 - wh * sc / 2
    return wm, ww, wh, d, sc, x0, ey, wx, wy


def banner(bg=BG):
    """Android TV / Google TV launcher banner, 320x180 dp."""
    wm, ww, wh, d, sc, x0, ey, wx, wy = _banner_layout()
    body = (f'<rect width="320" height="180" fill="{bg}"/>'
            f'<rect x="0" y="176" width="320" height="4" fill="{BLUE}"/>'
            + emblem(cat("standard", bg=None), "bn", x0, ey, d)
            + f'<g transform="translate({wx:.2f},{wy:.2f}) scale({sc:.4f})">{wm}</g>')
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 320 180" width="320" height="180">{body}</svg>'


def svg(body, size=108, vb="0 0 108 108", extra=""):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" '
            f'viewBox="{vb}" {extra}>{body}</svg>')


def round_icon(level="standard", size=512):
    """Launcher icon as seen through the circular mask (transparent corners)."""
    return svg(f'<clipPath id="ri"><circle cx="54" cy="54" r="36"/></clipPath>'
               f'<g clip-path="url(#ri)">{cat(level)}</g>', size, "18 18 72 72")


def macos_icon():
    """macOS app icon: the cat alone on a transparent canvas. macOS 26 puts every icon that isn't in
    Apple's new Icon Composer format (Xcode 26 only) on its own light plate; a dark background then
    shrinks to a small dark tile, while the bare cat stays large and reads well on the plate."""
    return svg(cat(bg=None), 1024, "15 15 78 78")


def write(rel, text):
    p = ROOT / rel
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(text)
    return p


# key: (file slug — kept from the original Portuguese names so existing files stay valid, builder)
DIRECTIONS = {
    "A": ("emblema", dir_a),
    "B": ("proibidao", dir_b),
    "C": ("durao", dir_c),
}


# ============================================== Android vector drawable export
import xml.etree.ElementTree as ET

NS = "{http://www.w3.org/2000/svg}"
INHERIT = ("fill", "stroke", "stroke-width", "stroke-linejoin", "stroke-linecap", "opacity")


def _circle_d(cx, cy, r):
    return f"M{cx - r},{cy} a{r},{r} 0 1,0 {2 * r},0 a{r},{r} 0 1,0 {-2 * r},0 z"


def _ellipse_d(cx, cy, rx, ry):
    return f"M{cx - rx},{cy} a{rx},{ry} 0 1,0 {2 * rx},0 a{rx},{ry} 0 1,0 {-2 * rx},0 z"


def svg_to_vector(svg_text, w_dp=108, h_dp=108, vb=(108, 108)):
    """Tiny SVG -> VectorDrawable converter for the primitives this file emits
    (circle, ellipse, rect, polygon, line, path, g). No masks/clips."""
    root = ET.fromstring(svg_text)
    paths = []

    def num(e, k, d=0.0):
        return float(e.get(k, d))

    def walk(e, st):
        st = dict(st)
        for k in INHERIT:
            if e.get(k) is not None:
                st[k] = e.get(k)
        tag = e.tag.replace(NS, "")
        d = None
        if tag == "circle":
            d = _circle_d(num(e, "cx"), num(e, "cy"), num(e, "r"))
        elif tag == "ellipse":
            d = _ellipse_d(num(e, "cx"), num(e, "cy"), num(e, "rx"), num(e, "ry"))
        elif tag == "rect":
            x, y, w, h = num(e, "x"), num(e, "y"), num(e, "width"), num(e, "height")
            d = f"M{x},{y}h{w}v{h}h{-w}z"
        elif tag == "polygon":
            pts = e.get("points").split()
            d = "M" + " L".join(pts) + "z"
        elif tag == "line":
            d = f"M{e.get('x1')},{e.get('y1')} L{e.get('x2')},{e.get('y2')}"
        elif tag == "path":
            d = e.get("d")
        if d:
            attrs = [f'android:pathData="{d}"']
            op = st.get("opacity")
            fill = st.get("fill", "#000")
            if fill != "none":
                attrs.append(f'android:fillColor="{fill}"')
                if op:
                    attrs.append(f'android:fillAlpha="{op}"')
            stroke = st.get("stroke")
            if stroke and stroke != "none":
                attrs.append(f'android:strokeColor="{stroke}"')
                attrs.append(f'android:strokeWidth="{st.get("stroke-width", "1")}"')
                if st.get("stroke-linejoin"):
                    attrs.append(f'android:strokeLineJoin="{st["stroke-linejoin"]}"')
                if st.get("stroke-linecap"):
                    attrs.append(f'android:strokeLineCap="{st["stroke-linecap"]}"')
                if op:
                    attrs.append(f'android:strokeAlpha="{op}"')
            paths.append("    <path\n        " + "\n        ".join(attrs) + " />")
        for c in e:
            walk(c, st)

    walk(root, {})
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<!-- Generated by branding/build_brand.py — do not edit by hand -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="{w_dp}dp"\n    android:height="{h_dp}dp"\n'
            f'    android:viewportWidth="{vb[0]}"\n    android:viewportHeight="{vb[1]}">\n'
            + "\n".join(paths) + "\n</vector>\n")


# ================================================================ PNG export
CHROME = "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"


def png(svg_path, out, w, h):
    out.parent.mkdir(parents=True, exist_ok=True)
    tmp = out.with_suffix(".tmp.html")
    tmp.write_text(f'<html><body style="margin:0;background:transparent">'
                   f'<img src="{svg_path.resolve().as_uri()}" style="width:{w}px;height:{h}px;display:block"></body></html>')
    subprocess.run([CHROME, "--headless=new", "--hide-scrollbars", "--disable-gpu",
                    "--allow-file-access-from-files", "--default-background-color=00000000",
                    f"--window-size={w},{h}", f"--screenshot={out.resolve()}", tmp.resolve().as_uri()],
                   check=True, capture_output=True)
    tmp.unlink()


# ================================================================== build all
def build(do_png=False):
    for key, (name, fn) in DIRECTIONS.items():
        write(f"exploration/direction_{key}_{name}.svg",
              svg(f'<clipPath id="x{key}"><circle cx="54" cy="54" r="36"/></clipPath><g clip-path="url(#x{key})">{fn()}</g>', 512, "18 18 72 72"))

    # A. primary icon -------------------------------------------------------
    write("icon/gatonet_icon_round.svg", round_icon())
    write("icon/gatonet_icon_full_bleed.svg", svg(cat(), 432))
    write("icon/gatonet_icon_macos.svg", macos_icon())
    write("icon/adaptive/ic_launcher_foreground.svg", svg(cat(bg=None), 432))
    write("icon/adaptive/ic_launcher_background.svg", svg(f'<rect width="108" height="108" fill="{BG}"/>', 432))
    write("icon/adaptive/ic_launcher_monochrome.svg", svg(cat_mono("#000", "am"), 432))
    # Android resources, ready to drop into app/src/main/res (not applied yet)
    write("android/res/drawable/ic_launcher_foreground.xml", svg_to_vector(svg(cat(bg=None))))
    write("android/res/values/ic_launcher_background.xml",
          f'<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">{BG}</color>\n</resources>\n')
    write("android/res/mipmap-anydpi-v26/ic_launcher.xml",
          '<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
          '    <background android:drawable="@color/ic_launcher_background" />\n'
          '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n</adaptive-icon>\n')
    write("android/res/drawable/app_banner.xml", svg_to_vector(banner_vector_svg(), 320, 180, (320, 180)))
    write("android/res/mipmap/ic_launcher.xml", legacy_icon_vector())
    for name, xml in in_app_vectors().items():
        write(f"android/res/drawable/{name}.xml", xml)
    write("android/res/mipmap/ic_launcher_round.xml", legacy_icon_vector())
    write("android/res/mipmap-anydpi-v26/ic_launcher_round.xml",
          (ROOT / "android/res/mipmap-anydpi-v26/ic_launcher.xml").read_text())

    # B. variations ---------------------------------------------------------
    for lv in LEVELS:
        write(f"mascot/gatonet_cat_{lv}.svg", round_icon(lv))
        write(f"mascot/gatonet_cat_{lv}_transparent.svg", svg(cat(lv, bg=None), 512))

    # C. logo ---------------------------------------------------------------
    write("logo/gatonet_tv_horizontal_dark.svg", lockup("horizontal", bg=BG))
    write("logo/gatonet_tv_horizontal_transparent.svg", lockup("horizontal"))
    write("logo/gatonet_tv_horizontal_light.svg", lockup("horizontal", main=INK, bg="#FFFFFF"))
    write("logo/gatonet_tv_stacked_dark.svg", lockup("stacked", bg=BG))
    write("logo/gatonet_tv_stacked_transparent.svg", lockup("stacked"))
    wm, ww, wh = wordmark()
    pad = 4
    write("logo/gatonet_tv_wordmark_transparent.svg",
          f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{-pad} {-pad} {ww + 2 * pad:.2f} {wh + 2 * pad:.2f}" '
          f'width="{(ww + 2 * pad) * 8:.0f}" height="{(wh + 2 * pad) * 8:.0f}">{wm}</svg>')

    # D. monochrome ---------------------------------------------------------
    write("mono/gatonet_cat_mono_white.svg", svg(cat_mono(LIGHT, "mw"), 512))
    write("mono/gatonet_cat_mono_black.svg", svg(cat_mono(INK, "mb"), 512))
    write("mono/gatonet_tv_horizontal_mono_white.svg", lockup("horizontal", mono=LIGHT))
    write("mono/gatonet_tv_horizontal_mono_black.svg", lockup("horizontal", mono=INK))

    # E. TV banner ----------------------------------------------------------
    write("banner/gatonet_tv_banner.svg", banner())
    write("construction.svg", construction())
    board()

    if do_png:
        P = ROOT / "png"
        for s in (48, 72, 96, 144, 192, 512):
            png(ROOT / "icon/gatonet_icon_round.svg", P / f"icon/gatonet_icon_round_{s}.png", s, s)
        png(ROOT / "icon/gatonet_icon_full_bleed.svg", P / "icon/gatonet_icon_full_bleed_432.png", 432, 432)
        png(ROOT / "icon/gatonet_icon_macos.svg", P / "icon/gatonet_icon_macos_1024.png", 1024, 1024)
        png(ROOT / "icon/adaptive/ic_launcher_foreground.svg", P / "icon/ic_launcher_foreground_432.png", 432, 432)
        for lv in LEVELS:
            png(ROOT / f"mascot/gatonet_cat_{lv}.svg", P / f"mascot/gatonet_cat_{lv}_512.png", 512, 512)
            png(ROOT / f"mascot/gatonet_cat_{lv}_transparent.svg", P / f"mascot/gatonet_cat_{lv}_transparent_1024.png", 1024, 1024)
        for name in ("horizontal_dark", "horizontal_transparent", "horizontal_light", "stacked_dark",
                     "stacked_transparent", "wordmark_transparent"):
            src = ROOT / f"logo/gatonet_tv_{name}.svg"
            ET_root = ET.fromstring(src.read_text())
            w, h = float(ET_root.get("width")), float(ET_root.get("height"))
            png(src, P / f"logo/gatonet_tv_{name}.png", int(w), int(h))
        png(ROOT / "mono/gatonet_cat_mono_white.svg", P / "mono/gatonet_cat_mono_white_1024.png", 1024, 1024)
        png(ROOT / "mono/gatonet_cat_mono_black.svg", P / "mono/gatonet_cat_mono_black_1024.png", 1024, 1024)
        png(ROOT / "banner/gatonet_tv_banner.svg", P / "banner/gatonet_tv_banner_320x180.png", 320, 180)
        png(ROOT / "banner/gatonet_tv_banner.svg", P / "banner/gatonet_tv_banner_640x360.png", 640, 360)
        png(ROOT / "banner/gatonet_tv_banner.svg", P / "banner/gatonet_tv_banner_1280x720.png", 1280, 720)


def legacy_icon_vector():
    """Pre-API-26 fallback (minSdk 23): the round icon as a plain vector —
    dark disc + cat, viewport cropped to the 72-unit visible circle."""
    v = svg_to_vector(svg(f'<circle cx="54" cy="54" r="36" fill="{BG}"/>' + cat(bg=None)), 48, 48, (72, 72))
    head, rest = v.split('android:viewportHeight="72">\n', 1)
    rest = rest.replace("</vector>", "    </group>\n</vector>")
    return head + 'android:viewportHeight="72">\n    <group android:translateX="-18" android:translateY="-18">\n' + rest


def offset_vector(svg_text, w_dp, h_dp, vw, vh, tx, ty):
    """VectorDrawable whose content is shifted by (tx,ty) inside a vw x vh viewport
    (svg_to_vector has no viewBox offset)."""
    v = svg_to_vector(svg_text, w_dp, h_dp, (vw, vh))
    marker = f'android:viewportHeight="{vh}">\n'
    head, rest = v.split(marker, 1)
    rest = rest.replace("</vector>", "    </group>\n</vector>")
    return head + marker + f'    <group android:translateX="{tx}" android:translateY="{ty}">\n' + rest


def in_app_vectors():
    """Drawables used inside the app UI (ui/components/Brand.kt)."""
    out = {}
    for name, lv in (("brand_cat", "standard"), ("brand_cat_expressive", "expressive")):
        out[name] = offset_vector(svg(cat(lv, bg=None)), 72, 72, 72, 72, -18, -18)
    wm, ww, wh = wordmark(subtitle=False)
    vw, vh = round(ww + 2, 2), round(CAP + 2, 2)
    out["brand_wordmark"] = offset_vector(
        f'<svg xmlns="http://www.w3.org/2000/svg">{wm}</svg>', round(vw * 24 / vh, 1), 24, vw, vh, 1, 1)
    return out


def banner_vector_svg():
    """Banner flattened to plain primitives (VectorDrawable has no clip-path
    or transforms here): cat + wordmark, coordinates baked in."""
    wm, ww, wh, d, sc, x0, ey, wx, wy = _banner_layout()
    k = d / 72
    g1, w1 = word("Gato")
    x2 = w1 + KERN[("o", "N")]
    g2, w2 = word("Net", x2)
    s_ = 0.36
    gt, wt = word("TV")
    tw = wt * s_
    y = CAP + 11
    ly = y + CAP * s_ / 2
    lx1, lx2 = (ww - tw) / 2 - 9, (ww + tw) / 2 + 9
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 320 180">'
            f'<rect width="320" height="180" fill="{BG}"/><rect x="0" y="176" width="320" height="4" fill="{BLUE}"/>'
            + _flatten(cat("standard", bg=None), x0 - 18 * k, ey - 18 * k, k)
            + _flatten(f'<g fill="{LIGHT}" stroke="{LIGHT}">{g1}</g><g fill="{BLUE}" stroke="{BLUE}">{g2}</g>', wx, wy, sc)
            + _flatten(f'<g fill="{SUB}" stroke="{SUB}">{gt}</g>', wx + (ww - tw) / 2 * sc, wy + y * sc, sc * s_)
            + _flatten(f'<path d="M{ww * .1:.2f},{ly:.2f} H{lx1:.2f} M{lx2:.2f},{ly:.2f} H{ww * .9:.2f}" stroke="{MUTED}" stroke-width="1.1"/>', wx, wy, sc)
            + '</svg>')


def _flatten(body, tx, ty, s, raw=False):
    """Apply translate+scale to primitives so the VectorDrawable needs no transforms
    (wraps in an Android-friendly <g> via inline numbers)."""
    root = ET.fromstring(f'<svg xmlns="http://www.w3.org/2000/svg">{body}</svg>')
    import re

    def T(x, y):
        return round(tx + float(x) * s, 3), round(ty + float(y) * s, 3)

    def tpath(d):
        # only absolute M/L/A/Q/H/V/Z and relative h/v/l/q/a/z appear in our art
        toks = re.findall(r"[A-Za-z]|-?\d*\.?\d+(?:e-?\d+)?", d)
        out, i, cmd = [], 0, None
        while i < len(toks):
            t = toks[i]
            if t.isalpha():
                cmd = t
                out.append(t)
                i += 1
                continue
            if cmd in "ML" or cmd == "Q":
                x, y = T(toks[i], toks[i + 1]); out.append(f"{x},{y}"); i += 2
            elif cmd in "mlq":
                out.append(f"{round(float(toks[i]) * s, 3)},{round(float(toks[i + 1]) * s, 3)}"); i += 2
            elif cmd == "H":
                out.append(str(round(tx + float(t) * s, 3))); i += 1
            elif cmd == "V":
                out.append(str(round(ty + float(t) * s, 3))); i += 1
            elif cmd in "hv":
                out.append(str(round(float(t) * s, 3))); i += 1
            elif cmd in "Aa":
                rx, ry = float(toks[i]) * s, float(toks[i + 1]) * s
                rot, la, sw = toks[i + 2], toks[i + 3], toks[i + 4]
                if cmd == "A":
                    x, y = T(toks[i + 5], toks[i + 6])
                else:
                    x, y = round(float(toks[i + 5]) * s, 3), round(float(toks[i + 6]) * s, 3)
                out.append(f"{round(rx, 3)},{round(ry, 3)} {rot} {la} {sw} {x},{y}"); i += 7
            else:
                raise ValueError(cmd)
        return " ".join(out)

    def walk(e):
        tag = e.tag.replace(NS, "")
        a = e.attrib
        if tag == "circle":
            x, y = T(a["cx"], a["cy"]); a["cx"], a["cy"], a["r"] = str(x), str(y), str(round(float(a["r"]) * s, 3))
        elif tag == "ellipse":
            x, y = T(a["cx"], a["cy"]); a["cx"], a["cy"] = str(x), str(y)
            a["rx"], a["ry"] = str(round(float(a["rx"]) * s, 3)), str(round(float(a["ry"]) * s, 3))
        elif tag == "rect":
            x, y = T(a.get("x", 0), a.get("y", 0)); a["x"], a["y"] = str(x), str(y)
            a["width"], a["height"] = str(round(float(a["width"]) * s, 3)), str(round(float(a["height"]) * s, 3))
        elif tag == "polygon":
            pts = [p.split(",") for p in a["points"].split()]
            a["points"] = " ".join(f"{x},{y}" for x, y in (T(px, py) for px, py in pts))
        elif tag == "line":
            a["x1"], a["y1"] = map(str, T(a["x1"], a["y1"])); a["x2"], a["y2"] = map(str, T(a["x2"], a["y2"]))
        elif tag == "path":
            a["d"] = tpath(a["d"])
        if "stroke-width" in a:
            a["stroke-width"] = str(round(float(a["stroke-width"]) * s, 3))
        elif tag == "g" and a.get("stroke") and a.get("stroke") != "none" and not raw:
            pass
        for c in e:
            walk(c)

    for c in root:
        walk(c)
    xml = "".join(ET.tostring(c, encoding="unicode") for c in root)
    xml = xml.replace("ns0:", "").replace('xmlns:ns0="http://www.w3.org/2000/svg"', "")
    return xml


# ============================================================ construction sheet
def construction():
    cx, cy, r = HEAD
    (L1, Lt, L2), (R1, Rt, R2) = ears(cx, cy, r)
    px, py, pr = PATCH
    ex, ey, er = EYE
    g = "#E0457B"
    k = f'fill="none" stroke="{g}" stroke-width=".35"'
    lines = (f'<circle cx="54" cy="54" r="36" {k} stroke-dasharray="1.2 1"/>'
             f'<circle cx="54" cy="54" r="33" {k} stroke-dasharray=".5 .8"/>'
             f'<circle cx="{cx}" cy="{cy}" r="{r}" {k}/>'
             f'<circle cx="{cx}" cy="{cy}" r=".8" fill="{g}"/>'
             f'<circle cx="{px}" cy="{py}" r="{pr}" {k}/><circle cx="{ex}" cy="{ey}" r="{er}" {k}/>'
             f'<line x1="{px - 14}" y1="{py}" x2="{ex + 14}" y2="{ey}" {k} stroke-dasharray="1 1"/>'
             f'<line x1="{cx}" y1="14" x2="{cx}" y2="94" {k} stroke-dasharray="1 1"/>'
             + "".join(f'<line x1="{cx}" y1="{cy}" x2="{q[0]}" y2="{q[1]}" {k}/>' for q in (L1, L2, R1, R2))
             + f'<polyline points="{f(L1)} {f(Lt)} {f(L2)}" {k}/><polyline points="{f(R1)} {f(Rt)} {f(R2)}" {k}/>'
             f'<path d="M{f(pt(cx, cy, r - .4, 57))} Q52,47 {f(pt(cx, cy, r - .4, 197))}" {k}/>'
             f'<g fill="{g}" font-family="Helvetica" font-size="2.6">'
             f'<text x="80" y="24">r 36 · visible area</text><text x="79" y="31">r 33 · safe zone</text>'
             f'<text x="{cx + 2}" y="{cy + 3}">head r 25</text>'
             f'<text x="20" y="77">eye patch r 8.8</text><text x="70" y="77">eye r 6.4</text>'
             f'<text x="14" y="20">ears: base at 150° / 104°</text></g>')
    return svg(f'<rect width="108" height="108" fill="{BG}"/><g opacity=".55">{cat(bg=None)}</g>{lines}', 640)


def board():
    import base64

    def img(path, w, cls=""):
        # embedded as data URI so the board is one self-contained file
        data = base64.b64encode((ROOT / path).read_bytes()).decode()
        return f'<img class="{cls}" src="data:image/svg+xml;base64,{data}" style="width:{w}px">'
    explo = [
        ("A", "Emblem", "exploration/direction_A_emblema.svg",
         "Head = 1 circle; the blue eye patch and strap become the signature.",
         "Solid silhouette, the best legibility at 24 px.", "Flat blue background looks like a generic icon; not very “nocturnal”."),
        ("B", "Outlaw", "exploration/direction_B_proibidao.svg",
         "Ring + diagonal strap: the face turns into a “no entry” sign.",
         "Clever visual joke; elegant, techy blue outline.", "At 24 px it becomes just a line; may read as “no cats allowed”."),
        ("C", "Tough guy", "exploration/direction_C_durao.svg",
         "Three circles: skull + wide cheeks; bitten ear.",
         "Strong street-cat personality, “owner of the block”.", "Heavy and square; the eye patch vanishes at small sizes."),
    ]
    explo_html = "".join(f"""
      <div class="card"><div class="tag">{k}</div>{img(p, 220, 'round')}
        <h3>{n}</h3><p>{d}</p><p class="pro">+ {pro}</p><p class="con">− {con}</p>
        <div class="sizes">{img(p, 48, 'round')}{img(p, 24, 'round')}</div></div>""" for k, n, p, d, pro, con in explo)
    def shot(name):
        f = ROOT / "screenshots" / name
        if not f.exists():
            return '<div class="tv"></div>'
        data = base64.b64encode(f.read_bytes()).decode()
        return f'<img src="data:image/png;base64,{data}" style="width:100%;border-radius:12px;border:1px solid {HAIRLINE};display:block">'
    levels = [("micro", "Ultra-simple · ≤ 32 px"), ("minimal", "Geometric minimum"),
              ("standard", "Standard · app icon"), ("expressive", "Expressive · mascot")]
    lv_html = "".join(f"""<div class="lv">{img(f'mascot/gatonet_cat_{lv}.svg', 170, 'round')}<p>{t}</p></div>""" for lv, t in levels)
    sizes = "".join(f'<div class="sz">{img("icon/gatonet_icon_round.svg", s, "round")}<span>{s}px</span></div>' for s in (192, 96, 72, 48, 32, 24))
    micro = "".join(f'<div class="sz">{img("mascot/gatonet_cat_micro.svg", s, "round")}<span>{s}px</span></div>' for s in (48, 32, 24, 16))
    pal = [(BLUE, "Electric blue", "accent · focus · “Net”"), (BLUE_DEEP, "Deep blue", "ears · pressed"),
           (INK, "Ink", "the cat"), (BG, "Background", "app · icon · banner"), (SURFACE, "Surface", "panels"),
           (PATCH_INK, "Eye patch", "graphite"), (NOSE, "Nose", "nose gray"), (HAIRLINE, "Line", "dividers"), (LIGHT, "Light", "eye · skull · text"),
           (SUB, "Light gray", "“TV” subtitle"), (MUTED, "Gray", "secondary text")]
    pal_html = "".join(f'<div class="sw"><div style="background:{c}"></div><b>{n}</b><code>{c}</code><span>{u}</span></div>' for c, n, u in pal)
    other = '<div class="tile"><i></i><span>Other app</span></div>'
    html = f"""<!doctype html><html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>GatoNet TV — Identity</title>
<style>
:root{{--bg:{BG};--sf:{SURFACE};--hl:{HAIRLINE};--tx:{LIGHT};--mu:{MUTED};--blue:{BLUE}}}
*{{box-sizing:border-box}} body{{margin:0;background:var(--bg);color:var(--tx);font:15px/1.5 Roboto,"Helvetica Neue",Arial,sans-serif}}
main{{max-width:1180px;margin:0 auto;padding:48px 24px 80px}}
h1{{font-size:14px;letter-spacing:.2em;text-transform:uppercase;color:var(--mu);margin:0 0 8px}}
h2{{font-size:26px;margin:72px 0 6px}} h2 small{{color:var(--blue);font-size:14px;margin-right:10px}}
.lead{{color:var(--mu);max-width:760px;margin:0 0 24px}}
.hero{{display:flex;align-items:center;gap:40px;flex-wrap:wrap}} .hero img{{max-width:100%}}
.grid{{display:grid;gap:18px}} .g3{{grid-template-columns:repeat(auto-fit,minmax(300px,1fr))}} .g4{{grid-template-columns:repeat(auto-fit,minmax(230px,1fr))}}
.card{{background:var(--sf);border:1px solid var(--hl);border-radius:14px;padding:22px;position:relative}}
.card h3{{margin:14px 0 4px}} .card p{{margin:4px 0;color:var(--mu)}} .pro{{color:#8fd3a6!important}} .con{{color:#e8a0a0!important}}
.tag{{position:absolute;top:16px;left:18px;font-weight:700;color:var(--blue)}}
.card.win{{border-color:var(--blue);box-shadow:0 0 0 1px var(--blue)}}
.round{{border-radius:50%;display:block}} .card>.round{{margin:0 auto}}
.sizes{{display:flex;gap:14px;align-items:center;margin-top:12px}}
.row{{display:flex;gap:28px;align-items:flex-end;flex-wrap:wrap}} .sz{{text-align:center;color:var(--mu);font-size:12px}} .sz img{{margin:0 auto 6px}}
.lv{{text-align:center}} .lv img{{margin:0 auto}} .lv p{{color:var(--mu)}}
.panel{{background:var(--sf);border:1px solid var(--hl);border-radius:14px;padding:28px}}
.light{{background:#fff}} .sw div{{height:72px;border-radius:10px;border:1px solid var(--hl);margin-bottom:8px}}
.sw b{{display:block}} .sw code{{color:var(--blue)}} .sw span{{display:block;color:var(--mu);font-size:13px}}
.pal{{display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:16px}}
/* mockups */
.tv{{aspect-ratio:16/9;background:var(--bg);border:1px solid var(--hl);border-radius:12px;overflow:hidden;position:relative}}
.cap{{color:var(--mu);font-size:13px;margin:8px 2px 0}}
.launcher{{background:linear-gradient(#16181d,#0b0c0f);padding:6% 5%}}
.launcher .t{{font-size:1.1vw;color:#cfd2d8;margin-bottom:1.6%}} .launcher .apps{{display:flex;gap:2.2%;align-items:center}}
.launcher img.ban{{width:26%;border-radius:8px;outline:3px solid #fff;outline-offset:3px;transform:scale(1.08);transform-origin:left center}}
.tile{{width:19%;aspect-ratio:16/9;border-radius:8px;background:#23262d;display:flex;align-items:center;justify-content:center;flex-direction:column;gap:6%;color:#7d818a;font-size:.8vw}}
.tile i{{width:18%;aspect-ratio:1;border-radius:50%;background:#33363e}}
.center{{position:absolute;inset:0;display:flex;align-items:center;justify-content:center;flex-direction:column}}
.bar{{width:34%;height:4px;background:#22252b;border-radius:2px;margin-top:3%;overflow:hidden}} .bar i{{display:block;width:62%;height:100%;background:var(--blue)}}
.small{{font-size:1vw;color:var(--mu);margin-top:2%}}
.set{{position:absolute;inset:0;padding:5% 6%}} .set .top{{display:flex;align-items:center;gap:2%;margin-bottom:5%}}
.set .top b{{font-size:1.7vw}} .fld{{background:#1E1F23;border-radius:8px;padding:2.2% 3%;margin-bottom:3%;font-size:1vw;color:var(--mu)}}
.fld.f{{outline:2px solid var(--blue);color:var(--tx)}} .foot{{position:absolute;bottom:6%;left:6%;right:6%;display:flex;align-items:center;gap:1.5%;color:var(--mu);font-size:.9vw;border-top:1px solid var(--hl);padding-top:2.4%}}
.chips{{display:flex;gap:28px;flex-wrap:wrap;align-items:center}}
.chip{{display:flex;align-items:center;gap:10px;background:#15171B;border:1px solid var(--hl);border-radius:10px;padding:10px 14px}}
.toast{{display:flex;align-items:center;gap:12px;background:#1E1F23;border-radius:12px;padding:12px 16px;max-width:420px}}
.empty{{text-align:center;color:var(--mu);padding:20px}}
ul.rules li{{margin:6px 0;color:#cfd2d8}} ul.rules b{{color:var(--tx)}}
.dont{{display:grid;grid-template-columns:repeat(auto-fit,minmax(200px,1fr));gap:16px}}
.dont div{{background:var(--sf);border:1px solid #5a2a2a;border-radius:12px;padding:14px;text-align:center;color:#e8a0a0;font-size:13px}}
</style></head><body><main>
<h1>GatoNet TV · Visual identity v1 · 2026-11-22</h1>
<div class="hero">{img('logo/gatonet_tv_stacked_transparent.svg', 420)}
<div><h2 style="margin-top:0">The cat that owns the network.</h2>
<p class="lead">A black, sarcastic pirate cat, built from a single circle. It uses the same colors as the app
(graphite <code>{BG}</code> + blue <code>{BLUE}</code>), so the icon, the banner and the interface form a single system.</p></div></div>

<h2><small>01</small>Exploration</h2>
<p class="lead">Three different constructions of the circular cat: silhouette, proportion, eye-patch treatment and personality.</p>
<div class="grid g3">{explo_html}</div>
<div class="card win" style="margin-top:18px"><div class="tag">✓</div>
<div class="hero">{img('icon/gatonet_icon_round.svg', 220, 'round')}
<div style="flex:1;min-width:280px"><h3>Final direction: Emblem + outline (A × B × your reference)</h3>
<p>The solid silhouette of <b>A</b> (reads at 24 px), the blue outline of <b>B</b> as a rim light and, from the reference,
the dark eye patch with a white skull, the half-closed white eye and the blue inner ears.
Final face, refined with you: <b>no mouth</b> (the deadpan face reinforces the sarcasm), <b>2 whiskers</b> in solid white
and a <b>larger gray nose</b>.
Graphite background, the same as the app's: the cat “comes out” of the interface itself.</p>
<div class="sizes">{img('icon/gatonet_icon_round.svg', 48, 'round')}{img('icon/gatonet_icon_round.svg', 24, 'round')}</div></div></div></div>

<h2><small>02</small>Circular construction</h2>
<p class="lead">Everything grows from the head circle (r 25 on a 108 canvas). The ears grow out of the circle itself (150° and 104°),
the eye patch and the eye sit on the same line, and the strap is a chord of the circle curved towards the forehead. Everything
essential stays inside the adaptive icon's 66 dp safe zone.</p>
<div class="panel" style="text-align:center">{img('construction.svg', 560)}</div>

<h2><small>03</small>App icon</h2>
<div class="panel"><div class="row">{sizes}</div>
<p class="cap">The standard icon holds up down to 24 px. Below 32 px, use the ultra-simple version:</p>
<div class="row">{micro}</div></div>

<h2><small>04</small>Mascot variations</h2>
<div class="grid g4">{lv_html}</div>

<h2><small>05</small>Logo</h2>
<div class="grid g3">
<div class="panel">{img('logo/gatonet_tv_stacked_transparent.svg', 300)}<p class="cap">Main (stacked): the cat leaning over the edge of the TV.</p></div>
<div class="panel" style="display:flex;flex-direction:column;justify-content:center">{img('logo/gatonet_tv_horizontal_transparent.svg', 330)}<p class="cap">Horizontal: emblem + wordmark.</p></div>
<div class="panel light" style="display:flex;flex-direction:column;justify-content:center">{img('logo/gatonet_tv_horizontal_light.svg', 330)}<p class="cap" style="color:#555">On a light background.</p></div>
</div>
<div class="panel" style="margin-top:18px;text-align:center">{img('logo/gatonet_tv_wordmark_transparent.svg', 520)}
<p class="cap">Custom-drawn wordmark using the cat's same circle + bar (G, a, o, e are circles). It doesn't depend on any installed font.</p></div>

<h2><small>06</small>Monochrome</h2>
<div class="grid g3">
<div class="panel" style="text-align:center">{img('mono/gatonet_cat_mono_white.svg', 160)}</div>
<div class="panel light" style="text-align:center">{img('mono/gatonet_cat_mono_black.svg', 160)}</div>
<div class="panel" style="display:flex;align-items:center">{img('mono/gatonet_tv_horizontal_mono_white.svg', 320)}</div>
</div>
<p class="cap">The details are cut-outs of the silhouette, not ink, so it works on any background. It also serves as the <code>monochrome</code> layer for themed icons (Android 13+).</p>

<h2><small>07</small>Palette</h2>
<p class="lead">It is the app's <code>Theme.kt</code> palette, with no new interface colors. The brand only adds supporting tones for the cat.</p>
<div class="pal">{pal_html}</div>

<h2><small>08</small>Typography</h2>
<div class="grid g3">
<div class="panel"><h3 style="margin-top:0">Wordmark</h3><p class="cap">Custom geometric lettering (vector). Never retype “GatoNet” in a font: use the file.</p></div>
<div class="panel"><h3 style="margin-top:0;font-family:Roboto,Arial">Roboto (interface)</h3><p class="cap">The Android TV default font the app already uses. Medium for titles and Regular for text. It keeps consistency with the current interface.</p></div>
<div class="panel"><h3 style="margin-top:0;font-family:Montserrat,'Avenir Next',Arial;font-weight:800">Montserrat ExtraBold</h3><p class="cap">Optional, only for pieces outside the app (web page, social media). It is the closest font to the wordmark; don't use it inside the app.</p></div>
</div>

<h2><small>09</small>In the app</h2>
<p class="lead">Real captures of the app (Google TV emulator) and of the GP520 launcher, not mockups.
Components in <code>ui/components/Brand.kt</code>: <code>BrandCat</code>, <code>BrandLockup</code>, <code>BrandSignature</code>, <code>BrandMessage</code>.</p>
<div class="grid g3" style="grid-template-columns:repeat(auto-fit,minmax(360px,1fr))"><div>{shot("gp520_apps_row.png")}<p class="cap">Google TV on the GP520: the “Your apps” row uses the <b>round icon</b>. The 320×180 banner shows in launchers like Projectivy.</p></div><div>{shot("app_first_run.png")}<p class="cap">First run: the full logo (cat + wordmark) introduces the brand.</p></div><div>{shot("app_guide.png")}<p class="cap">Guide: the cat in the top bar, left of the search. It is decorative and never takes focus.</p></div><div>{shot("app_settings.png")}<p class="cap">Settings: cat in the title and signature with the version in the footer.</p></div><div>{shot("app_favorites_empty.png")}<p class="cap">Empty state: the expressive cat (raised eyebrow) with microcopy.</p></div><div>{shot("app_exit.png")}<p class="cap">“Exit?”: the cat and a short line. Focus stays on Cancel.</p></div></div>

<h2><small>10</small>Quick usage guide</h2>
<div class="grid g3">
<div class="panel"><ul class="rules">
<li><b>Clear space:</b> around the logo, at least the height of the wordmark's “o”.</li>
<li><b>Minimum size:</b> the standard icon goes down to 32 px; below that, use micro. The wordmark goes down to 96 px wide.</li>
<li><b>Background:</b> graphite <code>{BG}</code> or <code>{SURFACE}</code>. On a light background, use the light version or the black mono one.</li>
</ul></div>
<div class="panel"><ul class="rules">
<li><b>Blue</b> only for accents: outline, “Net”, focus and progress. Never as the icon background.</li>
<li><b>Mascot and wordmark</b> are separate files; don't distort them or reposition one relative to the other.</li>
<li><b>Tone of voice:</b> wry and clever, never childish. Short, direct text; the cat is in the image, not in every sentence.</li>
<li><b>Expressive</b> (eyebrow) only when the cat “speaks”: empty states. On other screens, use the standard one.</li>
</ul></div>
<div class="dont"><div>✕ No glow, gradient or neon on the blue</div><div>✕ No hat, sword or ship</div>
<div>✕ Don't move the eye patch to the other side</div><div>✕ Don't crop the cat into a square with a margin</div></div>
</div>
</main></body></html>"""
    write("brand_board.html", html)


if __name__ == "__main__":
    build(do_png="--png" in sys.argv)
    print("ok")
