# Panoplies des niveaux 100 à 200 : icônes dessinées en pixel art (gabarits ci-dessous) et armure portée ornée
# (dégradé, liserés de métal, gemme sur le front et la poitrine, épaulières, genouillères), dans la palette de chaque
# panoplie. Génère aussi les modèles, l'équipement et les noms.
import json, sys
from PIL import Image

R = 'src/main/resources/assets/rpgmod/'
# id : (rampe sombre -> clair, métal des liserés (sombre, clair), gemme (sombre, clair), nom FR, nom EN)
SETS = {
    'eveil':    (['#10241c', '#1f4a38', '#337a5c', '#5aae84', '#a6e0c0'], ('#7a5a1a', '#e8c25a'), ('#0d6e55', '#6effcf'), "de l'Éveil", 'Awakening', ['#2a1a10', '#4a3020', '#6e4a30', '#94704a', '#b89870']),
    'astral':   (['#141a3a', '#26346e', '#3e56a8', '#6e8ad8', '#c4d2ff'], ('#7c86a8', '#f2f4ff'), ('#6a2ac0', '#e0b0ff'), 'astral', 'Astral', ['#120a28', '#24144a', '#3a2470', '#58389a', '#7c58c0']),
    'chronos':  (['#2e2010', '#5a4020', '#8a6a34', '#c09a52', '#ecd496'], ('#5a3414', '#d4943e'), ('#16728e', '#8ef0ff'), 'de Chronos', 'Chronos', ['#0c2028', '#163844', '#225462', '#3a7484', '#5a96a4']),
    'eclipse':  (['#0e0a12', '#1e1626', '#32263c', '#4c3c58', '#6e5a7c'], ('#5a1a0a', '#d0541c'), ('#b8200a', '#ffc040'), "d'Éclipse", 'Eclipse', ['#280606', '#480c0c', '#6c1414', '#8e2018', '#b03420']),
    'seraphin': (['#7a6c56', '#b4a684', '#dcd2b8', '#f2ecdc', '#ffffff'], ('#9a7414', '#ffd24a'), ('#1e78d8', '#b8e4ff'), 'du Séraphin', 'Seraph', ['#0e2a5a', '#184284', '#2660b0', '#4a86d4', '#7eb0ee']),
    'brasier':  (['#1e0e0a', '#3e1a10', '#6a2a14', '#a8481c', '#e88a3a'], ('#6a3a0a', '#ffb040'), ('#c03008', '#ffd060'), 'du Brasier', 'Brazier', ['#141010', '#241a18', '#3a2a24', '#54403a', '#6e5a50']),
    'sang_noir': (['#1a0a0e', '#34121a', '#561c28', '#86283a', '#c04a5a'], ('#3a3a3a', '#c0c0c8'), ('#800010', '#ff4060'), 'de Sang noir', 'Blackblood', ['#0a0a0a', '#1a1416', '#2a2024', '#3e3036', '#544448']),
    'neant':    (['#08061a', '#141038', '#221a5c', '#3a2c8a', '#6a58c0'], ('#2a2050', '#a090ff'), ('#3010a0', '#c0b0ff'), 'du Néant', 'Void', ['#04040c', '#0c0a1e', '#161230', '#221c46', '#30285e']),
    'ether':    (['#0a3030', '#165050', '#2a8080', '#58c0b8', '#b8fff4'], ('#7a8aa0', '#ffffff'), ('#10a0a0', '#c0fffa'), "d'Éther", 'Ether', ['#609898', '#80b0b0', '#a0c8c8', '#c8e0e0', '#e8f4f4']),
    'corsaire': (['#20140c', '#3a2614', '#5a3c20', '#80583a', '#a87c58'], ('#7a5a1a', '#e8c25a'), ('#1a4a8a', '#60a0ff'), 'du Corsaire', 'Corsair', ['#3a0808', '#5a1010', '#801818', '#a82828', '#d04040']),
    'druide':   (['#14200c', '#243a14', '#3a5a20', '#5a8034', '#8ab060'], ('#5a3a1a', '#a87a40'), ('#3a8a2a', '#c0ff80'), 'du Druide', 'Druid', ['#2a1a0c', '#3e2814', '#5a3c20', '#7a5430', '#9a7048']),
    'samourai': (['#1a0808', '#3a0e0e', '#6a1414', '#9a2020', '#d04040'], ('#2a2a2a', '#d0b060'), ('#ffffff', '#ffe0a0'), 'du Samouraï', 'Samurai', ['#0a0a14', '#141428', '#20203c', '#2e2e54', '#40406c']),
    'necromancien': (['#141414', '#262426', '#3a3638', '#58524e', '#8a8278'], ('#3a5a3a', '#80ff90'), ('#20a040', '#a0ffb0'), 'du Nécromancien', 'Necromancer', ['#0a140a', '#122012', '#1c301c', '#284428', '#385c38']),
    'seigneur_de_guerre': (['#290c09', '#521913', '#84281e', '#c63c2e', '#e0847a'], ('#6a5014', '#f0c850'), ('#ffffff', '#ffe0a0'), 'du Seigneur de guerre', 'Warlord', ['#1b1b17', '#36362f', '#57574b', '#828271', '#b3b3a7']),
    'bastion': (['#161c1c', '#2c3839', '#475a5c', '#6a888a', '#a2b6b7'], ('#3a5a8a', '#a0c8ff'), ('#2a70c0', '#c0e0ff'), 'du Bastion', 'Bulwark', ['#0e1424', '#1d2948', '#2e4174', '#4562af', '#8a9dd0']),
    'lame_nuit': (['#101822', '#213144', '#354f6d', '#5076a3', '#91abc9'], ('#3a3a4a', '#b0b0c8'), ('#6a2ac0', '#e0b0ff'), 'de la Lame-nuit', 'Nightblade', ['#14141e', '#28283d', '#414161', '#616192', '#9d9dbd']),
    'maitre_du_temple': (['#2c1806', '#59300c', '#8e4d14', '#d6741e', '#eaa970'], ('#7a5a1a', '#ffe08a'), ('#c02020', '#ffa0a0'), 'du Maître du temple', 'Temple Master', ['#281e0a', '#513d14', '#826220', '#c49330', '#debd7c']),
    'traqueur': (['#092917', '#13522e', '#1e8449', '#2ec66e', '#7ae0a5'], ('#5a3a1a', '#c89a5a'), ('#f0a020', '#ffe0a0'), 'du Traqueur', 'Tracker', ['#23190f', '#47321e', '#725030', '#ac7848', '#ceab8c']),
    'archimage': (['#091c29', '#133952', '#1e5c84', '#2e8ac6', '#7ab7e0'], ('#9a7414', '#ffd24a'), ('#8a20d0', '#e8b0ff'), 'de l\'Archimage', 'Archmage', ['#0b0b27', '#17174e', '#26267c', '#3939bb', '#8282d8']),
    'hoplite': (['#2c2506', '#594a0c', '#8e7614', '#d6b11e', '#ead270'], ('#7a2a10', '#e06a3a'), ('#2060c0', '#a0d0ff'), 'de l\'Hoplite', 'Hoplite', ['#2a0808', '#541111', '#861c1c', '#c92a2a', '#e27878']),
    'moissonneur': (['#1e0e24', '#3c1c49', '#602d75', '#9044b0', '#bc89d1'], ('#2a2a2a', '#c0c0c0'), ('#30c060', '#b0ffc0'), 'du Moissonneur', 'Reaper', ['#1a1818', '#353030', '#554d4d', '#807474', '#b1a9a9']),
    'chaman': (['#062c24', '#0d5849', '#158d75', '#20d3b0', '#71e9d1'], ('#6a4a2a', '#c8a070'), ('#e05020', '#ffc080'), 'du Chaman', 'Shaman', ['#28150a', '#502b15', '#804423', '#c06734', '#dba07e']),
    'artificier': (['#161b1c', '#2d3738', '#495859', '#6d8586', '#a5b4b5'], ('#8a4a14', '#e8a040'), ('#20a0d0', '#a0f0ff'), 'de l\'Artificier', 'Artificer', ['#23190f', '#47331e', '#715131', '#aa7a4a', '#cdad8d']),
    'forgeron': (['#1e1e22', '#36363c', '#55555c', '#7e7e86', '#b0b0b8'], ('#6a3a14', '#d08040'), ('#c04010', '#ffa040'), 'du Forgeron', 'Smith', ['#2a1608', '#40220e', '#5a3216', '#764420', '#94582c']),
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


# Emblèmes 6×5 au centre du plastron (g/G gemme, t/T métal, . = plaque).
EMBLEMS = {
    'eveil':    ["..GG..", ".gGGg.", "TtggtT", ".tggt.", "..tt.."],   # pousse
    'astral':   ["..GG..", ".gGGg.", "GGGGGG", ".gGGg.", "..gg.."],   # étoile
    'chronos':  ["TTTTTT", ".gGGg.", "..gg..", ".gGGg.", "TTTTTT"],   # sablier
    'eclipse':  ["......", ".TTTT.", "TgGGgT", ".TTTT.", "......"],   # œil de l'éclipse
    'seraphin': ["T.GG.T", "TtGGtT", ".tggt.", "..gg..", "......"],   # ailes
    'brasier':  ["..GG..", ".gGGg.", "gGggGg", "gGGGGg", ".gGGg."],   # flamme
    'sang_noir': ["..GG..", ".gGGg.", "gGGGGg", "gGGGGg", ".gggg."],  # goutte
    'neant':    ["TTTTTT", "T.gg.T", "TgGGgT", "T.gg.T", "TTTTTT"],   # anneau du vide
    'ether':    ["..GG..", ".gGGg.", "gGtTGg", ".gGGg.", "..gg.."],   # cristal
    'corsaire': ["T....T", ".T..T.", "..GG..", ".T..T.", "T....T"],   # sabres croisés
    'druide':   ["...GG.", "..gGG.", ".gGg..", "gGg...", "tt...."],   # feuille
    'samourai': ["..TT..", ".T..T.", "T.GG.T", ".T..T.", "..TT.."],   # mon
    'necromancien': ["..TT..", ".TTTT.", "TgTTgT", ".TTTT.", ".T..T."],  # crâne
    'seigneur_de_guerre': ["T.GG.T", "TTGGTT", "..TT..", "..TT..", ".TTTT."],
    'bastion': ["TTTTTT", "TgGGgT", "TgGGgT", ".TggT.", "..TT.."],
    'lame_nuit': ["....GT", "...GT.", "..GT..", ".GT...", "TT...."],
    'maitre_du_temple': ["..TT..", ".T..T.", "T.GG.T", "T.GG.T", ".TTTT."],
    'traqueur': ["..G...", ".GTT..", "GTTTTT", ".GTT..", "..G..."],
    'archimage': ["..G...", ".GGG..", "GGTGG.", ".GGG..", "..G..."],
    'hoplite': ["..TT..", ".TGGT.", ".TGGT.", "..TT..", "..TT.."],
    'moissonneur': ["TTTTT.", "....TT", "....T.", "...T..", "..T..."],
    'chaman': ["G....G", ".T..T.", "..TT..", ".TGGT.", "..TT.."],
    'artificier': [".T..T.", "TTGGTT", ".TGGT.", "TTGGTT", ".T..T."],
    'forgeron': [".TTTT.", ".TTTT.", "..TT..", "..TT..", "..TT.."],   # marteau
}
# Visière fermée (fentes lumineuses) ou ouverte en T (le visage du joueur reste visible).
CLOSED = {'chronos', 'eclipse', 'brasier', 'sang_noir', 'samourai', 'necromancien', 'seigneur_de_guerre', 'bastion', 'lame_nuit', 'hoplite', 'moissonneur'}


class Painter:
    """Peint l'armure face par face sur la grille 64×32 du modèle humanoïde, avec un ombrage en biseau par plaque
    (bord haut et gauche clairs, bas et droit sombres, centre bombé) : aucune texture de bruit, des volumes lisibles."""

    def __init__(self, ramp, trim, gem, cloth):
        self.im = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
        self.px = self.im.load()
        self.ramp, self.cloth = ramp, cloth
        self.T0, self.T1, self.G0, self.G1 = hx(trim[0]), hx(trim[1]), hx(gem[0]), hx(gem[1])
        self.line = shade(ramp, 0.0)

    def put(self, x, y, c):
        if c is not None:
            self.px[x, y] = c

    def plate(self, x0, y0, w, h, lum=0.62, ramp=None, light='tl'):
        """Plaque biseautée : 1 px de reflet en haut/à gauche, 1 px d'ombre en bas/à droite, centre plus clair."""
        ramp = ramp or self.ramp
        for y in range(h):
            for x in range(w):
                cx = abs((x + 0.5) / w - 0.5) * 2
                l = lum + 0.10 * (1 - cx)
                if y == 0: l += 0.22
                elif x == 0 and light in ('tl', 'l'): l += 0.12
                if y == h - 1 and h > 1: l -= 0.30
                elif x == w - 1 and w > 2 and light in ('tl', 'r'): l -= 0.14
                self.put(x0 + x, y0 + y, shade(ramp, l))

    def hline(self, x0, x1, y, c):
        for x in range(x0, x1):
            self.put(x, y, c)

    def vline(self, x, y0, y1, c):
        for y in range(y0, y1):
            self.put(x, y, c)

    def trim(self, x0, x1, y):
        """Liseré métallique avec reflet alterné."""
        for x in range(x0, x1):
            self.put(x, y, self.T1 if (x - x0) % 3 == 0 else self.T0)

    def cut(self, x, y):
        self.px[x, y] = (0, 0, 0, 0)

    # ---------------------------------------------------------------- casque
    def helmet(self, sid):
        # dessus : crête centrale
        self.plate(8, 0, 8, 8, 0.74)
        self.vline(11, 0, 8, self.T0); self.vline(12, 0, 8, self.T1)
        # côtés (droit 0..8, gauche 16..24) et arrière (24..32)
        for fx in (0, 16, 24):
            self.plate(fx, 8, 8, 4, 0.66)
            self.plate(fx, 12, 8, 4, 0.52)
            self.trim(fx, fx + 8, 8)
            self.hline(fx, fx + 8, 12, self.line)
        # rivets et oreillons
        for fx in (0, 16):
            self.put(fx + 2, 10, self.T1); self.put(fx + 5, 10, self.T1)
            self.vline(fx + 4, 12, 16, self.T0)
        for x in range(24, 32, 2):  # couvre-nuque en lames
            self.put(x, 14, self.line)
        # face avant
        self.plate(8, 8, 8, 8, 0.64)
        self.trim(8, 16, 8)
        self.put(11, 9, self.G0); self.put(12, 9, self.G1)
        self.put(10, 9, self.T1); self.put(13, 9, self.T1)
        if sid in CLOSED:
            # visière fermée : deux fentes lumineuses, grille de respiration
            for x in (9, 10, 13, 14):
                self.put(x, 11, self.G1 if x in (10, 13) else self.G0)
            self.hline(9, 15, 12, self.line)
            for x in (10, 12, 14):
                self.put(x, 13, self.line)
            self.vline(11, 10, 15, self.T0); self.vline(12, 10, 15, self.T1)
        else:
            # ouverture en T : yeux et bouche visibles, nasal central
            for x in range(9, 15):
                self.cut(x, 11)
            for y in range(12, 15):
                for x in (10, 13):
                    self.cut(x, y)
                self.cut(11, y); self.cut(12, y)
            self.put(11, 11, self.T1); self.put(12, 11, self.T0)
            self.put(11, 12, self.T0); self.put(12, 12, self.T0)
            self.cut(11, 13); self.cut(12, 13)
        self.hline(8, 16, 15, self.T0)

    # ---------------------------------------------------------------- plastron + bras
    def chest(self, sid):
        C = self.cloth
        # dessus/dessous du torse et des bras
        self.plate(20, 16, 8, 4, 0.7); self.plate(28, 16, 8, 4, 0.4)
        self.plate(44, 16, 4, 4, 0.78); self.plate(48, 16, 4, 4, 0.4)
        # face avant (20..28, 20..32) : gorgerin, cuirasse bombée, lames abdominales, ceinture
        self.plate(20, 20, 8, 2, 0.72)
        self.trim(20, 28, 21)
        self.plate(20, 22, 4, 6, 0.66, light='l'); self.plate(24, 22, 4, 6, 0.6, light='r')
        self.vline(23, 22, 28, shade(self.ramp, 0.95)); self.vline(24, 22, 28, shade(self.ramp, 0.8))
        for i, row in enumerate(EMBLEMS[sid]):
            for j, ch in enumerate(row):
                c = {'g': self.G0, 'G': self.G1, 't': self.T0, 'T': self.T1}.get(ch)
                if c: self.put(21 + j, 22 + i, c)
        self.plate(20, 27, 8, 2, 0.5); self.plate(20, 29, 8, 1, 0.42)
        self.hline(20, 28, 30, self.T0); self.put(23, 30, self.G0); self.put(24, 30, self.G1)
        self.plate(20, 31, 8, 1, 0.34, ramp=C)
        # flancs (16..20 et 28..32) et dos (32..40)
        for fx in (16, 28):
            self.plate(fx, 20, 4, 7, 0.55); self.plate(fx, 27, 4, 3, 0.44)
            self.hline(fx, fx + 4, 30, self.T0); self.plate(fx, 31, 4, 1, 0.3, ramp=C)
        self.plate(32, 20, 8, 2, 0.6); self.trim(32, 40, 21)
        self.plate(32, 22, 8, 5, 0.52)
        self.vline(35, 22, 27, self.line); self.vline(36, 22, 27, shade(self.ramp, 0.7))
        self.plate(32, 27, 8, 3, 0.44); self.hline(32, 40, 30, self.T0); self.plate(32, 31, 8, 1, 0.3, ramp=C)
        # bras (40..56, 20..32) : épaulière à trois lames, manche en tissu, canon d'avant-bras
        for fx in range(40, 56, 4):
            self.plate(fx, 20, 4, 2, 0.8); self.plate(fx, 22, 4, 1, 0.66); self.plate(fx, 23, 4, 1, 0.56)
            self.put(fx + 1, 20, self.T1)
            for y in range(24, 27):
                for x in range(4):
                    self.put(fx + x, y, shade(C, 0.55 - 0.08 * (y - 24) + (0.1 if x == 1 else 0)))
            self.trim(fx, fx + 4, 27)
            self.plate(fx, 28, 4, 3, 0.6)
            self.hline(fx, fx + 4, 31, self.T0)
        self.put(45, 29, self.G1); self.put(46, 29, self.G0)
        self.hline(40, 56, 20, self.T1)
        self.hline(40, 56, 24, self.line)

    # ---------------------------------------------------------------- bottes (couche humanoid, jambes 0..16, 16..32)
    def boots(self):
        self.plate(8, 16, 4, 4, 0.35)
        for fx in range(0, 16, 4):
            self.trim(fx, fx + 4, 25)
            self.plate(fx, 26, 4, 3, 0.6)
            self.plate(fx, 29, 4, 3, 0.48)
            self.hline(fx, fx + 4, 31, self.line)
        self.put(5, 27, self.G1); self.put(6, 27, self.G0)  # bout ferré avant
        self.hline(4, 8, 29, self.T0)

    # ---------------------------------------------------------------- jambières (couche humanoid_leggings)
    def leggings(self):
        C = self.cloth
        # taille sous le plastron : ceinture + faulde
        self.plate(20, 16, 8, 4, 0.5)
        for fx, w in ((16, 4), (20, 8), (28, 4), (32, 8)):
            self.hline(fx, fx + w, 20, self.T0)
            self.plate(fx, 21, w, 3, 0.62)
            self.plate(fx, 24, w, 3, 0.52)
            for y in range(27, 32):
                for x in range(w):
                    self.put(fx + x, y, shade(C, 0.45 - 0.05 * (y - 27)))
        self.put(23, 20, self.G0); self.put(24, 20, self.G1)
        # jambes : cuissots, genouillère à gemme, grève
        self.plate(4, 16, 4, 4, 0.6)
        for fx in range(0, 16, 4):
            self.plate(fx, 20, 4, 4, 0.6)
            self.plate(fx, 24, 4, 3, 0.8)
            self.hline(fx, fx + 4, 24, self.T1)
            self.plate(fx, 27, 4, 5, 0.52)
            self.vline(fx + 1, 27, 32, shade(self.ramp, 0.72))
        self.put(5, 25, self.G1); self.put(6, 25, self.G0)
        self.put(1, 25, self.G0); self.put(9, 25, self.G0)


if __name__ == '__main__':
    fr = json.load(open(R + 'lang/fr_fr.json'))
    en = json.load(open(R + 'lang/en_us.json'))
    sheet = Image.new('RGBA', (64 * 4 + 192, 64 * len(SETS)), (40, 44, 52, 255))
    for j, (sid, (ramp, trim, gem, frn, enn, cloth)) in enumerate(SETS.items()):
        for layer, leg in (('humanoid', False), ('humanoid_leggings', True)):
            pt = Painter(ramp, trim, gem, cloth)
            if leg:
                pt.leggings()
            else:
                pt.helmet(sid); pt.chest(sid); pt.boots()
            w = pt.im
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
