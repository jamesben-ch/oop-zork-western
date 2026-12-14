"""Erzeugt die Raumbilder fuer Zork (SVG). Danach als PNG nach src/main/resources/images/backgrounds/:
    python3 tools/raumbilder.py /tmp/svg && for f in /tmp/svg/*.svg; do rsvg-convert -w 1200 -h 800 $f -o src/main/resources/images/backgrounds/$(basename $f .svg).png; done

Blick immer nach Norden: Rueckwand = Nord, links = West, rechts = Ost, unten = Sued.
"""
import math
import random
import sys
from pathlib import Path

W, H = 1200, 800
BX1, BX2, BY1, BY2 = 300, 900, 170, 580  # Rueckwand
FONT = "DejaVu Sans, Verdana, sans-serif"


def poly(pts, fill, extra=""):
    p = " ".join(f"{x:.1f},{y:.1f}" for x, y in pts)
    return f'<polygon points="{p}" fill="{fill}" {extra}/>'


def rect(x, y, w, h, fill, rx=0, extra=""):
    return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}" fill="{fill}" {extra}/>'


def circle(cx, cy, r, fill, extra=""):
    return f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="{fill}" {extra}/>'


def text(x, y, s, size=22, fill="#3d3a6b", weight="bold", anchor="middle", extra=""):
    return (f'<text x="{x}" y="{y}" font-family="{FONT}" font-size="{size}" '
            f'font-weight="{weight}" fill="{fill}" text-anchor="{anchor}" {extra}>{s}</text>')


# ---------- Defs (Verlaeufe) ----------

def defs(c):
    return f"""<defs>
  <linearGradient id="gBack" x1="0" y1="0" x2="0" y2="1">
    <stop offset="0" stop-color="{c['back_top']}"/><stop offset="1" stop-color="{c['back_bottom']}"/></linearGradient>
  <linearGradient id="gLeft" x1="0" y1="0" x2="1" y2="0">
    <stop offset="0" stop-color="{c['side_dark']}"/><stop offset="1" stop-color="{c['side']}"/></linearGradient>
  <linearGradient id="gRight" x1="1" y1="0" x2="0" y2="0">
    <stop offset="0" stop-color="{c['side_dark']}"/><stop offset="1" stop-color="{c['side']}"/></linearGradient>
  <linearGradient id="gCeil" x1="0" y1="0" x2="0" y2="1">
    <stop offset="0" stop-color="{c['ceil_dark']}"/><stop offset="1" stop-color="{c['ceil']}"/></linearGradient>
  <linearGradient id="gFloor" x1="0" y1="0" x2="0" y2="1">
    <stop offset="0" stop-color="{c['floor']}"/><stop offset="1" stop-color="{c['floor_dark']}"/></linearGradient>
  <linearGradient id="gCone" x1="0" y1="0" x2="0" y2="1">
    <stop offset="0" stop-color="{c['light']}" stop-opacity="0.55"/><stop offset="1" stop-color="{c['light']}" stop-opacity="0"/></linearGradient>
  <linearGradient id="gDoorway" x1="0" y1="0" x2="0" y2="1">
    <stop offset="0" stop-color="{c['doorway_top']}"/><stop offset="1" stop-color="{c['doorway_bottom']}"/></linearGradient>
  <linearGradient id="gSky" x1="0" y1="0" x2="0" y2="1">
    <stop offset="0" stop-color="#8fb8e8"/><stop offset="1" stop-color="#f6d6e4"/></linearGradient>
  <linearGradient id="gSouth" x1="0" y1="0" x2="0" y2="1">
    <stop offset="0" stop-color="#ffffff" stop-opacity="0"/><stop offset="1" stop-color="#ffffff" stop-opacity="0.75"/></linearGradient>
  <radialGradient id="gGlow">
    <stop offset="0" stop-color="{c['light']}" stop-opacity="0.9"/><stop offset="1" stop-color="{c['light']}" stop-opacity="0"/></radialGradient>
  <radialGradient id="gVignette" cx="0.5" cy="0.45" r="0.75">
    <stop offset="0.6" stop-color="#2a2550" stop-opacity="0"/><stop offset="1" stop-color="#2a2550" stop-opacity="0.28"/></radialGradient>
</defs>"""


# ---------- Raumhuelle ----------

def shell(c):
    out = [
        poly([(0, 0), (W, 0), (BX2, BY1), (BX1, BY1)], "url(#gCeil)"),
        poly([(0, 0), (BX1, BY1), (BX1, BY2), (0, H)], "url(#gLeft)"),
        poly([(W, 0), (BX2, BY1), (BX2, BY2), (W, H)], "url(#gRight)"),
        rect(BX1, BY1, BX2 - BX1, BY2 - BY1, "url(#gBack)"),
        poly([(BX1, BY2), (BX2, BY2), (W, H), (0, H)], "url(#gFloor)"),
        # Kanten / Leisten
        f'<polyline points="0,0 {BX1},{BY1} {BX2},{BY1} {W},0" fill="none" stroke="{c["trim"]}" stroke-width="6"/>',
        f'<polyline points="0,{H} {BX1},{BY2} {BX2},{BY2} {W},{H}" fill="none" stroke="{c["trim_floor"]}" stroke-width="8"/>',
    ]
    return "\n".join(out)


def floor_planks(c, n=9):
    """Perspektivische Bodenlinien Richtung Fluchtpunkt."""
    out = []
    for i in range(1, n):
        xb = BX1 + (BX2 - BX1) * i / n
        xf = W * i / n
        out.append(f'<line x1="{xb:.1f}" y1="{BY2}" x2="{xf:.1f}" y2="{H}" stroke="{c["floor_line"]}" stroke-width="2" opacity="0.5"/>')
    return "\n".join(out)


def rug(fill, stripe):
    pts = [(470, 640), (730, 640), (820, 760), (380, 760)]
    return poly(pts, fill, 'opacity="0.95"') + "\n" + \
        f'<line x1="440" y1="700" x2="760" y2="700" stroke="{stripe}" stroke-width="10" opacity="0.8"/>'


# ---------- Licht ----------

def ceiling_lamp(x, y, c, width=90):
    return "\n".join([
        rect(x - width / 2, y - 6, width, 12, c["lamp"], rx=6),
        poly([(x - width / 2, y + 6), (x + width / 2, y + 6), (x + width * 1.6, BY2 + 60), (x - width * 1.6, BY2 + 60)],
             "url(#gCone)", 'opacity="0.55"'),
    ])


def pendant(x, y_top, y, c, shade="#f7c59f"):
    return "\n".join([
        f'<line x1="{x}" y1="{y_top}" x2="{x}" y2="{y}" stroke="#3d3a6b" stroke-width="3"/>',
        circle(x, y + 22, 70, "url(#gGlow)", 'opacity="0.55"'),
        poly([(x - 28, y + 26), (x + 28, y + 26), (x + 14, y), (x - 14, y)], shade),
        circle(x, y + 28, 7, "#fff6d8"),
    ])


def vignette():
    return rect(0, 0, W, H, "url(#gVignette)")


# ---------- Tueren ----------

def left_wall_y(x):
    return 170 * x / 300, 800 - 220 * x / 300  # oben, unten


def right_wall_y(x):
    return left_wall_y(W - x)


def side_door(side, label, c, x1=140, x2=250):
    f = left_wall_y if side == "west" else right_wall_y
    if side == "ost":
        x1, x2 = W - x1, W - x2
    t1, b1 = f(x1)
    t2, b2 = f(x2)
    d1 = b1 - 0.6 * (b1 - t1)
    d2 = b2 - 0.6 * (b2 - t2)
    frame = 12
    out = [
        poly([(x1 - (frame if side == "west" else -frame), d1 - frame), (x2 + (frame if side == "west" else -frame), d2 - frame),
              (x2 + (frame if side == "west" else -frame), b2), (x1 - (frame if side == "west" else -frame), b1)], c["door_frame"]),
        poly([(x1, d1), (x2, d2), (x2, b2), (x1, b1)], "url(#gDoorway)"),
        # Lichtschein auf dem Boden vor der Tuer
        poly([(x1, b1), (x2, b2), (x2 + (90 if side == "west" else -90), b2 + 40), (x1 + (60 if side == "west" else -60), b1 + 70)],
             c["light"], 'opacity="0.25"'),
    ]
    sx = (x1 + x2) / 2
    sy = min(d1, d2) - 52
    arrow = "◀ " if side == "west" else ""
    arrow_r = " ▶" if side == "ost" else ""
    out.append(sign(sx, sy, f"{arrow}{label}{arrow_r}", c))
    return "\n".join(out)


def back_door(label, c, x=600, w=130, h=230, glass=False):
    out = [
        rect(x - w / 2 - 12, BY2 - h - 12, w + 24, h + 12, c["door_frame"], rx=6),
        rect(x - w / 2, BY2 - h, w, h, "url(#gDoorway)", rx=3),
    ]
    if glass:
        out += [
            f'<line x1="{x}" y1="{BY2 - h}" x2="{x}" y2="{BY2}" stroke="{c["door_frame"]}" stroke-width="8"/>',
            poly([(x - w / 2 + 12, BY2 - h + 20), (x - w / 2 + 40, BY2 - h + 20), (x - w / 2 + 20, BY2 - 40), (x - w / 2 + 12, BY2 - 40)],
                 "#ffffff", 'opacity="0.35"'),
        ]
    out.append(poly([(x - w / 2, BY2), (x + w / 2, BY2), (x + w / 2 + 50, BY2 + 70), (x - w / 2 - 50, BY2 + 70)],
                    c["light"], 'opacity="0.22"'))
    out.append(sign(x, BY2 - h - 42, f"▲ {label}", c))
    return "\n".join(out)


def south_exit(label, c):
    return "\n".join([
        poly([(450, 690), (750, 690), (820, H), (380, H)], "url(#gSouth)"),
        f'<polyline points="560,712 600,742 640,712" fill="none" stroke="#ffffff" stroke-width="10" '
        f'stroke-linecap="round" stroke-linejoin="round" opacity="0.9"/>',
        f'<polyline points="560,742 600,772 640,742" fill="none" stroke="#ffffff" stroke-width="10" '
        f'stroke-linecap="round" stroke-linejoin="round" opacity="0.6"/>',
        sign(600, 672, f"▼ {label}", c),
    ])


def sign(x, y, s, c):
    w = 22 + 13.2 * len(s)
    return "\n".join([
        rect(x - w / 2, y - 22, w, 36, c["sign"], rx=10, extra='stroke="#ffffff" stroke-width="3"'),
        text(x, y + 4, s, size=20, fill=c["sign_text"]),
    ])


# ---------- Moebel / Details ----------

def window(x, y, w, h, c, snow=True, seed=1):
    rnd = random.Random(seed)
    out = [
        rect(x - 10, y - 10, w + 20, h + 20, c["door_frame"], rx=6),
        rect(x, y, w, h, "url(#gSky)"),
        # Huegel und Baeume
        f'<path d="M{x},{y + h * 0.75} Q{x + w * 0.3},{y + h * 0.55} {x + w * 0.6},{y + h * 0.72} T{x + w},{y + h * 0.68} V{y + h} H{x} Z" fill="#e9eef7"/>',
    ]
    for i in range(3):
        tx = x + w * (0.2 + 0.3 * i)
        ty = y + h * 0.72
        out.append(poly([(tx, ty - h * 0.3), (tx + 18, ty), (tx - 18, ty)], "#7fa7a0"))
    if snow:
        for _ in range(int(w * h / 900)):
            out.append(circle(x + rnd.random() * w, y + rnd.random() * h, rnd.choice([2, 2.5, 3]), "#ffffff", 'opacity="0.9"'))
    out += [
        f'<line x1="{x + w / 2}" y1="{y}" x2="{x + w / 2}" y2="{y + h}" stroke="{c["door_frame"]}" stroke-width="6"/>',
        f'<line x1="{x}" y1="{y + h / 2}" x2="{x + w}" y2="{y + h / 2}" stroke="{c["door_frame"]}" stroke-width="6"/>',
        poly([(x + 10, y + 10), (x + 40, y + 10), (x + 15, y + h / 2 - 10), (x + 10, y + h / 2 - 10)], "#ffffff", 'opacity="0.35"'),
    ]
    return "\n".join(out)


def plant(x, y, s=1.0, pot="#f08a7e"):
    return "\n".join([
        f'<path d="M{x},{y - 40 * s} q-40,-30 -30,-80" stroke="#4fa88a" stroke-width="{10 * s}" fill="none" stroke-linecap="round"/>',
        f'<path d="M{x},{y - 40 * s} q35,-35 25,-90" stroke="#5bbf98" stroke-width="{10 * s}" fill="none" stroke-linecap="round"/>',
        f'<ellipse cx="{x - 30 * s}" cy="{y - 105 * s}" rx="{22 * s}" ry="{12 * s}" fill="#5bbf98" transform="rotate(-30 {x - 30 * s} {y - 105 * s})"/>',
        f'<ellipse cx="{x + 25 * s}" cy="{y - 115 * s}" rx="{24 * s}" ry="{12 * s}" fill="#4fa88a" transform="rotate(30 {x + 25 * s} {y - 115 * s})"/>',
        f'<ellipse cx="{x}" cy="{y - 70 * s}" rx="{20 * s}" ry="{10 * s}" fill="#6fd0a8" transform="rotate(-70 {x} {y - 70 * s})"/>',
        poly([(x - 30 * s, y - 45 * s), (x + 30 * s, y - 45 * s), (x + 22 * s, y), (x - 22 * s, y)], pot),
    ])


def wall_clock(x, y, r=28):
    return "\n".join([
        circle(x, y, r + 5, "#3d3a6b"), circle(x, y, r, "#ffffff"),
        f'<line x1="{x}" y1="{y}" x2="{x}" y2="{y - r * 0.7}" stroke="#3d3a6b" stroke-width="4" stroke-linecap="round"/>',
        f'<line x1="{x}" y1="{y}" x2="{x + r * 0.5}" y2="{y + 4}" stroke="#3d3a6b" stroke-width="4" stroke-linecap="round"/>',
    ])


def garland(x1, x2, y, colors, seed=3):
    rnd = random.Random(seed)
    out = [f'<path d="M{x1},{y} Q{(x1 + x2) / 2},{y + 30} {x2},{y}" stroke="#3d3a6b" stroke-width="2" fill="none"/>']
    n = 10
    for i in range(1, n):
        t = i / n
        px = x1 + (x2 - x1) * t
        py = y + 60 * t * (1 - t)
        out.append(poly([(px - 10, py), (px + 10, py), (px, py + 22)], colors[i % len(colors)]))
    return "\n".join(out)


def wrap(c, body):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}" width="{W}" height="{H}">\n'
            + defs(c) + "\n" + body + "\n" + vignette() + "\n</svg>\n")


# =====================================================================
# Raeume
# =====================================================================

PASTEL = dict(
    trim="#ffffff", trim_floor="#f3a89a", floor_line="#c9928a", lamp="#ffffff", light="#fff4c2",
    door_frame="#3d3a6b", doorway_top="#fff6d8", doorway_bottom="#f7c59f",
    sign="#3fb5a8", sign_text="#ffffff",
)


def hoersaal():
    c = dict(PASTEL, back_top="#e9c8e0", back_bottom="#dcb6d6", side="#cfa7cb", side_dark="#b48cb6",
             ceil="#efe0ee", ceil_dark="#d4bfd8", floor="#e8b9a8", floor_dark="#d99d8d")
    b = [shell(c), floor_planks(c)]
    # Leinwand
    b += [rect(390, 200, 420, 250, "#ffffff", rx=4, extra='stroke="#3d3a6b" stroke-width="6"'),
          rect(410, 220, 380, 50, "#f4c6d4"),
          rect(410, 285, 180, 140, "#c7b8ea"), rect(605, 285, 185, 65, "#a9dcd5"), rect(605, 360, 185, 65, "#ffd9a8"),
          circle(500, 355, 35, "#ffffff", 'opacity="0.7"'),
          text(600, 254, "OOP mit Java", size=26, fill="#3d3a6b")]
    # Wandtafel links an der Rueckwand
    b += [rect(318, 300, 60, 150, "#4f7a6f", rx=3, extra='stroke="#c9a47a" stroke-width="6"'),
          rect(822, 300, 60, 150, "#4f7a6f", rx=3, extra='stroke="#c9a47a" stroke-width="6"')]
    # Pult
    b += [rect(520, 500, 160, 80, "#c98f6b", rx=6), rect(520, 500, 160, 14, "#e0a982", rx=4),
          rect(560, 470, 70, 32, "#3d3a6b", rx=4), rect(566, 475, 58, 22, "#a9dcd5")]
    # Sitzreihen (gebogen)
    for i, (y, sw) in enumerate([(620, 380), (690, 470), (765, 560)]):
        col = ["#f3a89a", "#f08a7e", "#e07a70"][i]
        b.append(f'<path d="M{600 - sw},{y + 20} Q600,{y - 30} {600 + sw},{y + 20} L{600 + sw},{y + 45} Q600,{y - 5} {600 - sw},{y + 45} Z" fill="{col}"/>')
        b.append(f'<path d="M{600 - sw},{y + 20} Q600,{y - 30} {600 + sw},{y + 20}" stroke="#ffd9c8" stroke-width="6" fill="none"/>')
    # Hefte und Laptop auf der vordersten Reihe
    b += [rect(330, 735, 70, 40, "#3d3a6b", rx=4, extra='transform="rotate(-8 365 755)"'),
          rect(336, 740, 58, 28, "#a9dcd5", rx=2, extra='transform="rotate(-8 365 755)"'),
          rect(800, 742, 60, 18, "#7c6bc4", rx=3, extra='transform="rotate(10 830 750)"'),
          rect(805, 728, 55, 16, "#3fb5a8", rx=3, extra='transform="rotate(10 830 735)"')]
    # Lampen
    b += [ceiling_lamp(450, 110, c, 120), ceiling_lamp(750, 110, c, 120)]
    b.append(side_door("west", "Campus", c))
    return wrap(c, "\n".join(b))


def taverne():
    c = dict(PASTEL, back_top="#5b4a8a", back_bottom="#7a5f9e", side="#6d5596", side_dark="#4a3a73",
             ceil="#4a3a73", ceil_dark="#2f2652", floor="#b9785e", floor_dark="#8f5a48",
             light="#ffd59a", trim="#8a6fc0", trim_floor="#d7905f", floor_line="#7a4a3a",
             doorway_top="#bfe3ff", doorway_bottom="#e8f3ff", sign="#f08a7e")
    b = [shell(c), floor_planks(c, 12)]
    # Backsteinmuster Rueckwand
    for row in range(10):
        y = BY1 + 10 + row * 40
        off = 0 if row % 2 == 0 else 40
        for x in range(BX1 + off, BX2, 80):
            b.append(rect(x + 4, y, 72, 34, "#ffffff", rx=3, extra='opacity="0.06"'))
    # Regal mit Flaschen
    for sy in (305, 375):
        b.append(rect(380, sy, 440, 10, "#c98f6b", rx=3))
        for i, x in enumerate(range(395, 810, 34)):
            col = ["#6fd0a8", "#f4c6d4", "#ffd9a8", "#a9dcd5", "#c7b8ea"][(i + sy) % 5]
            h = 40 + (i * 7 + sy) % 18
            b += [rect(x, sy - h, 18, h, col, rx=5, extra='opacity="0.95"'), rect(x + 5, sy - h - 12, 8, 14, col, rx=2)]
    # Neon-Schild mit Bierkrug
    b += [rect(480, 186, 240, 50, "none", rx=18, extra='stroke="#ff7ad9" stroke-width="5" opacity="0.95"'),
          rect(480, 186, 240, 50, "none", rx=18, extra='stroke="#ff7ad9" stroke-width="16" opacity="0.18"'),
          text(600, 222, "TAVERNE", size=30, fill="#ffd6f4", extra='letter-spacing="4"')]
    # Theke
    b += [rect(330, 440, 540, 30, "#e0a982", rx=8), rect(345, 470, 510, 115, "#a8664a"),
          rect(345, 470, 510, 115, "none", extra='stroke="#7a4a3a" stroke-width="4"')]
    for x in range(385, 850, 90):
        b.append(rect(x, 490, 60, 75, "#ffffff", rx=6, extra='opacity="0.08"'))
    # Zapfhahn und Krug
    b += [rect(560, 395, 16, 45, "#d9d9e8", rx=4), rect(600, 395, 16, 45, "#d9d9e8", rx=4),
          rect(680, 400, 34, 40, "#ffd36b", rx=4), rect(680, 396, 34, 10, "#ffffff", rx=4),
          f'<path d="M714,408 q16,0 16,14 q0,14 -16,14" stroke="#ffd36b" stroke-width="5" fill="none"/>']
    # Barhocker
    for x in (420, 560, 700):
        b += [f'<line x1="{x}" y1="560" x2="{x}" y2="640" stroke="#3d3a6b" stroke-width="7"/>',
              f'<ellipse cx="{x}" cy="560" rx="38" ry="12" fill="#3fb5a8"/>']
    # Runder Tisch vorne rechts
    b += [f'<ellipse cx="930" cy="700" rx="120" ry="34" fill="#e0a982"/>',
          f'<ellipse cx="930" cy="694" rx="120" ry="34" fill="#f0bf98"/>',
          rect(915, 725, 30, 75, "#a8664a"),
          rect(890, 650, 28, 34, "#ffd36b", rx=4), rect(890, 646, 28, 9, "#ffffff", rx=4),
          circle(965, 676, 16, "#f4c6d4")]
    # Seepferdchen (einfache Neon-Linie) an der rechten Wand
    b.append('<path d="M160,250 q-40,10 -30,50 q10,30 -15,55 q-25,30 10,60 q20,15 5,40" '
             'stroke="#7af7e8" stroke-width="6" fill="none" stroke-linecap="round" opacity="0.9"/>')
    b.append(circle(155, 255, 10, "#7af7e8", 'opacity="0.9"'))
    # Pendellampen
    b += [pendant(450, 60, 140, c), pendant(600, 40, 120, c), pendant(750, 60, 140, c)]
    b.append(side_door("ost", "Campus", c))
    return wrap(c, "\n".join(b))


def g_block():
    c = dict(PASTEL, back_top="#cfe0f2", back_bottom="#bcd2ea", side="#b0c6e3", side_dark="#8fa8cf",
             ceil="#eef3fb", ceil_dark="#cdd9ec", floor="#d9cfe8", floor_dark="#bfb0d8",
             trim_floor="#7c6bc4", floor_line="#9d8cc0", doorway_top="#9fd0f5", doorway_bottom="#e6f4ff",
             sign="#7c6bc4")
    b = [shell(c), floor_planks(c, 7)]
    # Glastuer nach draussen (Nord) mit Himmel
    b.append(back_door("Campus", c, glass=True, w=170, h=250))
    # Infotafel / Pinnwand
    b += [rect(340, 250, 150, 110, "#e0a982", rx=4, extra='stroke="#a8664a" stroke-width="6"'),
          rect(355, 265, 45, 35, "#fff6a8", extra='transform="rotate(-4 377 282)"'),
          rect(410, 262, 50, 40, "#a9dcd5"), rect(360, 310, 55, 38, "#f4c6d4"), rect(425, 312, 50, 34, "#ffffff"),
          circle(378, 268, 4, "#f08a7e"), circle(435, 266, 4, "#3fb5a8")]
    b.append(text(415, 395, "G-BLOCK", size=30, fill="#7c6bc4", extra='letter-spacing="3"'))
    # Spinde an der linken Wand
    for i in range(4):
        x1, x2 = 230 - i * 55, 280 - i * 55
        if x2 > 290:
            continue
        t1, b1 = left_wall_y(x1)
        t2, b2 = left_wall_y(x2)
        top1, top2 = b1 - 0.75 * (b1 - t1), b2 - 0.75 * (b2 - t2)
        col = ["#f08a7e", "#3fb5a8", "#ffd36b", "#c7b8ea"][i]
        b.append(poly([(x1, top1), (x2 - 4, top2), (x2 - 4, b2 - 8), (x1, b1 - 8)], col))
        for k in (0.2, 0.28, 0.36):
            b.append(f'<line x1="{x1 + 10}" y1="{top1 + (b1 - top1) * k}" x2="{x2 - 14}" y2="{top2 + (b2 - top2) * k}" stroke="#ffffff" stroke-width="3" opacity="0.6"/>')
    # Bank und Pflanze rechts an der Rueckwand
    b += [rect(700, 515, 150, 18, "#3fb5a8", rx=6), rect(710, 533, 12, 47, "#3d3a6b"), rect(828, 533, 12, 47, "#3d3a6b"),
          rect(712, 500, 40, 18, "#f4c6d4", rx=5), plant(870, 580, 0.9)]
    b.append(wall_clock(780, 230))
    # Neonleisten
    b += [ceiling_lamp(400, 95, c, 150), ceiling_lamp(800, 95, c, 150)]
    b.append(side_door("ost", "Sekretariat", c))
    b.append(rug("#c7b8ea", "#ffffff"))
    return wrap(c, "\n".join(b))


def sekretariat():
    c = dict(PASTEL, back_top="#fde3d0", back_bottom="#f7d1bc", side="#f2c2b0", side_dark="#dea18f",
             ceil="#fff3ea", ceil_dark="#f3d9cc", floor="#a9cfc6", floor_dark="#86b6ab",
             trim_floor="#3fb5a8", floor_line="#6c9c91", sign="#3fb5a8")
    b = [shell(c), floor_planks(c, 10)]
    # Fenster mit Schnee
    b.append(window(560, 210, 260, 190, c, snow=True, seed=7))
    # Girlande
    b.append(garland(330, 540, 200, ["#3fb5a8", "#f08a7e", "#ffd36b"]))
    # Aktenschraenke
    for i, x in enumerate((330, 420)):
        b += [rect(x, 380, 80, 200, "#7c6bc4" if i == 0 else "#c7b8ea", rx=4)]
        for k in range(4):
            b += [rect(x + 8, 390 + k * 48, 64, 40, "#ffffff", rx=3, extra='opacity="0.25"'),
                  rect(x + 30, 405 + k * 48, 20, 6, "#3d3a6b", rx=2)]
    b += [rect(338, 350, 30, 30, "#ffd36b", rx=3), rect(372, 340, 26, 40, "#f08a7e", rx=3)]
    # Schreibtisch mit Bildschirm
    b += [rect(560, 470, 300, 22, "#e0a982", rx=6), rect(575, 492, 20, 88, "#a8664a"), rect(825, 492, 20, 88, "#a8664a"),
          rect(745, 492, 90, 70, "#c98f6b", rx=4),
          rect(640, 375, 130, 85, "#3d3a6b", rx=6), rect(648, 383, 114, 69, "#a9dcd5"),
          rect(660, 395, 60, 10, "#ffffff"), rect(660, 412, 85, 8, "#ffffff", extra='opacity="0.7"'),
          rect(660, 426, 70, 8, "#ffffff", extra='opacity="0.7"'),
          rect(695, 460, 20, 12, "#3d3a6b"), rect(650, 476, 110, 10, "#ffffff", rx=3),
          rect(790, 448, 24, 24, "#f4c6d4", rx=4), f'<path d="M814,454 q10,0 10,8 q0,8 -10,8" stroke="#f4c6d4" stroke-width="4" fill="none"/>']
    b.append(wall_clock(500, 290, 24))
    # Buerostuhl vorne
    b += [f'<ellipse cx="700" cy="690" rx="70" ry="20" fill="#3d3a6b"/>', rect(690, 690, 20, 60, "#3d3a6b"),
          rect(640, 600, 120, 95, "#f08a7e", rx=20), rect(650, 610, 100, 25, "#ffffff", rx=10, extra='opacity="0.25"'),
          f'<line x1="640" y1="770" x2="760" y2="770" stroke="#3d3a6b" stroke-width="8" stroke-linecap="round"/>']
    # Pflanze und Stehlampe rechts
    b += [plant(1010, 730, 1.3, "#7c6bc4"),
          f'<line x1="1120" y1="300" x2="1120" y2="760" stroke="#3d3a6b" stroke-width="7"/>',
          f'<ellipse cx="1120" cy="762" rx="40" ry="10" fill="#3d3a6b"/>',
          poly([(1080, 300), (1160, 300), (1145, 240), (1095, 240)], "#ffffff"),
          poly([(1085, 300), (1155, 300), (1220, 560), (1020, 560)], "url(#gCone)", 'opacity="0.6"')]
    b.append(ceiling_lamp(600, 100, c, 110))
    b.append(side_door("west", "G-Block", c))
    return wrap(c, "\n".join(b))


def draussen():
    c = dict(PASTEL, back_top="#000", back_bottom="#000", side="#000", side_dark="#000", ceil="#000", ceil_dark="#000",
             floor="#cfe6c8", floor_dark="#a9d1a0", sign="#3fb5a8", doorway_top="#ffe9b8", doorway_bottom="#ffd08a")
    rnd = random.Random(11)
    b = [rect(0, 0, W, H, "url(#gSky)")]
    # Wolken und Sonne
    b += [circle(950, 120, 55, "#fff4c2", 'opacity="0.9"'), circle(950, 120, 110, "url(#gGlow)", 'opacity="0.6"')]
    for cx, cy in ((250, 110), (620, 80)):
        b += [f'<ellipse cx="{cx}" cy="{cy}" rx="90" ry="26" fill="#ffffff" opacity="0.85"/>',
              f'<ellipse cx="{cx + 40}" cy="{cy - 18}" rx="50" ry="24" fill="#ffffff" opacity="0.85"/>']
    # Huegel im Hintergrund (Norden, kein Weg)
    b += ['<path d="M0,430 Q250,330 520,410 T1200,380 V560 H0 Z" fill="#b9d6c9"/>',
          '<path d="M0,480 Q300,410 640,470 T1200,450 V600 H0 Z" fill="#a3cbb7"/>']
    # Wiese
    b.append('<path d="M0,520 Q600,480 1200,520 V800 H0 Z" fill="url(#gFloor)"/>')
    # Hecke / Zaun hinten (kein Durchgang nach Norden)
    for x in range(330, 880, 40):
        b.append(f'<ellipse cx="{x}" cy="505" rx="34" ry="24" fill="#7fbf8f"/>')
    # Platz (Pflaster) und Wege
    b += ['<ellipse cx="600" cy="640" rx="330" ry="90" fill="#f3e3d3"/>',
          '<path d="M330,620 Q150,560 0,560 V650 Q150,640 300,670 Z" fill="#f3e3d3"/>',
          '<path d="M870,620 Q1050,560 1200,560 V650 Q1050,640 900,670 Z" fill="#f3e3d3"/>',
          '<path d="M470,700 L730,700 L820,800 L380,800 Z" fill="#f3e3d3"/>']
    for k in range(6):
        b.append(f'<ellipse cx="600" cy="640" rx="{60 + k * 50}" ry="{16 + k * 14}" fill="none" stroke="#e2cdb8" stroke-width="3"/>')
    # Taverne-Gebaeude links (West)
    b += [rect(40, 380, 210, 190, "#f08a7e", rx=4), poly([(25, 385), (265, 385), (145, 300)], "#7c6bc4"),
          rect(120, 480, 50, 90, "#5b4a8a", rx=4), circle(145, 520, 40, "url(#gGlow)", 'opacity="0.7"'),
          rect(60, 420, 40, 40, "#ffe9b8", rx=3), rect(190, 420, 40, 40, "#ffe9b8", rx=3)]
    # A-Block rechts (Ost)
    b += [rect(950, 330, 220, 240, "#c7b8ea", rx=4), rect(950, 330, 220, 22, "#7c6bc4"),
          text(1060, 385, "A-BLOCK", size=22, fill="#3d3a6b")]
    for r in range(2):
        for k in range(3):
            b.append(rect(970 + k * 65, 410 + r * 60, 45, 40, "#e6f4ff", rx=3))
    b.append(rect(1035, 520, 50, 50, "#5b4a8a", rx=4))
    # Baeume
    for tx, ty, s in ((300, 470, 1.0), (900, 470, 1.1), (60, 640, 1.5)):
        b += [rect(tx - 8 * s, ty - 10, 16 * s, 70 * s, "#a8664a", rx=4),
              circle(tx, ty - 40 * s, 55 * s, "#6fbf8f"), circle(tx - 30 * s, ty - 10 * s, 35 * s, "#5aa97d"),
              circle(tx + 30 * s, ty - 15 * s, 38 * s, "#7fcf9c")]
    # Laterne und Bank
    b += [f'<line x1="820" y1="430" x2="820" y2="610" stroke="#3d3a6b" stroke-width="7"/>',
          rect(805, 410, 30, 26, "#3d3a6b", rx=4), circle(820, 423, 9, "#fff4c2"),
          rect(390, 585, 130, 14, "#c98f6b", rx=5), rect(390, 560, 130, 10, "#c98f6b", rx=5),
          rect(398, 599, 8, 25, "#3d3a6b"), rect(504, 599, 8, 25, "#3d3a6b")]
    # Wegweiser in der Mitte
    # Schneeflocken
    for _ in range(60):
        b.append(circle(rnd.random() * W, rnd.random() * 520, rnd.choice([2, 2.5, 3]), "#ffffff", 'opacity="0.85"'))
    # Schilder
    b += [sign(170, 270, "◀ Taverne", c), sign(1060, 290, "Hörsaal ▶", c), south_exit("G-Block", c)]
    return wrap(c, "\n".join(b))


RAEUME = {
    "campus": draussen,
    "lecture-hall": hoersaal,
    "tavern": taverne,
    "g-block": g_block,
    "office": sekretariat,
}

if __name__ == "__main__":
    ziel = Path(sys.argv[1])
    ziel.mkdir(parents=True, exist_ok=True)
    for name, f in RAEUME.items():
        (ziel / f"{name}.svg").write_text(f(), encoding="utf-8")
        print("geschrieben:", name)
