#!/usr/bin/env python3
"""
Genere l'icone 16x16 du telephone (objet teamrewind:phone) : un smartphone noir, ecran mort, fele, un peu de sang.

    python3 tools/gen_phone_item.py
"""
import os

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "teamrewind")

OUTLINE = (20, 11, 15, 255)
BODY = (43, 32, 38, 255)
EDGE = (66, 50, 58, 255)
SCREEN = (9, 6, 8, 255)
GLASS = (34, 14, 18, 255)
CRACK = (96, 84, 92, 255)
BLOOD = (140, 15, 26, 255)
BLOOD_HI = (205, 40, 52, 255)
LENS = (95, 90, 104, 255)


def main():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()

    def rect(x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                px[x, y] = c

    # corps (4..11 x 1..14) aux coins coupes
    rect(4, 1, 11, 14, OUTLINE)
    for x, y in ((4, 1), (11, 1), (4, 14), (11, 14)):
        px[x, y] = (0, 0, 0, 0)
    rect(5, 2, 10, 13, BODY)
    rect(5, 2, 5, 13, EDGE)
    # ecran eteint
    rect(6, 3, 9, 11, SCREEN)
    px[6, 3] = GLASS
    px[7, 3] = GLASS
    px[6, 4] = GLASS
    # fissure
    for x, y in ((9, 3), (8, 4), (8, 5), (7, 6), (7, 7), (8, 8)):
        px[x, y] = CRACK
    # camera et haut-parleur
    px[9, 2] = LENS
    px[7, 2] = EDGE
    px[8, 2] = EDGE
    # bouton
    px[7, 12] = EDGE
    px[8, 12] = EDGE
    # sang : une coulee depuis le bas de l'ecran et une tache sur le bord
    for y in range(9, 14):
        px[9, y] = BLOOD
    px[9, 14] = BLOOD
    px[9, 13] = BLOOD_HI
    px[10, 12] = BLOOD
    px[6, 10] = BLOOD
    px[6, 11] = BLOOD

    os.makedirs(os.path.join(ROOT, "textures", "item"), exist_ok=True)
    img.save(os.path.join(ROOT, "textures", "item", "phone.png"))

    os.makedirs(os.path.join(ROOT, "models", "item"), exist_ok=True)
    with open(os.path.join(ROOT, "models", "item", "phone.json"), "w", encoding="utf-8") as f:
        f.write('{\n  "parent": "item/generated",\n  "textures": {\n    "layer0": "teamrewind:item/phone"\n  }\n}\n')
    print("icone et modele ecrits")


if __name__ == "__main__":
    main()
