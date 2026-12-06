# Génère les textures, modèles et noms des matériaux d'armes au-delà de l'abyssal (niveaux 112 à 193).
import colorsys, json, os, sys
from PIL import Image
ROOT='src/main/resources/assets/rpgmod'
TEX=ROOT+'/textures/item/'
KINDS=['epee','katana','hache_de_guerre','masse','dagues','gantelets','baton_de_combat','baton_de_mage','grimoire','lance','hallebarde','faux','orbe','totem_invocateur','pistolet','cle_marteau']
# palettes du sombre au clair, et teinte du manche
TIERS={
 'primordial': (['#0c2620','#18513d','#2f9468','#86dbb0','#e6fff2'], None, None),
 'stellaire':  (['#0d1030','#1f2a6e','#3b55c4','#8fa8ff','#e9eeff'], '#ffffff', None),
 'temporel':   (['#2a1e10','#6b4b1c','#b08a3a','#e7c56a','#fff0b8'], '#f0d080', None),
 'eclipse':    (['#08060c','#1d1424','#3a2140','#c4561e','#ffb04a'], '#ff7a2a', None),
 'divin':      (['#4a3a1a','#b8913a','#f4e2a0','#fffbe8','#ffffff'], '#ffe9a0', '#d9b44a'),
}
def hx(c): return tuple(int(c[i:i+2],16) for i in (1,3,5))
def ramp(pal,l):
    t=max(0,min(0.999,l))*(len(pal)-1); i=int(t); f=t-i
    a,b=hx(pal[i]),hx(pal[min(i+1,len(pal)-1)])
    return tuple(round(a[k]+(b[k]-a[k])*f) for k in range(3))
def gen(kind,name,pal,spark,handle):
    src=Image.open(TEX+kind+'.png').convert('RGBA'); out=src.copy(); W,H=src.size
    px=src.load(); o=out.load()
    for y in range(H):
        for x in range(W):
            r,g,b,a=px[x,y]
            if a==0: continue
            h,l,s=colorsys.rgb_to_hls(r/255,g/255,b/255)
            metal = s<0.28 or (r>150 and g>150 and b>150)
            if metal:
                o[x,y]=ramp(pal,l*1.1)+(a,)
            elif handle:
                hr,hg,hb=hx(handle); o[x,y]=(round(hr*l*1.6),round(hg*l*1.6),round(hb*l*1.6),a)
    if spark:
        sr=hx(spark); n=0
        for y in range(H):
            for x in range(W):
                if o[x,y][3] and (x*7+y*13)%11==0 and colorsys.rgb_to_hls(*[c/255 for c in o[x,y][:3]])[1]>0.35:
                    o[x,y]=sr+(255,); n+=1
    return out
mode=sys.argv[1]
if mode=='preview':
    sheet=Image.new('RGBA',(16*6*6,16*len(KINDS)*6),(40,44,52,255))
    for j,k in enumerate(KINDS):
        row=[Image.open(TEX+k+'_abyssal.png').convert('RGBA')]+[gen(k,t,*TIERS[t]) for t in TIERS]
        for i,im in enumerate(row): sheet.paste(im.resize((96,96),Image.NEAREST),(i*96,j*96),im.resize((96,96),Image.NEAREST))
    sheet.save('/tmp/tiers/sheet.png')
else:
    lang_fr=json.load(open(ROOT+'/lang/fr_fr.json')); lang_en=json.load(open(ROOT+'/lang/en_us.json'))
    fr_suffix={'primordial':' primordial','stellaire':' stellaire','temporel':' temporel','eclipse':" d'éclipse",'divin':' divin'}
    en_prefix={'primordial':'Primordial ','stellaire':'Stellar ','temporel':'Temporal ','eclipse':'Eclipse ','divin':'Divine '}
    for k in KINDS:
        base_model=json.load(open(ROOT+'/models/item/'+k+'_abyssal.json'))
        base_items=json.load(open(ROOT+'/items/'+k+'_abyssal.json'))
        for t in TIERS:
            n=k+'_'+t
            gen(k,t,*TIERS[t]).save(TEX+n+'.png')
            m=json.loads(json.dumps(base_model).replace(k+'_abyssal',n)); json.dump(m,open(ROOT+'/models/item/'+n+'.json','w'),indent=2)
            it=json.loads(json.dumps(base_items).replace(k+'_abyssal',n)); json.dump(it,open(ROOT+'/items/'+n+'.json','w'),indent=2)
            fr=lang_fr.get('item.rpgmod.'+k,k); lang_fr['item.rpgmod.'+n]=fr+fr_suffix[t]
            en=lang_en.get('item.rpgmod.'+k,k); lang_en['item.rpgmod.'+n]=en_prefix[t]+en
    json.dump(lang_fr,open(ROOT+'/lang/fr_fr.json','w'),ensure_ascii=False,indent=2)
    json.dump(lang_en,open(ROOT+'/lang/en_us.json','w'),ensure_ascii=False,indent=2)
    print('ok')
