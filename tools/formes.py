#!/usr/bin/env python3
"""Générateur de monstres entièrement custom (formes).

Chaque forme est décrite ici en Python (parties, cubes, pivots, animations), puis le script :
  1. range les cubes dans un patron UV (box UV de Minecraft) ;
  2. peint la texture face par face selon le matériau de chaque cube (rampes de couleurs à décalage de teinte,
     dessus clair / dessous sombre, bord inférieur assombri, motifs propres au matériau) ;
  3. écrit assets/rpgmod/formes/<id>.json (lu par FormRenderer) et les textures (variantes + calque lumineux).

Repère Minecraft : y vers le bas, sol à y = 24 pour les parties attachées à la racine, l'avant du monstre vers -z.
Usage : python3 tools/formes.py   (depuis la racine du dépôt)
"""
import colorsys
import json
import math
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "rpgmod")
PI = math.pi


# ---------------------------------------------------------------- couleurs
def hx(h):
    if isinstance(h, tuple):
        return h
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def ramp(base, n=6, spread=0.55):
    """Rampe de n teintes autour de base : ombres plus froides et saturées, lumières plus chaudes et douces."""
    r, g, b = [c / 255 for c in base]
    h, l, s = colorsys.rgb_to_hls(r, g, b)
    out = []
    for i in range(n):
        t = i / (n - 1) * 2 - 1  # -1 ombre .. +1 lumière
        hh = (h + (-0.045 * t if True else 0)) % 1.0  # vers le bleu dans l'ombre, vers le jaune à la lumière
        # le décalage va vers 1/6 (jaune) en lumière et vers 2/3 (bleu) dans l'ombre
        target = 1 / 6 if t > 0 else 2 / 3
        d = ((target - h + 0.5) % 1.0) - 0.5
        hh = (h + d * 0.12 * abs(t)) % 1.0
        ll = max(0.03, min(0.95, l + t * spread * (0.5 if t > 0 else 0.62) * (1 - l * 0.3)))
        ss = max(0, min(1, s * (1 + (-0.25 * t if t > 0 else 0.2 * -t))))
        rr, gg, bb = colorsys.hls_to_rgb(hh, ll, ss)
        out.append((int(rr * 255), int(gg * 255), int(bb * 255)))
    return out


def shift(c, dh=0.0, ds=1.0, dl=0.0):
    r, g, b = [x / 255 for x in c]
    h, l, s = colorsys.rgb_to_hls(r, g, b)
    rr, gg, bb = colorsys.hls_to_rgb((h + dh) % 1, max(0, min(1, l + dl)), max(0, min(1, s * ds)))
    return (int(rr * 255), int(gg * 255), int(bb * 255))


# ---------------------------------------------------------------- description
class Form:
    def __init__(self, id, mats, hitbox, ai, variants=None, shadow=0.6, vscale=None, scale=1.0):
        self.vscale = vscale
        self.scale = scale
        self.id = id
        self.mats = mats  # nom -> (couleur, motif, lumineux)
        self.parts = []
        self.hitbox = hitbox
        self.ai = ai
        self.variants = variants or [{}]  # chaque variante : {mat: nouvelle couleur} ou {"*hue": décalage}
        self.shadow = shadow

    def part(self, name, parent="root", pivot=(0, 0, 0), rot=(0, 0, 0), anim=None, scale=None, only=None):
        p = {"only": only, "name": name, "parent": parent, "pivot": list(pivot), "rot": [round(r, 4) for r in rot], "cubes": [], "anim": anim or []}
        if scale:
            p["scale"] = scale
        self.parts.append(p)
        return name

    def box(self, part, o, s, mat, g=0.0, mirror=False):
        p = next(p for p in self.parts if p["name"] == part)
        s = [max(1, int(round(v))) for v in s]
        p["cubes"].append({"o": list(o), "s": s, "mat": mat, "g": g, "m": mirror})


def W(t, axis="x", amp=0.5, speed=1.0, phase=0.0):
    return {"t": t, "axis": axis, "amp": amp, "speed": speed, "phase": phase}


def LOOK(share=1.0):
    return {"t": "look", "share": share}


# ---------------------------------------------------------------- patron UV
def layout(form):
    cubes = [c for p in form.parts for c in p["cubes"]]
    for size in [(64, 64), (128, 64), (128, 128), (256, 128), (256, 256)]:
        tw, th = size
        order = sorted(cubes, key=lambda c: -(c["s"][2] + c["s"][1]))
        x = y = rowh = 0
        ok = True
        for c in order:
            w, h, d = c["s"]
            cw, ch = 2 * (d + w), d + h
            if cw > tw:
                ok = False
                break
            if x + cw > tw:
                x, y, rowh = 0, y + rowh, 0
            if y + ch > th:
                ok = False
                break
            c["uv"] = [x, y]
            x += cw
            rowh = max(rowh, ch)
        if ok:
            return tw, th
    raise SystemExit("patron UV trop grand pour " + form.id)


# ---------------------------------------------------------------- peinture
def paint_face(img, glow, x0, y0, w, h, kind, mat, pal, rnd, is_glow):
    """kind : top, bottom, side, front, back."""
    pattern = mat
    for j in range(h):
        for i in range(w):
            t = j / max(1, h - 1)  # 0 en haut de la face, 1 en bas
            k = 3.0
            if kind == "top":
                k = 4.2
            elif kind == "bottom":
                k = 1.4
            else:
                k = 4.0 - 2.2 * t
            n = rnd.random()
            if pattern == "fur":
                col = (i * 7 + int(rnd.random() * 2)) % 3
                k += (0.6 if col == 0 else -0.3 if col == 2 else 0) + (n - 0.5) * 0.5
                if kind != "top" and (j + i * 3) % 5 == 0:
                    k -= 0.7
            elif pattern == "chitin":
                if kind in ("side", "front", "back") and j == 1:
                    k += 1.2
                if kind == "top" and (i == w // 2 or i == w // 2 - 1):
                    k += 0.6
                if kind != "bottom" and j % 4 == 3:
                    k -= 0.9
                k += (n - 0.5) * 0.25
            elif pattern == "scales":
                off = 1 if (j // 2) % 2 else 0
                if (i + off) % 2 == 0 and j % 2 == 0:
                    k += 0.8
                elif j % 2 == 1:
                    k -= 0.5
                k += (n - 0.5) * 0.3
            elif pattern == "stone":
                cl = ((i // 2) * 31 + (j // 2) * 17 + rnd.randint(0, 1)) % 5
                k += [-0.5, 0.0, 0.4, -0.2, 0.25][cl]
                if rnd.random() < 0.05:
                    k -= 1.4
            elif pattern == "crystal":
                k = 3.6 + (1.0 if (i + j) % 4 == 0 else 0) - (0.8 if (i - j) % 5 == 0 else 0) + (0.6 if kind == "top" else 0)
            elif pattern == "bark":
                if i % 3 == 0:
                    k -= 1.1
                if rnd.random() < 0.06:
                    k -= 1.5
                k += (n - 0.5) * 0.4
            elif pattern == "leaf":
                k += rnd.choice([-1.2, -0.4, 0, 0.4, 0.9]) * 0.9
            elif pattern == "skin":
                k += (n - 0.5) * 0.35
                if rnd.random() < 0.04:
                    k -= 0.8
            elif pattern == "bone":
                if j == 0 or j == h - 1:
                    k -= 0.8
                if rnd.random() < 0.04:
                    k -= 1.2
                k += 0.6
            elif pattern == "membrane":
                if i % 4 == 0 or j == 0:
                    k -= 1.0
                k += (n - 0.5) * 0.2
            elif pattern == "cap":
                k += (n - 0.5) * 0.3
            elif pattern == "eye":
                k = 4.5 if kind == "front" else 2.5
            elif pattern == "metal":
                k += (1.0 if j == 1 else 0) + (-1.3 if (i in (0, w - 1) and j in (0, h - 1)) else 0)
            elif pattern == "glowvein":
                k = 1.0 + (n - 0.5) * 0.3
            k = max(0, min(len(pal) - 1, k))
            lo = int(k)
            hi = min(len(pal) - 1, lo + 1)
            f = k - lo
            c = tuple(int(pal[lo][q] * (1 - f) + pal[hi][q] * f) for q in range(3))
            # bord inférieur des faces latérales légèrement assombri (lecture du volume)
            if kind in ("side", "front", "back") and j == h - 1 and h > 2:
                c = shift(c, dl=-0.07)
            img.putpixel((x0 + i, y0 + j), c + (255,))
            if is_glow:
                glow.putpixel((x0 + i, y0 + j), c + (255,))
    if pattern == "cap" and kind in ("top", "side", "front", "back") and w >= 3:
        # taches blanches du chapeau
        for _ in range(max(1, w * h // 14)):
            a, b = rnd.randrange(w), rnd.randrange(h)
            img.putpixel((x0 + a, y0 + b), (236, 228, 214, 255))
    if pattern == "glowvein" and w >= 2 and h >= 2:
        # veines lumineuses
        a = rnd.randrange(w)
        for b in range(h):
            a = max(0, min(w - 1, a + rnd.choice([-1, 0, 0, 1])))
            col = (255, 170, 60, 255)
            img.putpixel((x0 + a, y0 + b), col)
            glow.putpixel((x0 + a, y0 + b), col)
    if pattern == "eye" and kind == "front" and w >= 2 and h >= 2:
        # pupille
        img.putpixel((x0 + w // 2, y0 + h // 2), (20, 10, 10, 255))
        glow.putpixel((x0 + w // 2, y0 + h // 2), (0, 0, 0, 0))


def paint(form, tw, th, variant):
    img = Image.new("RGBA", (tw, th), (0, 0, 0, 0))
    glow = Image.new("RGBA", (tw, th), (0, 0, 0, 0))
    rnd = random.Random(form.id)
    for p in form.parts:
        for c in p["cubes"]:
            base, pattern, lum = form.mats[c["mat"]]
            if c["mat"] in variant:
                base = variant[c["mat"]]
            elif "*hue" in variant and pattern not in ("eye",) and not lum:
                base = shift(hx(base) if isinstance(base, str) else base, dh=variant["*hue"], ds=variant.get("*sat", 1.0), dl=variant.get("*lum", 0))
            base = hx(base) if isinstance(base, str) else base
            pal = ramp(base)
            u, v = c["uv"]
            w, h, d = c["s"]
            faces = [
                (u + d, v, w, d, "top"), (u + d + w, v, w, d, "bottom"),
                (u, v + d, d, h, "side"), (u + d, v + d, w, h, "front"),
                (u + d + w, v + d, d, h, "side"), (u + 2 * d + w, v + d, w, h, "back"),
            ]
            for (x0, y0, fw, fh, kind) in faces:
                if fw > 0 and fh > 0:
                    paint_face(img, glow, x0, y0, fw, fh, kind, pattern, pal, rnd, lum)
    return img, glow


def emit(form):
    tw, th = layout(form)
    os.makedirs(os.path.join(ROOT, "formes"), exist_ok=True)
    tdir = os.path.join(ROOT, "textures", "entity", "formes")
    os.makedirs(tdir, exist_ok=True)
    any_glow = any(form.mats[c["mat"]][2] for p in form.parts for c in p["cubes"])
    for i, var in enumerate(form.variants):
        img, glow = paint(form, tw, th, var)
        img.save(os.path.join(tdir, form.id + ("" if i == 0 else "_%d" % i) + ".png"))
        if i == 0 and any_glow:
            glow.save(os.path.join(tdir, form.id + "_lueur.png"))
    out = {"tex": [tw, th], "variants": len(form.variants), **({"variantScale": form.vscale} if form.vscale else {}), **({"scale": form.scale} if form.scale != 1.0 else {}), "glow": any_glow, "shadow": form.shadow, "parts": []}
    for p in form.parts:
        q = {k: p[k] for k in ("name", "parent", "pivot", "rot")}
        if "scale" in p:
            q["scale"] = p["scale"]
        if p.get("only"):
            q["only"] = p["only"]
        q["cubes"] = [{"o": c["o"], "s": c["s"], "uv": c["uv"], **({"g": c["g"]} if c["g"] else {}), **({"m": True} if c["m"] else {})} for c in p["cubes"]]
        if p["anim"]:
            q["anim"] = p["anim"]
        out["parts"].append(q)
    with open(os.path.join(ROOT, "formes", form.id + ".json"), "w") as f:
        json.dump(out, f, separators=(",", ":"))
    return tw, th


# ---------------------------------------------------------------- briques réutilisables
def insect_leg(f, parent, name, x, y, z, side, length=8, low=10, splay=0.0, phase=0.0, mat="chitin", thick=2):
    """Patte d'insecte en deux segments, côté side (+1 droite / -1 gauche), animée en trépied."""
    up = 0.55
    f.part(name, parent, (x, y, z), (0, splay * side, -up * side),
           [W("walk", "y", 0.38, 1.0, phase), W("walk", "z", 0.22 * side, 1.0, phase + PI / 2)])
    f.box(name, (0 if side > 0 else -length, -thick / 2, -thick / 2), (length, thick, thick), mat)
    lo = name + "_b"
    f.part(lo, name, (length * side, 0, 0), (0, 0, (up - 0.3) * side))
    f.box(lo, (-thick / 2, 0, -thick / 2), (thick, low, thick), mat)
    f.box(lo, (-0.5, low - 0.5, -0.5), (1, 2, 1), "griffe" if "griffe" in f.mats else mat)


def quad_leg(f, parent, name, x, y, z, length, w, mat, phase, foot=None):
    f.part(name, parent, (x, y, z), anim=[W("walk", "x", 0.8, 1.0, phase)])
    f.box(name, (-w / 2, 0, -w / 2), (w, length, w), mat)
    if foot:
        f.box(name, (-w / 2 - 0.5, length - 2, -w / 2 - 1.5), (w + 1, 2, w + 2), foot)


# ---------------------------------------------------------------- les monstres
FORMS = []


def golem_de_cristal():
    f = Form("golem_de_cristal", {
        "pierre": ("#7d7f86", "stone", False), "pierre2": ("#5b5c66", "stone", False),
        "cristal": ("#7fd8ff", "crystal", True), "mousse": ("#4f7a2a", "leaf", False), "coeur": ("#d77bff", "crystal", True), "oeil": ("#a8f2ff", "eye", True),
    }, (1.5, 2.5), "ZOMBIE", variants=[{}, {"cristal": "#ff8fc8", "coeur": "#ffd36b", "oeil": "#ffd1ee"}, {"cristal": "#9cff8a", "pierre": "#77706a", "oeil": "#e3ffb0"}], shadow=1.0, vscale=[1.0, 0.92, 1.12])
    f.part("corps", "root", (0, 11, 0), anim=[W("walk", "z", 0.05), W("idle", "x", 0.03, 0.6)])
    f.box("corps", (-7, -6, -5), (14, 6, 10), "pierre2")
    f.box("corps", (-9, -20, -6), (18, 14, 12), "pierre")
    f.box("corps", (-8, -21, -4), (16, 2, 10), "pierre2")
    f.box("corps", (-3, -16, -7), (6, 6, 2), "coeur")
    for i, (x, y, z, rx, rz, s) in enumerate([(-5, -20, 2, -0.35, -0.35, (3, 9, 3)), (1, -21, 1, -0.2, 0.2, (4, 13, 4)),
                                             (6, -19, 3, -0.5, 0.45, (3, 7, 3)), (-1, -18, 5, -0.9, -0.1, (3, 8, 3)),
                                             (-8, -16, 1, -0.2, -0.9, (2, 5, 2))]):
        n = f.part("pic%d" % i, "corps", (x, y, z), (rx, 0, rz))
        f.box(n, (-s[0] / 2, -s[1], -s[2] / 2), s, "cristal")
    # variante 2 (cristal vert) : couverte de mousse et de lianes
    m = f.part("mousse", "corps", (0, -20, 0), only=[2])
    f.box(m, (-9.5, -1.5, -6.5), (19, 3, 13), "mousse")
    f.box(m, (-9.6, 2, 2), (3, 8, 4), "mousse")
    f.box(m, (6.6, 1, -1), (3, 6, 4), "mousse")
    f.part("tete", "corps", (0, -20, -3), anim=[LOOK(0.8)])
    f.box("tete", (-4, -7, -5), (8, 7, 8), "pierre")
    f.box("tete", (-4.5, -5, -5.6), (9, 2, 2), "pierre2")
    f.box("tete", (-3, -3, -5.4), (2, 1, 1), "oeil")
    f.box("tete", (1, -3, -5.4), (2, 1, 1), "oeil")
    for side in (1, -1):
        n = f.part("bras" + ("D" if side > 0 else "G"), "corps", (10 * side, -17, 0),
                   (0, 0, -0.08 * side), [W("walk", "x", 0.7, 1.0, PI if side > 0 else 0), W("attack", "x", -1.6)])
        f.box(n, (-3 if side > 0 else -3, -2, -3.5), (6, 13, 7), "pierre")
        f.box(n, (-3, -5, -3), (6, 4, 6), "pierre2")
        c = f.part(n + "_c", n, (0, -6, 0), (0.2, 0, 0.35 * side))
        f.box(c, (-1.5, -5, -1.5), (3, 5, 3), "cristal")
        m = f.part(n + "_main", n, (0, 11, 0), (-0.15, 0, 0))
        f.box(m, (-4, 0, -4), (8, 11, 8), "pierre")
        f.box(m, (-3.5, 11, -3.5), (7, 2, 7), "pierre2")
        n = f.part("jambe" + ("D" if side > 0 else "G"), "root", (4.5 * side, 12, 0), anim=[W("walk", "x", 0.65, 1.0, 0 if side > 0 else PI)])
        f.box(n, (-3.5, 0, -3.5), (7, 12, 7), "pierre")
        f.box(n, (-4, 9, -5), (8, 3, 9), "pierre2")
    return f


def scarabee_titan():
    f = Form("scarabee_titan", {
        "chitin": ("#2f6a6a", "chitin", False), "dessous": ("#2b2830", "chitin", False), "corne": ("#c9a86a", "bone", False),
        "oeil": ("#ffcf4a", "eye", True), "griffe": ("#1c1a1f", "chitin", False),
    }, (1.8, 1.2), "SPIDER", variants=[{}, {"chitin": "#7a3a2a"}, {"chitin": "#4a3a78", "corne": "#e0e0e8"}, {"chitin": "#b08a28"}], shadow=1.1, vscale=[1.0, 0.9, 1.0, 1.15])
    f.part("corps", "root", (0, 13, 1), anim=[W("walkbob", amp=0.6, speed=2.0), W("idle", "z", 0.02, 0.8)])
    f.box("corps", (-8, -8, -9), (16, 9, 20), "chitin")
    f.box("corps", (-7, 1, -8), (14, 3, 17), "dessous")
    f.box("corps", (-6.5, -10, -7), (13, 2, 16), "chitin")
    f.box("corps", (-1, -11, -6), (2, 1, 14), "chitin")
    f.box("corps", (-8.5, -6, 6), (17, 6, 5), "chitin")
    f.part("tete", "corps", (0, -1, -9), anim=[LOOK(0.5)])
    f.box("tete", (-5, -4, -6), (10, 7, 6), "chitin")
    f.box("tete", (-4.6, -2, -6.4), (2, 1, 1), "oeil")
    f.box("tete", (2.6, -2, -6.4), (2, 1, 1), "oeil")
    f.part("corne", "tete", (0, -3, -5), (-0.55, 0, 0), [W("attack", "x", -0.7), W("idle", "x", 0.04, 0.5)])
    f.box("corne", (-1.5, -1.5, -10), (3, 3, 10), "corne")
    f.part("corne_b", "corne", (0, 0, -10), (0.9, 0, 0))
    f.box("corne_b", (-1, -1, -5), (2, 2, 5), "corne")
    # variante 3 (dorée) : deux cornes latérales en plus, carapace plus grosse
    for side in (1, -1):
        c = f.part("corneL" + str(side), "tete", (4 * side, -3, -4), (-0.4, 0.5 * side, 0.3 * side), only=[3])
        f.box(c, (-1, -1, -6), (2, 2, 6), "corne")
    for side in (1, -1):
        n = f.part("mandibule" + str(side), "tete", (3.5 * side, 2, -6), (0, 0.3 * side, 0), [W("idle", "y", 0.15 * side, 1.5)])
        f.box(n, (-1, -1, -4), (2, 2, 4), "corne")
    for i, z in enumerate((-5, 0, 5)):
        for side in (1, -1):
            ph = (0 if (i % 2 == 0) == (side > 0) else PI)
            insect_leg(f, "corps", "patte%d%s" % (i, "D" if side > 0 else "G"), 7 * side, 1, z, side, 8, 11, splay=(i - 1) * -0.35, phase=ph, mat="dessous")
    return f


def wyverne():
    f = Form("wyverne_des_falaises", {
        "ecaille": ("#5d7a4a", "scales", False), "ventre": ("#c9b98a", "skin", False), "aile": ("#6b4e3a", "membrane", False),
        "corne": ("#e6dcc4", "bone", False), "oeil": ("#ff9a2e", "eye", True),
    }, (1.6, 1.4), "BLAZE", variants=[{}, {"ecaille": "#7a2f2a", "aile": "#3c2a2a"}, {"ecaille": "#3c5a7c", "aile": "#2a3550", "ventre": "#b8c4d0"}], shadow=0.9)
    f.part("corps", "root", (0, 8, 0), anim=[W("bob", amp=1.2, speed=1.0), W("idle", "x", 0.05, 1.0)])
    f.box("corps", (-5, -5, -8), (10, 9, 16), "ecaille")
    f.box("corps", (-4, 3, -7), (8, 2, 13), "ventre")
    f.box("corps", (-1, -6, -7), (2, 1, 14), "corne")
    f.part("cou", "corps", (0, -2, -8), (0.5, 0, 0), [W("idle", "x", 0.08, 1.0, 1.0), LOOK(0.4)])
    f.box("cou", (-2.5, -3, -7), (5, 5, 7), "ecaille")
    f.part("tete", "cou", (0, -1, -7), (-0.6, 0, 0), [LOOK(0.5)])
    f.box("tete", (-3.5, -3, -6), (7, 5, 6), "ecaille")
    f.box("tete", (-2.5, -1.5, -11), (5, 3, 5), "ecaille")
    f.box("tete", (-3.6, -2, -5), (1, 1, 1), "oeil")
    f.box("tete", (2.6, -2, -5), (1, 1, 1), "oeil")
    for side in (1, -1):
        c = f.part("corneT" + str(side), "tete", (2.5 * side, -3, -1), (0.7, 0, 0.3 * side))
        f.box(c, (-0.5, -5, -0.5), (1, 5, 1), "corne")
    f.part("machoire", "tete", (0, 1.5, -5), anim=[W("attack", "x", 0.6), W("idle", "x", 0.05, 0.7)])
    f.box("machoire", (-2, 0, -6), (4, 1, 6), "ventre")
    for side in (1, -1):
        n = f.part("aile" + str(side), "corps", (4.5 * side, -4, -3), (0, 0, 0.15 * side), [W("idle", "z", -0.55 * side, 1.8)])
        f.box(n, (0 if side > 0 else -12, -1, -1), (12, 2, 2), "ecaille")
        f.box(n, (0 if side > 0 else -12, 0, 0), (12, 0.5, 10), "aile")
        e = f.part(n + "_b", n, (12 * side, 0, 0), (0, 0, 0.25 * side), [W("idle", "z", -0.4 * side, 1.8, -0.6)])
        f.box(e, (0 if side > 0 else -12, -0.5, -0.5), (12, 1, 1), "corne")
        f.box(e, (0 if side > 0 else -12, 0, 0), (12, 0.5, 9), "aile")
        leg = f.part("patte" + str(side), "corps", (3 * side, 3, 4), (0.8, 0, 0), [W("idle", "x", 0.08, 1.0, side)])
        f.box(leg, (-1.5, 0, -1.5), (3, 5, 3), "ecaille")
        f.box(leg, (-1.5, 4, -3), (3, 1, 3), "corne")
    prev = "corps"
    z0 = 8
    for i, (w, l) in enumerate([(6, 7), (4, 7), (3, 7), (2, 6)]):
        n = f.part("queue%d" % i, prev, (0, -1 if i == 0 else 0, z0 if i == 0 else 7), (-0.15 if i == 0 else 0.1, 0, 0),
                   [W("idle", "y", 0.18, 0.9, -i * 0.7), W("idle", "x", 0.05, 0.9, -i * 0.7)])
        f.box(n, (-w / 2, -w / 2, 0), (w, w, l), "ecaille")
        prev = n
    tip = f.part("dard", prev, (0, 0, 6))
    f.box(tip, (-2, -0.5, 0), (4, 1, 4), "corne")
    return f


def rampant():
    f = Form("rampant_des_abysses", {
        "carapace": ("#3a2f4a", "chitin", False), "pattes": ("#7a4a5a", "chitin", False), "spot": ("#5affd2", "glowvein", True),
        "oeil": ("#5affd2", "eye", True), "griffe": ("#d8c0a8", "bone", False),
    }, (1.2, 0.7), "SPIDER", variants=[{}, {"carapace": "#5a2a1f", "pattes": "#c98a3a"}, {"carapace": "#2a3f2a", "pattes": "#6a8a3a"}], shadow=0.8)
    f.part("tete", "root", (0, 19, -14), anim=[LOOK(0.6), W("idle", "z", 0.06, 1.2)])
    f.box("tete", (-4, -3, -6), (8, 5, 6), "carapace")
    f.box("tete", (-3.5, -2, -6.4), (1, 1, 1), "oeil")
    f.box("tete", (2.5, -2, -6.4), (1, 1, 1), "oeil")
    f.box("tete", (-2.5, -2.6, -6.2), (1, 1, 1), "oeil")
    f.box("tete", (1.5, -2.6, -6.2), (1, 1, 1), "oeil")
    for side in (1, -1):
        m = f.part("crochet" + str(side), "tete", (3 * side, 1, -6), (0, 0.4 * side, 0), [W("attack", "y", -0.6 * side), W("idle", "y", 0.12 * side, 2.0)])
        f.box(m, (-0.5 - 0.5 * side, -0.5, -5), (2, 1, 5), "griffe")
        a = f.part("antenne" + str(side), "tete", (2 * side, -3, -5), (-0.6, 0.35 * side, 0), [W("idle", "x", 0.2, 1.6, side)])
        f.box(a, (-0.5, -0.5, -9), (1, 1, 9), "pattes")
    prev = "tete"
    for i in range(7):
        w = 9 - abs(i - 2) * 0.6
        n = f.part("seg%d" % i, prev, (0, 0, 0 if i == 0 else 5), (0, 0, 0),
                   [W("walk", "y", 0.12, 1.0, -i * 0.9), W("idle", "y", 0.05, 0.8, -i * 0.9)])
        f.box(n, (-w / 2, -3, 0), (w, 5, 5), "carapace")
        f.box(n, (-1, -3.5, 1), (2, 1, 3), "spot")
        for side in (1, -1):
            l = f.part(n + "_p" + str(side), n, (w / 2 * side, 1, 2.5), (0, 0, -0.35 * side),
                       [W("walk", "y", 0.5, 1.0, -i * 0.9 + (0 if side > 0 else PI)), W("walk", "z", 0.25 * side, 1.0, -i * 0.9 + PI / 2 + (0 if side > 0 else PI))])
            f.box(l, (0 if side > 0 else -6, -0.5, -0.5), (6, 1, 1), "pattes")
            b = f.part(l + "_b", l, (6 * side, 0, 0), (0, 0, 1.1 * side))
            f.box(b, (-0.5, 0, -0.5), (1, 5, 1), "pattes")
        if i == 0:
            n0 = n
        prev = n
    t = f.part("queue", prev, (0, 0, 5), anim=[W("idle", "y", 0.2, 1.0, -7)])
    f.box(t, (-2.5, -2, 0), (5, 3, 5), "carapace")
    for side in (1, -1):
        c = f.part("cerque" + str(side), t, (1.5 * side, -1, 5), (0.2, 0.4 * side, 0))
        f.box(c, (-0.5, -0.5, 0), (1, 1, 7), "griffe")
    # Le corps est attaché à la tête : on recule la tête pour que le centre du monstre soit au milieu.
    f.parts[0]["pivot"][2] = -18
    return f


def loup_garou():
    f = Form("loup_garou", {
        "poil": ("#5a4a3c", "fur", False), "poil2": ("#3a3029", "fur", False), "peau": ("#8a6a5a", "skin", False),
        "griffe": ("#e8e0d0", "bone", False), "oeil": ("#ffd23a", "eye", True), "dent": ("#f0ece0", "bone", False),
    }, (0.9, 2.3), "ZOMBIE", variants=[{}, {"poil": "#7a7a80", "poil2": "#4a4a52"}, {"poil": "#2a2626", "poil2": "#171515", "oeil": "#ff3a2a"}, {"poil": "#8a5a32", "poil2": "#5a3a22"}], shadow=0.8, vscale=[1.0, 1.0, 1.12, 0.95])
    f.part("bassin", "root", (0, 10, 2), (0.15, 0, 0), [W("walkbob", amp=0.8, speed=2.0)])
    f.box("bassin", (-4.5, -4, -3), (9, 6, 6), "poil")
    f.part("torse", "bassin", (0, -4, 0), (0.4, 0, 0), [W("walk", "y", 0.12), W("idle", "x", 0.04, 0.8), W("attack", "x", 0.4)])
    f.box("torse", (-6, -12, -4), (12, 12, 8), "poil")
    f.box("torse", (-6.5, -13, -3), (13, 6, 9), "poil2", g=0.3)
    f.box("torse", (-4, -11, -4.6), (8, 9, 1), "peau")
    # variante 2 (noire) : crinière hérissée le long du dos
    for k in range(4):
        cr = f.part("criniere%d" % k, "torse", (0, -12 + k * 3, 3.5), (0.6, 0, 0), only=[2])
        f.box(cr, (-1.5, -4, -1), (3, 4, 2), "poil2")
    f.part("tete", "torse", (0, -13, -2), (-0.45, 0, 0), [LOOK(0.8), W("rage", "z", 0.06, 1.0)])
    f.box("tete", (-4, -6, -5), (8, 7, 7), "poil")
    f.box("tete", (-2.5, -3, -11), (5, 4, 6), "poil")
    f.box("tete", (-1.5, -3.6, -11.5), (3, 1, 2), "poil2")
    f.box("tete", (-3.5, -4, -5.4), (2, 1, 1), "oeil")
    f.box("tete", (1.5, -4, -5.4), (2, 1, 1), "oeil")
    f.box("tete", (-2, 0.5, -10.5), (1, 1, 1), "dent")
    f.box("tete", (1, 0.5, -10.5), (1, 1, 1), "dent")
    f.part("gueule", "tete", (0, 1, -5), (0.15, 0, 0), [W("attack", "x", 0.7), W("rage", "x", 0.12, 1.0)])
    f.box("gueule", (-2, 0, -6), (4, 2, 6), "peau")
    for side in (1, -1):
        e = f.part("oreille" + str(side), "tete", (2.5 * side, -6, -1), (-0.2, 0, 0.25 * side), [W("idle", "z", 0.08 * side, 1.1)])
        f.box(e, (-1, -4, -1), (2, 4, 2), "poil2")
        a = f.part("bras" + str(side), "torse", (7 * side, -10, 0), (-0.4, 0, -0.15 * side),
                   [W("walk", "x", 0.8, 1.0, PI if side > 0 else 0), W("attack", "x", -1.4)])
        f.box(a, (-2, -2, -2.5), (4, 11, 5), "poil")
        b = f.part(a + "_b", a, (0, 9, 0), (-0.5, 0, 0))
        f.box(b, (-1.8, 0, -2), (4, 9, 4), "poil2")
        for k in (-1, 0, 1):
            g = f.part(b + "_g%d" % k, b, (k * 1.2, 9, -1), (-0.4, 0, 0))
            f.box(g, (-0.5, 0, -0.5), (1, 3, 1), "griffe")
        # jambe digitigrade : cuisse, jarret, pied
        l = f.part("cuisse" + str(side), "bassin", (2.8 * side, 0, 0), (-0.5, 0, 0), [W("walk", "x", 0.7, 1.0, 0 if side > 0 else PI)])
        f.box(l, (-2.5, -1, -2.5), (5, 8, 5), "poil")
        j = f.part(l + "_j", l, (0, 7, 0), (1.0, 0, 0))
        f.box(j, (-1.5, 0, -1.5), (3, 7, 3), "poil2")
        p = f.part(j + "_p", j, (0, 7, 0), (-0.5, 0, 0))
        f.box(p, (-2, 0, -4), (4, 2, 5), "peau")
    prev = "bassin"
    for i in range(3):
        q = f.part("queue%d" % i, prev, (0, -2 if i == 0 else 0, 3 if i == 0 else 4), (0.5 if i == 0 else 0.25, 0, 0), [W("idle", "y", 0.25, 0.9, -i * 0.6)])
        f.box(q, (-1.5, -1.5, 0), (3, 3, 4), "poil2" if i == 2 else "poil", g=0.3 if i == 1 else 0)
        prev = q
    return f


def treant():
    f = Form("treant_corrompu", {
        "ecorce": ("#4a3a2c", "bark", False), "ecorce2": ("#2f261f", "bark", False), "feuille": ("#3f5a2a", "leaf", False),
        "mousse": ("#5a7a32", "leaf", False), "oeil": ("#c2ff5a", "eye", True), "seve": ("#a8ff4a", "glowvein", True),
    }, (1.0, 3.2), "ZOMBIE", variants=[{}, {"feuille": "#7a4a2a", "mousse": "#8a6a2a", "oeil": "#ffb43a"}, {"feuille": "#4a3a5a", "mousse": "#5a4a6a", "oeil": "#d48aff"}], shadow=0.9)
    f.part("tronc", "root", (0, 9, 0.5), (0.08, 0, 0), anim=[W("walk", "z", 0.06), W("idle", "z", 0.025, 0.4)])
    f.box("tronc", (-5, -16, -4), (10, 16, 8), "ecorce")
    f.box("tronc", (-6, -4, -5), (12, 4, 10), "ecorce2")
    f.box("tronc", (-1, -14, -4.5), (2, 9, 1), "seve")
    f.box("tronc", (-5.5, -12, 1), (4, 6, 4), "mousse")
    f.part("tete", "tronc", (0, -16, -1), anim=[LOOK(0.4)])
    f.box("tete", (-4, -7, -4), (8, 7, 7), "ecorce")
    f.box("tete", (-3, -4.5, -4.4), (2, 2, 1), "oeil")
    f.box("tete", (1, -4.5, -4.4), (2, 2, 1), "oeil")
    f.box("tete", (-4.5, -2, -4.8), (9, 1, 2), "ecorce2")
    # couronne de feuillage en couches décalées (pas un cube unique)
    # couronne : branches qui sortent du crâne, touffes de feuilles décalées autour (pas un chapeau)
    for k, (x, z, rx, rz, l) in enumerate([(-2, 0, -0.2, -0.5, 9), (2, 1, -0.35, 0.55, 10), (0, 2, -0.6, 0.05, 8), (-1, -2, 0.35, -0.1, 7)]):
        br = f.part("cime%d" % k, "tete", (x, -6, z), (rx, 0, rz), [W("idle", "z", 0.04, 0.5, k)])
        f.box(br, (-1, -l, -1), (2, l, 2), "ecorce2")
        f.box(br, (-4, -l - 4, -4), (8, 5, 8), "feuille")
        f.box(br, (-3, -l - 6, -2), (5, 3, 6), "feuille")
        f.box(br, (1, -l - 2, 1), (4, 3, 4), "mousse")
    for side in (1, -1):
        b = f.part("branche" + str(side), "tronc", (6 * side, -14, 0), (0, 0, -0.5 * side), [W("walk", "x", 0.6, 1.0, PI if side > 0 else 0), W("attack", "x", -1.3), W("idle", "z", 0.05 * side, 0.6)])
        f.box(b, (-2, -1, -2), (4, 12, 4), "ecorce")
        c = f.part(b + "_b", b, (0, 11, 0), (0, 0, 0.6 * side))
        f.box(c, (-1.5, 0, -1.5), (3, 10, 3), "ecorce2")
        f.box(c, (-3, 6, -3), (6, 5, 6), "feuille")
        for k in (-1, 1):
            d = f.part(c + "_d%d" % k, c, (k, 10, 0), (0.3 * k, 0, 0.4 * k))
            f.box(d, (-0.5, 0, -0.5), (1, 4, 1), "ecorce2")
        sb = f.part("ramille" + str(side), b, (0, 4, 0), (0.5, 0, -0.7 * side))
        f.box(sb, (-0.5, -6, -0.5), (1, 6, 1), "ecorce2")
        f.box(sb, (-2, -9, -2), (4, 3, 4), "feuille")
        r = f.part("racine" + str(side), "root", (3 * side, 9, 0), anim=[W("walk", "x", 0.55, 1.0, 0 if side > 0 else PI)])
        f.box(r, (-2.5, 0, -2.5), (5, 12, 5), "ecorce")
        for k, ang in ((0, -0.9), (1, 0.9), (2, 0.0)):
            rr = f.part(r + "_r%d" % k, r, (0, 12, 0), (ang if k == 2 else 0.6, 0, ang if k < 2 else 0))
            f.box(rr, (-1, 0, -1 if k < 2 else -4), (2, 3, 2 if k < 2 else 4), "ecorce2")
    return f


def mante():
    f = Form("mante_geante", {
        "carapace": ("#6aa04a", "chitin", False), "ventre": ("#a8c86a", "skin", False), "aile": ("#8ab06a", "membrane", False),
        "lame": ("#d8e8b0", "bone", False), "oeil": ("#ffef8a", "eye", True),
    }, (1.0, 1.4), "SPIDER", variants=[{}, {"carapace": "#c89a5a", "ventre": "#e8c88a", "aile": "#b08a5a"}, {"carapace": "#d87ab0", "ventre": "#f0c0d8", "aile": "#e0a0c8"}], shadow=0.7)
    f.part("thorax", "root", (0, 12, -1), (-0.45, 0, 0), [W("idle", "x", 0.04, 0.7)])
    f.box("thorax", (-1.5, -12, -1.5), (3, 12, 3), "carapace")
    f.part("tete", "thorax", (0, -12, 0), (0.45, 0, 0), [LOOK(1.0), W("idle", "z", 0.1, 0.5)])
    f.box("tete", (-3.5, -3, -2), (7, 3, 3), "carapace")
    f.box("tete", (-1.5, 0, -2), (3, 3, 2), "carapace")
    f.box("tete", (-4, -3.5, -2.5), (2, 2, 2), "oeil")
    f.box("tete", (2, -3.5, -2.5), (2, 2, 2), "oeil")
    for side in (1, -1):
        a = f.part("antenne" + str(side), "tete", (1 * side, -3, -1), (-0.4, 0.4 * side, 0), [W("idle", "x", 0.15, 1.3, side)])
        f.box(a, (-0.5, -0.5, -8), (1, 1, 8), "lame")
        r = f.part("ravisseur" + str(side), "thorax", (2 * side, -10, -1), (-0.9, 0, -0.1 * side), [W("attack", "x", -1.2), W("idle", "x", 0.05, 0.8, side)])
        f.box(r, (-1, 0, -1), (2, 8, 2), "carapace")
        b = f.part(r + "_b", r, (0, 8, 0), (2.2, 0, 0), [W("attack", "x", 0.9)])
        f.box(b, (-1, 0, -1.5), (2, 8, 3), "lame")
        for k in range(3):
            f.box(b, (-0.5, 1 + k * 2.5, -2.4), (1, 1, 1), "lame")
    f.part("abdomen", "root", (0, 12, 0), (0.2, 0, 0), [W("idle", "x", 0.04, 0.6, 1)])
    f.box("abdomen", (-3, -2, 0), (6, 5, 14), "carapace")
    f.box("abdomen", (-2.5, 3, 1), (5, 1, 12), "ventre")
    for side in (1, -1):
        w = f.part("aile" + str(side), "abdomen", (1.5 * side, -2.2, 0), (0, 0.08 * side, 0), [W("rage", "z", -0.5 * side, 3.0)])
        f.box(w, (-3 if side > 0 else 0, 0, 0), (3, 0.5, 13), "aile")
    for i, z in enumerate((-1, 4)):
        for side in (1, -1):
            ph = 0 if (i % 2 == 0) == (side > 0) else PI
            insect_leg(f, "root", "patte%d%d" % (i, side), 2 * side, 12, z, side, 6, 10, splay=(0.4 if i == 0 else -0.5), phase=ph, mat="carapace", thick=1)
    return f


def champignon():
    f = Form("champignon_rodeur", {
        "chapeau": ("#b0302a", "cap", False), "pied": ("#e0d6c0", "skin", False), "lamelle": ("#ffb4f0", "glowvein", True),
        "oeil": ("#ffe8ff", "eye", True),
    }, (0.8, 1.2), "CREEPER", variants=[{}, {"chapeau": "#8a5a2a"}, {"chapeau": "#3a5ab0", "lamelle": "#7af0ff"}, {"chapeau": "#7a3ab0"}], shadow=0.6)
    f.part("pied", "root", (0, 14, 0), anim=[W("walkbob", amp=1.2, speed=2.0), W("walk", "z", 0.12, 1.0), W("breathe", amp=0.03, speed=1.0)])
    f.box("pied", (-3.5, -9, -3.5), (7, 9, 7), "pied")
    f.box("pied", (-3, -6, -3.8), (2, 2, 1), "oeil")
    f.box("pied", (1, -6, -3.8), (2, 2, 1), "oeil")
    f.part("chapeau", "pied", (0, -9, 0), anim=[W("idle", "z", 0.05, 0.7), W("walk", "x", 0.06, 2.0)])
    f.box("chapeau", (-8, -5, -8), (16, 4, 16), "chapeau")
    f.box("chapeau", (-6, -8, -6), (12, 3, 12), "chapeau")
    f.box("chapeau", (-3, -10, -3), (6, 2, 6), "chapeau")
    f.box("chapeau", (-7, -1, -7), (14, 1, 14), "lamelle")
    for side in (1, -1):
        l = f.part("pied" + str(side), "root", (2 * side, 14, 0), anim=[W("walk", "x", 1.0, 2.0, 0 if side > 0 else PI)])
        f.box(l, (-1.5, 0, -1.5), (3, 10, 3), "pied")
    return f


def fourmi():
    f = Form("fourmi_soldat", {
        "chitin": ("#5a2a1a", "chitin", False), "oeil": ("#ff5a2a", "eye", True), "griffe": ("#1f1410", "chitin", False),
    }, (1.0, 0.6), "SPIDER", variants=[{}, {"chitin": "#1f1a1a"}, {"chitin": "#8a6a1a"}], shadow=0.6)
    f.part("thorax", "root", (0, 16, 0), anim=[W("walkbob", amp=0.4, speed=2.0)])
    f.box("thorax", (-2.5, -3, -4), (5, 4, 8), "chitin")
    f.part("tete", "thorax", (0, -1, -4), (0.2, 0, 0), [LOOK(0.7)])
    f.box("tete", (-3.5, -3, -6), (7, 6, 6), "chitin")
    f.box("tete", (-3.8, -2, -5), (1, 2, 2), "oeil")
    f.box("tete", (2.8, -2, -5), (1, 2, 2), "oeil")
    for side in (1, -1):
        m = f.part("mandibule" + str(side), "tete", (2 * side, 2, -6), (0, 0.4 * side, 0), [W("attack", "y", -0.6 * side), W("idle", "y", 0.15 * side, 2.0)])
        f.box(m, (-0.5 - 0.5 * side, -0.5, -4), (2, 1, 4), "griffe")
        a = f.part("antenne" + str(side), "tete", (1.5 * side, -3, -5), (-0.8, 0.3 * side, 0), [W("idle", "x", 0.2, 1.6, side)])
        f.box(a, (-0.5, -0.5, -5), (1, 1, 5), "chitin")
        b = f.part(a + "_b", a, (0, 0, -5), (0.9, 0, 0))
        f.box(b, (-0.5, -0.5, -4), (1, 1, 4), "chitin")
    f.part("gastre", "thorax", (0, -1, 4), (-0.3, 0, 0), [W("idle", "x", 0.06, 0.6)])
    f.box("gastre", (-1, -1, 0), (2, 2, 2), "chitin")
    f.box("gastre", (-4, -3, 2), (8, 7, 10), "chitin")
    for i, z in enumerate((-3, 0, 3)):
        for side in (1, -1):
            ph = 0 if (i % 2 == 0) == (side > 0) else PI
            insect_leg(f, "thorax", "patte%d%d" % (i, side), 2 * side, 1, z, side, 6, 8, splay=(i - 1) * -0.5, phase=ph, thick=1)
    return f


def basilic():
    f = Form("basilic_des_sables", {
        "ecaille": ("#b08a4a", "scales", False), "dos": ("#6a4a2a", "scales", False), "ventre": ("#e0caa0", "skin", False),
        "collerette": ("#c0502a", "membrane", False), "oeil": ("#7aff3a", "eye", True), "griffe": ("#2a2018", "bone", False),
    }, (1.4, 0.9), "SPIDER", variants=[{}, {"ecaille": "#5a8a4a", "dos": "#2a4a2a", "collerette": "#e0b02a"}, {"ecaille": "#7a7a8a", "dos": "#3a3a4a", "collerette": "#5a8ae0"}], shadow=1.0)
    f.part("corps", "root", (0, 16, 0), anim=[W("walk", "y", 0.12), W("walkbob", amp=0.4, speed=2.0)])
    f.box("corps", (-5, -4, -9), (10, 7, 18), "ecaille")
    f.box("corps", (-4, 3, -8), (8, 1, 16), "ventre")
    for k in range(6):
        f.box("corps", (-0.5, -6, -8 + k * 3), (1, 2, 2), "dos")
    f.part("cou", "corps", (0, -1, -9), (-0.2, 0, 0), [LOOK(0.5)])
    f.box("cou", (-3, -3, -5), (6, 5, 5), "ecaille")
    f.part("tete", "cou", (0, 0, -5), (0.2, 0, 0), [LOOK(0.5), W("rage", "z", 0.08, 1.0)])
    f.box("tete", (-4, -3, -7), (8, 5, 7), "ecaille")
    f.box("tete", (-3, -2, -11), (6, 3, 4), "ecaille")
    f.box("tete", (-4.4, -2.5, -6), (1, 1, 2), "oeil")
    f.box("tete", (3.4, -2.5, -6), (1, 1, 2), "oeil")
    f.part("machoire", "tete", (0, 2, -6), anim=[W("attack", "x", 0.7)])
    f.box("machoire", (-3, 0, -5), (6, 1, 5), "ventre")
    for side in (1, -1):
        c = f.part("collerette" + str(side), "tete", (4 * side, -1, -1), (0, -0.4 * side, -0.3 * side), [W("rage", "y", 0.25 * side, 0.8), W("idle", "z", 0.06 * side, 0.6)])
        f.box(c, (0 if side > 0 else -6, -5, 0), (6, 9, 0.5), "collerette")
    for i, z in enumerate((-6, 6)):
        for side in (1, -1):
            ph = 0 if (i == 0) == (side > 0) else PI
            l = f.part("patte%d%d" % (i, side), "corps", (5 * side, 1, z), (0, 0, -0.6 * side), [W("walk", "y", 0.5, 1.0, ph), W("walk", "z", 0.2 * side, 1.0, ph + PI / 2)])
            f.box(l, (0 if side > 0 else -5, -1.5, -1.5), (5, 3, 3), "ecaille")
            b = f.part(l + "_b", l, (5 * side, 0, 0), (0, 0, 1.2 * side))
            f.box(b, (-1.5, 0, -1.5), (3, 5, 3), "ecaille")
            f.box(b, (-2, 5, -3), (4, 1, 4), "griffe")
    prev = "corps"
    for i, (w, l) in enumerate([(7, 7), (5, 7), (4, 7), (3, 6), (2, 6)]):
        q = f.part("queue%d" % i, prev, (0, -1 if i == 0 else 0, 9 if i == 0 else 7 if i < 3 else 6), (0.05, 0, 0),
                   [W("walk", "y", 0.2, 1.0, -i * 0.8), W("idle", "y", 0.12, 0.7, -i * 0.8)])
        f.box(q, (-w / 2, -w / 2, 0), (w, w, l), "ecaille")
        if w > 3:
            f.box(q, (-0.5, -w / 2 - 1.5, 1), (1, 2, 3), "dos")
        prev = q
    return f



# ---------------------------------------------------------------- familles paramétrées (monstres du bestiaire existants)
def fourmi_famille(fid, chitin, oeil="#ff5a2a", big_mandibles=False, wings=False, gaster=1.0):
    f = Form(fid, {"chitin": (chitin, "chitin", False), "oeil": (oeil, "eye", True), "griffe": ("#1f1410", "chitin", False),
                   "aile": ("#c8d8e0", "membrane", False)}, (1.0, 0.6), "SPIDER",
             variants=[{}, {"chitin": shift(hx(chitin), dl=-0.12)}, {"chitin": shift(hx(chitin), dh=0.06, dl=0.05)}], shadow=0.6)
    f.part("thorax", "root", (0, 16, 0), anim=[W("walkbob", amp=0.4, speed=2.0)])
    f.box("thorax", (-2.5, -3, -4), (5, 4, 8), "chitin")
    f.part("tete", "thorax", (0, -1, -4), (0.2, 0, 0), [LOOK(0.7)])
    hs = 1.25 if big_mandibles else 1.0
    f.box("tete", (-3.5 * hs, -3 * hs, -6), (7 * hs, 6 * hs, 6), "chitin")
    f.box("tete", (-3.5 * hs - 0.3, -2, -5), (1, 2, 2), "oeil")
    f.box("tete", (3.5 * hs - 0.7, -2, -5), (1, 2, 2), "oeil")
    for side in (1, -1):
        m = f.part("mandibule" + str(side), "tete", (2 * hs * side, 2, -6), (0, 0.4 * side, 0), [W("attack", "y", -0.6 * side), W("idle", "y", 0.15 * side, 2.0)])
        f.box(m, (-0.5 - 0.5 * side, -0.5, -4 * hs * hs), (2, 1, 4 * hs * hs), "griffe")
        a = f.part("antenne" + str(side), "tete", (1.5 * side, -3 * hs, -5), (-0.8, 0.3 * side, 0), [W("idle", "x", 0.2, 1.6, side)])
        f.box(a, (-0.5, -0.5, -5), (1, 1, 5), "chitin")
        b = f.part(a + "_b", a, (0, 0, -5), (0.9, 0, 0))
        f.box(b, (-0.5, -0.5, -4), (1, 1, 4), "chitin")
        if wings:
            w = f.part("aile" + str(side), "thorax", (1.5 * side, -3, 0), (0.1, 0.25 * side, 0), [W("idle", "y", 0.1 * side, 2.5)])
            f.box(w, (-2 if side > 0 else -2, 0, 0), (4, 1, 14), "aile")
    f.part("gastre", "thorax", (0, -1, 4), (-0.3, 0, 0), [W("idle", "x", 0.06, 0.6), W("breathe", amp=0.03 if gaster > 1 else 0, speed=0.6)])
    f.box("gastre", (-1, -1, 0), (2, 2, 2), "chitin")
    f.box("gastre", (-4 * gaster, -3 * gaster, 2), (8 * gaster, 7 * gaster, 10 * gaster), "chitin")
    for i, z in enumerate((-3, 0, 3)):
        for side in (1, -1):
            ph = 0 if (i % 2 == 0) == (side > 0) else PI
            insect_leg(f, "thorax", "patte%d%d" % (i, side), 2 * side, 1, z, side, 6, 8, splay=(i - 1) * -0.5, phase=ph, thick=1)
    return f


def scarabee_famille(fid, chitin, corne="#c9a86a", glow_mark=None, horn=True):
    mats = {"chitin": (chitin, "chitin", False), "dessous": ("#2b2830", "chitin", False), "corne": (corne, "bone", False),
            "oeil": ("#ffcf4a", "eye", True), "griffe": ("#1c1a1f", "chitin", False)}
    if glow_mark:
        mats["marque"] = (glow_mark, "glowvein", True)
    f = Form(fid, mats, (1.4, 0.9), "SPIDER", variants=[{}, {"chitin": shift(hx(chitin), dh=0.08)}, {"chitin": shift(hx(chitin), dl=-0.1)}], shadow=0.8)
    f.part("corps", "root", (0, 15, 1), anim=[W("walkbob", amp=0.5, speed=2.0)])
    f.box("corps", (-6, -6, -7), (12, 7, 15), "chitin")
    f.box("corps", (-5, -7.5, -6), (10, 2, 12), "chitin")
    f.box("corps", (-5, 1, -6), (10, 2, 12), "dessous")
    if glow_mark:
        f.box("corps", (-1.5, -8, -3), (3, 1, 6), "marque")
    f.part("tete", "corps", (0, -1, -7), anim=[LOOK(0.5)])
    f.box("tete", (-4, -3, -4), (8, 5, 4), "chitin")
    f.box("tete", (-3.6, -1.5, -4.4), (1, 1, 1), "oeil")
    f.box("tete", (2.6, -1.5, -4.4), (1, 1, 1), "oeil")
    if horn:
        f.part("corne", "tete", (0, -2, -4), (-0.7, 0, 0), [W("attack", "x", -0.6)])
        f.box("corne", (-1, -1, -6), (2, 2, 6), "corne")
    else:
        for side in (1, -1):
            m = f.part("pince" + str(side), "tete", (2.5 * side, 1, -4), (0, 0.4 * side, 0), [W("idle", "y", 0.12 * side, 1.5)])
            f.box(m, (-1, -0.5, -4), (2, 1, 4), "corne")
    for i, z in enumerate((-4, 0, 4)):
        for side in (1, -1):
            ph = 0 if (i % 2 == 0) == (side > 0) else PI
            insect_leg(f, "corps", "patte%d%d" % (i, side), 5 * side, 1, z, side, 6, 8, splay=(i - 1) * -0.35, phase=ph, mat="dessous")
    return f


def lezard_famille(fid, ecaille, dos, ventre, oeil, collerette=None, glow=None, legs=True, segs=5):
    mats = {"ecaille": (ecaille, "scales", False), "dos": (dos, "scales", False), "ventre": (ventre, "skin", False),
            "oeil": (oeil, "eye", True), "griffe": ("#2a2018", "bone", False)}
    if collerette:
        mats["collerette"] = (collerette, "membrane", False)
    if glow:
        mats["braise"] = (glow, "glowvein", True)
    f = Form(fid, mats, (1.4, 0.9), "SPIDER", variants=[{}, {"ecaille": shift(hx(ecaille), dh=0.07), "dos": shift(hx(dos), dh=0.07)},
                                                         {"ecaille": shift(hx(ecaille), dl=-0.1), "dos": shift(hx(dos), dl=-0.1)}], shadow=0.8)
    by = 18 if legs else 21
    f.part("corps", "root", (0, by, 0), anim=[W("walk", "y", 0.15), W("idle", "y", 0.05, 0.6)])
    f.box("corps", (-4, -3, -8), (8, 6, 16), "ecaille")
    f.box("corps", (-3.5, 3, -7), (7, 1, 14), "ventre")
    if glow:
        f.box("corps", (-1, -3.5, -6), (2, 1, 12), "braise")
    for k in range(5):
        f.box("corps", (-0.5, -4.5, -7 + k * 3), (1, 2, 2), "dos")
    f.part("tete", "corps", (0, -1, -8), anim=[LOOK(0.7)])
    f.box("tete", (-3, -2.5, -6), (6, 5, 6), "ecaille")
    f.box("tete", (-2.5, -1.5, -9), (5, 3, 3), "ecaille")
    f.box("tete", (-3.4, -2, -5), (1, 1, 2), "oeil")
    f.box("tete", (2.4, -2, -5), (1, 1, 2), "oeil")
    f.part("machoire", "tete", (0, 1.5, -5), anim=[W("attack", "x", 0.6)])
    f.box("machoire", (-2.5, 0, -4), (5, 1, 4), "ventre")
    if not legs:
        lang = f.part("langue", "tete", (0, 1, -9), anim=[W("idle", "x", 0.3, 3.0)])
        f.box(lang, (-0.5, 0, -3), (1, 1, 3), "collerette" if collerette else "ventre")
    if collerette and legs:
        for side in (1, -1):
            c = f.part("collerette" + str(side), "tete", (3 * side, -1, -1), (0, -0.4 * side, -0.3 * side), [W("rage", "y", 0.25 * side, 0.8)])
            f.box(c, (0 if side > 0 else -5, -4, 0), (5, 7, 1), "collerette")
    if legs:
        for i, z in enumerate((-5, 5)):
            for side in (1, -1):
                ph = 0 if (i == 0) == (side > 0) else PI
                l = f.part("patte%d%d" % (i, side), "corps", (4 * side, 1, z), (0, 0, -0.5 * side), [W("walk", "y", 0.5, 1.0, ph), W("walk", "z", 0.2 * side, 1.0, ph + PI / 2)])
                f.box(l, (0 if side > 0 else -4, -1, -1), (4, 2, 2), "ecaille")
                b = f.part(l + "_b", l, (4 * side, 0, 0), (0, 0, 1.1 * side))
                f.box(b, (-1, 0, -1), (2, 4, 2), "ecaille")
                f.box(b, (-1.5, 4, -2.5), (3, 1, 3), "griffe")
    prev = "corps"
    for i in range(segs):
        w = max(2, 6 - i)
        q = f.part("queue%d" % i, prev, (0, 0, 8 if i == 0 else 6), (0, 0, 0),
                   [W("walk", "y", 0.22, 1.0, -i * 0.8), W("idle", "y", 0.15 if not legs else 0.1, 0.7, -i * 0.8)])
        f.box(q, (-w / 2, -w / 2 + (0 if legs else 0.5), 0), (w, w, 6), "ecaille")
        if glow and i < 2:
            f.box(q, (-0.5, -w / 2 - 0.5, 1), (1, 1, 4), "braise")
        prev = q
    return f


def crabe_famille(fid, carapace, pince, oeil="#1a1a1a"):
    f = Form(fid, {"carapace": (carapace, "chitin", False), "pince": (pince, "chitin", False), "pattes": (shift(hx(carapace), dl=-0.08), "chitin", False),
                   "oeil": (oeil, "eye", True), "corail": ("#e86a8a", "leaf", False)}, (1.4, 0.9), "SPIDER",
             variants=[{}, {"carapace": shift(hx(carapace), dh=0.1)}, {"carapace": "#3a5a6a", "pince": "#5a7a8a"}], shadow=0.9)
    f.part("corps", "root", (0, 15, 0), anim=[W("walk", "z", 0.08, 1.0), W("breathe", amp=0.015, speed=0.8)])
    f.box("corps", (-9, -5, -6), (18, 6, 12), "carapace")
    f.box("corps", (-7, -7, -5), (14, 2, 10), "carapace")
    f.box("corps", (-8, 1, -5), (16, 2, 10), "pattes")
    c = f.part("corail", "corps", (3, -7, 1), only=[0])
    f.box(c, (-1, -3, -1), (2, 3, 2), "corail")
    f.box(c, (-4, -2, 1), (2, 2, 2), "corail")
    for side in (1, -1):
        e = f.part("oeil" + str(side), "corps", (2.5 * side, -5, -5), (0.2, 0, 0.1 * side), [W("idle", "x", 0.15, 1.3, side)])
        f.box(e, (-0.5, -3, -0.5), (1, 3, 1), "pattes")
        f.box(e, (-1, -4.5, -1), (2, 2, 2), "oeil")
        a = f.part("bras" + str(side), "corps", (8 * side, -1, -5), (0, -0.6 * side, -0.2 * side), [W("attack", "y", 0.7 * side), W("idle", "x", 0.08, 0.7, side)])
        f.box(a, (-1.5, -1.5, -6), (3, 3, 6), "pince")
        pz = f.part(a + "_p", a, (0, 0, -6), (0, 0.5 * side, 0), [W("rage", "y", 0.15 * side, 2.0)])
        f.box(pz, (-3, -3, -7), (6, 5, 7), "pince")
        d = f.part(a + "_d", pz, (0, 2, -7), (0.2, 0, 0), [W("idle", "x", 0.15, 2.0, side)])
        f.box(d, (-2, 0, -5), (4, 1, 5), "pince")
        for i, z in enumerate((-2, 1, 4)):
            ph = 0 if (i % 2 == 0) == (side > 0) else PI
            insect_leg(f, "corps", "patte%d%d" % (i, side), 8 * side, 0, z, side, 6, 9, splay=(i - 1) * -0.4, phase=ph, mat="pattes")
    return f


def crapaud():
    f = Form("crapaud_gobeur", {"peau": ("#5a7a3a", "skin", False), "ventre": ("#d8c88a", "skin", False), "pustule": ("#8aa04a", "leaf", False),
                                "oeil": ("#ffd23a", "eye", True), "langue": ("#d84a6a", "skin", False)}, (0.9, 1.0), "CREEPER",
             variants=[{}, {"peau": "#7a4a3a", "pustule": "#a05a3a"}, {"peau": "#3a5a7a", "pustule": "#5a8aa0"}, {"peau": "#8a7a2a"}], shadow=0.8, vscale=[1, 1.1, 0.9, 1.2])
    f.part("corps", "root", (0, 16, 1), (-0.35, 0, 0), [W("walkbob", amp=1.5, speed=1.0), W("breathe", amp=0.04, speed=1.0)])
    f.box("corps", (-7, -8, -7), (14, 10, 13), "peau")
    f.box("corps", (-6, 0, -6), (12, 3, 11), "ventre")
    for (x, y, z) in ((-5, -8.5, -3), (3, -8.5, 0), (-1, -8.5, 3), (5, -6, -4)):
        f.box("corps", (x, y, z), (2, 1, 2), "pustule")
    for side in (1, -1):
        e = f.part("oeil" + str(side), "corps", (4 * side, -8, -5), anim=[W("idle", "y", 0.05, 0.5, side)])
        f.box(e, (-2, -3, -2), (4, 3, 4), "peau")
        f.box(e, (-1.5, -3.2, -2.3), (3, 2, 1), "oeil")
    f.part("bouche", "corps", (0, -1, -7), (0, 0, 0), [W("attack", "x", 0.5)])
    f.box("bouche", (-6, 0, -1), (12, 2, 1), "ventre")
    lg = f.part("langue", "bouche", (0, 1, -1), (0.2, 0, 0), [W("attack", "x", -0.8)])
    f.box(lg, (-1, -0.5, -6), (2, 1, 6), "langue")
    for side in (1, -1):
        b = f.part("bras" + str(side), "corps", (5 * side, 1, -5), (0.3, 0, 0.2 * side), [W("walk", "x", 0.5, 1.0, 0 if side > 0 else PI)])
        f.box(b, (-1.5, 0, -1.5), (3, 7, 3), "peau")
        f.box(b, (-2.5, 6, -3), (5, 1, 4), "peau")
        j = f.part("cuisse" + str(side), "root", (5 * side, 18, 4), (0, -0.3 * side, 0), [W("walk", "x", 0.9, 1.0, PI if side > 0 else 0)])
        f.box(j, (-2.5, -2, -5), (5, 5, 9), "peau")
        f.box(j, (-3, 4, -6), (6, 2, 6), "peau")
    return f


def volant(fid, corps, aile, oeil, kind="moustique"):
    mats = {"corps": (corps, "fur" if kind == "chauve" else "chitin", False), "aile": (aile, "membrane", False), "oeil": (oeil, "eye", True),
            "trompe": ("#2a1a1a", "bone", False), "croc": ("#f0ece0", "bone", False)}
    f = Form(fid, mats, (0.9, 0.9), "BLAZE", variants=[{}, {"corps": shift(hx(corps), dh=0.08), "aile": shift(hx(aile), dh=0.08)}, {"corps": shift(hx(corps), dl=-0.1)}], shadow=0.5)
    f.part("corps", "root", (0, 10, 0), (0.25 if kind == "moustique" else 0, 0, 0), [W("bob", amp=1.0, speed=1.6), W("idle", "x", 0.06, 1.0)])
    if kind == "moustique":
        f.box("corps", (-2, -2, -3), (4, 4, 6), "corps")
        f.part("abdo", "corps", (0, 0, 3), (-0.4, 0, 0), [W("idle", "x", 0.1, 1.2)])
        f.box("abdo", (-2.5, -2, 0), (5, 4, 10), "corps")
        f.part("tete", "corps", (0, -1, -3), anim=[LOOK(0.8)])
        f.box("tete", (-2.5, -2.5, -4), (5, 5, 4), "corps")
        f.box("tete", (-2.8, -2, -4), (2, 2, 2), "oeil")
        f.box("tete", (0.8, -2, -4), (2, 2, 2), "oeil")
        t = f.part("trompe", "tete", (0, 1, -4), (0.4, 0, 0), [W("attack", "x", -0.4)])
        f.box(t, (-0.5, -0.5, -8), (1, 1, 8), "trompe")
        for side in (1, -1):
            w = f.part("aile" + str(side), "corps", (1.5 * side, -2, -1), (0, 0, 0), [W("idle", "z", -0.7 * side, 9.0)])
            f.box(w, (0 if side > 0 else -11, 0, -2), (11, 1, 5), "aile")
            for i, z in enumerate((-2, 0, 2)):
                l = f.part("patte%d%d" % (i, side), "corps", (2 * side, 2, z), (0.3 * (i - 1), 0, -0.9 * side), [W("idle", "z", 0.1 * side, 1.0, i)])
                f.box(l, (0 if side > 0 else -6, -0.5, -0.5), (6, 1, 1), "trompe")
                b = f.part(l + "_b", l, (6 * side, 0, 0), (0, 0, 1.6 * side))
                f.box(b, (-0.5, 0, -0.5), (1, 8, 1), "trompe")
    else:  # chauve-souris
        f.box("corps", (-3, -3, -3), (6, 8, 5), "corps")
        f.part("tete", "corps", (0, -3, -0.5), anim=[LOOK(0.8)])
        f.box("tete", (-3, -5, -3), (6, 5, 5), "corps")
        f.box("tete", (-1.5, -2.5, -4), (3, 2, 1), "corps")
        f.box("tete", (-2.5, -3.5, -3.4), (1, 1, 1), "oeil")
        f.box("tete", (1.5, -3.5, -3.4), (1, 1, 1), "oeil")
        f.box("tete", (-1.5, -0.5, -3.4), (1, 1, 1), "croc")
        f.box("tete", (0.5, -0.5, -3.4), (1, 1, 1), "croc")
        for side in (1, -1):
            e = f.part("oreille" + str(side), "tete", (2 * side, -5, 0), (0, 0, 0.3 * side))
            f.box(e, (-1, -4, -0.5), (2, 4, 1), "aile")
            w = f.part("aile" + str(side), "corps", (3 * side, -2, 0), (0, 0, 0), [W("idle", "z", -0.8 * side, 3.0)])
            f.box(w, (0 if side > 0 else -9, -0.5, -0.5), (9, 1, 1), "corps")
            f.box(w, (0 if side > 0 else -9, 0, 0), (9, 9, 1), "aile")
            w2 = f.part(w + "_b", w, (9 * side, 0, 0), (0, 0, 0.2 * side), [W("idle", "z", -0.5 * side, 3.0, -0.8)])
            f.box(w2, (0 if side > 0 else -8, 0, 0), (8, 7, 1), "aile")
            p = f.part("pied" + str(side), "corps", (1.5 * side, 5, 0), (0.4, 0, 0))
            f.box(p, (-0.5, 0, -0.5), (1, 3, 1), "croc")
    return f


def elementaire(fid, coeur, eclat, kind):
    f = Form(fid, {"coeur": (coeur, "crystal", True), "eclat": (eclat, "crystal" if kind != "foudre" else "glowvein", kind != "glace"),
                   "roche": ("#4a4a5a", "stone", False), "oeil": ("#ffffff", "eye", True)}, (0.8, 1.8), "BLAZE",
             variants=[{}, {"coeur": shift(hx(coeur), dh=0.12), "eclat": shift(hx(eclat), dh=0.12)}], shadow=0.6)
    f.part("coeur", "root", (0, 8, 0), anim=[W("bob", amp=1.0, speed=1.0), W("idle", "y", 0.3, 0.4)])
    f.box("coeur", (-3, -4, -3), (6, 8, 6), "coeur")
    f.box("coeur", (-2, -2, -3.3), (1, 1, 1), "oeil")
    f.box("coeur", (1, -2, -3.3), (1, 1, 1), "oeil")
    f.part("tete", "coeur", (0, -4, 0), anim=[LOOK(1.0)])
    f.box("tete", (-2.5, -4, -2.5), (5, 4, 5), "roche" if kind == "roche" else "eclat")
    f.part("anneau", "coeur", (0, 0, 0), anim=[W("spin", "y", speed=1.2)])
    for i in range(6):
        a = i * PI / 3
        x, z = math.cos(a) * 7, math.sin(a) * 7
        e = f.part("eclat%d" % i, "anneau", (x, (i % 2) * 3 - 1, z), (0.3 * math.sin(a), 0, 0.3 * math.cos(a)), [W("bob", amp=0.8, speed=1.3, phase=i)])
        h = 5 if i % 2 else 3
        f.box(e, (-1, -h, -1), (2, h * 2, 2), "eclat")
    f.part("anneau2", "coeur", (0, 6, 0), anim=[W("spin", "y", speed=-0.8)])
    for i in range(4):
        a = i * PI / 2 + PI / 4
        e = f.part("pierre%d" % i, "anneau2", (math.cos(a) * 4, 2, math.sin(a) * 4), (0.4, a, 0))
        f.box(e, (-1.5, -1.5, -1.5), (3, 3, 3), "roche")
    return f


def feu_follet(fid, coeur, voile):
    f = Form(fid, {"coeur": (coeur, "crystal", True), "voile": (voile, "membrane", True), "oeil": ("#1a1a2a", "eye", False)}, (0.6, 1.2), "BLAZE",
             variants=[{}, {"coeur": shift(hx(coeur), dh=0.15), "voile": shift(hx(voile), dh=0.15)}], shadow=0.2)
    f.part("coeur", "root", (0, 10, 0), anim=[W("bob", amp=1.5, speed=1.2), W("breathe", amp=0.08, speed=2.0)])
    f.box("coeur", (-3, -3, -3), (6, 6, 6), "coeur")
    f.box("coeur", (-4, -2, -2), (8, 4, 4), "voile", g=0.3)
    f.box("coeur", (-2, -1.5, -3.3), (1, 2, 1), "oeil")
    f.box("coeur", (1, -1.5, -3.3), (1, 2, 1), "oeil")
    prev = "coeur"
    for i, w in enumerate((4, 3, 2, 1)):
        q = f.part("traine%d" % i, prev, (0, 2.5 if i == 0 else 3, 1 if i == 0 else 0.5), (0.25, 0, 0), [W("idle", "z", 0.25, 1.4, -i * 0.7), W("idle", "x", 0.12, 1.0, -i)])
        f.box(q, (-w / 2, 0, -w / 2), (w, 3, w), "voile")
        prev = q
    return f


def ver(fid, peau, gueule, segs=6, glow=None):
    mats = {"peau": (peau, "skin", False), "anneau": (shift(hx(peau), dl=-0.1), "chitin", False), "gueule": (gueule, "skin", False),
            "dent": ("#f0e8d0", "bone", False)}
    if glow:
        mats["lueur"] = (glow, "glowvein", True)
    f = Form(fid, mats, (1.4, 0.9), "SPIDER", variants=[{}, {"peau": shift(hx(peau), dh=0.08)}, {"peau": shift(hx(peau), dl=-0.12)}], shadow=0.8)
    f.part("tete", "root", (0, 16, -14), (-0.5, 0, 0), [LOOK(0.6), W("rage", "x", 0.1, 1.0), W("idle", "x", 0.08, 0.6)])
    f.box("tete", (-5, -5, -6), (10, 10, 6), "anneau")
    f.box("tete", (-3.5, -3.5, -6.5), (7, 7, 1), "gueule")
    for (x, y) in ((-3, -4), (2, -4), (-4, 0), (3, 0), (-3, 3), (2, 3), (-0.5, -4.5), (-0.5, 3.5)):
        f.box("tete", (x, y, -8), (1, 1, 2), "dent")
    prev = "tete"
    for i in range(segs):
        w = 9 - i * (5 / segs)
        q = f.part("seg%d" % i, prev, (0, 0, 0 if i == 0 else 5), (0.5 / (i + 1) if i < 2 else 0, 0, 0),
                   [W("walk", "y", 0.15, 1.0, -i * 0.9), W("idle", "y", 0.08, 0.7, -i * 0.9), W("walk", "x", 0.05, 1.0, -i * 0.9 + 1)])
        f.box(q, (-w / 2, -w / 2, 0), (w, w, 5), "peau" if i % 2 else "anneau")
        if glow:
            f.box(q, (-1, -w / 2 - 0.5, 1), (2, 1, 3), "lueur")
        prev = q
    return f


def serpent(fid, ecaille, ventre, oeil):
    return lezard_famille(fid, ecaille, shift(hx(ecaille), dl=-0.12), ventre, oeil, collerette="#d84a6a", legs=False, segs=7)


EXTRA = [
    lambda: fourmi_famille("fourmi_guerriere", "#7a2a1a", big_mandibles=True),
    lambda: fourmi_famille("fourmi_reine", "#5a1a2a", oeil="#ff9a2a", wings=True, gaster=1.4),
    lambda: scarabee_famille("scarabee_des_sables", "#b08a4a"),
    lambda: scarabee_famille("scarabee_sacre", "#2a6a8a", corne="#e8c86a", glow_mark="#6affe8", horn=False),
    lambda: lezard_famille("salamandre_de_feu", "#c0502a", "#5a2a1a", "#f0b05a", "#ffe04a", glow="#ff9a2a"),
    lambda: serpent("serpent_emeraude", "#2a8a4a", "#d8e0a0", "#ffd23a"),
    lambda: crabe_famille("crabe_colosse", "#b04a2a", "#c85a32"),
    lambda: crabe_famille("crabe_des_abysses", "#2a3a5a", "#4a5a8a", oeil="#6affe8"),
    crapaud,
    lambda: volant("moustique_geant", "#4a3a2a", "#b8c8d0", "#ff3a2a", "moustique"),
    lambda: volant("chauve_souris_vampire", "#3a2a2a", "#5a2a32", "#ff2a2a", "chauve"),
    lambda: elementaire("elementaire_de_glace", "#bfefff", "#8ad8ff", "glace"),
    lambda: elementaire("elementaire_de_foudre", "#fff6a0", "#ffe04a", "foudre"),
    lambda: elementaire("eclat_vivant", "#e0a0ff", "#b06aff", "roche"),
    lambda: feu_follet("feu_follet", "#7affd2", "#3ab0a0"),
    lambda: feu_follet("ame_errante", "#d8e8ff", "#8a9ab8"),
    lambda: ver("ver_des_profondeurs", "#8a6a5a", "#5a1a2a", 7),
    lambda: ver("larve_de_racine", "#d8c8a0", "#6a4a2a", 5, glow=None),
]


# ---------------------------------------------------------------- boss (modèle d'environ 2 blocs, agrandi par "scale")
def roi_des_goules():
    f = Form("roi_des_goules", {
        "peau": ("#8a9a7a", "skin", False), "os": ("#e0d8c0", "bone", False), "cape": ("#4a1f2a", "fur", False),
        "couronne": ("#c9a43a", "metal", False), "gemme": ("#7affb0", "crystal", True), "oeil": ("#9aff6a", "eye", True),
    }, (1.3, 4.2), "ZOMBIE", variants=[{}], shadow=1.4, scale=2.0)
    for side in (1, -1):
        l = f.part("jambe" + str(side), "root", (2.5 * side, 12, 0), anim=[W("walk", "x", 0.6, 1.0, 0 if side > 0 else PI)])
        f.box(l, (-1, 0, -1), (2, 11, 2), "peau")
        f.box(l, (-1.5, 10, -3), (3, 2, 4), "peau")
    f.part("bassin", "root", (0, 12, 0), anim=[W("walkbob", amp=0.6, speed=2.0)])
    f.box("bassin", (-3.5, -3, -2), (7, 4, 4), "cape")
    f.part("torse", "bassin", (0, -3, 0), (0.5, 0, 0), [W("idle", "x", 0.05, 0.6), W("attack", "x", 0.3)])
    f.box("torse", (-4, -11, -2.5), (8, 11, 5), "peau")
    for k in range(3):
        f.box("torse", (-3.5, -9 + k * 2.5, -3), (7, 1, 1), "os")
    f.box("torse", (-5, -12, -3), (10, 2, 6), "cape", g=0.2)
    c = f.part("cape", "torse", (0, -11, 2.5), (0.15, 0, 0), [W("walk", "x", 0.15, 1.0), W("idle", "x", 0.05, 0.8)])
    f.box(c, (-5, 0, 0), (10, 17, 1), "cape")
    f.part("tete", "torse", (0, -11, -1), (-0.45, 0, 0), [LOOK(0.8), W("rage", "z", 0.06, 1.0)])
    f.box("tete", (-3, -6, -3.5), (6, 6, 6), "peau")
    f.box("tete", (-2, -4, -3.7), (1, 1, 1), "oeil")
    f.box("tete", (1, -4, -3.7), (1, 1, 1), "oeil")
    f.box("tete", (-3.5, -7, -3.5), (7, 1, 7), "couronne")
    for (x, z) in ((-3.5, -3.5), (2.5, -3.5), (-3.5, 2.5), (2.5, 2.5), (-0.5, -3.6)):
        f.box("tete", (x, -9 if x != -0.5 else -10, z), (1, 2 if x != -0.5 else 3, 1), "couronne")
    f.box("tete", (-0.5, -8, -3.9), (1, 1, 1), "gemme")
    j = f.part("machoire", "tete", (0, 0, -1), anim=[W("attack", "x", 0.6), W("rage", "x", 0.12, 1.0)])
    f.box(j, (-2.5, 0, -3), (5, 2, 4), "os")
    for side in (1, -1):
        a = f.part("bras" + str(side), "torse", (5 * side, -10, 0), (-0.3, 0, 0.12 * side), [W("walk", "x", 0.6, 1.0, PI if side > 0 else 0), W("attack", "x", -1.6)])
        f.box(a, (-1, -1, -1), (2, 12, 2), "peau")
        f.box(a, (-1.5, -2, -1.5), (3, 3, 3), "os")
        b = f.part(a + "_b", a, (0, 11, 0), (-0.4, 0, 0))
        f.box(b, (-1, 0, -1), (2, 10, 2), "peau")
        for k in (-1, 0, 1):
            g = f.part(b + "_g%d" % k, b, (k * 0.8, 10, -0.5), (-0.4, 0, 0))
            f.box(g, (-0.5, 0, -0.5), (1, 4, 1), "os")
    return f


def colosse():
    f = Form("colosse_de_la_foret", {
        "pierre": ("#6a6a5e", "stone", False), "mousse": ("#4f7a2a", "leaf", False), "bois": ("#5a4430", "bark", False),
        "feuille": ("#3f6a2a", "leaf", False), "oeil": ("#ffd24a", "eye", True), "coeur": ("#ffb43a", "glowvein", True),
    }, (1.8, 5.8), "ZOMBIE", shadow=1.8, scale=2.9)
    for side in (1, -1):
        l = f.part("jambe" + str(side), "root", (4 * side, 14, 0), anim=[W("walk", "x", 0.5, 1.0, 0 if side > 0 else PI)])
        f.box(l, (-3, 0, -3), (6, 10, 6), "pierre")
        f.box(l, (-3.5, 0, -3.5), (7, 2, 7), "mousse")
    f.part("corps", "root", (0, 14, 0), anim=[W("walk", "z", 0.05), W("idle", "x", 0.02, 0.5)])
    f.box("corps", (-6, -6, -4), (12, 6, 8), "pierre")
    f.box("corps", (-8, -15, -5), (16, 10, 10), "pierre")
    f.box("corps", (-8.5, -16, -5.5), (17, 2, 11), "mousse")
    f.box("corps", (-1, -13, -5.3), (2, 7, 1), "coeur")
    f.box("corps", (-8.5, -9, 2), (4, 5, 4), "mousse")
    t = f.part("arbre", "corps", (2, -15, 3), (-0.3, 0, 0.2), [W("idle", "z", 0.04, 0.5)])
    f.box(t, (-1, -8, -1), (2, 8, 2), "bois")
    f.box(t, (-4, -12, -4), (8, 5, 8), "feuille")
    f.box(t, (-3, -14, -2), (5, 2, 5), "feuille")
    f.box(t, (1, -10, 1), (4, 3, 4), "feuille")
    f.part("tete", "corps", (0, -15, -3), anim=[LOOK(0.6)])
    f.box("tete", (-3, -5, -3), (6, 5, 5), "pierre")
    f.box("tete", (-3.5, -4, -3.5), (7, 1, 2), "pierre")
    f.box("tete", (-2, -2.5, -3.3), (1, 1, 1), "oeil")
    f.box("tete", (1, -2.5, -3.3), (1, 1, 1), "oeil")
    for side in (1, -1):
        a = f.part("bras" + str(side), "corps", (9 * side, -13, 0), (0, 0, -0.08 * side), [W("walk", "x", 0.5, 1.0, PI if side > 0 else 0), W("attack", "x", -1.4)])
        f.box(a, (-4, -4, -3), (8, 4, 6), "pierre")
        f.box(a, (-4.5, -4.5, -3.5), (9, 2, 7), "mousse")
        f.box(a, (-2.5, 0, -2.5), (5, 10, 5), "bois")
        b = f.part(a + "_b", a, (0, 9, 0), (-0.2, 0, 0))
        f.box(b, (-3.5, 0, -3.5), (7, 9, 7), "pierre")
        f.box(b, (-4, 8, -4), (8, 3, 8), "pierre")
    return f


def yeti_alpha():
    f = Form("yeti_alpha", {
        "fourrure": ("#e8eef2", "fur", False), "fourrure2": ("#b8c4cc", "fur", False), "peau": ("#5a7a9a", "skin", False),
        "corne": ("#d8cfb8", "bone", False), "glace": ("#a8e8ff", "crystal", True), "oeil": ("#ff4a3a", "eye", True),
    }, (1.5, 4.8), "ZOMBIE", shadow=1.6, scale=2.55)
    for side in (1, -1):
        l = f.part("jambe" + str(side), "root", (3.5 * side, 15, 1), anim=[W("walk", "x", 0.6, 1.0, 0 if side > 0 else PI)])
        f.box(l, (-2.5, 0, -2.5), (5, 8, 5), "fourrure")
        f.box(l, (-3, 7, -4), (6, 2, 6), "peau")
    f.part("corps", "root", (0, 15, 1), (0.6, 0, 0), [W("walkbob", amp=0.6, speed=2.0), W("idle", "x", 0.04, 0.6), W("attack", "x", 0.3)])
    f.box("corps", (-5, -6, -4), (10, 6, 8), "fourrure")
    f.box("corps", (-7, -16, -5), (14, 10, 10), "fourrure")
    f.box("corps", (-4, -14, -5.4), (8, 7, 1), "peau")
    for k, (x, rz) in enumerate(((-3, -0.3), (0, 0), (3, 0.3))):
        sp = f.part("pic%d" % k, "corps", (x, -15, 3), (0.5, 0, rz))
        f.box(sp, (-1, -5 - (k == 1) * 2, -1), (2, 5 + (k == 1) * 2, 2), "glace")
    f.part("tete", "corps", (0, -16, -2), (-0.6, 0, 0), [LOOK(0.8), W("rage", "z", 0.08, 1.0)])
    f.box("tete", (-4, -6, -4), (8, 7, 7), "fourrure")
    f.box("tete", (-3, -4.5, -4.4), (6, 5, 1), "peau")
    f.box("tete", (-2, -3.5, -4.6), (1, 1, 1), "oeil")
    f.box("tete", (1, -3.5, -4.6), (1, 1, 1), "oeil")
    j = f.part("machoire", "tete", (0, 0.5, -3), anim=[W("attack", "x", 0.7), W("rage", "x", 0.15, 1.0)])
    f.box(j, (-3, 0, -1.5), (6, 2, 4), "peau")
    for side in (1, -1):
        c = f.part("corne" + str(side), "tete", (3.5 * side, -5, -1), (0, 0, -0.8 * side))
        f.box(c, (-1, -4, -1), (2, 4, 2), "corne")
        cb = f.part(c + "_b", c, (0, -4, 0), (-0.6, 0, 0.9 * side))
        f.box(cb, (-0.5, -4, -0.5), (1, 4, 1), "corne")
        a = f.part("bras" + str(side), "corps", (8 * side, -14, 0), (-0.55, 0, -0.08 * side), [W("walk", "x", 0.7, 1.0, PI if side > 0 else 0), W("attack", "x", -1.5)])
        f.box(a, (-2.5, -2, -2.5), (5, 12, 5), "fourrure")
        b = f.part(a + "_b", a, (0, 10, 0), (-0.3, 0, 0))
        f.box(b, (-3, 0, -3), (6, 10, 6), "fourrure2")
        f.box(b, (-3.5, 9, -3.5), (7, 3, 7), "peau")
    return f


def gardien_des_sables():
    f = Form("gardien_des_sables", {
        "gres": ("#d8c08a", "stone", False), "gres2": ("#b89a62", "stone", False), "or": ("#e8c04a", "metal", False),
        "lapis": ("#2a5ab0", "metal", False), "rune": ("#5affe8", "glowvein", True), "oeil": ("#5affe8", "eye", True), "tissu": ("#f0ece0", "skin", False),
    }, (1.4, 4.4), "ZOMBIE", shadow=1.4, scale=2.0)
    for side in (1, -1):
        l = f.part("jambe" + str(side), "root", (2.5 * side, 12, 0), anim=[W("walk", "x", 0.6, 1.0, 0 if side > 0 else PI)])
        f.box(l, (-2, 0, -2), (4, 12, 4), "gres")
        f.box(l, (-2.3, 5, -2.3), (4, 4, 4), "or", g=0.3)
    f.part("torse", "root", (0, 12, 0), anim=[W("walk", "y", 0.06), W("idle", "x", 0.02, 0.5)])
    f.box("torse", (-4, -2, -3), (8, 4, 6), "tissu")
    f.box("torse", (-4.2, -3, -3.2), (8, 1, 6), "or", g=0.2)
    f.box("torse", (-5, -13, -3), (10, 11, 6), "gres")
    f.box("torse", (-5.5, -13, -3.5), (11, 3, 7), "or")
    f.box("torse", (-5.5, -11, -3.6), (11, 1, 7), "lapis")
    f.box("torse", (-0.5, -9, -3.3), (1, 6, 1), "rune")
    f.part("tete", "torse", (0, -13, 0), anim=[LOOK(0.8)])
    f.box("tete", (-3, -6, -3), (6, 6, 6), "gres2")
    f.box("tete", (-1.5, -3, -8), (3, 3, 5), "gres2")
    f.box("tete", (-3.5, -6.5, -1), (7, 8, 4), "lapis")
    f.box("tete", (-3.6, -6.6, 0), (7, 1, 3), "or")
    f.box("tete", (-2, -4, -3.2), (1, 1, 1), "oeil")
    f.box("tete", (1, -4, -3.2), (1, 1, 1), "oeil")
    for side in (1, -1):
        e = f.part("oreille" + str(side), "tete", (2 * side, -6, -0.5), (0, 0, 0.15 * side))
        f.box(e, (-1, -6, -1), (2, 6, 2), "gres2")
        a = f.part("bras" + str(side), "torse", (6 * side, -12, 0), (-0.2 if side > 0 else 0, 0, 0.05 * side),
                   [W("walk", "x", 0.5 if side < 0 else 0.1, 1.0, PI if side > 0 else 0), W("attack", "x", -1.4)])
        f.box(a, (-1.5, -1, -1.5), (3, 11, 3), "gres")
        f.box(a, (-2, 6, -2), (4, 3, 4), "or")
        if side > 0:
            b = f.part("baton", a, (0, 10, 0), (0.1, 0, -0.05))
            f.box(b, (-0.5, -14, -0.5), (1, 26, 1), "or")
            f.box(b, (-1.5, -17, -1.5), (3, 3, 3), "rune")
            f.box(b, (-2.5, -15, -0.5), (5, 1, 1), "or")
    return f


def heraut_du_neant():
    f = Form("heraut_du_neant", {
        "robe": ("#2a2240", "skin", False), "robe2": ("#3a2a5a", "fur", False), "masque": ("#e8e0f0", "bone", False),
        "corne": ("#2a2238", "chitin", False), "neant": ("#c06aff", "glowvein", True), "oeil": ("#ff4aff", "eye", True),
        "eclat": ("#a04aff", "crystal", True),
    }, (1.4, 5.2), "ZOMBIE", shadow=1.2, scale=2.0)
    f.part("corps", "root", (0, 8, 0), anim=[W("bob", amp=1.2, speed=0.8), W("idle", "z", 0.03, 0.5)])
    f.box("corps", (-4, 0, -3), (8, 6, 6), "robe")
    f.box("corps", (-5, -12, -3.5), (10, 12, 7), "robe")
    f.box("corps", (-6.5, -12.5, -4), (13, 3, 8), "robe2")
    f.box("corps", (-0.5, -10, -3.8), (1, 9, 1), "neant")
    prev = "corps"
    for i, (w, h) in enumerate(((6, 5), (4, 4), (2, 3))):
        q = f.part("traine%d" % i, prev, (0, 6 if i == 0 else 5 if i == 1 else 4, 0), (0.1, 0, 0), [W("idle", "z", 0.12, 1.0, -i), W("idle", "x", 0.08, 0.8, -i)])
        f.box(q, (-w / 2, 0, -w / 2), (w, h, w), "robe" if i < 2 else "neant")
        prev = q
    f.part("tete", "corps", (0, -12, -0.5), anim=[LOOK(0.8)])
    f.box("tete", (-4, -8, -4), (8, 8, 8), "robe2")
    f.box("tete", (-3, -6.5, -4.4), (6, 6, 1), "masque")
    f.box("tete", (-2, -4.5, -4.6), (1, 1, 1), "oeil")
    f.box("tete", (1, -4.5, -4.6), (1, 1, 1), "oeil")
    for side in (1, -1):
        c = f.part("corne" + str(side), "tete", (3 * side, -7, 0), (-0.3, 0, 0.5 * side))
        f.box(c, (-1, -6, -1), (2, 6, 2), "corne")
        cb = f.part(c + "_b", c, (0, -6, 0), (0, 0, -0.8 * side))
        f.box(cb, (-0.5, -5, -0.5), (1, 5, 1), "corne")
        for k, (py, ln, amp) in enumerate(((-11, 12, 1.4), (-6, 9, 0.9))):
            a = f.part("bras%d%s" % (k, side), "corps", ((6 if k == 0 else 5) * side, py, -0.5), (-0.4 - 0.2 * k, 0, (0.25 + 0.3 * k) * side),
                       [W("idle", "x", 0.12, 0.9, k + side), W("attack", "x", -amp)])
            f.box(a, (-1.5, -1, -1.5), (3, ln, 3), "robe")
            f.box(a, (-1, ln - 1, -1), (2, 3, 2), "masque")
            for g in (-1, 1):
                cl = f.part(a + "_g%d" % g, a, (g * 0.7, ln + 1, -0.5), (-0.5, 0, 0.2 * g))
                f.box(cl, (-0.5, 0, -0.5), (1, 4, 1), "neant")
    f.part("halo", "tete", (0, -4, 4), anim=[W("spin", "z", speed=1.0)])
    for i in range(6):
        a = i * PI / 3
        e = f.part("eclat%d" % i, "halo", (math.cos(a) * 8, math.sin(a) * 8, 0), (0, 0, a))
        f.box(e, (-1, -2.5, -0.5), (2, 5, 1), "eclat")
    return f


def gardien_du_temps():
    f = Form("gardien_du_temps", {
        "laiton": ("#b08a3a", "metal", False), "laiton2": ("#7a5a22", "metal", False), "robe": ("#3a2e48", "skin", False),
        "sable": ("#f0d080", "glowvein", True), "verre": ("#cfe8f0", "crystal", True), "oeil": ("#ffe28a", "eye", True),
        "visage": ("#d8d0c0", "bone", False),
    }, (1.4, 5.0), "ZOMBIE", shadow=1.2, scale=2.0)
    f.part("corps", "root", (0, 8, 0), anim=[W("bob", amp=0.8, speed=0.6), W("idle", "y", 0.05, 0.3)])
    f.box("corps", (-4, -12, -3), (8, 12, 6), "robe")
    f.box("corps", (-5, -13, -3.5), (10, 3, 7), "laiton")
    f.box("corps", (-5, -1, -3.5), (10, 2, 7), "laiton2")
    # sablier sur la poitrine
    f.box("corps", (-1.5, -10, -3.8), (3, 1, 1), "laiton")
    f.box("corps", (-1, -9, -3.9), (2, 2, 1), "verre")
    f.box("corps", (-0.5, -7, -3.9), (1, 1, 1), "sable")
    f.box("corps", (-1, -6, -3.9), (2, 2, 1), "sable")
    f.box("corps", (-1.5, -4, -3.8), (3, 1, 1), "laiton")
    prev = "corps"
    for i, w in enumerate((7, 5, 3)):
        q = f.part("pan%d" % i, prev, (0, 0 if i == 0 else 4, 0), (0.05, 0, 0), [W("idle", "x", 0.06, 0.7, -i)])
        f.box(q, (-w / 2, 0, -w / 2 + 0.5), (w, 4, w - 1), "robe" if i < 2 else "sable")
        prev = q
    f.part("tete", "corps", (0, -13, 0), anim=[LOOK(0.7)])
    f.box("tete", (-3.5, -7, -3.5), (7, 7, 7), "laiton2")
    f.box("tete", (-2.5, -5.5, -3.8), (5, 4, 1), "visage")
    f.box("tete", (-1.8, -4.5, -4), (1, 1, 1), "oeil")
    f.box("tete", (0.8, -4.5, -4), (1, 1, 1), "oeil")
    f.box("tete", (-4, -8, -4), (8, 1.5, 8), "laiton")
    for side in (1, -1):
        a = f.part("bras" + str(side), "corps", (5.5 * side, -11, 0), (-0.2, 0, 0.15 * side), [W("idle", "x", 0.1, 0.8, side), W("attack", "x", -1.3)])
        f.box(a, (-1.5, -1, -1.5), (3, 11, 3), "robe")
        f.box(a, (-2, 0, -2), (4, 2, 4), "laiton")
        f.box(a, (-1.5, 9, -1.5), (3, 2, 3), "laiton2")
    # deux aiguilles d'horloge qui tournent derrière lui, et un cadran de 12 marques
    f.part("cadran", "corps", (0, -10, 4.5), anim=[W("spin", "z", speed=0.25)])
    for i in range(12):
        a = i * PI / 6
        m = f.part("marque%d" % i, "cadran", (math.cos(a) * 10, math.sin(a) * 10, 0), (0, 0, a))
        f.box(m, (-0.5, -1.5, -0.5), (1, 3 if i % 3 == 0 else 2, 1), "sable" if i % 3 == 0 else "laiton")
    h = f.part("aiguille_h", "corps", (0, -10, 4.8), anim=[W("spin", "z", speed=0.5)])
    f.box(h, (-0.5, -6, -0.5), (1, 6, 1), "laiton")
    mn = f.part("aiguille_m", "corps", (0, -10, 5.1), anim=[W("spin", "z", speed=1.6)])
    f.box(mn, (-0.5, -9, -0.5), (1, 9, 1), "sable")
    return f


def gardien_de_l_espace():
    f = Form("gardien_de_l_espace", {
        "vide": ("#141a3a", "skin", False), "vide2": ("#232a5a", "fur", False), "etoile": ("#e8f0ff", "glowvein", True),
        "nebuleuse": ("#8a5aff", "crystal", True), "planete": ("#4ab0ff", "crystal", True), "anneau": ("#e0b070", "metal", False),
        "oeil": ("#9ae8ff", "eye", True),
    }, (1.6, 5.6), "ZOMBIE", shadow=1.4, scale=2.1)
    f.part("corps", "root", (0, 6, 0), anim=[W("bob", amp=1.6, speed=0.5)])
    f.box("corps", (-5, -14, -3.5), (10, 14, 7), "vide")
    f.box("corps", (-6, -15, -4), (12, 4, 8), "vide2")
    for (x, y) in ((-3, -12), (2, -9), (-1, -6), (3, -4), (-4, -3), (0, -11)):
        f.box("corps", (x, y, -3.8), (1, 1, 1), "etoile")
    f.box("corps", (-0.5, -13, -3.7), (1, 10, 1), "nebuleuse")
    # traîne de poussière d'étoiles
    prev = "corps"
    for i, w in enumerate((8, 6, 4, 2)):
        q = f.part("traine%d" % i, prev, (0, 0 if i == 0 else 3, 0), (0.08, 0, 0), [W("idle", "z", 0.1, 0.9, -i), W("idle", "x", 0.08, 0.7, -i)])
        f.box(q, (-w / 2, 0, -w / 2), (w, 3, w), "vide2" if i < 2 else "nebuleuse")
        prev = q
    f.part("tete", "corps", (0, -15, 0), anim=[LOOK(0.6)])
    f.box("tete", (-4, -8, -4), (8, 8, 8), "vide")
    f.box("tete", (-3, -5, -4.3), (6, 1, 1), "oeil")
    for (x, y) in ((-3, -7), (2, -2), (-1, -1)):
        f.box("tete", (x, y, -4.2), (1, 1, 1), "etoile")
    f.part("couronne", "tete", (0, -9, 0), anim=[W("spin", "y", speed=0.6)])
    for i in range(8):
        a = i * PI / 4
        e = f.part("pointe%d" % i, "couronne", (math.cos(a) * 4, 0, math.sin(a) * 4))
        f.box(e, (-0.5, -3 if i % 2 == 0 else -2, -0.5), (1, 3 if i % 2 == 0 else 2, 1), "nebuleuse")
    for side in (1, -1):
        a = f.part("bras" + str(side), "corps", (6.5 * side, -13, 0), (-0.3, 0, 0.3 * side), [W("idle", "x", 0.1, 0.6, side), W("attack", "x", -1.4)])
        f.box(a, (-2, -1, -2), (4, 13, 4), "vide2")
        f.box(a, (-1, 4, -2.2), (1, 1, 1), "etoile")
        f.box(a, (-2.5, 11, -2.5), (5, 3, 5), "vide")
    # planètes en orbite, l'une avec un anneau
    for k, (r, sp, sz, mat) in enumerate(((13, 0.5, 4, "planete"), (17, -0.3, 3, "anneau"), (10, 0.9, 2, "nebuleuse"))):
        o = f.part("orbite%d" % k, "corps", (0, -8, 0), (0.3 * (k - 1), k * 2.1, 0), [W("spin", "y", speed=sp)])
        pl = f.part("planete%d" % k, o, (r, 0, 0))
        f.box(pl, (-sz / 2, -sz / 2, -sz / 2), (sz, sz, sz), mat)
        if k == 0:
            f.box(pl, (-sz, -0.25, -sz), (sz * 2, 0.5, sz * 2), "anneau")
    return f


def avatar_des_elements():
    f = Form("avatar_des_elements", {
        "cristal": ("#9a6ad8", "crystal", True), "cristal2": ("#5a3a9a", "crystal", False), "robe": ("#241a3a", "skin", False),
        "or": ("#e0b44a", "metal", False), "oeil": ("#f4e8ff", "eye", True),
        "feu": ("#e74c3c", "crystal", True), "eau": ("#3498db", "crystal", True), "vent": ("#a3e4d7", "crystal", True),
        "terre": ("#a0522d", "crystal", True), "foudre": ("#f4d03f", "crystal", True), "lumiere": ("#fdfefe", "crystal", True),
        "ombre": ("#8a44b8", "crystal", True),
    }, (1.5, 5.4), "ZOMBIE", shadow=1.3, scale=2.1)
    f.part("corps", "root", (0, 6, 0), anim=[W("bob", amp=1.2, speed=0.55), W("idle", "y", 0.06, 0.25)])
    f.box("corps", (-4, -13, -3), (8, 13, 6), "robe")
    f.box("corps", (-5, -14, -3.5), (10, 3, 7), "or")
    f.box("corps", (-3, -12, -3.4), (6, 8, 1), "cristal2")
    f.box("corps", (-1, -11, -3.8), (2, 5, 1), "cristal")
    # robe qui s'effile en traîne flottante
    prev = "corps"
    for i, w in enumerate((8, 6, 4, 2)):
        q = f.part("traine%d" % i, prev, (0, 0 if i == 0 else 3, 0), (0.06, 0, 0), [W("idle", "x", 0.08, 0.6, -i), W("idle", "z", 0.06, 0.8, -i)])
        f.box(q, (-w / 2, 0, -w / 2 + 0.5), (w, 3, max(1, w - 1)), "robe" if i < 3 else "cristal2")
        prev = q
    # tête de cristal et couronne à sept pointes
    f.part("tete", "corps", (0, -14, 0), anim=[LOOK(0.7)])
    f.box("tete", (-3, -7, -3), (6, 7, 6), "cristal")
    f.box("tete", (-2, -5, -3.3), (1.5, 1, 1), "oeil")
    f.box("tete", (0.5, -5, -3.3), (1.5, 1, 1), "oeil")
    f.box("tete", (-3.5, -8, -3.5), (7, 1.5, 7), "or")
    for i in range(7):
        a = i * 2 * PI / 7
        f.box("tete", (math.cos(a) * 3 - 0.5, -11 + (i % 2), math.sin(a) * 3 - 0.5), (1, 3 - (i % 2), 1), "or")
    for side in (1, -1):
        b = f.part("bras" + str(side), "corps", (5.5 * side, -12, 0), (-0.3, 0, 0.25 * side), [W("idle", "x", 0.12, 0.7, side), W("attack", "x", -1.4)])
        f.box(b, (-1.5, -1, -1.5), (3, 10, 3), "robe")
        f.box(b, (-2, -1.5, -2), (4, 3, 4), "or")
        f.box(b, (-1.5, 8, -1.5), (3, 3, 3), "cristal")
    # sept orbes d'élément en orbite (deux anneaux qui tournent en sens inverse)
    names = ["feu", "eau", "vent", "terre", "foudre", "lumiere", "ombre"]
    ring_a = f.part("orbite_a", "corps", (0, -8, 0), anim=[W("spin", "y", speed=0.6)])
    ring_b = f.part("orbite_b", "corps", (0, -3, 0), anim=[W("spin", "y", speed=-0.45)])
    for i, n in enumerate(names):
        a = i * 2 * PI / 7
        parent = ring_a if i % 2 == 0 else ring_b
        o = f.part("orbe_" + n, parent, (math.cos(a) * 11, (i % 3) - 1, math.sin(a) * 11), anim=[W("bob", amp=0.6, speed=1.0 + i * 0.1)])
        f.box(o, (-1.5, -1.5, -1.5), (3, 3, 3), n)
    return f


def roi_du_crepuscule():
    f = Form("roi_du_crepuscule", {
        "plaque": ("#3a3448", "metal", False), "plaque2": ("#262236", "metal", False), "or": ("#e0a83a", "metal", False),
        "cape": ("#7a1e2a", "fur", False), "soleil": ("#ffb43a", "glowvein", True), "oeil": ("#ffd45a", "eye", True),
        "lame": ("#f4e2b0", "crystal", True),
    }, (1.4, 5.0), "ZOMBIE", shadow=1.3, scale=2.0)
    for side in (1, -1):
        l = f.part("jambe" + str(side), "root", (2.5 * side, 12, 0), anim=[W("walk", "x", 0.55, 1.0, 0 if side > 0 else PI)])
        f.box(l, (-2, 0, -2), (4, 12, 4), "plaque2")
        f.box(l, (-2.5, 4, -2.6), (5, 3, 1), "plaque")
        f.box(l, (-2.4, 10, -3), (4.8, 2, 5.5), "plaque")
    f.part("corps", "root", (0, 12, 0), anim=[W("walk", "z", 0.04), W("breathe", "x", 0.02, 0.5)])
    f.box("corps", (-4.5, -13, -3), (9, 13, 6), "plaque")
    f.box("corps", (-5, -3, -3.5), (10, 3, 7), "or")
    f.box("corps", (-3, -11, -3.4), (6, 6, 1), "plaque2")
    f.box("corps", (-1, -10, -3.8), (2, 4, 1), "soleil")
    # cape
    c = f.part("cape", "corps", (0, -12.5, 3.2), (0.12, 0, 0), [W("walk", "x", 0.12), W("idle", "x", 0.05, 0.6)])
    f.box(c, (-5, 0, 0), (10, 22, 1), "cape")
    for side in (1, -1):
        e = f.part("epaule" + str(side), "corps", (6 * side, -12, 0), (0, 0, 0.12 * side))
        f.box(e, (-3, -2, -3.5), (6, 4, 7), "plaque")
        f.box(e, (-3.2, -2.6, -3.7), (6.4, 1, 7.4), "or")
        b = f.part("bras" + str(side), "corps", (6 * side, -10, 0), (0, 0, 0.08 * side),
                   [W("walk", "x", 0.4, 1.0, PI if side > 0 else 0), W("attack", "x", -1.6)])
        f.box(b, (-1.8, 0, -1.8), (3.6, 11, 3.6), "plaque2")
        f.box(b, (-2.2, 7, -2.2), (4.4, 4, 4.4), "plaque")
    # épée à deux mains dans la main droite
    s = f.part("epee", "bras1", (0, 10, -1), (-1.3, 0, 0))
    f.box(s, (-0.5, -2, -0.5), (1, 4, 1), "plaque2")
    f.box(s, (-3, 2, -0.8), (6, 1, 1.6), "or")
    f.box(s, (-1, 3, -0.4), (2, 18, 0.8), "lame")
    f.box(s, (-0.3, 3, -0.6), (0.6, 18, 1.2), "soleil")
    # tête : heaume à visière, couronne-soleil qui tourne derrière
    f.part("tete", "corps", (0, -13, 0), anim=[LOOK(0.8)])
    f.box("tete", (-3.5, -8, -3.5), (7, 8, 7), "plaque")
    f.box("tete", (-3, -5, -3.8), (6, 1, 1), "oeil")
    f.box("tete", (-3.8, -8.5, -3.8), (7.6, 1.5, 7.6), "or")
    for i in range(5):
        f.box("tete", (-3 + i * 1.5, -11 + (i % 2), -3.6), (1, 2.5 - (i % 2), 1), "or")
    f.part("halo", "tete", (0, -5, 5), anim=[W("spin", "z", speed=0.5)])
    for i in range(10):
        a = i * PI / 5
        r = f.part("rayon%d" % i, "halo", (math.cos(a) * 7, math.sin(a) * 7, 0), (0, 0, a + PI / 2))
        f.box(r, (-0.5, -2 - (i % 2), -0.5), (1, 4 + 2 * (i % 2), 1), "soleil")
    return f


def dame_de_la_nuit():
    f = Form("dame_de_la_nuit", {
        "robe": ("#1a1e3a", "skin", False), "robe2": ("#2a3060", "fur", False), "argent": ("#c8d0e8", "metal", False),
        "peau": ("#d8dcf0", "bone", False), "lune": ("#e8eeff", "glowvein", True), "oeil": ("#8ab4ff", "eye", True),
        "etoile": ("#a8c4ff", "crystal", True),
    }, (1.0, 4.4), "ZOMBIE", shadow=1.0, scale=2.0)
    f.part("corps", "root", (0, 8, 0), anim=[W("bob", amp=1.4, speed=0.6), W("idle", "z", 0.03, 0.4)])
    f.box("corps", (-3, -11, -2), (6, 11, 4), "robe")
    f.box("corps", (-3.5, -11.5, -2.4), (7, 2, 4.8), "argent")
    f.box("corps", (-0.5, -9, -2.3), (1, 7, 1), "lune")
    prev = "corps"
    for i, w in enumerate((8, 7, 6, 4)):
        q = f.part("robe%d" % i, prev, (0, 0 if i == 0 else 4, 0), (0.05, 0, 0), [W("idle", "x", 0.08, 0.7, -i), W("idle", "z", 0.06, 0.9, -i)])
        f.box(q, (-w / 2, 0, -w / 2 + 1), (w, 4, w - 2), "robe2" if i % 2 else "robe")
        prev = q
    for side in (1, -1):
        b = f.part("bras" + str(side), "corps", (4 * side, -10, 0), (-0.2, 0, 0.35 * side),
                   [W("idle", "x", 0.15, 0.8, side), W("attack", "x", -1.2)])
        f.box(b, (-1, 0, -1), (2, 10, 2), "robe2")
        f.box(b, (-0.8, 10, -0.8), (1.6, 2, 1.6), "peau")
        # manche longue qui pend
        m = f.part(b + "_manche", b, (0, 3, 0.5), (0.3, 0, 0), [W("idle", "x", 0.12, 1.0, side)])
        f.box(m, (-1.5, 0, -0.5), (3, 8, 2), "robe")
    f.part("tete", "corps", (0, -11.5, 0), anim=[LOOK(0.8)])
    f.box("tete", (-3, -7, -3), (6, 7, 6), "peau")
    f.box("tete", (-3.4, -8, -3.4), (6.8, 3, 6.8), "robe2")
    f.box("tete", (-3.4, -5, 0), (6.8, 8, 3.6), "robe2")
    f.box("tete", (-2, -4, -3.2), (1.2, 1, 1), "oeil")
    f.box("tete", (0.8, -4, -3.2), (1.2, 1, 1), "oeil")
    f.box("tete", (-0.5, -8.6, -3.6), (1, 1, 1), "lune")
    # croissant de lune derrière la tête et étoiles en orbite
    f.part("croissant", "tete", (0, -5, 4.5), anim=[W("idle", "z", 0.1, 0.4)])
    for i in range(9):
        a = PI * 0.15 + i * PI * 0.7 / 8 + PI / 2
        r = 7 - abs(i - 4) * 0.4
        f.box("croissant", (math.cos(a) * r - 1, -math.sin(a) * r - 1, 0), (2, 2, 1), "lune")
    orb = f.part("orbite", "corps", (0, -6, 0), anim=[W("spin", "y", speed=-0.5)])
    for i in range(5):
        a = i * 2 * PI / 5
        o = f.part("etoile%d" % i, orb, (math.cos(a) * 9, (i % 2) * 2 - 1, math.sin(a) * 9), anim=[W("bob", amp=0.5, speed=1.2 + i * 0.1)])
        f.box(o, (-1, -1, -1), (2, 2, 2), "etoile")
    return f


def souverain_des_braises():
    f = Form("souverain_des_braises", {
        "roche": ("#2a1a16", "skin", False), "roche2": ("#46261a", "skin", False), "lave": ("#ff7a1e", "glowvein", True),
        "braise": ("#ffcf4a", "crystal", True), "oeil": ("#fff0a0", "eye", True), "or": ("#c08a2a", "metal", False),
    }, (1.6, 4.8), "ZOMBIE", shadow=1.4, scale=2.1)
    for side in (1, -1):
        l = f.part("jambe" + str(side), "root", (3 * side, 12, 0), anim=[W("walk", "x", 0.5, 1.0, 0 if side > 0 else PI)])
        f.box(l, (-2.5, 0, -2.5), (5, 12, 5), "roche")
        f.box(l, (-2.6, 5, -2.6), (5.2, 1, 5.2), "lave")
    f.part("corps", "root", (0, 12, 0), anim=[W("walk", "z", 0.04), W("breathe", "x", 0.03, 0.5)])
    f.box("corps", (-6, -14, -3.5), (12, 14, 7), "roche2")
    f.box("corps", (-5, -12, -3.8), (10, 2, 1), "lave")
    f.box("corps", (-1, -10, -4.2), (2, 7, 1), "lave")
    f.box("corps", (-3, -7, -4), (6, 1, 1), "lave")
    for side in (1, -1):
        e = f.part("epaule" + str(side), "corps", (7 * side, -13, 0))
        f.box(e, (-3, -3, -3.5), (6, 5, 7), "roche")
        for k in range(3):
            f.box(e, (-1.5 + k * 1.2 * side, -6 - k, -0.5), (1, 3 + k, 1), "braise")
        b = f.part("bras" + str(side), "corps", (7 * side, -10, 0), (0, 0, 0.1 * side),
                   [W("walk", "x", 0.4, 1.0, PI if side > 0 else 0), W("attack", "x", -1.5)])
        f.box(b, (-2.2, 0, -2.2), (4.4, 12, 4.4), "roche2")
        f.box(b, (-2.4, 4, -2.4), (4.8, 1, 4.8), "lave")
        f.box(b, (-2.6, 10, -2.6), (5.2, 4, 5.2), "roche")
    f.part("tete", "corps", (0, -14, 0), anim=[LOOK(0.7)])
    f.box("tete", (-4, -8, -4), (8, 8, 8), "roche")
    f.box("tete", (-3, -5, -4.2), (2, 1, 1), "oeil")
    f.box("tete", (1, -5, -4.2), (2, 1, 1), "oeil")
    f.box("tete", (-2, -2, -4.2), (4, 1, 1), "lave")
    f.box("tete", (-4.3, -9, -4.3), (8.6, 1.5, 8.6), "or")
    for i in range(6):
        a = i * 2 * PI / 6
        f.box("tete", (math.cos(a) * 3.6 - 0.5, -13 + (i % 2), math.sin(a) * 3.6 - 0.5), (1, 4 - (i % 2), 1), "braise")
    return f


def archonte_du_vide():
    f = Form("archonte_du_vide", {
        "vide": ("#120a24", "skin", False), "vide2": ("#2a1a50", "fur", False), "etoile": ("#c0b0ff", "crystal", True),
        "oeil": ("#e0d0ff", "eye", True), "argent": ("#9aa0c0", "metal", False), "eclat": ("#8060ff", "glowvein", True),
    }, (1.2, 5.2), "ZOMBIE", shadow=1.0, scale=2.1)
    f.part("corps", "root", (0, 7, 0), anim=[W("bob", amp=1.6, speed=0.5)])
    f.box("corps", (-4, -14, -2.5), (8, 14, 5), "vide")
    f.box("corps", (-4.5, -14.5, -3), (9, 2, 6), "argent")
    f.box("corps", (-0.5, -12, -2.9), (1, 9, 1), "eclat")
    prev = "corps"
    for i, w in enumerate((8, 6, 4, 2)):
        q = f.part("voile%d" % i, prev, (0, 0 if i == 0 else 4, 0), (0.05, 0, 0), [W("idle", "x", 0.1, 0.6, -i), W("idle", "z", 0.08, 0.8, -i)])
        f.box(q, (-w / 2, 0, -w / 2 + 0.5), (w, 4, max(1, w - 1)), "vide2" if i % 2 else "vide")
        prev = q
    for side in (1, -1):
        b = f.part("bras" + str(side), "corps", (5 * side, -13, 0), (-0.25, 0, 0.4 * side), [W("idle", "x", 0.15, 0.7, side), W("attack", "x", -1.4)])
        f.box(b, (-1.2, 0, -1.2), (2.4, 13, 2.4), "vide2")
        f.box(b, (-1.5, 12, -1.5), (3, 3, 3), "etoile")
    f.part("tete", "corps", (0, -14.5, 0), anim=[LOOK(0.8)])
    f.box("tete", (-3, -7, -3), (6, 7, 6), "vide")
    f.box("tete", (-1.5, -5, -3.3), (3, 2, 1), "oeil")
    # couronne d'éclats et anneaux d'étoiles
    for i in range(8):
        a = i * 2 * PI / 8
        f.box("tete", (math.cos(a) * 4.5 - 0.5, -9 - (i % 2) * 2, math.sin(a) * 4.5 - 0.5), (1, 3, 1), "eclat")
    ring = f.part("anneau", "corps", (0, -8, 0), anim=[W("spin", "y", speed=0.4)])
    for i in range(10):
        a = i * 2 * PI / 10
        f.box(ring, (math.cos(a) * 10 - 0.75, (i % 2) - 0.5, math.sin(a) * 10 - 0.75), (1.5, 1.5, 1.5), "etoile")
    return f


def mimique():
    f = Form("mimique", {
        "bois": ("#8a5a2a", "bark", False), "fer": ("#c8a040", "metal", False), "dent": ("#f0ead8", "bone", False),
        "langue": ("#c83a5a", "skin", False), "gorge": ("#3a0e14", "skin", False), "oeil": ("#ffd040", "eye", True),
    }, (0.95, 1.0), "ZOMBIE", variants=[{}, {"bois": "#5a3a1e"}, {"bois": "#6a6a74", "fer": "#e0c050"}], shadow=0.7)
    f.part("corps", "root", (0, 22, 0), anim=[W("walkbob", amp=1.4, speed=2.4), W("walk", "z", 0.10, 1.2), W("breathe", amp=0.02, speed=1.0)])
    f.box("corps", (-7, -9, -7), (14, 9, 14), "bois")
    f.box("corps", (-6, -8.5, -6), (12, 1, 12), "gorge")
    for x in (-7.5, 6.5):
        for z in (-7.5, 6.5):
            f.box("corps", (x, -9, z), (1, 9, 1), "fer")
    f.box("corps", (-1, -8, -7.6), (2, 3, 1), "fer")
    for x in range(-6, 7, 2):
        f.box("corps", (x - 0.5, -10, -6.6), (1, 1, 1), "dent")
    f.box("corps", (-2, -9.6, -5), (4, 1, 7), "langue")
    # couvercle articulé à l'arrière : il bâille au repos, s'ouvre grand pour mordre
    f.part("couvercle", "corps", (0, -9, 7), rot=(-0.55, 0, 0), anim=[W("idle", "x", 0.12, 1.6), W("attack", "x", -0.9), W("walk", "x", 0.15, 2.4)])
    f.box("couvercle", (-7, -5, -14), (14, 5, 14), "bois")
    f.box("couvercle", (-7.5, -5.5, -14.5), (15, 1, 1), "fer")
    f.box("couvercle", (-7.5, -5.5, -0.5), (15, 1, 1), "fer")
    for x in range(-6, 7, 2):
        f.box("couvercle", (x - 0.5, 0, -13.6), (1, 1, 1), "dent")
    f.box("couvercle", (-5, -3.5, -14.4), (3, 2, 1), "oeil")
    f.box("couvercle", (2, -3.5, -14.4), (3, 2, 1), "oeil")
    for sx in (1, -1):
        for sz in (1, -1):
            leg = f.part("patte%d%d" % (sx, sz), "root", (5 * sx, 22, 5 * sz), anim=[W("walk", "x", 0.9, 2.4, 0 if sx * sz > 0 else PI)])
            f.box(leg, (-1.5, 0, -1.5), (3, 2, 3), "bois")
    return f


BOSSES = [roi_des_goules, colosse, yeti_alpha, gardien_des_sables, heraut_du_neant, gardien_du_temps, gardien_de_l_espace, avatar_des_elements, roi_du_crepuscule, dame_de_la_nuit, souverain_des_braises, archonte_du_vide]

FORMS = [golem_de_cristal, scarabee_titan, wyverne, rampant, loup_garou, treant, mante, champignon, fourmi, basilic] + EXTRA + BOSSES + [mimique]

if __name__ == "__main__":
    meta = {}
    for fn in FORMS:
        f = fn()
        tw, th = emit(f)
        meta[f.id] = {"hitbox": f.hitbox, "ai": f.ai}
        print("%-24s %dx%d  %d parties  %d cubes  %d variantes" % (f.id, tw, th, len(f.parts), sum(len(p["cubes"]) for p in f.parts), len(f.variants)))
