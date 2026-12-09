"""Compare le kit de base (sorts niv. 1 à 50) de chaque classe : dégâts nominaux par seconde et mana par seconde.

Usage : python3 tools/equilibrage_classes.py   (depuis la racine du dépôt)
Les dégâts « nominaux » ignorent les coups multiples, critiques et invocations : c'est une borne de comparaison,
pas une vérité. Le multiplicateur de classe (SpellMath.classScale) resserre l'écart entre classes.
"""
import re, glob, collections

SCALE = dict(GUERRIER=1.0, GARDIEN=1.15, VOLEUR=1.25, MOINE=1.2, CHASSEUR=1.15, MAGE=0.9,
             LANCIER=0.9, FAUCHEUR=1.1, INVOCATEUR=1.0, MECANICIEN=0.95)
ROLE = dict(GUERRIER='dégâts', GARDIEN='tank', VOLEUR='dégâts (crit.)', MOINE='soutien', CHASSEUR='dégâts',
            MAGE='dégâts', LANCIER='dégâts', FAUCHEUR='hybride (âmes)', INVOCATEUR='soutien (invoc.)', MECANICIEN='dégâts')

rows = collections.defaultdict(list)
for f in glob.glob('src/main/java/com/carlostm2/rpgmod/spell/kit/*Spells.java'):
    if 'High' in f or 'Utility' in f:
        continue
    s = open(f).read()
    c = re.search(r'RpgClass C = RpgClass\.(\w+)', s).group(1)
    for m in re.finditer(r'Spells\.add\(C, (\d+), "(\w+)", "[^"]+", (\d+), ([\d.]+), ([\d.]+)f?, (true|false)', s):
        rows[c].append((int(m.group(1)), int(m.group(3)), float(m.group(4)), float(m.group(5))))

print('%-11s %-16s %7s %7s %7s' % ('classe', 'rôle', 'avant', 'après', 'mana/s'))
for c, l in sorted(rows.items()):
    base = [r for r in l if r[0] <= 50]
    dps = sum(r[3] / r[2] for r in base)
    mps = sum(r[1] / r[2] for r in base)
    print('%-11s %-16s %7.2f %7.2f %7.2f' % (c, ROLE[c], dps, dps * SCALE[c], mps))
