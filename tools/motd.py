#!/usr/bin/env python3
"""Fabrique la ligne `motd=` de server.properties (la description affichee dans la liste des serveurs).

    python3 tools/motd.py                       # le modele par defaut (horreur)
    python3 tools/motd.py directeur             # un autre modele : horreur, directeur, sobre, horror, director, plain
    python3 tools/motd.py "&4&lMon serveur" "&7ma deuxieme ligne"     # vos propres textes
    python3 tools/motd.py --full                # le bloc complet (motd + places + liste), a coller dans server.properties

Ecrivez avec les codes de couleur habituels, en remplacant le signe paragraphe par `&` :
    &0 noir  &1 bleu fonce  &2 vert fonce  &3 cyan fonce  &4 rouge fonce  &5 violet  &6 or  &7 gris clair
    &8 gris  &9 bleu  &a vert  &b cyan  &c rouge  &d rose  &e jaune  &f blanc
    &l gras  &o italique  &n souligne  &m barre  &k illisible  &r remise a zero
Le script s'occupe de tout ce qui piege : signe paragraphe et accents ecrits en \\uXXXX (le fichier server.properties
est lu en ISO-8859-1 : un accent ou un signe paragraphe tape tel quel s'affiche mal), retour a la ligne \\n, et il
estime la largeur de chaque ligne pour vous prevenir si elle depasse la place disponible (271 pixels dans la liste).
"""
import re
import sys

# 2 lignes seulement s'affichent dans la liste. Largeur utile : 305 - 32 (icone) - 2 = 271 pixels d'interface.
MAX_WIDTH = 271

PRESETS = {
    'horreur': ('&4&lTEAM REWIND &r&8| &cUne vie pour tous', '&7Une mort, et tout le monde &4recommence&7.'),
    'directeur': ('&4&lTEAM REWIND &r&8| &cLe Directeur vous attend', '&7Bande de cobayes. &4Ne mourez pas&7.'),
    'sobre': ('&4&lTEAM REWIND', '&7Survie en vie partagée &8- &71.20.1 Forge'),
    'horror': ('&4&lTEAM REWIND &r&8| &cOne life for all', '&7One death, and everybody &4starts over&7.'),
    'director': ('&4&lTEAM REWIND &r&8| &cThe Director is waiting', '&7You lab rats. &4Try not to die&7.'),
    'plain': ('&4&lTEAM REWIND', '&7Shared-health survival &8- &71.20.1 Forge'),
}

# Les lignes a ajouter a server.properties en plus de la description.
EXTRA = [
    ('max-players', '8', "nombre de places affiche dans la liste (0/8) ; 2 a 8 joueurs est le public vise"),
    ('hide-online-players', 'false', "false : la liste montre qui est connecte (survol du compteur)"),
    ('enable-status', 'true', "true : le serveur repond a la liste. A false la liste le montre injoignable"),
]

CODE = re.compile(r'[&§]([0-9a-fk-orA-FK-OR])')
# largeur d'avance (pixels) dans la police par defaut de Minecraft ; tout le reste vaut 6
NARROW = {'i': 2, '!': 2, ',': 2, '.': 2, ':': 2, ';': 2, "'": 2, '|': 2, 'l': 3, '`': 3,
          'I': 4, 't': 4, '[': 4, ']': 4, ' ': 4, 'f': 5, 'k': 5, '<': 5, '>': 5, '(': 5, ')': 5,
          '{': 5, '}': 5, '*': 5, '"': 5, '@': 7, '~': 7}


def width(line):
    """Largeur estimee en pixels d'interface (les codes de format ne comptent pas, le gras ajoute 1 par lettre)."""
    total, bold, pos = 0, False, 0
    while pos < len(line):
        m = CODE.match(line, pos)
        if m:
            c = m.group(1).lower()
            if c == 'l':
                bold = True
            elif c in '0123456789abcdefr':
                bold = False
            pos = m.end()
            continue
        total += NARROW.get(line[pos], 6) + (1 if bold else 0)
        pos += 1
    return total


def escape(line):
    """Le texte au format server.properties : \\u00A7 pour les couleurs, \\uXXXX pour tout caractere non ASCII."""
    out, pos = [], 0
    while pos < len(line):
        m = CODE.match(line, pos)
        if m:
            out.append('\\u00A7' + m.group(1).lower())
            pos = m.end()
            continue
        ch = line[pos]
        if ch == '\\':
            out.append('\\\\')
        elif ord(ch) > 126 or (ch == ' ' and not out):  # un espace au tout debut serait mange par le format
            out.append('\\u%04X' % ord(ch))
        else:
            out.append(ch)
        pos += 1
    return ''.join(out)


def motd_line(lines):
    return 'motd=' + '\\n'.join(escape(l) for l in lines)


def main(argv):
    full = '--full' in argv
    args = [a for a in argv if a != '--full']
    if not args:
        lines = PRESETS['horreur']
    elif len(args) == 1 and args[0].lower() in PRESETS:
        lines = PRESETS[args[0].lower()]
    elif len(args) == 2:
        lines = tuple(args)
    else:
        sys.exit(__doc__)
    ok = True
    for i, l in enumerate(lines, 1):
        w = width(l)
        flag = '' if w <= MAX_WIDTH else '   <-- TROP LONG (%d max) : la ligne sera coupee' % MAX_WIDTH
        ok = ok and not flag
        print('# ligne %d : ~%d px sur %d%s' % (i, w, MAX_WIDTH, flag), file=sys.stderr)
    if full:
        print('# Apparence dans la liste des serveurs (a coller dans server.properties, serveur ARRETE).')
        print('# Gardez les autres lignes de votre fichier telles quelles ; ne remplacez pas le fichier entier.')
        print(motd_line(lines))
        for key, value, why in EXTRA:
            print('# %s' % why)
            print('%s=%s' % (key, value))
        print('# L\'icone, c\'est le fichier server-icon.png (64x64) a la racine du serveur : rien a ecrire ici.')
    else:
        print(motd_line(lines))
    return 0 if ok else 1


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
