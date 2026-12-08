# Nouvelles armes : dessins 16×16 (métal gris, manche brun, accent) et leurs 11 paliers recolorés d'après l'épée.
import colorsys, json
from PIL import Image
R='src/main/resources/assets/rpgmod/'
T=R+'textures/item/'
C={'o':(26,22,26),'1':(232,232,238),'2':(184,186,196),'3':(132,134,146),'4':(88,90,102),
   'h':(110,70,40),'H':(70,44,26),'g':(200,160,40),'G':(250,214,90),'b':(70,160,230),'B':(170,220,255)}
D={
'claymore':["...........o1o..","..........o121o.",".........o1232o.",
            "........o1232o..",".......o1232o...","......o1232o....",".....o1232o.....","....o1232o......",
            ".gg.o232o.......",".gGgo2o.........","..gGgo..........","..ohGg..........",".ohH.gg.........","ohH.............","oo..............","................"],
'rapiere':["..............o.",".............o1o","............o1o.","...........o1o..","..........o2o...",
           ".........o2o....","........o3o.....",".......o3o......","...ggGg3o.......","..g..Gg.........",
           "..g.gGg.........","..gGg.g.........","..ohg...........",".ohH............","ohH.............","oo.............."],
'sceptre':["...........oBo..","..........oBbBo.","..........obBbo.","........o2oboo..","........o12o....",
           ".......o232o....","......ohg2o.....",".....ohHo.......","....ohHo........","...ohHo.........",
           "..ohHo..........",".ohHo...........","ohHo............","oGo.............","oo..............","................"],
'marteau':["........oooo....",".......o1122o...","......o112233o..",".....o1122334o..","......o12234o...",
           ".......o2344o...","......ohoo4o....",".....ohHo.......","....ohHo........","...ohHo.........",
           "..ohHo..........",".ohHo...........","ohHo............","oGo.............","oo..............","................"],
}
def draw(rows):
    im=Image.new('RGBA',(16,16),(0,0,0,0)); px=im.load()
    for y,row in enumerate(rows):
        for x,ch in enumerate(row[:16]):
            if ch!='.': px[x,y]=C[ch]+(255,)
    return im
# table luminance -> couleur pour chaque palier, apprise sur l'épée (pixels gris de la base)
def lum(c): return colorsys.rgb_to_hls(c[0]/255,c[1]/255,c[2]/255)
base=Image.open(T+'epee.png').convert('RGBA').load()
TIERS=['mithril','obsidienne','draconique','runique','celeste','abyssal','primordial','stellaire','temporel','eclipse','divin']
LUT={}
for t in TIERS:
    tp=Image.open(T+'epee_'+t+'.png').convert('RGBA').load()
    pairs=[]
    for y in range(16):
        for x in range(16):
            a=base[x,y]; b=tp[x,y]
            if a[3] and b[3]:
                h,l,s=lum(a)
                if s<0.28: pairs.append((l,b[:3]))
    pairs.sort()
    LUT[t]=pairs
def mapc(t,c):
    h,l,s=lum(c)
    pairs=LUT[t]
    best=min(pairs,key=lambda p:abs(p[0]-l))
    return best[1]
names={'claymore':('Claymore','Claymore'),'rapiere':('Rapière','Rapier'),'sceptre':('Sceptre','Scepter'),'marteau':('Marteau de guerre','War hammer')}
sheet=Image.new('RGBA',(12*36+4,4*36+4),(40,44,52,255))
for j,(k,rows) in enumerate(D.items()):
    im=draw(rows); im.save(T+k+'.png')
    sheet.alpha_composite(im.resize((32,32),Image.NEAREST),(2,2+j*36))
    for i,t in enumerate(TIERS):
        o=im.copy(); px=o.load()
        for y in range(16):
            for x in range(16):
                c=px[x,y]
                if c[3] and lum(c)[2]<0.12 and c[:3]!=C['o']: px[x,y]=mapc(t,c)+(255,)
        o.save(T+k+'_'+t+'.png')
        sheet.alpha_composite(o.resize((32,32),Image.NEAREST),(2+(i+1)*36,2+j*36))
sheet.save('/tmp/armes.png')
