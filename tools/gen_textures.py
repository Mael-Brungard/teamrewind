#!/usr/bin/env python3
"""
Genere les textures d'ambiance de l'interface (aucune image externe) :
  noise.png     bruit de neige (tuile 128x128, repetee et decalee au hasard a chaque image)
  vignette.png  degrade radial blanc/transparent (teinte par le code : noir, rouge...)
  splats.png    8 eclaboussures de sang (atlas 4x2 de 128x128)
  scan.png      lignes de balayage de tele cathodique (tuile 4x3)

    python3 tools/gen_textures.py
"""
import os

import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets",
                   "teamrewind", "textures", "gui")
os.makedirs(OUT, exist_ok=True)


def save(arr, name):
    Image.fromarray(arr.astype(np.uint8), "RGBA").save(os.path.join(OUT, name), optimize=True)


def noise():
    rng = np.random.default_rng(7)
    g = rng.integers(0, 256, (128, 128))
    # quelques points plus lumineux, comme de la neige de magnetoscope
    g = np.where(rng.random((128, 128)) > 0.985, 255, g * 0.8)
    a = np.full((128, 128), 255)
    arr = np.stack([g, g, g, a], axis=-1)
    save(arr, "noise.png")


def vignette():
    n = 256
    y, x = np.mgrid[0:n, 0:n]
    dx = (x - n / 2 + 0.5) / (n / 2)
    dy = (y - n / 2 + 0.5) / (n / 2)
    d = np.sqrt(dx**2 + dy**2) / 1.25
    a = np.clip((d - 0.30) / 0.70, 0, 1) ** 1.7
    arr = np.stack([np.full((n, n), 255)] * 3 + [(a * 255)], axis=-1)
    save(arr, "vignette.png")


def smoothstep(x, lo, hi):
    t = np.clip((x - lo) / (hi - lo), 0, 1)
    return t * t * (3 - 2 * t)


def one_splat(seed, size=128):
    rng = np.random.default_rng(seed)
    yy, xx = np.mgrid[0:size, 0:size].astype(float)
    cx, cy = size / 2 + rng.normal(0, 4), size / 2 + rng.normal(0, 4)
    dens = np.zeros((size, size))

    def blob(px, py, r, k=1.0):
        return k * np.exp(-(((xx - px) ** 2 + (yy - py) ** 2) / (2 * r * r)))

    dens += blob(cx, cy, rng.uniform(11, 17), 1.8)
    for _ in range(rng.integers(7, 13)):
        ang = rng.uniform(0, 2 * np.pi)
        length = rng.uniform(16, 50)
        w = rng.uniform(1.6, 4.2)
        for s in np.linspace(0, 1, 36):
            px, py = cx + np.cos(ang) * length * s, cy + np.sin(ang) * length * s
            dens += blob(px, py, w * (1 - s * 0.65), 0.5)
        dens += blob(cx + np.cos(ang) * length * 1.08, cy + np.sin(ang) * length * 1.08, w * 1.25, 0.9)
    for _ in range(rng.integers(8, 16)):
        ang = rng.uniform(0, 2 * np.pi)
        dist = rng.uniform(24, 60)
        dens += blob(cx + np.cos(ang) * dist, cy + np.sin(ang) * dist, rng.uniform(1.1, 3.2), 1.2)
    # une coulee vers le bas
    for s in np.linspace(0, 1, 30):
        dens += blob(cx + rng.normal(0, 0.3), cy + 10 + s * rng.uniform(30, 52), 2.3 * (1 - s * 0.5), 0.4)
    alpha = smoothstep(dens, 0.42, 0.62)
    alpha = gaussian_filter(alpha, 0.6)
    t = np.clip((dens - 0.5) / 1.8, 0, 1)
    r = 78 + 92 * t
    g = 3 + 20 * t
    b = 8 + 18 * t
    return np.stack([r, g, b, alpha * 255], axis=-1)


def splats():
    atlas = np.zeros((256, 512, 4))
    for i in range(8):
        cx, cy = (i % 4) * 128, (i // 4) * 128
        atlas[cy : cy + 128, cx : cx + 128] = one_splat(100 + i)
    save(atlas, "splats.png")


def scan():
    arr = np.zeros((3, 4, 4))
    arr[0, :, 3] = 255  # une ligne sombre sur trois ; la teinte et l'opacite viennent du code
    save(arr, "scan.png")


if __name__ == "__main__":
    noise()
    vignette()
    splats()
    scan()
    for f in sorted(os.listdir(OUT)):
        print(f, os.path.getsize(os.path.join(OUT, f)), "octets")
