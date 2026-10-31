package fr.teamrewind.stats;

import java.util.ArrayList;
import java.util.List;

/** Une run : du départ d'un monde neuf jusqu'à la mort de l'équipe. */
public final class RunRecord {
    public int number;
    /** Début de la run (ms depuis 1970). */
    public long startedAt;
    /** Durée en ticks (uniquement le temps de jeu, sans le replay ni les attentes). */
    public int ticks;
    public boolean finished;
    /** Run trop courte pour compter dans les classements (test avec /rewind test...). */
    public boolean practice;

    public String victim = "";
    /** Message de mort, en JSON de Component : traduit chez chaque joueur. */
    public String death = "";

    /** Vie partagée à l'instant de l'envoi (run en cours uniquement). */
    public float hp;
    public float hpMax;
    /** Plus longue série sans aucun dégât (ticks). */
    public int noHit;
    /** Note d'équipe sur 100. */
    public float score;

    public List<PlayerStats> players = new ArrayList<>();

    public RunRecord() {}

    public float totalTaken() {
        float t = 0.0F;
        for (PlayerStats p : players) t += p.taken;
        return t;
    }

    public float totalHealed() {
        float t = 0.0F;
        for (PlayerStats p : players) t += p.healed;
        return t;
    }

    public float[] totalCauses() {
        float[] t = new float[Cause.VALUES.length];
        for (PlayerStats p : players) {
            for (int i = 0; i < t.length && i < p.causes.length; i++) t[i] += p.causes[i];
        }
        return t;
    }
}
