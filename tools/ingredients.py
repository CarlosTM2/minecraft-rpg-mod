# Icônes 16×16 dessinées à la main des nouveaux ingrédients (o = contour, chiffres = rampe 1 clair → 3 sombre, h = reflet).
import json
from PIL import Image
R='src/main/resources/assets/rpgmod/'
def h(s): return tuple(int(s[i:i+2],16) for i in (1,3,5))
I={
'truffe_des_braises':(["................","................",".....oooooo.....","...oo122222oo...","..o1h12222223o..","..o1122222233o..","..o2222232333o..","...oo222333oo...","....ooo55ooo....","......o55o......","......o55o......","......o44o......",".....o4554o.....","....oooooooo....","................","................"],
  {'1':'#ff7a3a','2':'#d8401a','3':'#8a1e10','h':'#ffd090','4':'#6a3a20','5':'#a06030'}),
'fruit_du_vide':(["................",".......44.......","......4..4......",".....oooooo.....","...oo122222oo...","..o1h1222222o...","..o11222g2223o..","..o1222g22233o..","..o12222g2233o..","..o22222g2333o..","...o2222g233o...","...oo2223333o...",".....oo3333o....","......oooo......","................","................"],
  {'1':'#c8a0ff','2':'#8a50d8','3':'#4a2090','h':'#ffffff','g':'#f0d0ff','4':'#5a8a6a'}),
'petale_d_ether':(["................","..........oo....",".........o11o...","........o1h1o...",".......o1122o...","......o11222o...",".....o112223o...","....o1122233o...","...o11222333o...","...o1222333o....","..o1222333o.....","..o222333o......","..o2333oo.......","...ooo..........","................","................"],
  {'1':'#e0fffa','2':'#80f0e0','3':'#30b0b0','h':'#ffffff'}),
'varech_luminescent':(["................","......o..o......",".....o1oo1o.....",".....o12o1o.....","....o122o2o.....","....o12o12o.....","...o122o22o.....","...o12o122o.....","...o12o22o......","...o22o2go......","...o2go2o.......","....oo2go.......",".....o22o.......","......oo........","................","................"],
  {'1':'#a0ffb0','2':'#30c070','g':'#e0ffe0'}),
'baie_sauvage':(["................",".......4........","......444.......","....oo.4.oo.....","...o12o4o12o....","...o1h2oo1h2o...","...o2223o223o...","....o23oo23o....",".....oo12ooo....","......o1h2o.....","......o2223o....",".......o23o.....","........oo......","................","................","................"],
  {'1':'#ff6a8a','2':'#d02050','3':'#801030','h':'#ffffff','4':'#3a8a3a'}),
'coeur_de_magma':(["................","................","...ooo....ooo...","..o122o..o122o..",".o12h22oo12222o.",".o1222g222g223o.",".o12222g2g2233o.",".o222g22g22233o.","..o2222g222g3o..","...o222g22g3o...","....o2222g3o....",".....o2233o.....","......o23o......",".......oo.......","................","................"],
  {'1':'#ffb040','2':'#e05010','3':'#701808','h':'#fff0c0','g':'#300806'}),
'ecaille_d_ombre':(["................","................","......oooo......","....oo1122oo....","...o11h12223o...","..o112222233o...","..o1222g22333o..","..o122g2g2333o..","..o12g222g233o..","..o2g22222g33o..","...o222222333o..","....oo2223oo....","......oooo......","................","................","................"],
  {'1':'#7a6aa0','2':'#3a2a60','3':'#1a1030','h':'#d0c8ff','g':'#a080ff'}),
}
for n,(rows,pal) in I.items():
    im=Image.new('RGBA',(16,16),(0,0,0,0)); px=im.load()
    for y,row in enumerate(rows):
        for x,ch in enumerate(row[:16]):
            if ch=='.': continue
            px[x,y]=((22,16,20) if ch=='o' else h(pal[ch]))+(255,)
    im.save(R+'textures/item/mat_'+n+'.png')
    json.dump({"model":{"type":"minecraft:model","model":"rpgmod:item/mat_"+n}},open(R+'items/mat_'+n+'.json','w'))
    json.dump({"parent":"minecraft:item/generated","textures":{"layer0":"rpgmod:item/mat_"+n}},open(R+'models/item/mat_'+n+'.json','w'))
N={'truffe_des_braises':('Truffe des braises','Ember truffle'),'fruit_du_vide':('Fruit du vide','Void fruit'),'petale_d_ether':("Pétale d'éther",'Ether petal'),
   'varech_luminescent':('Varech luminescent','Glowing kelp'),'baie_sauvage':('Baie sauvage','Wild berry'),'coeur_de_magma':('Cœur de magma','Magma heart'),
   'ecaille_d_ombre':("Écaille d'ombre",'Shadow scale')}
for f,i in (('fr_fr.json',0),('en_us.json',1)):
    d=json.load(open(R+'lang/'+f))
    for n,v in N.items(): d['item.rpgmod.mat_'+n]=v[i]
    json.dump(d,open(R+'lang/'+f,'w'),ensure_ascii=False,indent=2)
o=Image.new('RGBA',(7*68+8,76),(40,44,52,255))
for k,n in enumerate(I): o.alpha_composite(Image.open(R+'textures/item/mat_'+n+'.png').resize((64,64),Image.NEAREST),(4+k*68,6))
o.save('/tmp/ingredients.png')
