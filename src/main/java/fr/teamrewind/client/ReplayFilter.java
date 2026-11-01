package fr.teamrewind.client;

/**
 * Les filtres de caméra du replay (touche V, ou un clic sur la barre au-dessus de la timeline).
 * Chacun sert à quelque chose : ce ne sont pas des décorations.
 *
 * <ul>
 *   <li>{@link #RAW} : image nette, la plus lisible ;</li>
 *   <li>{@link #NIGHT} : vraie vision nocturne (la lumière est amplifiée), pour comprendre ce qui se passait dans une
 *       grotte ou en pleine nuit ;</li>
 *   <li>{@link #THREAT} : les monstres hostiles brillent à travers les murs, avec leur nom, et un compteur annonce
 *       combien sont autour du joueur suivi : on voit ce qui vous a tués ;</li>
 *   <li>{@link #AUTOPSY} : chaque coup reçu par un joueur est repéré sur la timeline et listé ; un clic saute une seconde
 *       avant.</li>
 * </ul>
 */
enum ReplayFilter {
    RAW("raw"), NIGHT("night"), THREAT("threat"), AUTOPSY("autopsy");

    /** Le filtre choisi : il reste le même d'un replay à l'autre. */
    static ReplayFilter current = RAW;

    final String key;

    ReplayFilter(String key) {
        this.key = key;
    }

    String nameKey() {
        return "teamrewind.filter." + key;
    }

    String descKey() {
        return "teamrewind.filter." + key + ".desc";
    }

    boolean brightens() {
        return this == NIGHT;
    }

    boolean highlightsThreats() {
        return this == THREAT;
    }

    boolean marksHits() {
        return this == AUTOPSY;
    }

    static ReplayFilter step(ReplayFilter from, int dir) {
        ReplayFilter[] all = values();
        return all[Math.floorMod(from.ordinal() + dir, all.length)];
    }
}
