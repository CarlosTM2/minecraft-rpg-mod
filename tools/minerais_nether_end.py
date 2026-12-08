# Génère les textures des minerais du Nether et de l'End (blocs et matériaux bruts), sans bruit aléatoire.
import colorsys, json
from PIL import Image
R='src/main/resources/assets/rpgmod/'
T=R+'textures/'
def base_from(path, ore_test):
    im=Image.open(path).convert('RGBA'); px=im.load(); W,H=im.size
    out=im.copy(); o=out.load()
    for y in range(H):
        for x in range(W):
            if ore_test(px[x,y]):
                # remplace par le voisin non-minerai le plus proche (ligne)
                for d in (1,-1,2,-2,3,-3):
                    q=px[(x+d)%W,y]
                    if not ore_test(q): o[x,y]=q; break
    return out
def sat(c):
    h,l,s=colorsys.rgb_to_hls(c[0]/255,c[1]/255,c[2]/255); return s,l,h
nether=base_from(T+'block/minerai_d_infernite.png', lambda c: sat(c)[0]>0.6 and sat(c)[1]>0.35)
end=base_from(T+'block/minerai_d_astralite.png', lambda c: sat(c)[0]>0.3 and abs(c[0]-c[1])>25)
def tint(im, f):
    out=im.copy(); o=out.load()
    for y in range(16):
        for x in range(16):
            r,g,b,a=o[x,y]; o[x,y]=f(r,g,b)+(a,)
    return out
basalt=tint(nether, lambda r,g,b:(int((r+g+b)/3*0.55+8),)*1+(int((r+g+b)/3*0.55+8),int((r+g+b)/3*0.6+12)))
soul=tint(nether, lambda r,g,b:(int(r*0.45+20),int(g*0.4+16),int(b*0.35+12)))
endv=tint(end, lambda r,g,b:(int(r*0.62),int(g*0.58),int(b*0.75+10)))
# amas de minerai : positions fixes et formes dessinées (centre, forme)
SPOTS=[(3,3),(10,2),(6,8),(12,10),(2,12),(9,13)]
SHAPES=[[(0,0),(1,0),(0,1)],[(0,0),(1,0),(1,1),(2,1)],[(0,0),(0,1),(1,1)],[(1,0),(0,1),(1,1),(2,1),(1,2)]]
def ore(base, cols, n_spots, name, glow=False):
    im=base.copy(); o=im.load()
    dark,mid,light,hi=cols
    for k,(sx,sy) in enumerate(SPOTS[:n_spots]):
        sh=SHAPES[k%len(SHAPES)]
        for i,(dx,dy) in enumerate(sh):
            x,y=(sx+dx)%16,(sy+dy)%16
            o[x,y]=(mid if i%2 else light)+(255,)
        # ombre en bas à droite, reflet en haut à gauche
        x,y=(sx+sh[-1][0]+1)%16,(sy+sh[-1][1])%16; o[x,y]=dark+(255,)
        o[sx%16,sy%16]=hi+(255,)
    im.save(T+'block/'+name+'.png')
def h(s): return tuple(int(s[i:i+2],16) for i in (1,3,5))
ore(basalt,[h('#6a2a08'),h('#d86a1a'),h('#ffb040'),h('#fff0b0')],5,'minerai_de_pyrolithe')
ore(soul,[h('#4a0612'),h('#a01830'),h('#e8405a'),h('#ffc0c8')],6,'minerai_de_sanguinite')
ore(endv,[h('#0a0418'),h('#2a1460'),h('#5a3ad0'),h('#c0b0ff')],5,'minerai_de_neantite')
ore(end,[h('#0a4a4a'),h('#20c0c0'),h('#80fff0'),h('#ffffff')],4,'minerai_d_etherium')
# matériaux bruts : recolore l'infernite brute
src=Image.open(T+'item/mat_infernite_brute.png').convert('RGBA')
def recolor(name, pal):
    out=src.copy(); o=out.load()
    for y in range(out.height):
        for x in range(out.width):
            r,g,b,a=o[x,y]
            if a==0: continue
            l=colorsys.rgb_to_hls(r/255,g/255,b/255)[1]
            t=min(0.999,l*1.15)*(len(pal)-1); i=int(t); f=t-i
            A,B=h(pal[i]),h(pal[min(i+1,len(pal)-1)])
            o[x,y]=tuple(round(A[k]+(B[k]-A[k])*f) for k in range(3))+(a,)
    out.save(T+'item/mat_'+name+'.png')
recolor('pyrolithe_brute',['#2a1006','#7a3008','#d86a1a','#ffb040','#fff0b0'])
recolor('sanguinite',['#200408','#6a0e1c','#b8203a','#f05a70','#ffd0d8'])
recolor('neantite_brute',['#06020e','#1e0e44','#4a2ab0','#9a86ff','#e8e0ff'])
recolor('etherium',['#032a2a','#0e7070','#30d0c8','#a0fff4','#ffffff'])
for n in ['minerai_de_pyrolithe','minerai_de_sanguinite','minerai_de_neantite','minerai_d_etherium']:
    json.dump({"variants":{"":{"model":"rpgmod:block/"+n}}},open(R+'blockstates/'+n+'.json','w'),indent=2)
    json.dump({"parent":"minecraft:block/cube_all","textures":{"all":"rpgmod:block/"+n}},open(R+'models/block/'+n+'.json','w'),indent=2)
    json.dump({"model":{"type":"minecraft:model","model":"rpgmod:block/"+n}},open(R+'items/'+n+'.json','w'),indent=2)
for n in ['pyrolithe_brute','sanguinite','neantite_brute','etherium']:
    json.dump({"model":{"type":"minecraft:model","model":"rpgmod:item/mat_"+n}},open(R+'items/mat_'+n+'.json','w'))
    json.dump({"parent":"minecraft:item/generated","textures":{"layer0":"rpgmod:item/mat_"+n}},open(R+'models/item/mat_'+n+'.json','w'))
L={'fr_fr.json':{"block.rpgmod.minerai_de_pyrolithe":"Minerai de pyrolithe","block.rpgmod.minerai_de_sanguinite":"Minerai de sanguinite",
  "block.rpgmod.minerai_de_neantite":"Minerai de néantite","block.rpgmod.minerai_d_etherium":"Minerai d'éthérium",
  "item.rpgmod.mat_pyrolithe_brute":"Pyrolithe brute","item.rpgmod.mat_sanguinite":"Sanguinite","item.rpgmod.mat_neantite_brute":"Néantite brute","item.rpgmod.mat_etherium":"Éthérium"},
 'en_us.json':{"block.rpgmod.minerai_de_pyrolithe":"Pyrolith ore","block.rpgmod.minerai_de_sanguinite":"Sanguinite ore",
  "block.rpgmod.minerai_de_neantite":"Voidite ore","block.rpgmod.minerai_d_etherium":"Etherium ore",
  "item.rpgmod.mat_pyrolithe_brute":"Raw pyrolith","item.rpgmod.mat_sanguinite":"Sanguinite","item.rpgmod.mat_neantite_brute":"Raw voidite","item.rpgmod.mat_etherium":"Etherium"}}
for f,v in L.items():
    d=json.load(open(R+'lang/'+f)); d.update(v); json.dump(d,open(R+'lang/'+f,'w'),ensure_ascii=False,indent=2)
# aperçu
o=Image.new('RGBA',(4*84+8,184),(40,44,52,255))
for k,n in enumerate(['minerai_de_pyrolithe','minerai_de_sanguinite','minerai_de_neantite','minerai_d_etherium']):
    o.alpha_composite(Image.open(T+'block/'+n+'.png').resize((80,80),Image.NEAREST),(4+k*84,4))
for k,n in enumerate(['pyrolithe_brute','sanguinite','neantite_brute','etherium']):
    o.alpha_composite(Image.open(T+'item/mat_'+n+'.png').resize((80,80),Image.NEAREST),(4+k*84,96))
o.save('/tmp/minerais.png')
