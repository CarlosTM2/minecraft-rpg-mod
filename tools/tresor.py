# Icônes 16×16 : carte au trésor, fiole d'étoile, longue-vue.
import json
from PIL import Image
R='src/main/resources/assets/rpgmod/'
def h(s): return tuple(int(s[i:i+2],16) for i in (1,3,5))
I={
'carte_au_tresor':(["................","..oooooooooooo..",".o11112111121o..",".o12111x1x1121o.",".o1111x.x.x111o.",".o11211x1x1121o.",".o1111111111o...",".o1211r.r12111o.",".o11111r111111o.",".o1121r.r11121o.",".o111111111211o.","..o12111111111o.","..oooooooooooo..","................","................","................"],
  {'1':'#f0d8a0','2':'#c8a060','x':'#8a6a40','r':'#d02020'}),
'fiole_d_etoile':(["................","......oooo......","......o44o......",".......oo.......","......o11o......",".....o1hh1o.....","....o122221o....","...o12s22s21o...","...o122s2221o...","...o12222s21o...","...o1s222221o...","....o122221o....",".....oooooo.....","................","................","................"],
  {'1':'#b0e0ff','2':'#3060c0','h':'#ffffff','s':'#ffffa0','4':'#8a5a2a'}),
'longue_vue':(["................","................","............oo..","...........o11o.","..........o1hh1o","........oo1221o.",".......o2o2oo...","......o222o.....",".....o222o......","....o2g2o.......","...o222o........","..o333o.........","..o33o..........","..ooo...........","................","................"],
  {'1':'#c0c0d0','2':'#d0a040','3':'#8a5a20','h':'#a0e0ff','g':'#fff0a0'}),
}
names={'carte_au_tresor':('Carte au trésor','Treasure map'),'fiole_d_etoile':("Fiole d'étoile",'Star vial'),'longue_vue':('Longue-vue','Spyglass')}
fr=json.load(open(R+'lang/fr_fr.json')); en=json.load(open(R+'lang/en_us.json'))
o=Image.new('RGBA',(3*68+8,76),(40,44,52,255))
for k,(n,(rows,pal)) in enumerate(I.items()):
    im=Image.new('RGBA',(16,16),(0,0,0,0)); px=im.load()
    for y,row in enumerate(rows):
        for x,ch in enumerate(row[:16]):
            if ch=='.': continue
            px[x,y]=((22,16,20) if ch=='o' else h(pal[ch]))+(255,)
    im.save(R+'textures/item/'+n+'.png')
    json.dump({"model":{"type":"minecraft:model","model":"rpgmod:item/"+n}},open(R+'items/'+n+'.json','w'))
    json.dump({"parent":"minecraft:item/generated","textures":{"layer0":"rpgmod:item/"+n}},open(R+'models/item/'+n+'.json','w'))
    fr['item.rpgmod.'+n]=names[n][0]; en['item.rpgmod.'+n]=names[n][1]
    o.alpha_composite(im.resize((64,64),Image.NEAREST),(4+k*68,6))
json.dump(fr,open(R+'lang/fr_fr.json','w'),ensure_ascii=False,indent=2); json.dump(en,open(R+'lang/en_us.json','w'),ensure_ascii=False,indent=2)
o.save('/tmp/tresor.png')
