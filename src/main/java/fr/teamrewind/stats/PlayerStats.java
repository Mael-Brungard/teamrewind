package fr.teamrewind.stats;

import java.util.ArrayList;
import java.util.List;

/** Statistiques d'un joueur sur une run. Champs publics : sérialisé tel quel en JSON (Gson). */
public final class PlayerStats {
    public String id = "";
    public String name = "";

    /** PV perdus (dégâts réellement subis, après armure). */
    public float taken;
    /** PV regagnés. */
    public float healed;
    /** Dégâts infligés à ses coéquipiers. */
    public float friendly;
    /** Dégâts infligés aux monstres. */
    public float dealt;
    /** Plus gros coup encaissé d'un seul coup. */
    public float biggest;
    /** Distance parcourue à pied/en vol (blocs). */
    public float distance;
    /** PV perdus par cause (index = Cause.ordinal()). */
    public float[] causes = new float[Cause.VALUES.length];

    public int kills;
    public int blocks;
    /** Ticks passés en ligne pendant la run. */
    public int ticks;
    /** A encaissé le coup fatal. */
    public boolean fatal;

    /** Note sur 100 (calculée par {@link Scoring}). */
    public float score;
    /** Clés des récompenses obtenues (calculées par {@link Scoring}). */
    public List<String> awards = new ArrayList<>();

    public PlayerStats() {}
}
