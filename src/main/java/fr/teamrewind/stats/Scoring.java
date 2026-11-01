package fr.teamrewind.stats;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToDoubleFunction;

/**
 * Notation des joueurs et de l'équipe, relative à l'objectif : battre l'Ender Dragon.
 *
 * <b>Conduite d'un joueur</b> (C, sur 100) : sa façon de jouer, quelle que soit l'avancée.
 * <pre>
 *   55                                     base
 *   + min(15, minutes de run)              la durée récompense toute l'équipe
 *   + 25 * (1 - part)  (de -35 à +25)      part = (ses PV perdus / PV perdus par l'équipe) * nb de joueurs
 *                                          1.0 = il a pris sa part équitable, 0 = il n'a rien pris, 2.0 = le double
 *   - min(20, 2 * dégâts infligés à l'équipe)
 *   - 8 s'il a pris le coup fatal
 *   + min(10, 0.4 * monstres tués)
 *   + min(8, dégâts infligés / 25)
 *   + min(5, distance / 800)
 * </pre>
 * <b>Quête</b> (Q, sur 100) : voir {@link Quest#score} (92 % des points des actes franchis + 8 points de rythme).
 * <pre>
 *   note d'un joueur = 0.50 * Q  +  0.35 * C  +  15 * min(1, sa part des actes * nb de joueurs)
 *   note d'équipe    = 0.60 * Q  +  0.40 * (moyenne des C + jusqu'à 5 points pour la plus longue série sans dégâts)
 * </pre>
 * Une run d'avant la 0.6 (sans quête) garde son ancienne formule : C seule, plus la série sans dégâts pour l'équipe.
 * Lettres : S >= 90, A >= 80, B >= 70, C >= 60, D >= 50, E >= 35, F en dessous.
 */
public final class Scoring {
    private Scoring() {}

    /** Calcule les notes et les récompenses de tous les joueurs de la run. */
    public static void apply(RunRecord r) {
        int n = Math.max(1, r.players.size());
        double total = r.totalTaken();
        double time = Math.min(15.0, r.ticks / 1200.0);
        boolean quest = Quest.tracked(r);
        double q = quest ? Quest.score(r) : 0.0;
        int done = quest ? Quest.points(r) : 0;

        double sum = 0.0;
        double conductSum = 0.0;
        for (PlayerStats p : r.players) {
            double share = total < 0.05 ? 0.5 : p.taken / total * n;
            double c = 55.0 + time;
            c += clamp(25.0 * (1.0 - share), -35.0, 25.0);
            c -= Math.min(20.0, p.friendly * 2.0);
            if (p.fatal) c -= 8.0;
            c += Math.min(10.0, p.kills * 0.4);
            c += Math.min(8.0, p.dealt / 25.0);
            c += Math.min(5.0, p.distance / 800.0);
            c = clamp(c, 0.0, 100.0);
            conductSum += c;

            if (!quest) {
                p.score = round1(c);
            } else {
                // part des actes crédités à ce joueur, rapportée à une part équitable (1 = sa part ou plus)
                double fair = done <= 0 ? 1.0 : Math.min(1.0, Quest.credit(r, p.id) / (double) done * n);
                p.score = round1(clamp(0.50 * q + 0.35 * c + 15.0 * fair, 0.0, 100.0));
            }
            sum += p.score;
        }

        double team;
        if (!quest) {
            team = r.players.isEmpty() ? 0.0 : sum / r.players.size();
            team += Math.min(5.0, r.noHit / 1200.0 * 2.5);
        } else {
            double conduct = r.players.isEmpty() ? 0.0 : conductSum / r.players.size();
            conduct = Math.min(100.0, conduct + Math.min(5.0, r.noHit / 1200.0 * 2.5));
            team = 0.60 * q + 0.40 * conduct;
        }
        r.score = round1(clamp(team, 0.0, 100.0));
        awards(r);
    }

    /**
     * Lettre à afficher pendant la partie : pendant les premières minutes, tant qu'aucun acte n'est franchi, la note
     * n'a pas de sens (elle serait un F injuste) : on affiche "?".
     */
    public static String liveGrade(RunRecord r, double score) {
        if (!r.finished && Quest.tracked(r) && Quest.doneCount(r) == 0 && r.ticks < 4 * 60 * 20) return "?";
        return grade(score);
    }

    /** Récompenses fun : une par catégorie, au joueur qui la mérite. */
    private static void awards(RunRecord r) {
        for (PlayerStats p : r.players) p.awards.clear();
        int n = r.players.size();
        if (n == 0) return;

        if (n >= 2) {
            PlayerStats top = pick(r, p -> p.score, true);
            PlayerStats low = pick(r, p -> p.score, false);
            if (top != null && low != null && top != low && top.score > low.score) {
                top.awards.add("mvp");
                low.awards.add("boulet");
            }
            PlayerStats most = pick(r, p -> p.taken, true);
            PlayerStats least = pick(r, p -> p.taken, false);
            if (most != null && least != null && most.taken - least.taken > 0.5F) {
                most.awards.add("tank");
                if (least != most) least.awards.add("ghost");
            }
            give(r, "hunter", p -> p.kills, 1.0);
            give(r, "miner", p -> p.blocks, 20.0);
            give(r, "runner", p -> p.distance, 100.0);
        }
        if (Quest.tracked(r)) {
            if (n >= 2) give(r, "pioneer", p -> Quest.credit(r, p.id), 1.0);
            String slayer = r.questBy[Quest.DRAGON.ordinal()];
            for (PlayerStats p : r.players) {
                if (Quest.done(r, Quest.DRAGON) && p.id.equals(slayer)) p.awards.add("slayer");
            }
        }
        give(r, "traitor", p -> p.friendly, 0.5);
        give(r, "cascadeur", p -> p.causes[Cause.FALL.ordinal()], 1.0);
        give(r, "grille", p -> p.causes[Cause.FIRE.ordinal()], 1.0);
        give(r, "boom", p -> p.causes[Cause.EXPLOSION.ordinal()], 1.0);
        for (PlayerStats p : r.players) {
            if (p.fatal) p.awards.add("fatal");
        }
    }

    private static PlayerStats pick(RunRecord r, ToDoubleFunction<PlayerStats> f, boolean max) {
        PlayerStats best = null;
        double bv = 0.0;
        for (PlayerStats p : r.players) {
            double v = f.applyAsDouble(p);
            if (best == null || (max ? v > bv : v < bv)) {
                best = p;
                bv = v;
            }
        }
        return best;
    }

    private static void give(RunRecord r, String key, ToDoubleFunction<PlayerStats> f, double min) {
        PlayerStats best = pick(r, f, true);
        if (best != null && f.applyAsDouble(best) >= min) best.awards.add(key);
    }

    // ------------------------------------------------------------------ présentation

    /** Joueurs triés du meilleur au moins bon. */
    public static List<PlayerStats> ranking(RunRecord r) {
        List<PlayerStats> list = new ArrayList<>(r.players);
        list.sort((a, b) -> Float.compare(b.score, a.score));
        return list;
    }

    public static String grade(double score) {
        if (score >= 90.0) return "S";
        if (score >= 80.0) return "A";
        if (score >= 70.0) return "B";
        if (score >= 60.0) return "C";
        if (score >= 50.0) return "D";
        if (score >= 35.0) return "E";
        return "F";
    }

    public static int color(String grade) {
        return switch (grade) {
            case "?" -> 0xFF8C8794;
            case "S" -> 0xFFE8C65A;
            case "A" -> 0xFF8FB35A;
            case "B" -> 0xFF4FA3A0;
            case "C" -> 0xFF7A8FC4;
            case "D" -> 0xFFE39A3A;
            case "E" -> 0xFFD9632B;
            default -> 0xFFE0303A;
        };
    }

    public static int color(double score) {
        return color(grade(score));
    }

    /** 3:05 ou 1:03:05 */
    public static String time(int ticks) {
        int s = Math.max(0, ticks) / 20;
        int h = s / 3600;
        int m = (s / 60) % 60;
        int sec = s % 60;
        return h > 0
                ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec)
                : String.format(Locale.ROOT, "%d:%02d", m, sec);
    }

    /** 12.5 (une décimale, jamais d'exposant). */
    public static String hp(double v) {
        double c = Double.isNaN(v) ? 0.0 : Math.max(-9999.9, Math.min(9999.9, v)); // jamais de nombre a 40 chiffres
        return String.format(Locale.ROOT, "%.1f", c);
    }

    /** PV perdus : "-12.5", ou simplement "0" quand il n'y a rien (plus jamais de "-0.0"). */
    public static String lost(double v) {
        return !(v >= 0.05) ? "0" : "-" + hp(v);
    }

    /** Une quantité de PV : "12.5", ou "0" quand elle est nulle. */
    public static String amount(double v) {
        return !(v >= 0.05) ? "0" : hp(v);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static float round1(double v) {
        return Math.round(v * 10.0) / 10.0F;
    }
}
