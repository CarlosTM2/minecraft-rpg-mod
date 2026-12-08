# Icônes 16×16 des reliques des boss régionaux (o = contour, 1 clair → 3 sombre, h = reflet, g = détail).
import json
from PIL import Image
R='src/main/resources/assets/rpgmod/'
def h(s): return tuple(int(s[i:i+2],16) for i in (1,3,5))
I={
'coeur_du_colosse':(["................","....oo....oo....","...o12o..o12o...","..o1h22oo1222o..","..o12g222g223o..","..o122g2g22233o.","..o2222g222233o.","...o2222g2233o..","....o222g233o...",".....o22g23o....","......o2g3o.....",".......o3o......","........o.......","................","................","................"],
  {'1':'#a0d070','2':'#5a8a3a','3':'#2e4a20','h':'#e8ffc8','g':'#8a6a3a'}),
'croc_du_yeti':(["................","..........oo....",".........o1o....","........o1ho....",".......o112o....","......o1122o....",".....o11223o....","....o11223o.....","...o1122g3o.....","..o1122g3o......","..o122g3o.......",".o1223oo........",".o223o..........",".oooo...........","................","................"],
  {'1':'#ffffff','2':'#d0e8f8','3':'#7aa0c0','h':'#ffffff','g':'#a0d8ff'}),
'amulette_des_dunes':(["......oooo......",".....o....o.....","....o......o....","....o......o....",".....o....o.....","......oooo......",".....o1122o.....","....o1h1223o....","...o112g2233o...","...o12ggg233o...","...o1122g233o...","....o122233o....",".....o2233o.....","......oooo......","................","................"],
  {'1':'#ffe8a0','2':'#e0b040','3':'#8a6018','h':'#ffffff','g':'#40c0c0'}),
}
for n,(rows,pal) in I.items():
    im=Image.new('RGBA',(16,16),(0,0,0,0)); px=im.load()
    for y,row in enumerate(rows):
        for x,ch in enumerate(row[:16]):
            if ch=='.': continue
            px[x,y]=((22,16,20) if ch=='o' else h(pal[ch]))+(255,)
    im.save(R+'textures/item/relique_'+n+'.png')
    json.dump({"model":{"type":"minecraft:model","model":"rpgmod:item/relique_"+n}},open(R+'items/relique_'+n+'.json','w'))
    json.dump({"parent":"minecraft:item/generated","textures":{"layer0":"rpgmod:item/relique_"+n}},open(R+'models/item/relique_'+n+'.json','w'))
N={'coeur_du_colosse':('Cœur du Colosse','Colossus heart'),'croc_du_yeti':('Croc du Yéti','Yeti fang'),'amulette_des_dunes':('Amulette des dunes','Dune amulet')}
for f,i in (('fr_fr.json',0),('en_us.json',1)):
    d=json.load(open(R+'lang/'+f))
    for n,v in N.items(): d['item.rpgmod.relique_'+n]=('Relique : ' if i==0 else 'Relic: ')+v[i]
    json.dump(d,open(R+'lang/'+f,'w'),ensure_ascii=False,indent=2)
o=Image.new('RGBA',(3*68+8,76),(40,44,52,255))
for k,n in enumerate(I): o.alpha_composite(Image.open(R+'textures/item/relique_'+n+'.png').resize((64,64),Image.NEAREST),(4+k*68,6))
o.save('/tmp/reliques_new.png')
