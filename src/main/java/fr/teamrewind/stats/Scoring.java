package fr.teamrewind.stats;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.ToDoubleFunction;

/**
 * Notation des joueurs et de l'équipe.
 *
 * Note d'un joueur (sur 100) :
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
 * Note d'équipe = moyenne des joueurs + jusqu'à 5 points pour la plus longue série sans dégâts.
 * Lettres : S >= 90, A >= 80, B >= 70, C >= 60, D >= 50, E >= 35, F en dessous.
 */
public final class Scoring {
    private Scoring() {}

    /** Calcule les notes et les récompenses de tous les joueurs de la run. */
    public static void apply(RunRecord r) {
        int n = Math.max(1, r.players.size());
        double total = r.totalTaken();
        double time = Math.min(15.0, r.ticks / 1200.0);

        double sum = 0.0;
        for (PlayerStats p : r.players) {
            double share = total < 0.05 ? 0.5 : p.taken / total * n;
            double s = 55.0 + time;
            s += clamp(25.0 * (1.0 - share), -35.0, 25.0);
            s -= Math.min(20.0, p.friendly * 2.0);
            if (p.fatal) s -= 8.0;
            s += Math.min(10.0, p.kills * 0.4);
            s += Math.min(8.0, p.dealt / 25.0);
            s += Math.min(5.0, p.distance / 800.0);
            p.score = round1(clamp(s, 0.0, 100.0));
            sum += p.score;
        }
        double team = r.players.isEmpty() ? 0.0 : sum / r.players.size();
        team += Math.min(5.0, r.noHit / 1200.0 * 2.5);
        r.score = round1(clamp(team, 0.0, 100.0));
        awards(r);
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
