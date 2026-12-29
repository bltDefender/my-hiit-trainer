"""Erzeugt die Zeichnungen (SVG) für die Übungen ohne Foto.

Die Figur folgt üblichen Körperproportionen: Alle Längen und Breiten sind Anteile der Körpergröße S.
Arme und Beine werden aus Hüfte, Schulter und Zielpunkt berechnet, dadurch bleiben die Längen
in jeder Haltung gleich. Benötigt nur die Python-Standardbibliothek.

Aufruf: python3 make_drawings.py ZIELORDNER
"""
import math
import os
import sys

OUT = sys.argv[1] if len(sys.argv) > 1 else "drawings"
W, H, FLOOR = 600, 400, 366
INK, BG = "#2b2320", "#eef0f2"
SKIN, SKIN_FAR, SHADE = "#d9a183", "#b98267", "#a8694d"
SHIRT, SHIRT_LINE = "#5f7f95", "#41596b"
SHORTS, SHORTS_FAR = "#2f3640", "#232830"
HAIR, SHOE, SHOE_FAR, SOLE = "#3a2a22", "#4a525c", "#363c44", "#ffffff"
ACC = "#ff4f00"

# Segmentlängen als Anteil der Körpergröße
THIGH, SHIN, UPPER, FORE, TORSO, ANKLE = 0.245, 0.24, 0.175, 0.15, 0.29, 0.042

# Umrisse: (Position entlang des Segments, Breite nach vorn, Breite nach hinten)
P_THIGH = [(0, .050, .054), (.25, .056, .051), (.55, .047, .042), (.85, .033, .031), (1, .031, .029)]
P_SHIN = [(0, .031, .028), (.12, .028, .034), (.3, .025, .046), (.5, .022, .038), (.78, .017, .020), (1, .017, .019)]
P_UPPER = [(0, .034, .036), (.22, .037, .036), (.5, .031, .032), (.8, .023, .024), (1, .021, .022)]
P_FORE = [(0, .022, .022), (.22, .028, .025), (.55, .021, .020), (1, .0135, .0135)]
P_UPPER_F = [(0, .029, .031), (.22, .033, .031), (.5, .027, .027), (.8, .021, .021), (1, .020, .020)]
P_THIGH_F = [(0, .040, .044), (.25, .047, .045), (.6, .042, .037), (.88, .031, .031), (1, .030, .030)]
P_SHIN_F = [(0, .030, .030), (.28, .037, .035), (.55, .029, .028), (.85, .017, .017), (1, .018, .018)]
P_TORSO = [(0, .030, .036), (.10, .042, .056), (.30, .066, .064), (.48, .060, .054), (.70, .050, .040), (.88, .052, .052), (1, .050, .064)]


def add(a, b, k=1.0):
    return (a[0] + b[0] * k, a[1] + b[1] * k)


def unit(a, b):
    dx, dy = b[0] - a[0], b[1] - a[1]
    n = math.hypot(dx, dy) or 1
    return dx / n, dy / n


def polar(deg):
    """Richtung: 0 = nach unten, 90 = nach rechts (Blickrichtung), 180 = nach oben."""
    r = math.radians(deg)
    return math.sin(r), math.cos(r)


def smooth(pts, closed=True):
    """Weiche Kurve durch alle Punkte (Catmull-Rom als Bézier)."""
    n = len(pts)
    g = (lambda i: pts[i % n]) if closed else (lambda i: pts[max(0, min(n - 1, i))])
    d = f"M{pts[0][0]:.1f},{pts[0][1]:.1f}"
    for i in range(n if closed else n - 1):
        p0, p1, p2, p3 = g(i - 1), g(i), g(i + 1), g(i + 2)
        c1 = (p1[0] + (p2[0] - p0[0]) / 6, p1[1] + (p2[1] - p0[1]) / 6)
        c2 = (p2[0] - (p3[0] - p1[0]) / 6, p2[1] - (p3[1] - p1[1]) / 6)
        d += f"C{c1[0]:.1f},{c1[1]:.1f} {c2[0]:.1f},{c2[1]:.1f} {p2[0]:.1f},{p2[1]:.1f}"
    return d + ("Z" if closed else "")


def circ(c, r):
    return f"M{c[0]-r:.1f},{c[1]:.1f}a{r:.1f},{r:.1f} 0 1 0 {2*r:.1f},0a{r:.1f},{r:.1f} 0 1 0 {-2*r:.1f},0Z"


def group(shapes, w=3.2):
    """Zeichnet Formen als verschmolzene Fläche mit gemeinsamer Außenlinie."""
    a = "".join(f'<path d="{d}" fill="{INK}" stroke="{INK}" stroke-width="{2*w}" stroke-linejoin="round"/>' for d, _ in shapes)
    return a + "".join(f'<path d="{d}" fill="{c}"/>' for d, c in shapes)


def stroke(pts, color=SHADE, w=2.4, op=1):
    return f'<path d="{smooth(pts, False)}" fill="none" stroke="{color}" stroke-width="{w}" stroke-linecap="round" opacity="{op}"/>'


class Fig:
    def __init__(self, s):
        self.s = s

    def at(self, a, b, t, off):
        """Punkt bei Anteil t zwischen a und b, seitlich versetzt (positiv = Körpervorderseite)."""
        d = unit(a, b)
        p = (a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t)
        return p[0] + d[1] * off * self.s, p[1] - d[0] * off * self.s

    def seg(self, a, b, prof, color, side=1, t0=0.0, t1=1.0, grow=0.0):
        rows = [r for r in prof if t0 <= r[0] <= t1]
        if t1 < 1:
            hi = next(r for r in prof if r[0] > t1)
            lo = rows[-1]
            k = (t1 - lo[0]) / (hi[0] - lo[0])
            rows.append((t1, lo[1] + (hi[1] - lo[1]) * k, lo[2] + (hi[2] - lo[2]) * k))
        f = [self.at(a, b, t, (x + grow) * side) for t, x, _ in rows]
        k = [self.at(a, b, t, -(y + grow) * side) for t, _, y in rows]
        out = [(smooth_open_body(f, k), color)]
        if t0 == 0:
            out.append((circ(a, (rows[0][1] + rows[0][2]) / 2 * self.s + grow * self.s), color))
        if t1 == 1:
            out.append((circ(b, (rows[-1][1] + rows[-1][2]) / 2 * self.s), color))
        return out

    def ik(self, a, b, l1, l2, bend):
        """Mittelgelenk zwischen a und b. bend = 1 oder -1 wählt die Beugerichtung."""
        l1, l2 = l1 * self.s, l2 * self.s
        d = math.hypot(b[0] - a[0], b[1] - a[1])
        u = unit(a, b)
        d2 = min(d, (l1 + l2) * .9995)
        b = add(a, u, d2)
        x = (l1 * l1 - l2 * l2 + d2 * d2) / (2 * d2)
        h = math.sqrt(max(l1 * l1 - x * x, 0)) * bend
        return (a[0] + u[0] * x + u[1] * h, a[1] + u[1] * x - u[0] * h), b

    # ----- Seitenansicht, Blick nach rechts -----

    def shoe(self, ankle, deg, far=False):
        """Schuh von der Seite. deg = Neigung der Sohle, 0 = flach, positiv = Ferse angehoben."""
        s, r = self.s, math.radians(deg)
        def p(x, y):
            return (ankle[0] + (x * math.cos(r) - y * math.sin(r)) * s, ankle[1] + (x * math.sin(r) + y * math.cos(r)) * s)
        up = smooth([p(-.024, -.012), p(.020, -.014), p(.050, .008), p(.088, .017), p(.106, .030), p(.100, .040),
                     p(.03, .040), p(-.034, .040), p(-.040, .022)])
        sole = f'<path d="{smooth([p(-.036, .037), p(.03, .038), p(.100, .037)], False)}" fill="none" stroke="{SOLE}" stroke-width="{.010*s:.1f}" stroke-linecap="round"/>'
        return group([(up, SHOE_FAR if far else SHOE)]) + sole

    def leg_side(self, hip, ankle, foot=0, far=False, bend=1):
        c = SKIN_FAR if far else SKIN
        knee, ankle = self.ik(hip, ankle, THIGH, SHIN, bend)
        o = self.shoe(ankle, foot, far)
        o += group(self.seg(knee, ankle, P_SHIN, c) + self.seg(hip, knee, P_THIGH, c))
        if not far:
            o += stroke([self.at(knee, ankle, t, x) for t, x in ((.12, -.012), (.32, -.022), (.52, -.012))])
            o += stroke([self.at(hip, knee, t, x) for t, x in ((.62, .012), (.8, .014), (.93, .004))])
            o += stroke([self.at(hip, knee, .97, .018), self.at(knee, ankle, .03, .020), self.at(knee, ankle, .09, .014)])
        sh = SHORTS_FAR if far else SHORTS
        o += group(self.seg(hip, knee, P_THIGH, sh, t1=.52, grow=.005))
        return o

    def hand_side(self, wrist, d, c, flat):
        s = self.s
        if flat is not None:  # flach auf Boden oder Wand: flat = Fingerrichtung in Grad
            u = polar(flat)
            n = (u[1], -u[0])
            pts = [(-.012, .012), (.02, .016), (.055, .010), (.078, .004), (.078, -.006), (.03, -.010), (-.012, -.012)]
        else:
            u, n = d, (d[1], -d[0])
            pts = [(-.008, .013), (.018, .020), (.040, .022), (.062, .014), (.072, .002), (.060, -.010), (.03, -.016), (-.008, -.013)]
        return [(smooth([add(add(wrist, u, x * s), n, y * s) for x, y in pts]), c)]

    def arm_side(self, sh, wrist, bend=-1, far=False, flat=None):
        c = SKIN_FAR if far else SKIN
        el, wrist = self.ik(sh, wrist, UPPER, FORE, bend)
        o = group(self.hand_side(wrist, unit(el, wrist), c, flat) + self.seg(el, wrist, P_FORE, c) + self.seg(sh, el, P_UPPER, c))
        if not far:
            o += stroke([self.at(sh, el, t, x) for t, x in ((.36, .026), (.43, .004), (.36, -.022))])
            o += stroke([self.at(sh, el, t, x) for t, x in ((.55, .008), (.72, .010), (.88, .004))])
            o += stroke([self.at(el, wrist, t, x) for t, x in ((.12, .006), (.3, .008), (.46, .003))])
        return o

    def spine(self, hip, deg, curve):
        """Linie vom Nacken zur Hüfte, leicht gebogen. Liefert Punkte für t = 0 (Nacken) bis 1."""
        neck = add(hip, polar(deg), TORSO * self.s)
        d = unit(neck, hip)
        m = (d[1], -d[0])
        def q(t, off=0.0):
            b = curve * self.s * 4 * t * (1 - t)
            p = (neck[0] + (hip[0] - neck[0]) * t, neck[1] + (hip[1] - neck[1]) * t)
            return add(p, m, off * self.s - b)
        return neck, q

    def head_side(self, neck, deg):
        """Kopf im Profil. deg = Richtung vom Nacken zum Scheitel (180 = aufrecht)."""
        s, up = self.s, polar(deg)
        f = (-up[1], up[0])  # Gesichtsrichtung
        c = add(neck, up, .098 * s)
        def p(x, y):
            return add(add(c, f, x * s), up, y * s)
        throat = smooth([p(-.036, -.03), p(.022, -.045), p(.018, -.105), p(.030, -.125), p(-.042, -.125), p(-.032, -.085)])
        face = smooth([p(-.052, .012), p(-.040, .052), p(.000, .068), p(.040, .052), p(.050, .022), p(.050, .010), p(.066, -.012),
                       p(.053, -.018), p(.056, -.030), p(.051, -.038), p(.052, -.054), p(.032, -.064), p(.004, -.044), p(-.026, -.040), p(-.046, -.020)])
        hair = smooth([p(.046, .040), p(.030, .066), p(-.004, .076), p(-.044, .058), p(-.060, .016), p(-.050, -.022), p(-.030, -.030),
                       p(-.018, -.002), p(-.004, .012), p(.006, .036), p(.030, .042)])
        o = group([(throat, SKIN), (face, SKIN)]) + f'<path d="{hair}" fill="{HAIR}"/>'
        o += f'<path d="{smooth([p(-.016, .006), p(-.004, .008), p(-.003, -.008), p(-.012, -.018), p(-.018, -.006)])}" fill="{SKIN}" stroke="{SHADE}" stroke-width="2"/>'
        o += stroke([p(.030, .018), p(.038, .020), p(.046, .017)], INK, 2.6) + stroke([p(.036, .008), p(.042, .008)], INK, 3.4)
        return o + stroke([p(.038, -.036), p(.049, -.034)], INK, 2)

    def side(self, hip, deg, near_leg, far_leg, near_arm, far_arm, curve=0.0, head=None, arm_behind=False):
        """Ganze Figur. deg = Richtung Hüfte zu Nacken (180 = aufrecht), Beine und Arme als Zielpunkt plus Optionen."""
        neck, q = self.spine(hip, deg, curve)
        sh = q(.10, -.004)
        o = self.arm_side(add(sh, (.012 * self.s, 0)), far_arm[0], far=True, **far_arm[1]) if far_arm else ""
        o += self.leg_side(hip, far_leg[0], far=True, **far_leg[1]) if far_leg else ""
        if arm_behind:
            o += self.arm_side(sh, near_arm[0], **near_arm[1])
        o += self.head_side(neck, deg if head is None else head)
        o += self.leg_side(hip, near_leg[0], **near_leg[1])
        body = smooth_open_body([q(t, f) for t, f, _ in P_TORSO], [q(t, -b) for t, _, b in P_TORSO])
        o += group([(body, SHIRT)])
        o += stroke([q(.40, .050), q(.45, .022), q(.42, -.004)], SHIRT_LINE) + stroke([q(.62, .036), q(.75, .030), q(.86, .034)], SHIRT_LINE)
        knee, _ = self.ik(hip, near_leg[0], THIGH, SHIN, near_leg[1].get("bend", 1))
        pel = smooth([q(.84, .053), q(.84, -.052), q(.95, -.066), q(1.08, -.062), q(1.14, -.02), q(1.12, .03), q(1.0, .052)])
        o += group([(pel, SHORTS)] + self.seg(hip, knee, P_THIGH, SHORTS, t1=.52, grow=.005))
        if not arm_behind:
            o += self.arm_side(sh, near_arm[0], **near_arm[1])
        return o

    # ----- Vorderansicht -----

    def shoe_front(self, ankle, sx, toe_out=.03, tip=False):
        s = self.s
        def p(x, y):
            return ankle[0] + sx * x * s, ankle[1] + y * s
        y = .060 if tip else .040
        d = smooth([p(-.022, -.012), p(.022, -.012), p(.030 + toe_out * .6, .016), p(.034 + toe_out, y - .004), p(toe_out * .6, y), p(-.026, y - .002), p(-.026, .014)])
        sole = stroke([p(-.022, y - .003), p(.030 + toe_out, y - .005)], SOLE, .010 * s)
        return group([(d, SHOE)]) + sole + stroke([p(-.010, .008), p(.014, .008)], SOLE, 2) + stroke([p(-.008, .018), p(.018, .018)], SOLE, 2)

    def leg_front(self, hip, knee, ankle, sx, **foot):
        o = self.shoe_front(ankle, sx, **foot)
        o += group(self.seg(knee, ankle, P_SHIN_F, SKIN, sx) + self.seg(hip, knee, P_THIGH_F, SKIN, sx))
        o += stroke([self.at(knee, ankle, t, x * sx) for t, x in ((.14, -.014), (.32, -.019), (.5, -.010))])
        o += stroke([add(knee, (-.017 * self.s, .004 * self.s)), add(knee, (0, .020 * self.s)), add(knee, (.017 * self.s, .004 * self.s))])
        o += stroke([self.at(hip, knee, t, x * sx) for t, x in ((.68, -.006), (.82, -.018), (.92, -.014))])
        return o + group(self.seg(hip, knee, P_THIGH_F, SHORTS, sx, t1=.55, grow=.007))

    def arm_front(self, sh, el, wrist, sx, fist=True):
        o = group(self.hand_side(wrist, unit(el, wrist), SKIN, None) + self.seg(el, wrist, P_FORE, SKIN, sx) + self.seg(sh, el, P_UPPER_F, SKIN, sx))
        o += stroke([self.at(sh, el, t, x) for t, x in ((.38, .020), (.46, 0), (.38, -.020))])
        return o + stroke([self.at(el, wrist, t, x * sx) for t, x in ((.12, .004), (.3, .006), (.46, 0))])

    def front(self, hip, legs, arms, tip=False, arms_behind=False, back=False, short=False):
        """hip = Beckenmitte. legs und arms: je (links, rechts) als Punktlisten relativ zur Figur (Anteile von S).
        back = Ansicht von hinten oder oben, short = Oberarm verkürzt (Stütz von oben gesehen)."""
        s = self.s
        def p(x, y):
            return hip[0] + x * s, hip[1] - y * s
        o = ""
        arm = ""
        for sx, (el, wr) in zip((-1, 1), arms):
            sh = p(sx * .100, .262)
            e2 = el if short else add(sh, unit(sh, el), UPPER * s)
            arm += self.arm_front(sh, e2, wr, sx)
        if arms_behind:
            o += arm
        for sx, (kn, an) in zip((-1, 1), legs):
            o += self.leg_front(p(sx * .050, 0), kn, an, sx, tip=tip)
        # Hals, Kopf
        neck = smooth([p(-.030, .345), p(.030, .345), p(.034, .305), p(.070, .285), p(-.070, .285), p(-.034, .305)])
        face = smooth([p(0, .476), p(.040, .462), p(.050, .425), p(.046, .385), p(.028, .354), p(0, .342), p(-.028, .354), p(-.046, .385), p(-.050, .425), p(-.040, .462)])
        ears = [(circ(p(sx * .051, .404), .012 * s), SKIN) for sx in (-1, 1)]
        o += group([(neck, SKIN)]) + group(ears + [(face, SKIN)])
        hair = smooth([p(-.051, .412), p(-.054, .452), p(-.030, .482), p(.004, .488), p(.036, .478), p(.054, .450), p(.051, .412), p(.042, .440), p(.010, .450), p(-.034, .444)])
        if back:
            hair = smooth([p(0, .490), p(.040, .474), p(.054, .425), p(.046, .378), p(.024, .356), p(-.024, .356), p(-.046, .378), p(-.054, .425), p(-.040, .474)])
        o += f'<path d="{hair}" fill="{HAIR}"/>'
        for sx in () if back else (-1, 1):
            o += stroke([p(sx * .012, .424), p(sx * .022, .428), p(sx * .032, .423)], INK, 2.6) + stroke([p(sx * .019, .411), p(sx * .025, .411)], INK, 3.8)
        if not back:
            o += stroke([p(.002, .405), p(.007, .388), p(-.003, .386)], SHADE, 2.2) + stroke([p(-.014, .368), p(0, .365), p(.014, .368)], INK, 2.2)
        # Rumpf
        half = [(.040, .302), (.078, .288), (.092, .262), (.094, .215), (.086, .165), (.073, .105), (.076, .050), (.086, .010)]
        body = smooth([p(x, y) for x, y in half] + [p(-x, y) for x, y in reversed(half)])
        o += group([(body, SHIRT)])
        dip = .292 if back else .264
        o += f'<path d="{smooth([p(-.040, .306), p(0, dip), p(.040, .306), p(0, .314)])}" fill="{SKIN}"/>'
        for sx in (-1, 1):
            o += stroke([p(sx * .036, .240), p(sx * .030, .195), p(sx * .062, .165)] if back
                        else [p(sx * .082, .205), p(sx * .045, .188), p(sx * .006, .198)], SHIRT_LINE)
        o += stroke([p(0, .255 if back else .185), p(0, .060)], SHIRT_LINE)
        pel = smooth([p(-.074, .042), p(.074, .042), p(.087, .005), p(.090, -.04), p(.030, -.055), p(0, -.040), p(-.030, -.055), p(-.090, -.04), p(-.087, .005)])
        sh = [(pel, SHORTS)]
        for sx, (kn, _) in zip((-1, 1), legs):
            sh += self.seg(p(sx * .050, 0), kn, P_THIGH_F, SHORTS, sx, t1=.55, grow=.007)
        o += group(sh)
        return o if arms_behind else o + arm


def smooth_open_body(front, back):
    """Umriss aus Vorder- und Rückseite: Längsseiten weich, Enden gerade."""
    a, b = smooth(front, False), smooth(list(reversed(back)), False)
    return a + "L" + b[1:] + "Z"


def arrow(a, b):
    """Orangefarbener Bewegungspfeil."""
    u = unit(a, b)
    n = (u[1], -u[0])
    e = add(b, u, -16)
    tip = [b, add(e, n, 11), add(e, n, -11)]
    return (f'<path d="M{a[0]:.1f},{a[1]:.1f}L{e[0]:.1f},{e[1]:.1f}" stroke="{ACC}" stroke-width="8" stroke-linecap="round"/>'
            f'<path d="M{tip[0][0]:.1f},{tip[0][1]:.1f}L{tip[1][0]:.1f},{tip[1][1]:.1f}L{tip[2][0]:.1f},{tip[2][1]:.1f}Z" fill="{ACC}" stroke="{ACC}" stroke-width="4" stroke-linejoin="round"/>')


def panel(body, wall=None, extra=""):
    o = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}"><rect width="{W}" height="{H}" fill="{BG}"/>'
    o += f'<rect y="{FLOOR}" width="{W}" height="{H-FLOOR}" fill="#d3d7dc"/>'
    if wall:
        x, w = wall
        o += f'<rect x="{x}" width="{w}" height="{FLOOR}" fill="#c2c8cf"/>'
    return o + body + extra + "</svg>"


P = {}
F = Fig(335)
S = F.s
GY = FLOOR - ANKLE * S          # Höhe des Knöchels bei flachem Fuß
LEG = (THIGH + SHIN) * S


def stand(x, drop=0.004):
    return x, GY - LEG * (1 - drop)


# Wandsitz: Rücken an der Wand, Füße vor dem Körper
hip = (258, GY - LEG * .955)
P["wall-sit"] = [
    panel(F.side(hip, 180, ((306, GY), {}), ((318, GY), {}), ((hip[0] + 14, hip[1] + 14), {}), None), (0, 234)),
]
hip = (258, GY - SHIN * S * 1.10)
P["wall-sit"].append(panel(
    F.side(hip, 180, ((346, GY), {}), ((358, GY), {}), ((hip[0] + 60, hip[1] - 20), {}), None), (0, 234),
    arrow((440, 150), (440, 230))))

# Pike Push-up: Hüfte hoch, Kopf senkt sich zwischen die Hände
G = Fig(330)
foot, hand = (190, FLOOR - 31), (380, FLOOR - 6)
def pike(hip, deg, head):
    return G.side(hip, deg, (foot, {"foot": 38}), ((201, FLOOR - 31), {"foot": 38}), (hand, {"flat": 90}), ((392, FLOOR - 6), {"flat": 90}), head=head)
P["pike-pushup"] = [
    panel(pike((284, 207), 56, 46)),
    panel(pike((282, 210), 38, 42), extra=arrow((480, 220), (480, 296))),
]

# Seitlicher Ausfallschritt
fl = F.front


def straight_legs(hip, gap, y=None):
    y = GY if y is None else y
    r = []
    for sx in (-1, 1):
        h = (hip[0] + sx * .050 * S, hip[1])
        an = (hip[0] + sx * gap * S, y)
        r.append((add(h, unit(h, an), THIGH * S), an))
    return r


def hands_front(hip, y=.17):
    r = []
    for sx in (-1, 1):
        r.append(((hip[0] + sx * .165 * S, hip[1] - .09 * S), (hip[0] + sx * .028 * S, hip[1] - y * S)))
    return r


hip = stand(300)
P["side-lunge"] = [panel(fl(hip, straight_legs(hip, .055), hands_front(hip)))]
hip = (330, GY - LEG * .70)
la = (330 - .050 * S - math.sqrt(LEG ** 2 - (LEG * .70) ** 2) * .99, GY)
lh = (hip[0] - .050 * S, hip[1])
P["side-lunge"].append(panel(
    fl(hip, [(add(lh, unit(lh, la), THIGH * S), la), ((hip[0] + .222 * S, hip[1] + .125 * S), (hip[0] + .205 * S, GY))], hands_front(hip)),
    extra=arrow((455, 150), (520, 190))))

# Hohes Marschieren im Wechsel
hip = stand(300)
up = (hip[0] + .245 * S, hip[1] + .205 * S)
front_hand, back_hand = (hip[0] + .185 * S, hip[1] - .215 * S), (hip[0] - .135 * S, hip[1] - .045 * S)
flat = ((hip[0], GY), {})
P["hohes-marschieren"] = [
    panel(F.side(hip, 180, (up, {"foot": 6}), flat, (back_hand, {}), (front_hand, {}))),
    panel(F.side(hip, 180, flat, (up, {"foot": 6}), (front_hand, {}), (back_hand, {}))),
]

# Wadenheben, Hände an der Wand
hip = stand(290)
P["wadenheben"] = [panel(F.side(hip, 180, ((290, GY), {}), ((300, GY), {}), ((392, hip[1] - .235 * S), {"flat": 175}), ((398, hip[1] - .26 * S), {"flat": 175})), (408, W - 408))]
lift = .062 * S
hip = (hip[0], hip[1] - lift)
P["wadenheben"].append(panel(
    F.side(hip, 180, ((290, GY - lift), {"foot": 40}), ((300, GY - lift), {"foot": 40}), ((392, hip[1] - .22 * S), {"flat": 175}), ((398, hip[1] - .245 * S), {"flat": 175})),
    (408, W - 408), arrow((205, 330), (205, 262))))

# Good Morning: Hände am Hinterkopf, Hüfte nach hinten, Rücken gerade
hip = stand(290)
def behind_head(hip, deg):
    neck = add(hip, polar(deg), TORSO * S)
    u = polar(deg)
    return add(add(neck, u, .085 * S), (u[1], -u[0]), .088 * S)
P["good-morning"] = [panel(F.side(hip, 180, ((290, GY), {}), ((302, GY), {}), (behind_head(hip, 180), {"bend": 1}), None))]
hip = (240, GY - LEG * .965)
P["good-morning"].append(panel(
    F.side(hip, 104, ((285, GY), {}), ((297, GY), {}), (behind_head(hip, 104), {"bend": 1}), None, head=112),
    extra=arrow((445, 95), (478, 158))))

# Vorfuß-Jack: auf dem Vorderfuß, Arme über den Kopf, Beine öffnen
F2 = F
S0 = 292
F = Fig(S0)
S = S0
fl = F.front
LEG = (THIGH + SHIN) * S
TY = FLOOR - .060 * S
hip = (300, TY - LEG * .996)
P["vorfuss-jack"] = [panel(fl(hip, straight_legs(hip, .045, TY), [((300 + sx * .155 * S, hip[1] - .09 * S), (300 + sx * .150 * S, hip[1] + .050 * S)) for sx in (-1, 1)], tip=True))]
hip = (300, TY - LEG * .955)
P["vorfuss-jack"].append(panel(
    fl(hip, straight_legs(hip, .19, TY), [((300 + sx * .200 * S, hip[1] - .42 * S), (300 + sx * .125 * S, hip[1] - .565 * S)) for sx in (-1, 1)], tip=True, arms_behind=True),
    extra=arrow((432, 300), (480, 300)) + arrow((168, 300), (120, 300))))

# Sumo Squat: breiter Stand, Knie folgen den Fußspitzen
F, S = F2, F2.s
fl = F.front
LEG = (THIGH + SHIN) * S
gap = .235
hip = (300, GY - LEG * .915)
P["sumo-squat"] = [panel(fl(hip, straight_legs(hip, gap), hands_front(hip)))]
hip = (300, GY - LEG * .60)
P["sumo-squat"].append(panel(
    fl(hip, [((300 + sx * .262 * S, hip[1] + .075 * S), (300 + sx * gap * S, GY)) for sx in (-1, 1)], hands_front(hip)),
    extra=arrow((500, 130), (500, 210))))

# Hollow Hold: Rückenlage, dann Schultern und Beine vom Boden
F = Fig(400)
S = F.s
LY = FLOOR - .066 * S
hip = (318, LY)
P["hollow-hold"] = [panel(F.side(hip, 270, ((hip[0] + .484 * S, LY + 4), {"foot": -80}), ((hip[0] + .484 * S, LY), {"foot": -80}), ((hip[0] - .60 * S, LY + 8), {}), ((hip[0] - .60 * S, LY), {}), arm_behind=True))]
hip = (305, LY)
P["hollow-hold"].append(panel(
    F.side(hip, 251, ((hip[0] + .468 * S, LY - .125 * S), {"foot": -62}), ((hip[0] + .468 * S, LY - .135 * S), {"foot": -62}),
           ((hip[0] - .55 * S, LY - .215 * S), {}), ((hip[0] - .55 * S, LY - .235 * S), {}), curve=.022, head=238, arm_behind=True),
    extra=arrow((520, 250), (520, 190)) + arrow((95, 210), (95, 150))))

# ----- Varianten, die sonst dasselbe Foto wie eine andere Übung hätten -----

GLYPH = {"2": [[(0, .25), (.12, .05), (.38, .02), (.52, .22), (.35, .55), (0, 1), (.55, 1)]],
         "3": [[(0, .12), (.25, 0), (.5, .15), (.42, .42), (.2, .48), (.46, .55), (.54, .8), (.28, 1), (0, .88)]],
         "s": [[(.42, .5), (.2, .42), (.03, .55), (.22, .7), (.42, .84), (.22, 1), (0, .92)]]}


def seconds(n, x, y, h=54):
    """Dauer als Linienzeichen, damit keine Schriftart nötig ist."""
    o = ""
    for ch, dx in ((n, 0), ("s", .85)):
        for g in GLYPH[ch]:
            o += stroke([(x + (dx + a) * h, y + b * h) for a, b in g], ACC, 8)
    return o


F = Fig(335)
S = F.s
LEG = (THIGH + SHIN) * S


def squat(up=0.0, extra=""):
    """Kniebeuge von der Seite, Knie etwa im rechten Winkel. up = höher in Pixeln."""
    hip = (244 + up * .35, GY - 94 - up)
    neck = add(hip, polar(146), TORSO * S)
    hand = (neck[0] + .295 * S, neck[1] + .035 * S)
    return panel(F.side(hip, 146, ((302, GY), {}), ((314, GY), {}), (hand, {}), ((hand[0] + 5, hand[1] - 5), {}), head=164), extra=extra)


def upright(tip=False, extra=""):
    lift = .055 * S if tip else 0
    hip = (290, GY - LEG * .996 - lift)
    foot = {"foot": 40} if tip else {}
    hand = (hip[0] + .30 * S, hip[1] - .235 * S)
    return panel(F.side(hip, 180, ((290, GY - lift), foot), ((301, GY - lift), foot), (hand, {}), ((hand[0] + 5, hand[1] - 5), {})), extra=extra)


def pause_sign(x, y):
    return "".join(f'<rect x="{x + d}" y="{y}" width="14" height="54" rx="4" fill="{ACC}"/>' for d in (0, 26))


P["tempo-squat"] = [squat(extra=arrow((130, 120), (130, 230)) + seconds("3", 28, 145)), upright(True, arrow((190, 230), (190, 120)))]
P["pause-squat"] = [upright(), squat(extra=pause_sign(60, 145) + seconds("2", 122, 145))]
P["squat-pulse"] = [squat(extra=arrow((150, 270), (150, 220))), squat(24, arrow((150, 220), (150, 270)))]

# Star Reach Squat: unten Kniebeuge, oben Arme als Stern und auf die Zehen
hip = (300, GY - LEG * .62)
P["star-reach-squat"] = [panel(F.front(hip, [((300 + sx * .165 * S, hip[1] + .085 * S), (300 + sx * .125 * S, GY)) for sx in (-1, 1)], hands_front(hip)))]
E = Fig(300)
TY = FLOOR - .060 * E.s
hip = (300, TY - (THIGH + SHIN) * E.s * .985)
legs = []
for sx in (-1, 1):
    h, an = (300 + sx * .050 * E.s, hip[1]), (300 + sx * .125 * E.s, TY)
    legs.append((add(h, unit(h, an), THIGH * E.s), an))
P["star-reach-squat"].append(panel(
    E.front(hip, legs, [((300 + sx * .235 * E.s, hip[1] - .375 * E.s), (300 + sx * .335 * E.s, hip[1] - .488 * E.s)) for sx in (-1, 1)], tip=True, arms_behind=True),
    extra=arrow((455, 200), (505, 150)) + arrow((145, 200), (95, 150))))

# Hand-Release Push-up und Shoulder Tap: Hochstütz von der Seite
L = Fig(385)
toe = FLOOR - 38
hip = (322, 268)


def high_plank(near, extra=""):
    return panel(L.side(hip, 107, ((144, toe), {"foot": 58}), ((150, toe), {"foot": 58}), near, ((440, FLOOR - 7), {"flat": 90}), head=112), extra=extra)


support = ((431, FLOOR - 6), {"flat": 90})
P["hand-release-push-up"] = [
    high_plank(support),
    panel(L.side((322, FLOOR - 27), 93, ((133, toe + 2), {"foot": 58}), ((139, toe + 2), {"foot": 58}), ((408, FLOOR - 34), {"flat": 90}), None, head=104),
          extra=arrow((420, 270), (420, 205))),
]
P["plank-shoulder-tap"] = [high_plank(support), high_plank(((432, 262), {"bend": -1}), arrow((500, 330), (470, 285)))]


# Ansichten von oben: Figur liegt quer auf einer Matte
def top_view(body, extra=""):
    o = f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}"><rect width="{W}" height="{H}" fill="#d3d7dc"/>'
    o += '<rect x="22" y="92" width="556" height="216" rx="12" fill="#a9bcae" stroke="#8ba292" stroke-width="3"/>'
    return o + f'<g transform="rotate(90 300 200)">{body}</g>' + extra + "</svg>"


T = Fig(400)
hip = (300, 212)


def top_legs(out=0.0):
    r = []
    for sx, w in ((-1, .06), (1, .06 + out)):
        h = (hip[0] + sx * .050 * T.s, hip[1])
        d = unit(h, (hip[0] + sx * w * T.s, hip[1] + .485 * T.s))
        r.append((add(h, d, THIGH * T.s), add(h, d, (THIGH + SHIN) * T.s)))
    return r


fore = [((hip[0] + sx * .108 * T.s, hip[1] - .300 * T.s), (hip[0] + sx * .100 * T.s, hip[1] - .445 * T.s)) for sx in (-1, 1)]
P["plank-step-out"] = [
    top_view(T.front(hip, top_legs(), fore, arms_behind=True, back=True, short=True)),
    top_view(T.front(hip, top_legs(.17), fore, arms_behind=True, back=True, short=True), arrow((78, 326), (78, 384))),
]


def wings(a, b):
    """Arme gestreckt: a, b = Winkel von Ober- und Unterarm, 0 = zu den Füßen, 180 = zum Kopf."""
    r = []
    for sx in (-1, 1):
        sh = (hip[0] + sx * .100 * T.s, hip[1] - .262 * T.s)
        u, v = polar(a), polar(b)
        el = (sh[0] + sx * u[0] * UPPER * T.s, sh[1] + u[1] * UPPER * T.s)
        r.append((el, (el[0] + sx * v[0] * FORE * T.s, el[1] + v[1] * FORE * T.s)))
    return r


P["reverse-snow-angel"] = [
    top_view(T.front(hip, top_legs(), wings(18, 8), back=True)),
    top_view(T.front(hip, top_legs(), wings(140, 158), back=True, arms_behind=True), arrow((330, 335), (400, 350)) + arrow((330, 65), (400, 50))),
]

os.makedirs(OUT, exist_ok=True)
n = 0
for name, panels in P.items():
    for i, svg in enumerate(panels):
        with open(f"{OUT}/pic-{name}_{i}.svg", "w", encoding="utf-8") as f:
            f.write(svg)
        n += 1
print(f"{n} Zeichnungen in {OUT}")
