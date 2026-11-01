#!/usr/bin/env python3
"""Portrait pixel-art du Directeur (docteur fou), 24x30, 3 bouches.

    python3 tools/gen_director_art.py            # apercus PNG dans tools/_preview/ + src/.../client/DirectorArt.java

Le dessin est decrit dans build() / mouth_frames() avec une palette de lettres (PAL). Le script regenere
la classe Java DirectorArt (images + palette) : on ne retouche jamais celle-ci a la main.
"""
import math, sys, json, os
from PIL import Image

W,H=24,30
PAL={
 'K':(11,8,12),'H':(214,210,222),'h':(140,134,156),'S':(178,192,160),'s':(120,134,106),
 'W':(237,228,208),'Y':(226,208,130),'R':(179,18,27),'r':(92,10,17),'E':(255,58,58),
 'G':(190,152,70),'g':(120,92,40),'L':(150,216,200),'l':(86,150,140),'M':(206,214,224),'m':(130,140,156),
 'C':(206,202,189),'c':(138,134,126),'N':(34,28,40),'P':(30,60,48),'Z':(70,60,84),
}
def canvas(): return [['.']*W for _ in range(H)]
def px(c,x,y,ch):
    x=int(x);y=int(y)
    if 0<=x<W and 0<=y<H: c[y][x]=ch
def ell(c,cx,cy,rx,ry,ch,only=None):
    for y in range(H):
        for x in range(W):
            if ((x+0.5-cx)/rx)**2+((y+0.5-cy)/ry)**2<=1.0:
                if only is None or c[y][x] in only: c[y][x]=ch
def rect(c,x0,y0,x1,y1,ch):
    for y in range(y0,y1+1):
        for x in range(x0,x1+1): px(c,x,y,ch)
def line(c,x0,y0,x1,y1,ch):
    n=max(abs(x1-x0),abs(y1-y0),1)
    for i in range(n+1):
        px(c,round(x0+(x1-x0)*i/n),round(y0+(y1-y0)*i/n),ch)

HALF={3:4.0,4:5.8,5:6.8,6:7.4,7:7.6,8:7.7,9:7.7,10:7.7,11:7.7,12:7.7,13:7.6,14:7.5,15:7.3,16:7.1,17:6.8,18:6.3,19:5.6,20:4.8,21:3.8,22:2.6}

def build():
    import random
    global H
    c=canvas()
    cx=11.5
    # --- hair wings (derriere la tete)
    rnd=random.Random(11)
    for (x0,x1,y0,y1) in [(0,6,5,15),(17,23,4,14)]:
        for y in range(y0,y1+1):
            for x in range(x0,x1+1):
                edge=min(abs(x-x0),abs(x-x1))
                core=(y>y0+1 and y<y1-1)
                if edge>=2 and core: c[y][x]='H'
                elif rnd.random()<0.55 and (edge>=1 or core): c[y][x]='H'
    for (x,y0,l) in [(1,2,3),(3,1,4),(5,2,3),(7,1,2),(16,1,2),(18,0,4),(20,1,3),(22,3,2),(0,15,2),(3,16,2),(21,14,2),(19,15,2),(22,6,1),(0,6,1)]:
        for k in range(l): px(c,x,y0+k,'H')
    for y in range(H):
        for x in range(W):
            if c[y][x]=='H' and (x*3+y*5)%4==0: c[y][x]='h'
    # --- cou et blouse
    rect(c,10,22,13,25,'s')
    for y in range(25,H):
        half=5+(y-25)*1.9
        for x in range(W):
            if abs(x+0.5-cx)<=half: c[y][x]='C'
    for y in range(25,H):
        for x in range(W):
            if c[y][x]=='C' and x+0.5>cx+2.5+(y-25)*0.7: c[y][x]='c'
    for y in range(25,28):
        for dx in range(-(2-(y-25)//2),(2-(y-25)//2)+1): px(c,cx-0.5+dx,y,'N')
    rect(c,9,24,10,25,'P'); rect(c,13,24,14,25,'P'); rect(c,11,24,12,25,'N')
    # --- tete (forme par rangees)
    for y,hw in HALF.items():
        for x in range(W):
            if abs(x+0.5-cx)<=hw: c[y][x]='S' if x+0.5<=cx+3.9 else 's'
    # oreilles
    ell(c,3.6,13.0,1.5,2.1,'S'); ell(c,19.4,13.0,1.5,2.1,'s')
    # meches sur le dome
    for (x,y) in [(7,2),(9,1),(12,2),(14,1),(16,2),(6,3),(17,3),(8,3),(15,3)]: px(c,x,y,'h')
    px(c,6,4,'H'); px(c,17,4,'H')
    # --- miroir frontal
    for x in range(5,19): px(c,x,5,'m' if x%2 else 'N'); px(c,x,6,'N')
    ell(c,cx,4.2,3.4,3.0,'m'); ell(c,cx,4.0,3.0,2.6,'M'); ell(c,cx,4.0,1.0,0.9,'K')
    px(c,9,3,'W'); px(c,10,2,'W')
    # --- sourcils mechants
    line(c,5,8,10,10,'K'); line(c,18,7,13,10,'K')
    # --- lunettes
    ell(c,7.8,13.2,3.2,3.1,'G'); ell(c,7.8,13.2,2.4,2.3,'L')
    ell(c,15.6,13.2,3.9,3.7,'G'); ell(c,15.6,13.2,3.1,2.9,'L')
    rect(c,11,12,12,12,'G')
    for (x,y) in [(6,14),(7,15),(9,14)]: px(c,x,y,'l')
    for (x0,y0,x1,y1) in [(14,10,17,15),(15,13,18,12),(16,14,15,16)]:
        n=max(abs(x1-x0),abs(y1-y0),1)
        for i in range(n+1):
            x=round(x0+(x1-x0)*i/n); y=round(y0+(y1-y0)*i/n)
            if 0<=x<W and 0<=y<H and c[y][x] in 'LlW': c[y][x]='K'
    px(c,14,11,'W'); px(c,6,12,'W')
    ell(c,7.8,13.2,1.8,1.5,'W'); ell(c,15.4,13.4,2.3,2.2,'W')
    line(c,4,13,5,13,'G'); line(c,19,13,18,13,'G')
    # --- nez
    for (x,y) in [(11,15),(11,16),(12,16),(11,17),(12,17)]: px(c,x,y,'s')
    px(c,10,17,'K'); px(c,13,17,'K')
    # joues creusees
    for (x,y) in [(6,16),(6,17),(17,16),(17,17),(7,18),(16,18)]: px(c,x,y,'s')
    # cicatrice recousue
    line(c,18,14,17,19,'r')
    for y in (15,16,17,18): px(c,16,y,'K'); px(c,19,y,'K')
    # sang
    for (x,y) in [(5,15),(4,16),(8,21),(13,24),(15,25),(7,26),(12,28),(17,27),(10,25),(20,16)]: px(c,x,y,'R')
    for (x,y) in [(5,16),(8,22),(13,25),(15,26)]: px(c,x,y,'r')
    line(c,16,26,18,29,'R')
    return c

def mouth_frames():
    def frame(k):
        c=canvas()
        if k==0:   # grand sourire fige, dents visibles
            line(c,6,18,8,20,'K'); line(c,8,20,15,20,'K'); line(c,15,20,17,18,'K')
            for x in range(8,16): px(c,x,19,'W' if x%2 else 'Y')
            line(c,6,18,17,18,'K')
            for x in range(9,15): px(c,x,18,'r')
            px(c,5,17,'K'); px(c,18,17,'K')
        elif k==1: # mi-ouverte
            line(c,6,18,8,21,'K'); line(c,8,21,15,21,'K'); line(c,15,21,17,18,'K')
            rect(c,7,19,16,20,'r')
            for x in range(8,16): px(c,x,19,'W' if x%2 else 'Y')
            for x in range(9,15): px(c,x,20,'R')
            line(c,6,18,17,18,'K')
        else:      # grande ouverte
            line(c,6,17,7,22,'K'); line(c,7,22,16,22,'K'); line(c,16,22,17,17,'K')
            rect(c,7,19,16,21,'r'); rect(c,9,20,14,21,'R')
            for x in range(8,16): px(c,x,18,'W' if x%2 else 'Y')
            for x in range(9,15,2): px(c,x,22,'Y')
            line(c,6,17,17,17,'K')
        return c
    return [frame(i) for i in range(3)]

def rows(c): return [''.join(r) for r in c]

def java_class(base, mouths):
    def arr(rows):
        return ",\n".join('            "%s"' % r for r in rows)
    sw=[]
    for ch,(r,g,b) in sorted(PAL.items()):
        sw.append("            case '%s' -> 0xFF%02X%02X%02X;" % (ch,r,g,b))
    mouth_txt=",\n".join("        {\n%s\n        }" % arr(m) for m in mouths)
    return """package fr.teamrewind.client;

/**
 * Portrait pixel-art du Directeur de la Peur (24 x 30). GENERE par tools/gen_director_art.py : ne pas modifier a la main.
 * Chaque lettre est une couleur (voir {@link #color}), '.' = transparent.
 */
final class DirectorArt {
    private DirectorArt() {}

    static final int W = %d;
    static final int H = %d;

    /** Le visage, sans bouche ni pupilles. */
    static final String[] BASE = {
%s
    };

    /** Trois bouches : 0 = sourire fige, 1 = mi-ouverte, 2 = grande ouverte. Se dessinent par-dessus BASE. */
    static final String[][] MOUTH = {
%s
    };

    /** Couleur ARGB d'une lettre, 0 pour une lettre inconnue / transparente. */
    static int color(char c) {
        return switch (c) {
%s
            default -> 0;
        };
    }
}
""" % (W,H,arr(base),mouth_txt,"\n".join(sw))

if __name__=='__main__':
    base=build()
    mf=mouth_frames()
    scale=14
    for i,m in enumerate(mf):
        im=Image.new('RGB',(W*scale+40,H*scale+40),(18,12,20))
        comp=[row[:] for row in base]
        for y in range(H):
            for x in range(W):
                if m[y][x]!='.': comp[y][x]=m[y][x]
        # pupils
        for (x,y,ch) in [(7,13,'E'),(8,13,'E'),(15,13,'E'),(16,13,'E'),(15,14,'E'),(16,14,'E')]:
            comp[y][x]=ch
        comp[13][16]='K'
        for y in range(H):
            for x in range(W):
                ch=comp[y][x]
                if ch!='.':
                    for dy in range(scale):
                        for dx in range(scale):
                            im.putpixel((20+x*scale+dx,20+y*scale+dy),PAL[ch])
        os.makedirs(os.path.join(os.path.dirname(os.path.abspath(__file__)),'_preview'),exist_ok=True); im.save(os.path.join(os.path.dirname(os.path.abspath(__file__)),'_preview',f'preview_{i}.png'))
    import os
    os.makedirs('tools/_preview',exist_ok=True) if os.path.isdir('tools') else None
    here=os.path.dirname(os.path.abspath(__file__))
    root=os.path.dirname(here)
    out=os.path.join(root,'src/main/java/fr/teamrewind/client/DirectorArt.java')
    open(out,'w').write(java_class(rows(base),[rows(m) for m in mf]))
    json.dump({'base':rows(base),'mouth':[rows(m) for m in mf]},open(os.path.join(here,'_preview','portrait.json'),'w'))
    print('ok',out)
