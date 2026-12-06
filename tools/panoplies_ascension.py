# Génère les panoplies d'armure des niveaux 100 à 200 (textures portées, icônes, modèles, équipement, noms) par
# recoloration d'une panoplie existante : le métal et le tissu suivent la rampe de couleurs de la panoplie.
import colorsys, json, sys
from PIL import Image
R = 'src/main/resources/assets/rpgmod/'
SETS = {  # id: (base, rampe sombre -> clair, nom FR « de … », nom EN)
    'eveil':    ('chevalier', ['#0f2a1c', '#1d5a3a', '#35a067', '#9fe8bd', '#f0fff6'], "de l'Éveil", 'Awakening'),
    'astral':   ('celeste',   ['#0b0f33', '#1c2a7a', '#3c58d8', '#9db0ff', '#ffffff'], 'astral', 'Astral'),
    'chronos':  ('chevalier', ['#2a1e0e', '#6e4d1c', '#b58c3a', '#ead07a', '#fff4c8'], 'de Chronos', 'Chronos'),
    'eclipse':  ('dragon',    ['#07050b', '#1c1226', '#3b1f43', '#cf5b1c', '#ffb85a'], "d'Éclipse", 'Eclipse'),
    'seraphin': ('celeste',   ['#5a4420', '#b8913a', '#f2dea0', '#fffbe8', '#ffffff'], 'du Séraphin', 'Seraph'),
}
PIECES = [('casque', 'Casque', 'Helmet'), ('plastron', 'Plastron', 'Chestplate'), ('jambieres', 'Jambières', 'Leggings'), ('bottes', 'Bottes', 'Boots')]


def hx(c):
    return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5))


def ramp(pal, l):
    t = max(0, min(0.999, l)) * (len(pal) - 1)
    i = int(t)
    f = t - i
    a, b = hx(pal[i]), hx(pal[min(i + 1, len(pal) - 1)])
    return tuple(round(a[k] + (b[k] - a[k]) * f) for k in range(3))


def recolor(path, pal, out):
    im = Image.open(path).convert('RGBA')
    px = im.load()
    for y in range(im.size[1]):
        for x in range(im.size[0]):
            r, g, b, a = px[x, y]
            if a:
                h, l, s = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
                # accentue le contraste pour garder les reliefs de l'armure
                px[x, y] = ramp(pal, min(1, max(0, (l - 0.5) * 1.5 + 0.4))) + (a,)
    im.save(out)
    return im


if __name__ == '__main__':
    fr = json.load(open(R + 'lang/fr_fr.json'))
    en = json.load(open(R + 'lang/en_us.json'))
    sheet = Image.new('RGBA', (64 * 4, 64 * len(SETS)), (40, 44, 52, 255))
    for j, (sid, (base, pal, frn, enn)) in enumerate(SETS.items()):
        for layer in ('humanoid', 'humanoid_leggings'):
            recolor(R + 'textures/entity/equipment/%s/%s.png' % (layer, base), pal, R + 'textures/entity/equipment/%s/%s.png' % (layer, sid))
        json.dump({"layers": {"humanoid": [{"texture": "rpgmod:" + sid}], "humanoid_leggings": [{"texture": "rpgmod:" + sid}]}},
                  open(R + 'equipment/%s.json' % sid, 'w'), indent=1)
        for i, (p, pfr, pen) in enumerate(PIECES):
            n = p + '_' + sid
            im = recolor(R + 'textures/item/%s_%s.png' % (p, base), pal, R + 'textures/item/%s.png' % n)
            json.dump({"model": {"type": "minecraft:model", "model": "rpgmod:item/" + n}}, open(R + 'items/%s.json' % n, 'w'), indent=1)
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "rpgmod:item/" + n}}, open(R + 'models/item/%s.json' % n, 'w'), indent=1)
            fr['item.rpgmod.' + n] = pfr + ' ' + frn
            en['item.rpgmod.' + n] = enn + ' ' + pen
            big = im.resize((64, 64), Image.NEAREST)
            sheet.paste(big, (i * 64, j * 64), big)
    json.dump(fr, open(R + 'lang/fr_fr.json', 'w'), ensure_ascii=False, indent=2)
    json.dump(en, open(R + 'lang/en_us.json', 'w'), ensure_ascii=False, indent=2)
    sheet.save(sys.argv[1] if len(sys.argv) > 1 else '/tmp/panoplies.png')
