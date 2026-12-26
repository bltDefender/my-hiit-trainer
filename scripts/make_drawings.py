"""Erzeugt die Strichzeichnungen (SVG) für die Übungen ohne Foto.

Aufruf: python3 make_drawings.py ZIELORDNER
"""
import os
import sys

OUT = sys.argv[1] if len(sys.argv) > 1 else "drawings"
INK, FAR, ACC, BG, FLOOR, WALL = "#23262b", "#9aa0a8", "#ff4f00", "#eef0f2", "#c9ccd1", "#b3b8bf"
W = 3.4


def pl(points, color=INK, w=W):
    pts = " ".join(f"{x},{y}" for x, y in points)
    return f'<polyline points="{pts}" fill="none" stroke="{color}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round"/>'


def head(c, color=INK):
    return f'<circle cx="{c[0]}" cy="{c[1]}" r="6" fill="{BG}" stroke="{color}" stroke-width="{W}"/>'


def line(a, b, color, w=3):
    return pl([a, b], color, w)


def panel(items, floor=90, wall=None):
    parts = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 150 100"><rect width="150" height="100" fill="{BG}"/>']
    parts.append(line((8, floor), (142, floor), FLOOR, 2))
    if wall:
        parts.append(line((wall, 8), (wall, floor), WALL, 4))
    parts += items
    parts.append("</svg>")
    return "".join(parts)


def side(hd, sh, hip, arms=(), legs=(), torso_color=INK):
    out = []
    for pts, col in legs:
        out.append(pl(pts, col))
    out.append(pl([sh, hip], torso_color))
    for pts, col in arms:
        out.append(pl(pts, col))
    out.append(head(hd))
    return out


def front(hd, shl, shr, hip, arms=(), legs=()):
    mid = ((shl[0] + shr[0]) / 2, (shl[1] + shr[1]) / 2)
    out = []
    for pts, col in legs:
        out.append(pl(pts, col))
    out.append(pl([mid, hip]))
    out.append(line(shl, shr, INK))
    for pts, col in arms:
        out.append(pl(pts, col))
    out.append(head(hd))
    return out


P = {}

P["wall-sit"] = [
    panel(side((60, 21), (58, 32), (58, 52),
               arms=[([(58, 32), (57, 46), (59, 60)], INK)],
               legs=[([(60, 52), (60, 71), (60, 90)], FAR), ([(58, 52), (58, 71), (58, 90)], INK)]), wall=50),
    panel(side((60, 40), (58, 51), (58, 71),
               arms=[([(58, 51), (62, 63), (74, 68)], INK)],
               legs=[([(60, 71), (80, 71), (80, 90)], FAR), ([(58, 71), (78, 71), (78, 90)], ACC)]), wall=50),
]

P["pike-pushup"] = [
    panel(side((109, 66), (100, 62), (82, 54),
               arms=[([(100, 62), (103, 76), (106, 90)], INK)],
               legs=[([(82, 54), (73, 72), (64, 90)], INK)])),
    panel(side((108, 82), (98, 76), (84, 60),
               arms=[([(98, 76), (92, 86), (106, 90)], INK)],
               legs=[([(84, 60), (74, 75), (64, 90)], INK)])),
]

P["side-lunge"] = [
    panel(front((75, 19), (68, 31), (82, 31), (75, 52),
                arms=[([(68, 31), (63, 42), (73, 46)], INK), ([(82, 31), (87, 42), (77, 46)], INK)],
                legs=[([(71, 52), (71, 71), (71, 90)], INK), ([(79, 52), (79, 71), (79, 90)], INK)])),
    panel(front((82, 27), (75, 38), (89, 38), (82, 60),
                arms=[([(75, 38), (72, 47), (81, 51)], INK), ([(89, 38), (92, 47), (83, 51)], INK)],
                legs=[([(78, 60), (63, 75), (48, 90)], INK), ([(86, 60), (102, 72), (98, 90)], ACC)])),
]

P["hohes-marschieren"] = [
    panel(side((60, 21), (60, 31), (60, 51),
               arms=[([(60, 31), (52, 43), (48, 55)], INK), ([(60, 31), (68, 41), (76, 34)], FAR)],
               legs=[([(60, 51), (60, 70), (60, 90)], INK), ([(60, 51), (80, 51), (80, 70)], ACC)])),
    panel(side((60, 21), (60, 31), (60, 51),
               arms=[([(60, 31), (68, 41), (76, 34)], INK), ([(60, 31), (52, 43), (48, 55)], FAR)],
               legs=[([(60, 51), (80, 51), (80, 70)], FAR), ([(60, 51), (60, 70), (60, 90)], INK)])),
]

P["wadenheben"] = [
    panel(side((75, 21), (75, 31), (75, 51),
               arms=[([(75, 31), (86, 38), (94, 40)], INK)],
               legs=[([(75, 51), (75, 70), (75, 90)], INK), ([(75, 90), (85, 90)], INK)]), wall=97),
    panel(side((75, 13), (75, 23), (75, 43),
               arms=[([(75, 23), (86, 30), (94, 32)], INK)],
               legs=[([(75, 43), (75, 62), (75, 82)], INK), ([(75, 82), (85, 90)], ACC)]), wall=97),
]

P["good-morning"] = [
    panel(side((60, 21), (60, 31), (60, 51),
               arms=[([(60, 31), (52, 25), (60, 17)], INK)],
               legs=[([(60, 51), (60, 70), (60, 90)], INK)])),
    panel(side((78, 38), (70, 42), (52, 52),
               arms=[([(70, 42), (66, 33), (76, 34)], INK)],
               legs=[([(52, 52), (55, 71), (58, 90)], INK)])),
]

P["vorfuss-jack"] = [
    panel(front((75, 19), (68, 31), (82, 31), (75, 52),
                arms=[([(68, 31), (65, 44), (67, 56)], INK), ([(82, 31), (85, 44), (83, 56)], INK)],
                legs=[([(72, 52), (72, 71), (72, 88)], INK), ([(78, 52), (78, 71), (78, 88)], INK)])),
    panel(front((75, 19), (68, 31), (82, 31), (75, 52),
                arms=[([(68, 31), (58, 20), (54, 8)], ACC), ([(82, 31), (92, 20), (96, 8)], ACC)],
                legs=[([(72, 52), (64, 71), (57, 88)], INK), ([(78, 52), (86, 71), (93, 88)], INK)])),
]

P["sumo-squat"] = [
    panel(front((75, 19), (68, 31), (82, 31), (75, 52),
                arms=[([(68, 31), (63, 42), (73, 45)], INK), ([(82, 31), (87, 42), (77, 45)], INK)],
                legs=[([(70, 52), (60, 71), (52, 90)], INK), ([(80, 52), (90, 71), (98, 90)], INK)])),
    panel(front((75, 36), (68, 48), (82, 48), (75, 68),
                arms=[([(68, 48), (63, 58), (73, 62)], INK), ([(82, 48), (87, 58), (77, 62)], INK)],
                legs=[([(70, 68), (54, 76), (52, 90)], ACC), ([(80, 68), (96, 76), (98, 90)], ACC)])),
]

P["hollow-hold"] = [
    panel(side((26, 84), (38, 86), (58, 86),
               arms=[([(38, 86), (24, 86), (10, 86)], INK)],
               legs=[([(58, 86), (78, 86), (98, 86)], INK)])),
    panel(side((44, 64), (52, 72), (70, 86),
               arms=[([(52, 72), (38, 68), (25, 64)], ACC)],
               legs=[([(70, 86), (89, 80), (108, 74)], ACC)])),
]

os.makedirs(OUT, exist_ok=True)
for name, panels in P.items():
    for i, svg in enumerate(panels):
        with open(f"{OUT}/pic-{name}_{i}.svg", "w", encoding="utf-8") as f:
            f.write(svg)
print(f"{len(os.listdir(OUT))} Zeichnungen in {OUT}")
