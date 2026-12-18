"""Équilibrage des monstres des zones de fin de jeu (Archipel, Abysses, Plan élémentaire, Royaume des Ombres,
Abysses profondes) : coups pour tuer et coups pour mourir, avant/après, à partir des mesures en jeu du SelfTest
(joueur équipé d'une panoplie épique de son niveau ; référence : Chevalier déchu, 30 PV et 5 de dégâts de base).

Usage : python3 tools/equilibrage_zones.py [--appliquer]   (depuis la racine du dépôt)
"""
import re, sys, math

F = 'src/main/java/com/carlostm2/rpgmod/mob/Bestiary.java'
ZONES = {'archipel': (58, 82), 'abysses': (90, 100), 'plan_feu': (100, 150), 'plan_eau': (100, 150), 'plan_terre': (100, 150),
         'plan_air': (100, 150), 'ombres_foret': (150, 185), 'ombres_marais': (150, 185), 'ombres_cendres': (150, 185),
         'profond_sculk': (185, 200), 'profond_cristal': (185, 200), 'profond_fournaise': (185, 200)}
# Mesures du SelfTest (coup du joueur, PV, armure) par niveau ; interpolées.
PLAYER = [(60, 39, 110, 14), (86, 62, 137, 18), (98, 63, 133, 19), (150, 135, 272, 23), (165, 126, 245, 23),
          (180, 212, 231, 26), (190, 228, 242, 26), (200, 170, 324, 28)]

def player(L):
    for (a, *va), (b, *vb) in zip(PLAYER, PLAYER[1:]):
        if a <= L <= b:
            t = (L - a) / (b - a)
            return [x + (y - x) * t for x, y in zip(va, vb)]
    return PLAYER[-1][1:] if L > 100 else PLAYER[0][1:]

def hm(l): return 1 + 0.08 * l + 0.0012 * l * l
def dm(l): q = min(l, 99); return 1 + 0.03 * l + 0.0002 * q * q
def mit(dmg, armor, tough=0): return dmg * (1 - min(20, max(armor / 5, armor - dmg / (2 + tough / 4))) / 25)

def stats(hp, dmg, armor, L):
    l = L - 1
    mhp, mdm, mar = hp * 0.85 * hm(l), dmg * 0.75 * dm(l), armor + 0.1 * l
    hit, php, par = player(L)
    return math.ceil(mhp / mit(hit, mar)), php / max(0.1, mit(mdm, par))

def target(rarity, scale):
    big = scale >= 1.3
    hp = 30 * (1.3 if rarity == 'RARE' else 1.6) * (1.25 if big else 1)
    dmg = 5 * (1.15 if rarity == 'RARE' else 1.3) * (1.1 if big else 1)
    return round(hp), round(dmg, 1)

src = open(F).read()
pat = re.compile(r'new Def\("(\w+)", Kind\.(\w+), ([\d.]+)f, ([\d.]+), ([\d.]+), ([\d.]+), ([\d.]+), Hit\.(\w+), ItemRarity\.(\w+), "(\w+)", (\d+)\)')
print('%-26s %-15s %5s | %-17s | %-17s' % ('monstre', 'zone', 'niv', 'avant (tuer/mourir)', 'après (tuer/mourir)'))
out = src
for m in pat.finditer(src):
    zid, kind, sc, hp, dmg, sp, ar, hit, rar, zone, w = m.groups()
    if zone not in ZONES: continue
    L = sum(ZONES[zone]) // 2
    nhp, ndm = target(rar, float(sc))
    b, a = stats(float(hp), float(dmg), float(ar), L), stats(nhp, ndm, float(ar), L)
    print('%-26s %-15s %5d | %4d coups / %4.1f | %4d coups / %4.1f' % (zid, zone, L, b[0], b[1], a[0], a[1]))
    out = out.replace(m.group(0), m.group(0).replace(', %s, %s, %s, %s, Hit.' % (hp, dmg, sp, ar), ', %d, %s, %s, %s, Hit.' % (nhp, ('%g' % ndm), sp, ar), 1))
if '--appliquer' in sys.argv:
    open(F, 'w').write(out)
    print('Bestiaire mis à jour.')
