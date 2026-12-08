# Emblèmes de classe (16×16) : écusson à la couleur de la classe, symbole doré de la panoplie au centre.
import json, colorsys, sys
from PIL import Image
sys.path.insert(0, 'tools')
R='src/main/resources/assets/rpgmod/'
def h(s): return tuple(int(s[i:i+2],16) for i in (1,3,5))
def ramp(hexc):
    r,g,b=(int(hexc[i:i+2],16)/255 for i in (1,3,5)); hh,l,s=colorsys.rgb_to_hls(r,g,b)
    return [tuple(int(c*255) for c in colorsys.hls_to_rgb(hh,L,min(.75,s*.9+.05))) for L in (.16,.30,.46,.64)]
C=[('guerrier','Guerrier','Warrior','#C0392B','seigneur_de_guerre'),('gardien','Gardien','Guardian','#95A5A6','bastion'),
   ('voleur','Voleur','Rogue','#4A6A90','lame_nuit'),('moine','Moine','Monk','#E67E22','maitre_du_temple'),
   ('chasseur','Chasseur','Hunter','#27AE60','traqueur'),('mage','Mage','Mage','#2980B9','archimage'),
   ('lancier','Lancier','Lancer','#F1C40F','hoplite'),('faucheur','Faucheur','Reaper','#8E44AD','moissonneur'),
   ('invocateur','Invocateur','Summoner','#1ABC9C','chaman'),('mecanicien','Mécanicien','Mechanic','#7F8C8D','artificier')]
import importlib.util
spec=importlib.util.spec_from_file_location('pa','tools/panoplies_ascension.py')
src=open('tools/panoplies_ascension.py').read()
EM={}
start=src.index('EMBLEMS'); exec(src[start:src.index('\n}',start)+2], {}, EM)
EMB=EM['EMBLEMS']
# Écusson : largeur par ligne (y 1..14).
W=[12,12,12,12,12,12,12,12,10,10,8,6,4,2]
GOLD=[h('#7a5410'),h('#d8a838'),h('#ffe890')]
for cid,fr,en,col,sid in C:
    rp=ramp(col); im=Image.new('RGBA',(16,16),(0,0,0,0)); px=im.load()
    lum=sum(h(col))/765
    GOLD=[h('#7a5410'),h('#d8a838'),h('#ffe890')] if cid!='lancier' else [h('#2a1a08'),h('#5a3a10'),h('#3a2408')]
    for i,w in enumerate(W):
        y=i+1; x0=8-w//2
        for x in range(x0-1,x0+w+1): px[x,y]=(22,16,20,255)
    for x in range(8-W[0]//2-1,8+W[0]//2+1): px[x,0]=(22,16,20,255)
    for i,w in enumerate(W):
        y=i+1; x0=8-w//2
        for x in range(x0,x0+w):
            t=(x-x0)/max(1,w-1); k=3 if t<.25 and y<9 else 2 if t<.6 else 1 if t<.85 else 0
            if y>=11: k=max(0,k-1)
            px[x,y]=rp[k]+(255,)
    # bordure dorée en haut
    for x in range(3,13): px[x,1]=GOLD[2]+(255,)
    for x in range(3,13): px[x,2]=GOLD[1]+(255,) if x in (3,12) else px[x,2]
    rows=EMB[sid]
    for j,row in enumerate(rows):
        for i,ch in enumerate(row):
            if ch=='.': continue
            c={'T':GOLD[2],'t':GOLD[1],'G':(255,255,255),'g':GOLD[1]}.get(ch,GOLD[1])
            px[5+i,4+j]=c+(255,)
            if px[5+i+1,4+j+1][:3] not in (GOLD[2],(255,255,255)) and row[i+1:i+2] in ('','.'): px[5+i+1,4+j+1]=GOLD[0]+(255,)
    n='embleme_'+cid
    im.save(R+'textures/item/mat_'+n+'.png')
    json.dump({"model":{"type":"minecraft:model","model":"rpgmod:item/mat_"+n}},open(R+'items/mat_'+n+'.json','w'))
    json.dump({"parent":"minecraft:item/generated","textures":{"layer0":"rpgmod:item/mat_"+n}},open(R+'models/item/mat_'+n+'.json','w'))
for f,i in (('fr_fr.json',0),('en_us.json',1)):
    d=json.load(open(R+'lang/'+f))
    for cid,fr,en,_,_ in C: d['item.rpgmod.mat_embleme_'+cid]=('Emblème du '+fr) if i==0 else (en+' emblem')
    json.dump(d,open(R+'lang/'+f,'w'),ensure_ascii=False,indent=2)
o=Image.new('RGBA',(10*68+8,76),(40,44,52,255))
for k,c in enumerate(C): o.alpha_composite(Image.open(R+'textures/item/mat_embleme_'+c[0]+'.png').resize((64,64),Image.NEAREST),(4+k*68,6))
o.save('/tmp/emblemes.png')
