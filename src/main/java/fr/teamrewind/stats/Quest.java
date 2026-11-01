package fr.teamrewind.stats;

import javax.annotation.Nullable;

/**
 * La quête du Dragon : neuf actes qui mènent de la première barre de fer à la mort de l'Ender Dragon.
 *
 * L'équipe franchit un acte dès qu'UN de ses joueurs le réussit. Le serveur détecte les actes avec les progrès
 * (advancements) du jeu : aucun fichier de données à installer, ça marche avec n'importe quel modpack qui garde les
 * progrès vanilla. L'acte {@link #EYE} fait exception (pas de progrès vanilla) : il est détecté dans l'inventaire.
 *
 * Chaque acte vaut des points (le total fait 100). Plus l'équipe est rapide par rapport au temps conseillé
 * ({@link #parMinutes}), plus elle gagne du bonus de rythme. Voir {@link Scoring} pour la note finale.
 */
public enum Quest {
    IRON("iron", "minecraft:story/smelt_iron", 6, 10),
    DIAMOND("diamond", "minecraft:story/mine_diamond", 9, 22),
    NETHER("nether", "minecraft:story/enter_the_nether", 11, 30),
    FORTRESS("fortress", "minecraft:nether/find_fortress", 9, 40),
    BLAZE("blaze", "minecraft:nether/obtain_blaze_rod", 11, 50),
    EYE("eye", null, 9, 60),
    STRONGHOLD("stronghold", "minecraft:story/follow_ender_eye", 10, 70),
    END("end", "minecraft:story/enter_the_end", 12, 80),
    DRAGON("dragon", "minecraft:end/kill_dragon", 23, 95);

    public static final Quest[] VALUES = values();

    /** Part des points de progression, et part du bonus de rythme, dans la note de quête (somme = 100). */
    private static final double PROGRESS_SHARE = 92.0;
    private static final double PACE_SHARE = 8.0;

    /** Identifiant court (clés de langue : {@code teamrewind.quest.<key>}). */
    public final String key;
    /** Progrès vanilla qui valide l'acte, ou null si l'acte est détecté autrement. */
    @Nullable
    public final String advancement;
    /** Points de l'acte (le total des neuf actes fait 100). */
    public final int weight;
    /** Temps conseillé (minutes de jeu) pour être dans les temps. */
    public final int parMinutes;

    Quest(String key, @Nullable String advancement, int weight, int parMinutes) {
        this.key = key;
        this.advancement = advancement;
        this.weight = weight;
        this.parMinutes = parMinutes;
    }

    public String nameKey() {
        return "teamrewind.quest." + key;
    }

    public String hintKey() {
        return "teamrewind.quest." + key + ".hint";
    }

    /** Numéro de l'acte en chiffres romains (I à IX), pour les titres. */
    public String roman() {
        return switch (ordinal()) {
            case 0 -> "I";
            case 1 -> "II";
            case 2 -> "III";
            case 3 -> "IV";
            case 4 -> "V";
            case 5 -> "VI";
            case 6 -> "VII";
            case 7 -> "VIII";
            default -> "IX";
        };
    }

    // ------------------------------------------------------------------ état d'une run

    /** Prépare le suivi des actes d'une run neuve (aucun acte franchi). */
    public static void init(RunRecord r) {
        r.ver = 1;
        r.questAt = new int[VALUES.length];
        r.questBy = new String[VALUES.length];
        for (int i = 0; i < VALUES.length; i++) {
            r.questAt[i] = -1;
            r.questBy[i] = "";
        }
        r.victory = false;
    }

    /** Vrai si cette run suit la quête (les runs d'avant la 0.6 ne la connaissent pas). */
    public static boolean tracked(RunRecord r) {
        return r.ver >= 1 && r.questAt != null && r.questAt.length == VALUES.length
                && r.questBy != null && r.questBy.length == VALUES.length;
    }

    public static boolean done(RunRecord r, Quest q) {
        return tracked(r) && r.questAt[q.ordinal()] >= 0;
    }

    public static int doneCount(RunRecord r) {
        int n = 0;
        for (Quest q : VALUES) {
            if (done(r, q)) n++;
        }
        return n;
    }

    /** Points déjà gagnés par les actes franchis (0 à 100). */
    public static int points(RunRecord r) {
        int p = 0;
        for (Quest q : VALUES) {
            if (done(r, q)) p += q.weight;
        }
        return p;
    }

    /** Le premier acte pas encore franchi, ou null si tout est fait. */
    @Nullable
    public static Quest next(RunRecord r) {
        for (Quest q : VALUES) {
            if (!done(r, q)) return q;
        }
        return null;
    }

    /** Dernier acte franchi (le plus récent dans le temps), ou null. */
    @Nullable
    public static Quest latest(RunRecord r) {
        Quest best = null;
        int at = -1;
        for (Quest q : VALUES) {
            if (done(r, q) && r.questAt[q.ordinal()] >= at) {
                at = r.questAt[q.ordinal()];
                best = q;
            }
        }
        return best;
    }

    /** Rythme d'un acte franchi : 1 = dans les temps (ou plus vite), tend vers 0 quand c'est bien plus lent. */
    public static double pace(RunRecord r, Quest q) {
        if (!done(r, q)) return 0.0;
        double ticks = Math.max(1, r.questAt[q.ordinal()]);
        return Math.max(0.0, Math.min(1.0, q.parMinutes * 1200.0 / ticks));
    }

    /**
     * Note de quête sur 100 : 92 % des points des actes franchis + jusqu'à 8 points de rythme
     * (chaque acte compte pour son poids, dans les temps = bonus complet).
     */
    public static double score(RunRecord r) {
        if (!tracked(r)) return 0.0;
        double progress = 0.0;
        double pace = 0.0;
        for (Quest q : VALUES) {
            if (!done(r, q)) continue;
            progress += q.weight;
            pace += q.weight * pace(r, q);
        }
        return Math.max(0.0, Math.min(100.0, progress * PROGRESS_SHARE / 100.0 + pace * PACE_SHARE / 100.0));
    }

    /** Points d'acte crédités à un joueur (id texte de son UUID). */
    public static int credit(RunRecord r, String playerId) {
        if (!tracked(r)) return 0;
        int c = 0;
        for (Quest q : VALUES) {
            if (done(r, q) && playerId.equals(r.questBy[q.ordinal()])) c += q.weight;
        }
        return c;
    }

    /** Temps (ticks) d'un acte franchi, ou -1. */
    public static int ticksOf(RunRecord r, Quest q) {
        return done(r, q) ? r.questAt[q.ordinal()] : -1;
    }
}
