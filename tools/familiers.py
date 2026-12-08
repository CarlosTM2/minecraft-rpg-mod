# Œufs de familiers 16×16 : coquille à la couleur du familier, taches, reflet ; œuf mystère violet avec un « ? ».
import json, colorsys
from PIL import Image
R='src/main/resources/assets/rpgmod/'
def h(s): return tuple(int(s[i:i+2],16) for i in (1,3,5))
def shade(c,f):
    r,g,b=[v/255 for v in c]; hh,l,s=colorsys.rgb_to_hls(r,g,b); l=max(0,min(1,l*f))
    return tuple(int(v*255) for v in colorsys.hls_to_rgb(hh,l,s))
P=[('poussin','#ffe070','#ffa020','Poussin','Chick'),('renardeau','#e07a30','#fff0e0','Renardeau','Fox cub'),
   ('perroquet','#e03030','#30a0e0','Perroquet des îles','Island parrot'),('grenouille','#c08040','#70a040','Grenouille des marais','Swamp frog'),
   ('abeille','#f0c030','#2a2a2a','Abeille dorée','Golden bee'),('axolotl','#f0a0c0','#d04080','Axolotl','Axolotl'),
   ('esprit','#60d0ff','#e0ffff','Esprit lumineux','Bright spirit')]
SPOTS={(6,6),(9,5),(10,9),(5,10),(8,11),(7,8)}
def egg(shell,spots,qmark=False):
    im=Image.new('RGBA',(16,16),(0,0,0,0)); px=im.load()
    base=h(shell); sp=h(spots)
    for y in range(16):
        for x in range(16):
            cx,cy=7.5,8.8; rx=5.2; ry=6.2 if y>=cy else 6.6
            d=((x-cx)/rx)**2+((y-cy)/ry)**2
            if d>1: continue
            edge=d>0.72
            t=(x-cx)/rx*0.6+(y-cy)/ry*0.6
            c=shade(base,1.25-0.35*(t+0.5))
            if (x,y) in SPOTS and not qmark: c=sp
            if edge: c=shade(c,0.7)
            px[x,y]=c+(255,)
    # contour
    out=im.copy(); op=out.load()
    for y in range(16):
        for x in range(16):
            if px[x,y][3]: continue
            if any(0<=x+a<16 and 0<=y+b<16 and px[x+a,y+b][3] for a,b in ((1,0),(-1,0),(0,1),(0,-1))): op[x,y]=(22,16,20,255)
    op[5,5]=(255,255,255,255); op[6,4]=(255,255,255,255)
    if qmark:
        for x,y in [(7,5),(8,5),(9,6),(9,7),(8,8),(8,9),(8,11)]: op[x,y]=(255,240,160,255)
    return out
fr=json.load(open(R+'lang/fr_fr.json')); en=json.load(open(R+'lang/en_us.json'))
o=Image.new('RGBA',(8*68+8,76),(40,44,52,255))
items=[(('familier_'+i),egg(s,t),'Œuf de familier : '+f,'Pet egg: '+e) for i,s,t,f,e in P]+[('oeuf_mystere',egg('#8040c0','#000000',True),'Œuf mystère','Mystery egg')]
for k,(n,im,f,e) in enumerate(items):
    im.save(R+'textures/item/'+n+'.png')
    json.dump({"model":{"type":"minecraft:model","model":"rpgmod:item/"+n}},open(R+'items/'+n+'.json','w'))
    json.dump({"parent":"minecraft:item/generated","textures":{"layer0":"rpgmod:item/"+n}},open(R+'models/item/'+n+'.json','w'))
    fr['item.rpgmod.'+n]=f; en['item.rpgmod.'+n]=e
    o.alpha_composite(im.resize((64,64),Image.NEAREST),(4+k*68,6))
json.dump(fr,open(R+'lang/fr_fr.json','w'),ensure_ascii=False,indent=2); json.dump(en,open(R+'lang/en_us.json','w'),ensure_ascii=False,indent=2)
o.save('/tmp/familiers.png')
