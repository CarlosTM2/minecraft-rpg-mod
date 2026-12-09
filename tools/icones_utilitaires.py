"""Icônes des sorts utilitaires : glyphe existant + liseré vert « utilitaire ». Lancer depuis le dossier des sprites de sorts."""
from PIL import Image, ImageDraw
M = {'guerrier': [('etendard_de_guerre', 'crown'), ('cri_d_intimidation', 'horn')],
     'gardien': [('rempart', 'dome'), ('chaine_de_rappel', 'chain')],
     'voleur': [('poudre_aveuglante', 'bomb'), ('filin_d_evasion', 'boot')],
     'moine': [('paume_purificatrice', 'heart'), ('marche_des_nuages', 'dash')],
     'chasseur': [('fusee_eclairante', 'burst'), ('bolas', 'net')],
     'mage': [('bulle_temporelle', 'orb'), ('translation', 'swirl')],
     'lancier': [('elan_de_phalange', 'horn'), ('saut_a_la_perche', 'spear')],
     'faucheur': [('lien_d_agonie', 'skull'), ('voile_des_ames', 'spirit')],
     'invocateur': [('cercle_de_rappel', 'swirl'), ('totem_de_purification', 'totem')],
     'mecanicien': [('balise_de_reparation', 'wrench'), ('tremplin', 'boot')]}
for c, l in M.items():
    for sid, g in l:
        im = Image.open(g + '.png').convert('RGBA')
        out = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
        d = ImageDraw.Draw(out)
        d.rounded_rectangle((0, 0, 31, 31), radius=5, outline=(72, 201, 176, 255), width=2)
        out.alpha_composite(im.resize((26, 26), Image.NEAREST), (3, 3))
        out.save('s_%s_%s.png' % (c, sid))
