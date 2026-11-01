#!/usr/bin/env python3
"""Icone du serveur (liste multijoueur de Minecraft) : 64x64 pixels exactement.

    python3 tools/gen_server_icon.py                 # ecrit server-config/server-icon.png
    python3 tools/gen_server_icon.py mon-icone.png   # ecrit ailleurs

Le dessin reutilise le portrait pixel-art du Directeur (tools/gen_director_art.py) double de taille, sur un fond
noir/rouge sang tramé, avec un cadre et des gouttes. Minecraft exige un PNG de 64x64 : le script verifie la taille.
Pour une autre image : faites-la en 64x64 (pas 63, pas 128) et appelez-la server-icon.png.
"""
import os
import sys

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import gen_director_art as art  # noqa: E402  (le script ne fait rien a l'import)

SIZE = 64
BG = [(11, 8, 12), (40, 7, 13), (70, 9, 16), (92, 10, 17)]  # du bord vers le centre
BLOOD, BLOOD_HI, BLOOD_DK = (179, 18, 27), (226, 56, 66), (92, 10, 17)
BONE = (233, 224, 204)

BAYER = [[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]


def background(img):
    cx, cy = SIZE / 2 - 0.5, SIZE / 2 - 0.5
    for y in range(SIZE):
        for x in range(SIZE):
            d = (((x - cx) / (SIZE / 2)) ** 2 + ((y - cy) / (SIZE / 2)) ** 2) ** 0.5  # 0 centre, ~1 bord
            v = max(0.0, 1.0 - d) * (len(BG) - 1)  # 0..3
            lo = int(v)
            frac = v - lo
            hi = min(lo + 1, len(BG) - 1)
            pick = hi if frac * 16 > BAYER[y % 4][x % 4] else lo
            img.putpixel((x, y), BG[pick])


def portrait():
    base = art.build()
    mouth = art.mouth_frames()[0]  # grand sourire fige
    comp = [row[:] for row in base]
    for y in range(art.H):
        for x in range(art.W):
            if mouth[y][x] != '.':
                comp[y][x] = mouth[y][x]
    for (x, y, ch) in [(7, 13, 'E'), (8, 13, 'E'), (15, 13, 'E'), (16, 13, 'E'), (15, 14, 'E'), (16, 14, 'E')]:
        comp[y][x] = ch
    comp[13][16] = 'K'
    return comp


def draw_portrait(img, comp, ox, oy):
    for y in range(art.H):
        for x in range(art.W):
            ch = comp[y][x]
            if ch == '.':
                continue
            for dy in range(2):
                for dx in range(2):
                    img.putpixel((ox + x * 2 + dx, oy + y * 2 + dy), art.PAL[ch])


def frame(img):
    # cadre rouge sombre de 2 px, coins coupes
    for i in range(SIZE):
        for t in range(2):
            for (x, y) in [(i, t), (i, SIZE - 1 - t), (t, i), (SIZE - 1 - t, i)]:
                img.putpixel((x, y), BLOOD_DK)
    for (x, y) in [(0, 0), (1, 0), (0, 1), (SIZE - 1, 0), (SIZE - 2, 0), (SIZE - 1, 1),
                   (0, SIZE - 1), (1, SIZE - 1), (0, SIZE - 2), (SIZE - 1, SIZE - 1), (SIZE - 2, SIZE - 1), (SIZE - 1, SIZE - 2)]:
        img.putpixel((x, y), BG[0])


def drips(img):
    # gouttes de sang qui coulent du cadre du haut
    for x, length in [(7, 9), (8, 9), (18, 5), (45, 7), (46, 7), (55, 12), (56, 12), (56, 13)]:
        for y in range(2, 2 + length):
            img.putpixel((x, y), BLOOD)
        img.putpixel((x, 2 + length - 1), BLOOD_HI if x % 2 else BLOOD)
        img.putpixel((x, 2), BLOOD_DK if x == 8 else BLOOD)


def rewind(img, x0, y0):
    # deux triangles pointant a gauche (7 de haut, 4 de large) : le symbole du rembobinage, en os
    for k in range(2):
        ox = x0 + k * 4
        for r in range(7):
            for dx in range(abs(r - 3), 4):
                img.putpixel((ox + dx, y0 + r), BONE)


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(HERE), 'server-config', 'server-icon.png')
    os.makedirs(os.path.dirname(os.path.abspath(out)), exist_ok=True)
    img = Image.new('RGB', (SIZE, SIZE))
    background(img)
    draw_portrait(img, portrait(), (SIZE - art.W * 2) // 2, 4)
    drips(img)
    frame(img)
    rewind(img, 4, 52)
    assert img.size == (SIZE, SIZE)
    img.save(out, optimize=True)
    print('ok', out, img.size)


if __name__ == '__main__':
    main()
