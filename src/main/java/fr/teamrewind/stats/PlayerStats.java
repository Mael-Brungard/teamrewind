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

    /** Aucune valeur de jeu realiste n'approche ce seuil : au-dela, c'est un degat "infini" (commande /kill = Float.MAX_VALUE). */
    private static boolean absurd(float v) {
        return Float.isNaN(v) || Math.abs(v) >= 1.0e6F;
    }

    /**
     * Repare les valeurs aberrantes d'une ancienne run (avant que le mod ne plafonne les degats) :
     * les PV perdus / degats subis retombent a {@code cap}, les autres compteurs (soins, tirs amis...) a 0.
     *
     * @return true si quelque chose a ete modifie
     */
    public boolean sanitize(float cap) {
        boolean changed = false;
        if (absurd(taken)) { taken = cap; changed = true; }
        if (absurd(friendly)) { friendly = 0.0F; changed = true; } // dans le doute, on n'accuse personne
        if (absurd(biggest)) { biggest = cap; changed = true; }
        if (absurd(healed)) { healed = 0.0F; changed = true; }
        if (absurd(dealt)) { dealt = 0.0F; changed = true; }
        if (absurd(distance)) { distance = 0.0F; changed = true; }
        if (causes != null) {
            for (int i = 0; i < causes.length; i++) {
                if (absurd(causes[i])) { causes[i] = cap; changed = true; }
            }
        }
        return changed;
    }
}
