#!/usr/bin/env python3
"""Aperçu local des formes (sans lancer Minecraft) : rendu 3D orthographique texturé, vue de 3/4 avant et de profil.
Usage : python3 tools/apercu_formes.py [sortie.png] [id ...]"""
import json
import math
import os
import sys

from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "rpgmod")


def rot_zyx(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    Rx = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    Ry = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    Rz = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    return mul(mul(Rz, Ry), Rx)


def mul(A, B):
    return [[sum(A[i][k] * B[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def app(M, v):
    return [sum(M[i][k] * v[k] for k in range(3)) for i in range(3)]


def faces_of(c, tex):
    """Liste de (coin, axe_u, axe_v, région texture) pour chaque face d'un cube (box UV)."""
    (x, y, z), (w, h, d), (u, v) = c["o"], c["s"], c["uv"]
    g = c.get("g", 0)
    x0, y0, z0, x1, y1, z1 = x - g, y - g, z - g, x + w + g, y + h + g, z + d + g
    sx, sy, sz = (x1 - x0) / w, (y1 - y0) / h, (z1 - z0) / d
    return [
        ((x0, y0, z0), (sx, 0, 0), (0, 0, sz), (u + d, v, w, d), (0, -1, 0)),
        ((x0, y1, z0), (sx, 0, 0), (0, 0, sz), (u + d + w, v, w, d), (0, 1, 0)),
        ((x1, y0, z0), (0, 0, sz), (0, sy, 0), (u, v + d, d, h), (1, 0, 0)),
        ((x1, y0, z0), (-sx, 0, 0), (0, sy, 0), (u + d, v + d, w, h), (0, 0, -1)),
        ((x0, y0, z1), (0, 0, -sz), (0, sy, 0), (u + d + w, v + d, d, h), (-1, 0, 0)),
        ((x0, y0, z1), (sx, 0, 0), (0, sy, 0), (u + 2 * d + w, v + d, w, h), (0, 0, 1)),
    ]


def render(fid, yaw, pitch=-0.42, size=320, variant=""):
    j = json.load(open(os.path.join(ROOT, "formes", fid + ".json")))
    tp = os.path.join(ROOT, "textures", "entity", "formes", fid + variant + ".png")
    if not os.path.exists(tp):
        tp = os.path.join(ROOT, "textures", "entity", "formes", fid + ".png")
    tex = Image.open(tp).convert("RGBA")
    mats = {"root": ([[1, 0, 0], [0, 1, 0], [0, 0, 1]], [0, 0, 0])}
    quads = []
    for p in j["parts"]:
        PM, PT = mats[p["parent"]]
        R = rot_zyx(*p["rot"])
        M = mul(PM, R)
        T = [PT[i] + app(PM, p["pivot"])[i] for i in range(3)]
        sc = p.get("scale", 1)
        if sc != 1:
            M = [[M[i][k] * sc for k in range(3)] for i in range(3)]
        mats[p["name"]] = (M, T)
        for c in p["cubes"]:
            for (o, au, av, (tu, tv, tw, th), n) in faces_of(c, tex):
                nw = app(M, n)
                for a in range(tw):
                    for b in range(th):
                        col = tex.getpixel((tu + a, tv + b))
                        if col[3] == 0:
                            continue
                        pts = []
                        for (da, db) in ((a, b), (a + 1, b), (a + 1, b + 1), (a, b + 1)):
                            q = [o[i] + au[i] * da + av[i] * db for i in range(3)]
                            q = app(M, q)
                            pts.append([q[i] + T[i] for i in range(3)])
                        quads.append((pts, col, nw))
    # caméra : monde Minecraft (y vers le haut), monstre tourné de yaw, vue plongeante
    cy, sy, cp, sp = math.cos(yaw), math.sin(yaw), math.cos(pitch), math.sin(pitch)
    out = []
    for pts, col, nw in quads:
        sp2 = []
        for (x, y, z) in pts:
            y = 24 - y
            x, z = x * cy - z * sy, x * sy + z * cy
            y2, z2 = y * cp - z * sp, y * sp + z * cp
            sp2.append((x, y2, z2))
        nx, ny, nz = nw[0], -nw[1], nw[2]
        nx, nz = nx * cy - nz * sy, nx * sy + nz * cy
        ny2, nz2 = ny * cp - nz * sp, ny * sp + nz * cp
        if nz2 > 0.01:
            continue  # face tournée vers l'arrière
        light = 0.55 + 0.45 * max(0, -nz2 * 0.6 + ny2 * 0.5 + nx * 0.2)
        depth = sum(p[2] for p in sp2) / 4
        out.append((depth, sp2, tuple(int(col[i] * light) for i in range(3))))
    out.sort(key=lambda t: -t[0])
    xs = [p[0] for _, s, _ in out for p in s]
    ys = [p[1] for _, s, _ in out for p in s]
    span = max(max(xs) - min(xs), max(ys) - min(ys), 1)
    k = (size - 20) / span
    mx, my = (max(xs) + min(xs)) / 2, (max(ys) + min(ys)) / 2
    img = Image.new("RGB", (size, size), (52, 60, 72))
    dr = ImageDraw.Draw(img)
    for _, s, col in out:
        dr.polygon([(size / 2 + (p[0] - mx) * k, size / 2 - (p[1] - my) * k) for p in s], fill=col)
    dr.text((6, 4), fid + variant, fill=(240, 240, 240))
    return img


if __name__ == "__main__":
    dst = sys.argv[1] if len(sys.argv) > 1 else "/tmp/formes.png"
    ids = sys.argv[2:] or sorted(f[:-5] for f in os.listdir(os.path.join(ROOT, "formes")))
    size = 300
    sheet = Image.new("RGB", (size * 3, size * len(ids)))
    for r, fid in enumerate(ids):
        sheet.paste(render(fid, 0.65, size=size), (0, r * size))
        sheet.paste(render(fid, -math.pi / 2, -0.1, size=size), (size, r * size))
        sheet.paste(render(fid, -0.75, size=size, variant="_1"), (2 * size, r * size))
    sheet.save(dst)
    print(dst)
