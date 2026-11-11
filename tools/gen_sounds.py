#!/usr/bin/env python3
"""
Genere TOUS les sons du mod (aucun fichier audio externe) : synthese additive/FM/bruit filtre avec numpy + scipy,
puis encodage OGG Vorbis avec ffmpeg. Ecrit aussi assets/teamrewind/sounds.json.

    python3 tools/gen_sounds.py                  # tous les sons
    python3 tools/gen_sounds.py --only back,quest  # seulement ceux-la

Les sons sont deterministes (graine fixe). Pour changer un son, modifie sa fonction ci-dessous et relance.
"""
import json
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np
import scipy.signal as sg

SR = 44100
RNG = np.random.default_rng(1337)
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "teamrewind")
SOUNDS_DIR = os.path.join(ROOT, "sounds")


# ----------------------------------------------------------------------------- outils


def n_of(d):
    return int(SR * d)


def tt(d):
    return np.arange(n_of(d)) / SR


def noise(d):
    return RNG.standard_normal(n_of(d))


def lp(x, fc, order=4):
    return sg.sosfilt(sg.butter(order, min(fc, SR / 2 - 100), "low", fs=SR, output="sos"), x)


def hp(x, fc, order=4):
    return sg.sosfilt(sg.butter(order, fc, "high", fs=SR, output="sos"), x)


def bp(x, lo, hi, order=3):
    return sg.sosfilt(sg.butter(order, [lo, min(hi, SR / 2 - 100)], "band", fs=SR, output="sos"), x)


def exp_env(d, tau, attack=0.002):
    n = n_of(d)
    t = np.arange(n) / SR
    e = np.exp(-t / tau)
    a = np.minimum(1.0, t / max(attack, 1e-4))
    return e * a


def swell(d, peak_at=0.5, power=2.0):
    """Montee puis chute (0..1), peak_at en fraction de la duree."""
    n = n_of(d)
    x = np.linspace(0, 1, n)
    up = (x / peak_at) ** power
    down = ((1 - x) / (1 - peak_at)) ** power
    return np.where(x < peak_at, up, down)


def sine(f, d, phase=0.0):
    return np.sin(2 * np.pi * f * tt(d) + phase)


def glide(f0, f1, d, curve="exp"):
    """Sinus dont la frequence glisse de f0 a f1."""
    n = n_of(d)
    x = np.linspace(0, 1, n)
    if curve == "exp":
        f = f0 * (f1 / f0) ** x
    else:
        f = f0 + (f1 - f0) * x
    return np.sin(2 * np.pi * np.cumsum(f) / SR)


def saw(f, d):
    return sg.sawtooth(2 * np.pi * f * tt(d))


def square(f, d):
    return sg.square(2 * np.pi * f * tt(d))


def pad(x, d):
    n = n_of(d)
    out = np.zeros(n)
    out[: min(n, len(x))] = x[:n]
    return out


def add(*xs):
    """Somme de signaux de longueurs differentes (le plus court est complete par du silence)."""
    n = max(len(x) for x in xs)
    out = np.zeros(n)
    for x in xs:
        out[: len(x)] += x
    return out


def place(buf, x, at):
    i = n_of(at)
    if i >= len(buf):
        return
    m = min(len(x), len(buf) - i)
    buf[i : i + m] += x[:m]


def reverb(x, rt60=1.4, wet=0.3, predelay=0.015, tone=5000):
    n = n_of(rt60 * 1.2)
    t = np.arange(n) / SR
    ir = RNG.standard_normal(n) * np.exp(-6.9 * t / rt60)
    ir = lp(ir, tone, 2)
    ir[: n_of(predelay)] = 0.0
    ir /= np.sqrt(np.sum(ir**2)) + 1e-9
    y = sg.fftconvolve(x, ir)[: len(x) + n_of(rt60)]
    out = np.zeros(len(y))
    out[: len(x)] += x * (1 - wet)
    out += y * wet * 2.5
    return out


def distort(x, drive=3.0):
    return np.tanh(x * drive) / np.tanh(drive)


def bitcrush(x, bits=6, hold=4):
    q = 2 ** (bits - 1)
    y = np.round(x * q) / q
    if hold > 1:
        y = np.repeat(y[::hold], hold)[: len(x)]
    return y


def fade(x, a=0.004, r=0.02):
    x = x.copy()
    na, nr = min(n_of(a), len(x) // 2), min(n_of(r), len(x) // 2)
    if na > 0:
        x[:na] *= np.linspace(0, 1, na)
    if nr > 0:
        x[-nr:] *= np.linspace(1, 0, nr)
    return x


def trim_silence(x, thresh=0.002, tail=0.03):
    idx = np.where(np.abs(x) > thresh)[0]
    if len(idx) == 0:
        return x
    return x[: min(len(x), idx[-1] + n_of(tail))]


def vibrato(x, rate, depth, phase=0.0):
    """Wow/flutter : lit le signal a une vitesse qui oscille (resampling)."""
    n = len(x)
    t = np.arange(n) / SR
    pos = np.arange(n) + depth * SR / (2 * np.pi * rate) * np.sin(2 * np.pi * rate * t + phase)
    pos = np.clip(pos, 0, n - 1)
    return np.interp(pos, np.arange(n), x)


def circ_filter_noise(d, lo, hi, slope=0.0):
    """Bruit filtre PERIODIQUE (filtrage en frequence) : boucle sans raccord."""
    n = n_of(d)
    spec = np.fft.rfft(RNG.standard_normal(n))
    f = np.fft.rfftfreq(n, 1 / SR)
    mask = ((f >= lo) & (f <= hi)).astype(float)
    if slope:
        mask = mask * (np.maximum(f, 1.0) ** slope)
    out = np.fft.irfft(spec * mask, n)
    return out / (np.max(np.abs(out)) + 1e-9)


def bell(f0, d, tau=1.6, brightness=1.0, strike=0.5):
    """Cloche / gong : partiels inharmoniques + choc a l'impact."""
    ratios = [0.5, 1.0, 1.19, 1.56, 2.0, 2.51, 2.74, 3.0, 3.76, 4.07, 5.43]
    amps = [0.6, 1.0, 0.7, 0.55, 0.5, 0.35, 0.3, 0.25, 0.18, 0.14, 0.08]
    out = np.zeros(n_of(d))
    for r, a in zip(ratios, amps):
        f = f0 * r
        if f > 16000:
            continue
        tau_r = tau / (0.6 + r * 0.55)
        out += a * (brightness if r > 2 else 1.0) * sine(f, d, RNG.uniform(0, 6.28)) * exp_env(d, tau_r, 0.001)
    hit = hp(noise(0.06), 800) * exp_env(0.06, 0.012, 0.0005)
    out[: len(hit)] += hit * strike
    return out


def norm(x, peak=0.8):
    m = np.max(np.abs(x)) + 1e-9
    return x / m * peak


# ----------------------------------------------------------------------------- sons d'interface


def ui_hover():
    d = 0.07
    click = bp(noise(d), 1800, 4500) * exp_env(d, 0.012, 0.0004)
    body = sine(210, d) * exp_env(d, 0.02, 0.0004) * 0.6
    return fade(click + body, 0.001, 0.02)


def ui_tick():
    d = 0.04
    return fade(hp(noise(d), 1500) * exp_env(d, 0.006, 0.0002) + sine(1100, d) * exp_env(d, 0.008) * 0.3, 0.0005, 0.01)


def ui_click():
    d = 0.28
    sq = bp(noise(d), 200, 1400) * exp_env(d, 0.05, 0.001)
    sweep = lp(noise(d), 600) * exp_env(d, 0.09)
    thump = glide(120, 48, d) * exp_env(d, 0.07, 0.001)
    crack = hp(noise(0.02), 2500) * exp_env(0.02, 0.004, 0.0002)
    x = sq * 0.8 + sweep * 0.5 + thump * 1.1
    x[: len(crack)] += crack * 0.6
    return reverb(fade(x, 0.001, 0.05), 0.5, 0.15)


def ui_tab():
    d = 0.3
    x = noise(d)
    # parchemin : bruit dont la bande monte, haché par du crepitement
    out = np.zeros(n_of(d))
    steps = 12
    for i in range(steps):
        a, b = int(len(out) * i / steps), int(len(out) * (i + 1) / steps)
        lo = 500 + i * 160
        seg = bp(x[a:b], lo, lo + 1400, 2) if b - a > 40 else x[a:b]
        out[a:b] = seg * (0.4 + 0.6 * RNG.random())
    out *= swell(d, 0.35, 1.6)
    thump = glide(95, 55, 0.12) * exp_env(0.12, 0.05, 0.001)
    out[: len(thump)] += thump * 0.8
    return reverb(fade(out, 0.002, 0.06), 0.6, 0.2)


def ui_back():
    """Couvercle de livre qui se referme : un "toc" de bois sec, un souffle de poussiere, une resonance qui s'eteint.

    Aucune oscillation de hauteur, aucun bruit grave (l'ancienne version, une dent de scie qui ondulait vers le grave,
    ressemblait a un pet). Tout est stable, court et assez aigu pour rester propre sur de petites enceintes.
    """
    d = 0.42
    out = np.zeros(n_of(d))
    # claquement : choc de papier / cuir, tres bref
    slap = bp(noise(0.05), 700, 3800, 2) * exp_env(0.05, 0.009, 0.0003)
    place(out, slap * 0.55, 0.0)
    # "toc" : bois, hauteur quasi fixe (petite descente de 20 ms seulement)
    knock = glide(230, 168, 0.12) * exp_env(0.12, 0.028, 0.0006)
    place(out, knock * 0.85, 0.004)
    # resonance de la boite : deux partiels inharmoniques qui s'eteignent
    ring = (sine(412, d) * 0.22 + sine(655, d) * 0.12 + sine(1019, d) * 0.05) * exp_env(d, 0.07, 0.001)
    place(out, ring, 0.012)
    # poussiere : un souffle aigu et leger
    dust = hp(noise(0.3), 3200) * swell(0.3, 0.2, 1.8) * 0.05
    place(out, dust, 0.03)
    return reverb(fade(out, 0.0008, 0.12), 0.7, 0.16)


def ui_quest():
    """Une etape de la quete du Dragon est franchie : cloche grave, ombre qui passe, battement."""
    d = 2.6
    out = np.zeros(n_of(d))
    place(out, bell(110, d, tau=2.1, brightness=0.8, strike=0.45) * 0.62, 0.0)
    place(out, bell(165, 1.6, tau=1.0, brightness=0.5, strike=0.0) * 0.28, 0.16)
    shade = bp(noise(1.1), 140, 520, 2) * swell(1.1, 0.3, 1.5) * 0.30
    place(out, shade, 0.05)
    thump = glide(78, 40, 0.4) * exp_env(0.4, 0.1, 0.002)
    place(out, thump * 0.7, 0.0)
    return reverb(fade(out, 0.002, 0.4), 1.6, 0.30)


def ui_filter():
    """Changement de filtre de camera : bague d'objectif qui claque et une brindille de neige."""
    d = 0.2
    out = np.zeros(n_of(d))
    click = hp(noise(0.012), 2000) * exp_env(0.012, 0.003, 0.0002)
    place(out, click * 0.8, 0.0)
    place(out, sine(960, 0.05) * exp_env(0.05, 0.012, 0.0005) * 0.35, 0.0)
    place(out, click * 0.55, 0.055)
    place(out, sine(640, 0.07) * exp_env(0.07, 0.016, 0.0005) * 0.3, 0.055)
    place(out, hp(noise(0.12), 3000) * swell(0.12, 0.3, 1.5) * 0.12, 0.07)
    return fade(out, 0.0005, 0.04)


def ui_vote():
    # allumage d'une bougie : souffle qui monte, petit crepitement, cloche grave douce
    d = 1.6
    out = np.zeros(n_of(d))
    breath = hp(noise(0.45), 1500) * swell(0.45, 0.55, 1.4)
    place(out, breath * 0.35, 0.0)
    for i in range(14):
        c = hp(noise(0.012), 3000) * exp_env(0.012, 0.003, 0.0003)
        place(out, c * RNG.uniform(0.1, 0.35), RNG.uniform(0.3, 0.9))
    place(out, bell(130, 1.2, 1.3, 0.5, 0.2) * 0.55, 0.35)
    return reverb(fade(out, 0.002, 0.2), 1.1, 0.3)


def ui_vote_all():
    d = 4.2
    out = np.zeros(n_of(d))
    place(out, bell(55, 3.8, 3.0, 0.9, 0.9) * 1.2, 0.0)
    place(out, bell(82.4, 3.0, 2.2, 0.7, 0.3) * 0.6, 0.55)
    # nappe de voix : sinus legerement desaccordes en accord mineur, qui gonfle
    pad_ = np.zeros(n_of(d))
    for f in (110, 130.8, 164.8, 220, 261.6, 329.6):
        for det in (-0.8, 0.0, 0.9):
            pad_ += sine(f + det, d, RNG.uniform(0, 6.28)) * (0.5 if f < 200 else 0.25)
    pad_ = lp(pad_, 1800, 2) * swell(d, 0.45, 1.5)
    out += pad_ * 0.12
    return reverb(fade(out, 0.002, 0.4), 2.6, 0.35)


def ui_play():
    d = 0.22
    thump = glide(90, 48, d) * exp_env(d, 0.05, 0.0008)
    click = hp(noise(0.012), 2000) * exp_env(0.012, 0.003, 0.0002)
    whirr = sine(150, d) * swell(d, 0.2, 1.0) * 0.18 + bp(noise(d), 600, 2200, 2) * swell(d, 0.3) * 0.12
    x = thump + whirr
    x[: len(click)] += click * 0.8
    return fade(x, 0.0008, 0.05)


def ui_pause():
    d = 0.2
    thump = glide(70, 38, d) * exp_env(d, 0.05, 0.0008)
    click = hp(noise(0.012), 1500) * exp_env(0.012, 0.003, 0.0002)
    slide = glide(260, 90, d) * swell(d, 0.1, 1.0) * 0.2
    x = thump * 1.2 + slide
    x[: len(click)] += click * 0.7
    return fade(x, 0.0008, 0.05)


def ui_seek():
    d = 0.34
    base = bp(noise(d), 900, 2800, 2)
    wob = 0.5 + 0.5 * np.sin(2 * np.pi * 24 * tt(d))
    x = base * wob * swell(d, 0.4, 1.2) * 0.8 + sine(320, d) * swell(d, 0.4) * 0.08
    return fade(x, 0.003, 0.08)


def ui_speed():
    d = 0.3
    x = glide(180, 520, d) * swell(d, 0.45, 1.3) * 0.5
    x += bp(noise(d), 500, 3000, 2) * swell(d, 0.3) * 0.25
    return fade(distort(x, 1.6), 0.002, 0.08)


def ui_toast():
    d = 1.0
    x = np.zeros(n_of(d))
    for f, a, tau in ((1246.5, 0.7, 0.45), (1801, 0.4, 0.3), (622, 0.5, 0.6), (333, 0.4, 0.7)):
        x += a * sine(f, d) * exp_env(d, tau, 0.001)
    return reverb(fade(x, 0.001, 0.2), 1.0, 0.3)


def ui_error():
    d = 0.3
    x = square(92, d) * 0.5 + saw(138, d) * 0.3
    x = lp(x, 800, 2) * np.where((np.arange(n_of(d)) // n_of(0.07)) % 2 == 0, 1.0, 0.4)
    return fade(x * exp_env(d, 0.15), 0.002, 0.06)


def ui_stamp():
    d = 0.9
    thump = glide(100, 35, 0.5) * exp_env(0.5, 0.14, 0.0008)
    slap = bp(noise(0.08), 900, 4200) * exp_env(0.08, 0.02, 0.0004)
    wood = sine(180, 0.2) * exp_env(0.2, 0.05, 0.0006)
    x = np.zeros(n_of(d))
    place(x, thump * 1.3, 0)
    place(x, slap * 0.9, 0)
    place(x, wood * 0.5, 0)
    return reverb(fade(x, 0.0008, 0.15), 0.9, 0.25)


def ui_static():
    d = 1.0
    n = noise(d)
    gate = np.repeat(RNG.random(int(d * 45)) > 0.25, SR // 45 + 1)[: n_of(d)].astype(float)
    x = hp(n, 400) * gate
    x = lp(x, 9000, 2) * np.concatenate([np.linspace(0, 1, n_of(0.04)), np.ones(n_of(d) - n_of(0.04))])
    x *= np.linspace(1.0, 0.0, n_of(d)) ** 0.8
    return fade(bitcrush(x, 7, 2) + sine(60, d) * 0.1, 0.002, 0.1)


def ui_glitch():
    d = 0.42
    base = hp(noise(d), 300) * 0.8 + square(220, d) * 0.15
    out = np.zeros(n_of(d))
    slice_n = n_of(0.032)
    i = 0
    while i < n_of(d):
        src = RNG.integers(0, len(base) - slice_n)
        reps = int(RNG.integers(1, 4))
        for _ in range(reps):
            m = min(slice_n, n_of(d) - i)
            if m <= 0:
                break
            out[i : i + m] = base[src : src + m] * RNG.uniform(0.4, 1.0)
            i += m
    return fade(bitcrush(out, 5, 3) * exp_env(d, 0.3, 0.0005), 0.0005, 0.06)


def ui_rec():
    d = 0.16
    x = square(880, d) * 0.35 + sine(880, d) * 0.4
    return fade(lp(x, 4000, 2) * exp_env(d, 0.12, 0.0008), 0.0006, 0.03)


def ui_grade_good():
    d = 3.2
    out = np.zeros(n_of(d))
    for f, a in ((110, 0.9), (164.8, 0.7), (220, 0.6), (261.6, 0.5), (329.6, 0.45), (440, 0.25), (659.3, 0.15)):
        for det in (-1.1, 0.0, 1.0):
            out += a * saw(f + det, d) * 0.12
    out = lp(out, 2400, 2) * swell(d, 0.12, 1.0) * np.exp(-tt(d) / 1.6)
    place(out, bell(220, 2.6, 2.0, 1.0, 0.4) * 0.4, 0.0)
    shimmer = hp(sine(2093, d) * exp_env(d, 0.9, 0.05) * 0.1 + sine(3136, d) * exp_env(d, 0.7, 0.1) * 0.06, 1000)
    out += shimmer
    return reverb(fade(out, 0.002, 0.5), 2.4, 0.4)


def ui_grade_bad():
    d = 2.6
    f = np.linspace(120, 32, n_of(d)) ** 1.0
    mod = 0.55 + 0.45 * np.sin(2 * np.pi * np.cumsum(np.linspace(26, 8, n_of(d))) / SR)
    x = sg.sawtooth(2 * np.pi * np.cumsum(f) / SR) * mod
    x = lp(distort(x, 4.0), 1100, 2)
    x += lp(noise(d), 500) * 0.35 * swell(d, 0.3)
    x *= swell(d, 0.08, 0.7)
    sub = glide(70, 28, d) * 0.8 * exp_env(d, 1.2, 0.01)
    return reverb(fade(x * 0.7 + sub, 0.003, 0.4), 2.0, 0.3)


def ui_countdown():
    d = 3.0
    x = bell(98, d, 1.8, 0.8, 0.8)
    return reverb(fade(x, 0.001, 0.4), 1.8, 0.3)


# ----------------------------------------------------------------------------- ambiances


def amb_dread():
    """Boucle de 24 s, sans raccord : drones graves, souffle, grondements qui reviennent."""
    d = 24.0
    n = n_of(d)
    t = np.arange(n) / SR
    out = np.zeros(n)
    # frequences multiples de 1/d => boucle parfaite
    for f, a in ((36.0, 0.9), (36.25, 0.7), (54.0, 0.5), (72.5, 0.35), (108.25, 0.2), (144.0, 0.1)):
        f = round(f * d) / d
        lfo = 0.65 + 0.35 * np.sin(2 * np.pi * (round(0.125 * d) / d) * t + RNG.uniform(0, 6.28))
        out += a * np.sin(2 * np.pi * f * t + RNG.uniform(0, 6.28)) * lfo
    # souffle de vent
    wind = circ_filter_noise(d, 120, 900, -0.6)
    wlfo = 0.4 + 0.6 * (0.5 + 0.5 * np.sin(2 * np.pi * (round(0.0625 * d) / d) * t + 1.3)) ** 2
    out += wind * wlfo * 0.55
    # grincement tres aigu, faible, qui monte et descend
    squeal = circ_filter_noise(d, 3000, 3600) * (0.5 + 0.5 * np.sin(2 * np.pi * (round(0.0417 * d) / d) * t)) ** 6
    out += squeal * 0.05
    # grondements ponctuels (gaussiennes circulaires)
    for c in (4.2, 11.5, 18.3):
        dist = np.minimum(np.abs(t - c), d - np.abs(t - c))
        g = np.exp(-(dist**2) / (2 * 0.9**2))
        out += circ_filter_noise(d, 30, 160) * g * 0.9
    out = np.tanh(out * 0.8)
    # fondu croise sur 0 pour absorber toute discontinuite residuelle
    return norm(out - np.mean(out), 0.55)


def amb_heartbeat():
    d = 0.95
    out = np.zeros(n_of(d))
    for at, amp, f0 in ((0.0, 1.0, 82), (0.3, 0.75, 70)):
        th = add(glide(f0, f0 * 0.5, 0.25) * exp_env(0.25, 0.07, 0.003),
                 lp(noise(0.12), 180) * exp_env(0.12, 0.03, 0.002) * 0.6)
        place(out, th * amp, at)
    return reverb(fade(out, 0.002, 0.15), 0.8, 0.15, tone=900)


def amb_breath():
    d = 2.6
    n = n_of(d)
    t = np.arange(n) / SR
    inh = bp(noise(1.1), 500, 2600, 2) * swell(1.1, 0.7, 1.4)
    exh = bp(noise(1.2), 350, 1800, 2) * swell(1.2, 0.3, 1.8) * 0.8
    out = np.zeros(n)
    place(out, inh * 0.7, 0.0)
    place(out, exh, 1.25)
    out = lp(out, 4500, 2) * (1 + 0.15 * np.sin(2 * np.pi * 31 * t))
    return reverb(fade(out, 0.01, 0.2), 0.7, 0.15)


def amb_whisper():
    d = 3.2
    n = n_of(d)
    out = np.zeros(n)
    for voice in range(3):
        base = noise(d)
        f1 = bp(base, 700 + voice * 130, 1200 + voice * 180, 2)
        f2 = bp(base, 2000 + voice * 220, 3200 + voice * 300, 2)
        hiss = hp(base, 5000) * 0.4
        sig = f1 + f2 * 0.8 + hiss
        env = np.zeros(n)
        pos = RNG.uniform(0.05, 0.4)
        while pos < d - 0.3:
            ln = RNG.uniform(0.07, 0.22)
            seg = swell(ln, 0.35, 1.3)
            place(env, seg, pos)
            pos += ln + RNG.uniform(0.02, 0.18)
        out += sig * env * 0.5
    out = lp(out, 7000, 2)
    return reverb(fade(out, 0.05, 0.4), 1.8, 0.45)


# ----------------------------------------------------------------------------- frayeurs


def scare_stinger():
    d = 2.2
    out = np.zeros(n_of(d))
    for f in (233.1, 246.9, 261.6, 277.2, 466.2, 493.9):  # cluster de demi-tons
        out += saw(f, d) * 0.12 * exp_env(d, 0.7, 0.002)
    out = lp(out, 3500, 2)
    slam = hp(noise(0.5), 500) * exp_env(0.5, 0.12, 0.0005)
    place(out, slam * 0.7, 0)
    place(out, glide(110, 30, 1.2) * exp_env(1.2, 0.4, 0.002) * 1.2, 0)
    return reverb(fade(distort(out, 1.8), 0.001, 0.3), 1.6, 0.3)


def scare_scream():
    d = 1.7
    n = n_of(d)
    t = np.arange(n) / SR
    carrier = 700 + 900 * (1 - np.exp(-t / 0.35)) + 60 * np.sin(2 * np.pi * 11 * t)
    mod = np.sin(2 * np.pi * np.cumsum(carrier * 1.414) / SR)
    x = np.sin(2 * np.pi * np.cumsum(carrier) / SR + 6.0 * mod * (0.6 + 0.4 * np.sin(2 * np.pi * 5 * t)))
    x2 = sg.sawtooth(2 * np.pi * np.cumsum(carrier * 0.502) / SR)
    x = x * 0.7 + x2 * 0.3 + noise(d) * 0.18
    x = bp(distort(x, 4.0), 500, 5200, 2)
    env = np.minimum(1.0, t / 0.015) * np.exp(-np.maximum(0, t - 0.9) / 0.35)
    return reverb(fade(x * env, 0.001, 0.2), 1.5, 0.3)


def scare_knock():
    d = 2.0
    out = np.zeros(n_of(d))
    for at in (0.0, 0.34, 0.62):
        k = add(glide(180, 90, 0.18) * exp_env(0.18, 0.05, 0.0006),
                lp(noise(0.05), 1500) * exp_env(0.05, 0.01, 0.0003),
                sine(310, 0.2) * exp_env(0.2, 0.04, 0.0006) * 0.4)
        place(out, k * RNG.uniform(0.85, 1.0), at)
    return reverb(fade(out, 0.0008, 0.3), 1.4, 0.3, tone=3500)


def scare_steps():
    d = 3.4
    out = np.zeros(n_of(d))
    for i, at in enumerate((0.1, 0.78, 1.5, 2.3)):
        th = add(lp(noise(0.14), 220) * exp_env(0.14, 0.04, 0.002) * 1.2,
                 glide(95, 50, 0.12) * exp_env(0.12, 0.04, 0.002) * 0.8,
                 bp(noise(0.12), 900, 4200, 2) * exp_env(0.12, 0.03, 0.001) * 0.5)
        place(out, th, at + RNG.uniform(-0.03, 0.03))
    return reverb(fade(out, 0.002, 0.3), 1.0, 0.2, tone=3000)


def scare_drag():
    d = 3.0
    n = n_of(d)
    t = np.arange(n) / SR
    x = noise(d)
    f_c = 380 - 120 * t / d
    out = np.zeros(n)
    block = 2048
    for i in range(0, n, block):
        fc = float(f_c[min(i, n - 1)])
        seg = x[i : i + block]
        b, a = sg.iirpeak(fc / (SR / 2), 4.0)
        out[i : i + block] = sg.lfilter(b, a, seg)
    out *= 0.4 + 0.6 * np.abs(np.sin(2 * np.pi * 1.6 * t + 0.4)) ** 1.5
    out += hp(noise(d), 3000) * 0.05 * (0.5 + 0.5 * np.sin(2 * np.pi * 7 * t))
    out *= swell(d, 0.5, 0.6)
    return reverb(fade(norm(out, 0.8), 0.05, 0.4), 1.4, 0.3)


def scare_musicbox():
    d = 8.0
    notes = [659.3, 783.99, 987.77, 880.0, 783.99, 659.3, 587.33, 659.3,
             783.99, 880.0, 783.99, 659.3, 587.33, 493.88, 523.25]
    tempo = 0.46
    out = np.zeros(n_of(d))
    for i, f in enumerate(notes):
        if i == len(notes) - 1:
            f *= 0.94  # derniere note fausse
        dur = 1.6
        x = np.zeros(n_of(dur))
        for r, a, tau in ((1.0, 1.0, 0.9), (2.76, 0.45, 0.3), (5.4, 0.18, 0.12), (8.93, 0.08, 0.06)):
            x += a * sine(f * r, dur) * exp_env(dur, tau, 0.0008)
        place(out, x * 0.5, 0.3 + i * tempo * (1 + 0.012 * i))
    out = vibrato(out, 0.7, 0.012)
    out = lp(out, 5200, 2) + hp(noise(d), 6000) * 0.004
    # le mecanisme ralentit a la fin
    return reverb(fade(out, 0.002, 0.6), 2.0, 0.35)


# ----------------------------------------------------------------------------- mort et monde


def death_flatline():
    d = 5.0
    out = np.zeros(n_of(d))
    for at in (0.0, 0.85, 1.55):
        b = sine(880, 0.11) * 0.9
        place(out, fade(lp(b, 3000, 2), 0.002, 0.01), at)
    cont_start = 2.1
    cont = sine(880, d - cont_start) * 0.8 * np.concatenate(
        [np.ones(n_of(2.0)), np.linspace(1, 0, n_of(d - cont_start) - n_of(2.0))])
    place(out, fade(lp(cont, 3000, 2), 0.004, 0.2), cont_start)
    out += hp(noise(d), 4000) * 0.02
    return reverb(out, 1.4, 0.2)


def death_stinger():
    d = 4.0
    out = np.zeros(n_of(d))
    rise = hp(noise(0.9), 300) * swell(0.9, 0.97, 2.5) * 0.7
    rise += saw(80, 0.9) * swell(0.9, 0.97, 2.5) * 0.15
    place(out, rise, 0.0)
    place(out, glide(100, 22, 2.8) * exp_env(2.8, 1.0, 0.002) * 1.4, 0.9)
    place(out, hp(noise(0.6), 400) * exp_env(0.6, 0.15, 0.0005) * 0.9, 0.9)
    place(out, bell(41, 3.0, 2.4, 0.8, 0.0) * 0.5, 0.9)
    scrape = bp(noise(1.6), 1500, 5200, 2) * exp_env(1.6, 0.6, 0.05) * 0.18
    place(out, scrape, 1.0)
    return reverb(fade(distort(out, 1.4), 0.001, 0.4), 2.4, 0.35)


def world_awaken():
    d = 5.0
    out = np.zeros(n_of(d))
    inh = bp(noise(1.5), 250, 1800, 2) * swell(1.5, 0.92, 2.2) * 0.8
    place(out, inh, 0.0)
    place(out, glide(55, 36, 3.2) * exp_env(3.2, 1.4, 0.01) * 0.9, 1.35)
    place(out, bell(73.4, 3.5, 2.8, 1.0, 0.7) * 0.9, 1.4)
    place(out, hp(noise(0.3), 1000) * exp_env(0.3, 0.07, 0.0005) * 0.4, 1.4)
    return reverb(fade(out, 0.01, 0.5), 2.6, 0.35)


def world_rumble():
    d = 4.0
    n = n_of(d)
    t = np.arange(n) / SR
    out = lp(noise(d), 90, 3) * swell(d, 0.7, 1.1) * 3.5
    out += sine(34, d) * swell(d, 0.7, 1.2) * 0.8
    for _ in range(60):
        c = lp(noise(0.03), 1800, 2) * exp_env(0.03, 0.008, 0.0004)
        place(out, c * RNG.uniform(0.05, 0.4), RNG.uniform(0.1, d - 0.2) )
    return fade(distort(out, 1.3), 0.02, 0.4)


# ----------------------------------------------------------------------------- le Directeur (voix)


def formant_voice(f0, d, formants, vib=5.5, vib_depth=0.025, breath=0.12, glide_to=None):
    """Voix de gorge synthetique : source en dents de scie filtree par des formants (voyelle)."""
    n = n_of(d)
    t = np.arange(n) / SR
    base = f0 if glide_to is None else f0 * (glide_to / f0) ** (t / d)
    f = base * (1.0 + vib_depth * np.sin(2 * np.pi * vib * t))
    src = sg.sawtooth(2 * np.pi * np.cumsum(f) / SR)
    out = np.zeros(n)
    for fc, bw, g in formants:
        out += g * bp(src, max(60.0, fc - bw / 2), fc + bw / 2, 2)
    out += breath * bp(noise(d), 900, 5200, 2)
    return out


A_VOWEL = [(700, 130, 1.0), (1220, 160, 0.7), (2600, 300, 0.25)]
O_VOWEL = [(450, 100, 1.0), (800, 120, 0.6), (2500, 300, 0.12)]


def director_blip():
    """Une syllabe de la voix du Directeur, jouee a chaque lettre ou deux (la hauteur est variee cote client)."""
    d = 0.085
    x = formant_voice(105, d, O_VOWEL, vib=0.0, vib_depth=0.0, breath=0.18)
    x = distort(lp(x, 2800, 2) * exp_env(d, 0.05, 0.004) * 3.0, 1.6)
    return x


def director_laugh():
    """Rire de dementiel : six "ha" qui descendent, une octave grave en doublure, un peu de salle."""
    d = 2.2
    out = np.zeros(n_of(d))
    pos = 0.05
    for i in range(7):
        f0 = 205 * (0.86 ** i) + RNG.uniform(-6, 6)
        dur = 0.15 + 0.012 * i
        ha = formant_voice(f0, dur, A_VOWEL, vib=6.5, vib_depth=0.05, breath=0.35, glide_to=f0 * 0.93)
        low = formant_voice(f0 * 0.5, dur, O_VOWEL, vib=5.0, vib_depth=0.04, breath=0.1)
        x = (ha * 0.8 + low * 0.7) * exp_env(dur, dur * 0.55, 0.012) * (1.0 - 0.07 * i)
        place(out, x, pos)
        pos += dur + 0.085 + 0.012 * i
    last = formant_voice(88, 0.55, A_VOWEL, vib=7.0, vib_depth=0.07, breath=0.3, glide_to=70)
    place(out, last * exp_env(0.55, 0.3, 0.02) * 0.9, pos)
    out = distort(bp(out, 90, 6000, 2) * 2.4, 2.2)
    return reverb(fade(out, 0.004, 0.25), 1.4, 0.28)


def director_appear():
    """Il s'allume : montee aigue de tube cathodique, neige, un coup sourd."""
    d = 0.95
    out = np.zeros(n_of(d))
    place(out, glide(160, 9500, 0.22, "exp") * exp_env(0.22, 0.2, 0.002) * 0.3, 0.0)
    place(out, hp(noise(0.55), 1500) * exp_env(0.55, 0.14, 0.001) * 0.7, 0.0)
    place(out, lp(sine(46, 0.7) + 0.4 * saw(46, 0.7), 400, 2) * exp_env(0.7, 0.22, 0.004) * 1.2, 0.05)
    place(out, bitcrush(hp(noise(0.25), 600) * exp_env(0.25, 0.07, 0.001), 4, 5) * 0.25, 0.2)
    return reverb(fade(out, 0.001, 0.2), 0.9, 0.2)


def director_leave():
    """Il s'eteint : la neige se vide, le tube retombe."""
    d = 0.6
    out = np.zeros(n_of(d))
    place(out, hp(noise(0.4), 1200) * swell(0.4, 0.15, 1.0) * 0.5, 0.0)
    place(out, glide(7000, 90, 0.4, "exp") * exp_env(0.4, 0.14, 0.001) * 0.35, 0.0)
    place(out, lp(sine(40, 0.4), 300, 2) * exp_env(0.4, 0.1, 0.002) * 0.9, 0.18)
    return fade(out, 0.001, 0.12)



# ----------------------------------------------------------------------------- telephone


def phone_ring():
    """Sonnerie d'un vieux telephone, un peu desaccordee : deux rafales de timbre metallique, puis un long silence (boucle 2,6 s)."""
    total = 2.6
    out = np.zeros(n_of(total))
    for start in (0.0, 0.5):
        d = 0.38
        t = tt(d)
        am = 0.55 + 0.45 * np.sign(np.sin(2 * np.pi * 22 * t))          # hache a 22 Hz : le "dring" du marteau
        am = lp(am, 120, 1)
        tone = sine(437, d) * 0.7 + sine(493, d) * 0.7 + sine(874, d, 1.1) * 0.25 + sine(1580, d, 0.4) * 0.12
        body = tone * am * exp_env(d, 0.5, 0.004)
        clack = hp(noise(d), 2500) * (np.abs(np.sin(2 * np.pi * 22 * t)) ** 6) * 0.12
        place(out, fade(body + clack, 0.003, 0.03), start)
    out = reverb(out, 0.5, 0.15)[: n_of(total)]
    return out


def phone_ringback():
    """Tonalite d'attente pendant que ca sonne chez l'autre : un la grave voile, une seconde, puis le silence (boucle 3,2 s)."""
    total = 3.2
    out = np.zeros(n_of(total))
    d = 1.0
    t = tt(d)
    tone = (sine(425, d) * 0.6 + sine(440, d) * 0.45) * (1.0 + 0.08 * np.sin(2 * np.pi * 5 * t))
    tone = lp(tone, 900, 2) * swell(d, 0.4, 0.5)
    place(out, fade(tone, 0.02, 0.08), 0.0)
    return out


def phone_notify():
    """Notification : deux notes sourdes de verre, la seconde plus grave, comme un message qui ne sera pas bon a lire."""
    out = np.zeros(n_of(0.9))
    place(out, bell(660, 0.5, 0.18, 0.4, 0.12) * 0.8, 0.0)
    place(out, bell(494, 0.7, 0.28, 0.35, 0.1), 0.14)
    return reverb(lp(out, 5200, 2), 0.7, 0.2)


def phone_send():
    d = 0.16
    t = glide(520, 980, d) * exp_env(d, 0.05, 0.002)
    air = hp(noise(d), 3000) * exp_env(d, 0.03, 0.001) * 0.2
    return fade(lp(t * 0.7 + air, 4000, 2), 0.002, 0.04)


def phone_shutter():
    out = np.zeros(n_of(0.3))
    for at, f in ((0.0, 2600), (0.085, 1700)):
        click = bp(noise(0.05), f * 0.4, f * 1.6, 2) * exp_env(0.05, 0.007, 0.0002)
        body = sine(f / 8, 0.05) * exp_env(0.05, 0.012, 0.0004) * 0.6
        place(out, click * 1.0 + body, at)
    place(out, lp(noise(0.12), 900, 2) * exp_env(0.12, 0.04, 0.003) * 0.25, 0.03)
    return reverb(out, 0.25, 0.12)


def phone_pickup():
    d = 0.14
    t = glide(330, 740, d) * exp_env(d, 0.06, 0.002)
    return fade(lp(t, 3000, 2) * 0.8, 0.002, 0.04)


def phone_hangup():
    out = np.zeros(n_of(0.5))
    for at in (0.0, 0.19):
        d = 0.14
        tone = (sine(480, d) + sine(620, d) * 0.8) * exp_env(d, 0.2, 0.002)
        place(out, fade(tone, 0.002, 0.03) * 0.7, at)
    return lp(out, 3500, 2)


def phone_key():
    d = 0.035
    return fade(bp(noise(d), 1500, 5200, 2) * exp_env(d, 0.005, 0.0002) + sine(900, d) * exp_env(d, 0.008) * 0.25, 0.0004, 0.01)


# ----------------------------------------------------------------------------- catalogue
# (groupe, nom, fonction, crete, stream)
CATALOG = [
    ("ui", "hover", ui_hover, 0.45, False),
    ("ui", "tick", ui_tick, 0.5, False),
    ("ui", "click", ui_click, 0.8, False),
    ("ui", "tab", ui_tab, 0.7, False),
    ("ui", "back", ui_back, 0.7, False),
    ("ui", "quest", ui_quest, 0.9, False),
    ("ui", "filter", ui_filter, 0.55, False),
    ("ui", "vote", ui_vote, 0.8, False),
    ("ui", "vote_all", ui_vote_all, 0.9, False),
    ("ui", "play", ui_play, 0.7, False),
    ("ui", "pause", ui_pause, 0.7, False),
    ("ui", "seek", ui_seek, 0.6, False),
    ("ui", "speed", ui_speed, 0.6, False),
    ("ui", "toast", ui_toast, 0.55, False),
    ("ui", "error", ui_error, 0.6, False),
    ("ui", "stamp", ui_stamp, 0.95, False),
    ("ui", "static", ui_static, 0.7, False),
    ("ui", "glitch", ui_glitch, 0.7, False),
    ("ui", "rec", ui_rec, 0.45, False),
    ("ui", "grade_good", ui_grade_good, 0.85, False),
    ("ui", "grade_bad", ui_grade_bad, 0.95, False),
    ("ui", "countdown", ui_countdown, 0.9, False),
    ("phone", "ring", phone_ring, 0.8, False),
    ("phone", "ringback", phone_ringback, 0.5, False),
    ("phone", "notify", phone_notify, 0.7, False),
    ("phone", "send", phone_send, 0.5, False),
    ("phone", "shutter", phone_shutter, 0.85, False),
    ("phone", "pickup", phone_pickup, 0.55, False),
    ("phone", "hangup", phone_hangup, 0.6, False),
    ("phone", "key", phone_key, 0.4, False),
    ("amb", "dread", amb_dread, 0.55, True),
    ("amb", "heartbeat", amb_heartbeat, 0.9, False),
    ("amb", "breath", amb_breath, 0.6, False),
    ("amb", "whisper", amb_whisper, 0.6, False),
    ("scare", "stinger", scare_stinger, 0.95, False),
    ("scare", "scream", scare_scream, 0.9, False),
    ("scare", "knock", scare_knock, 0.9, False),
    ("scare", "steps", scare_steps, 0.8, False),
    ("scare", "drag", scare_drag, 0.7, False),
    ("scare", "musicbox", scare_musicbox, 0.6, False),
    ("death", "flatline", death_flatline, 0.7, False),
    ("death", "stinger", death_stinger, 0.95, False),
    ("world", "awaken", world_awaken, 0.9, False),
    ("world", "rumble", world_rumble, 0.9, False),
    ("director", "blip", director_blip, 0.5, False),
    ("director", "laugh", director_laugh, 0.9, False),
    ("director", "appear", director_appear, 0.8, False),
    ("director", "leave", director_leave, 0.6, False),
]


def write_ogg(path, x):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    pcm = (np.clip(x, -1, 1) * 32767).astype("<i2")
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
        wav_path = tmp.name
    try:
        with wave.open(wav_path, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(SR)
            w.writeframes(pcm.tobytes())
        subprocess.run(
            ["ffmpeg", "-y", "-loglevel", "error", "-i", wav_path, "-c:a", "libvorbis", "-q:a", "5", "-ac", "1", "-ar", str(SR), path],
            check=True,
        )
    finally:
        os.remove(wav_path)


def main():
    # --only back,quest : ne regenere que ces fichiers (sounds.json est toujours reecrit en entier).
    only = None
    if "--only" in sys.argv:
        only = set(sys.argv[sys.argv.index("--only") + 1].split(","))
    sounds_json = {}
    report = []
    for group, name, fn, peak, stream in CATALOG:
        if only is not None and name not in only:
            sounds_json[f"{group}.{name}"] = {"category": "master", "sounds": [dict({"name": f"teamrewind:{group}/{name}"}, **({"stream": True} if stream else {}))]}
            continue
        x = np.nan_to_num(fn().astype(np.float64))
        if (group, name) not in (("amb", "dread"), ("phone", "ring"), ("phone", "ringback")):
            # coupe la queue de reverb : -34 dB pour les sons d'interface (doivent rester courts), -48 dB pour les autres
            rel = 0.02 if group == "ui" and name not in ("vote", "vote_all", "grade_good", "grade_bad", "countdown", "toast", "quest") else 0.004
            x = trim_silence(x, rel * float(np.max(np.abs(x)) + 1e-9), 0.04)
            x = fade(x, 0.0005, 0.05)
        x = norm(x - np.mean(x), peak)
        rel = f"{group}/{name}"
        write_ogg(os.path.join(SOUNDS_DIR, group, name + ".ogg"), x)
        entry = {"name": f"teamrewind:{rel}"}
        if stream:
            entry["stream"] = True
        sounds_json[f"{group}.{name}"] = {"category": "master", "sounds": [entry]}
        report.append((f"{group}.{name}", len(x) / SR, float(np.sqrt(np.mean(x**2)))))
    with open(os.path.join(ROOT, "sounds.json"), "w", encoding="utf-8") as f:
        json.dump(sounds_json, f, indent=2)
    for name, dur, rms in report:
        print(f"{name:20s} {dur:5.2f}s  rms={rms:.3f}")
    print(f"{len(report)} sons ecrits dans {SOUNDS_DIR}")


if __name__ == "__main__":
    sys.exit(main())
