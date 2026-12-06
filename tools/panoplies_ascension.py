# Panoplies des niveaux 100 à 200 : icônes dessinées en pixel art (gabarits ci-dessous) et armure portée ornée
# (dégradé, liserés de métal, gemme sur le front et la poitrine, épaulières, genouillères), dans la palette de chaque
# panoplie. Génère aussi les modèles, l'équipement et les noms.
import json, sys
from PIL import Image

R = 'src/main/resources/assets/rpgmod/'
# id : (rampe sombre -> clair, métal des liserés (sombre, clair), gemme (sombre, clair), nom FR, nom EN)
SETS = {
    'eveil':    (['#0b241a', '#17503a', '#2f8f62', '#6ccf98', '#c9f7dc'], ('#8a6a1e', '#f0cf6a'), ('#0f6b5a', '#7affd8'), "de l'Éveil", 'Awakening'),
    'astral':   (['#090c2c', '#18246b', '#3148c0', '#7f98ff', '#e6ebff'], ('#8f9ab8', '#ffffff'), ('#5a1fa8', '#d9a8ff'), 'astral', 'Astral'),
    'chronos':  (['#24190c', '#5e4118', '#a07a30', '#dcbf6a', '#fff2c0'], ('#5a3a14', '#c48a3a'), ('#1f6f8a', '#9ef0ff'), 'de Chronos', 'Chronos'),
    'eclipse':  (['#060409', '#150d1d', '#2c1834', '#4a2a54', '#7a4a86'], ('#8a2c0a', '#ff8a2a'), ('#a81a0a', '#ffcf5a'), "d'Éclipse", 'Eclipse'),
    'seraphin': (['#6b5a3a', '#b8a77a', '#e8dcc0', '#fbf6ea', '#ffffff'], ('#a8801e', '#ffd75a'), ('#2a7fd8', '#bfe6ff'), 'du Séraphin', 'Seraph'),
}
PIECES = [('casque', 'Casque', 'Helmet'), ('plastron', 'Plastron', 'Chestplate'), ('jambieres', 'Jambières', 'Leggings'), ('bottes', 'Bottes', 'Boots')]

# Gabarits 16×16 : o contour, 1 à 5 rampe (sombre -> clair), t/T liseré (sombre/clair), g/G gemme (sombre/clair).
ICONS = {
'casque': [
"................",
".......oo.......",
"......oTTo......",
"....oo4tt4oo....",
"...o44533544o...",
"..o4455335544o..",
"..o3445gG54433o.",
"..o3tttggtttt3o.",
"..o3o1111111o3o.",
"..o3o1oooo1o23o.",
"..o32o1111o233o.",
"..o3tt2oo2tt3o..",
"...ot3oooo3to...",
"....oo....oo....",
"................",
"................"],
'plastron': [
"................",
"..oooo....oooo..",
".oTt44o..o44tTo.",
".ot4554oo4554to.",
".ot45443344554to",
"..o3t455554t3o..",
"...o3455G5543o..",
"...o34gGGg543o..",
"...o345gg5443o..",
"...ottttttttto..",
"...o23344332o...",
"...o23344332o...",
"...o2t3443t2o...",
"...ottttttttto..",
"....oooooooo....",
"................"],
'jambieres': [
"................",
"....oooooooo....",
"....otTtttTto...",
"....o3454453o...",
"....o34gG543o...",
"....o3454o43o...",
"....o345oo453o..",
"....o34o..o43o..",
"....oTto..otTo..",
"....o34o..o43o..",
"....o34o..o43o..",
"....o23o..o32o..",
"....o23o..o32o..",
"....oooo..oooo..",
"................",
"................"],
'bottes': [
"................",
"................",
"................",
"................",
"................",
"...oooo..oooo...",
"...oTto..otTo...",
"...o45o..o54o...",
"...o45o..o54o...",
"...o34o..o43o...",
"..ot34o..o43to..",
".otG34o..o43Gto.",
".o2233o..o3322o.",
".oooooo..oooooo.",
"................",
"................"],
}


def hx(c):
    return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def icon(kind, ramp, trim, gem):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = im.load()
    for y, row in enumerate(ICONS[kind]):
        for x, ch in enumerate(row):
            if ch == '.':
                continue
            c = {'o': '#0a0710', 't': trim[0], 'T': trim[1], 'g': gem[0], 'G': gem[1]}.get(ch)
            px[x, y] = hx(c) if c else hx(ramp[int(ch) - 1])
    return im


def shade(ramp, l):
    t = max(0, min(0.999, l)) * (len(ramp) - 1)
    i = int(t)
    f = t - i
    a, b = hx(ramp[i]), hx(ramp[min(i + 1, len(ramp) - 1)])
    return tuple(round(a[k] + (b[k] - a[k]) * f) for k in range(3)) + (255,)


def worn(base_path, ramp, trim, gem, leggings):
    """Armure portée : dégradé vertical par face, liserés aux bords, ornements."""
    src = Image.open(base_path).convert('RGBA')
    im = Image.new('RGBA', src.size, (0, 0, 0, 0))
    sp, px = src.load(), im.load()
    W, H = src.size
    for y in range(H):
        for x in range(W):
            if not sp[x, y][3]:
                continue
            # position dans la face de 8 (tête) ou de 12 (corps, membres) de haut
            fy = (y % 8) / 7 if y < 16 else ((y - 20) % 12) / 11 if y >= 20 else 0.0
            n = ((x * 7 + y * 13) % 5) / 40
            px[x, y] = shade(ramp, 0.78 - fy * 0.45 + n)
    T0, T1, G0, G1 = hx(trim[0]), hx(trim[1]), hx(gem[0]), hx(gem[1])

    def P(x, y, c):
        if 0 <= x < W and 0 <= y < H and sp[x, y][3]:
            px[x, y] = c

    if not leggings:
        # Casque : bandeau de métal, arête centrale, gemme frontale, visière sombre.
        for x in range(0, 32):
            P(x, 8, T0); P(x, 15, T0)
        for x in range(8, 16):
            P(x, 12, hx(ramp[0]))
            P(x, 13, hx(ramp[0]) if x not in (11, 12) else T0)
        for y in range(0, 8):
            P(12, y, T1); P(11, y, T0)
        P(11, 9, G0); P(12, 9, G1); P(11, 10, G0); P(12, 10, G0)
        # Plastron : col et ceinture en métal, gemme au cœur, bandes verticales.
        for x in range(16, 40):
            P(x, 20, T1); P(x, 30, T0); P(x, 31, T0)
        for y in range(21, 30):
            P(21, y, T0); P(26, y, T0); P(32, y, T0); P(37, y, T0)
        for (x, y, c) in ((23, 23, G1), (24, 23, G0), (23, 24, G0), (24, 24, G0), (22, 23, T1), (25, 23, T1), (23, 22, T1), (24, 25, T1)):
            P(x, y, c)
        # Épaulières : haut des bras en métal clair, bord sombre.
        for x in range(40, 56):
            P(x, 20, T1); P(x, 21, T0); P(x, 22, T0)
        for x in range(44, 52):
            P(x, 16, T1); P(x, 17, T1)
        # Bottes : bout et cheville en métal.
        for x in range(0, 16):
            P(x, 28, T0); P(x, 31, T1)
    else:
        # Jambières : ceinture, genouillères avec petite gemme, bande latérale.
        for x in range(16, 40):
            P(x, 20, T1); P(x, 21, T0)
        P(23, 22, G1); P(24, 22, G0)
        for x in range(0, 16):
            P(x, 25, T0); P(x, 26, T1)
        P(5, 25, G1); P(6, 25, G0); P(1, 25, G0)
        for y in range(20, 32):
            P(0, y, T0); P(8, y, T0)
    return im


if __name__ == '__main__':
    fr = json.load(open(R + 'lang/fr_fr.json'))
    en = json.load(open(R + 'lang/en_us.json'))
    sheet = Image.new('RGBA', (64 * 4 + 192, 64 * len(SETS)), (40, 44, 52, 255))
    for j, (sid, (ramp, trim, gem, frn, enn)) in enumerate(SETS.items()):
        for layer, leg in (('humanoid', False), ('humanoid_leggings', True)):
            w = worn(R + 'textures/entity/equipment/%s/chevalier.png' % layer, ramp, trim, gem, leg)
            w.save(R + 'textures/entity/equipment/%s/%s.png' % (layer, sid))
            if not leg:
                big = w.resize((192, 96), Image.NEAREST).crop((0, 0, 192, 64))
                sheet.paste(big, (256, j * 64), big)
        json.dump({"layers": {"humanoid": [{"texture": "rpgmod:" + sid}], "humanoid_leggings": [{"texture": "rpgmod:" + sid}]}},
                  open(R + 'equipment/%s.json' % sid, 'w'), indent=1)
        for i, (p, pfr, pen) in enumerate(PIECES):
            n = p + '_' + sid
            im = icon(p, ramp, trim, gem)
            im.save(R + 'textures/item/%s.png' % n)
            json.dump({"model": {"type": "minecraft:model", "model": "rpgmod:item/" + n}}, open(R + 'items/%s.json' % n, 'w'), indent=1)
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": "rpgmod:item/" + n}}, open(R + 'models/item/%s.json' % n, 'w'), indent=1)
            fr['item.rpgmod.' + n] = pfr + ' ' + frn
            en['item.rpgmod.' + n] = enn + ' ' + pen
            big = im.resize((64, 64), Image.NEAREST)
            sheet.paste(big, (i * 64, j * 64), big)
    json.dump(fr, open(R + 'lang/fr_fr.json', 'w'), ensure_ascii=False, indent=2)
    json.dump(en, open(R + 'lang/en_us.json', 'w'), ensure_ascii=False, indent=2)
    sheet.save(sys.argv[1] if len(sys.argv) > 1 else '/tmp/panoplies.png')
