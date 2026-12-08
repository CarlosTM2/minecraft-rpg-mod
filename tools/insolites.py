import json
from PIL import Image
R='src/main/resources/assets/rpgmod/'
def h(s): return tuple(int(s[i:i+2],16) for i in (1,3,5))
I={
'grappin':(["................","..o.....o.......",".o1o...o1o......",".o12o.o12o......","..o12o12o.......","...o1222o.......","....o22o........","....o3o.........","...oo3o.........","..o.o3o.........",".o..o3o.........","o...o4o.........","....o4o.........","...o444o........","...ooooo........","................"],
  {'1':'#e0e0e8','2':'#9a9aa8','3':'#8a6a40','4':'#5a3a1a'}),
'lanterne_spectrale':(["................","......oooo......",".....o1111o.....","......o11o......",".....oooooo.....","....o2bbbb2o....","....o2bBBb2o....","....o2bBBb2o....","....o2bBBb2o....","....o2bbbb2o....",".....oooooo.....","......o22o......","......oooo......","................","................","................"],
  {'1':'#5a5a68','2':'#3a3a48','b':'#3ac0d0','B':'#c0ffff'}),
'cloche_du_voyageur':(["................",".......oo.......","......o44o......","......oooo......",".....o1112o.....","....o111122o....","....o111222o....","....o112222o....","...o11122223o...","...o12222233o...","..oooooooooooo..","..o3333333333o..","..oooooooooooo..",".......oo.......",".......o3o......","........o......."],
  {'1':'#ffe080','2':'#e0a830','3':'#8a5a10','4':'#6a4a2a'}),
'pierre_de_rappel':(["................","................",".....oooooo.....","....o111112o....","...o11gG1122o...","...o1gGGg122o...","...o11gGg222o...","...o112g2223o...","...o12222233o...","...o22222333o...","....o233333o....",".....oooooo.....","................","................","................","................"],
  {'1':'#7a7a90','2':'#4e4e66','3':'#2e2e40','g':'#a050ff','G':'#e0b0ff'}),
'aimant_a_butin':(["................","................","...oooo..oooo...","...o11o..o22o...","...oWWo..oWWo...","...o11o..o22o...","...o11o..o22o...","...o11o..o22o...","...o11oooo22o...","...o111112222o..","....o1111222o...",".....oo1122o....",".......oooo.....","................","................","................"],
  {'1':'#d03030','2':'#3060d0','W':'#e8e8f0'}),
}
names={'grappin':('Grappin','Grappling hook'),'lanterne_spectrale':('Lanterne spectrale','Spectral lantern'),'cloche_du_voyageur':('Cloche du voyageur',"Traveler's bell"),
       'pierre_de_rappel':('Pierre de rappel','Recall stone'),'aimant_a_butin':('Aimant à butin','Loot magnet')}
fr=json.load(open(R+'lang/fr_fr.json')); en=json.load(open(R+'lang/en_us.json'))
o=Image.new('RGBA',(5*68+8,76),(40,44,52,255))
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
o.save('/tmp/insolites.png')
