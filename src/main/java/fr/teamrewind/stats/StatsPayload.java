package fr.teamrewind.stats;

import java.util.List;

/**
 * Contenu d'un message de stats serveur -> client.
 *
 * {@code history == true} : {@code runs} remplace tout l'historique et {@code current} (peut être absent) la run en cours.
 * {@code history == false} : simple mise à jour de la run en cours.
 */
public final class StatsPayload {
    public boolean history;
    public List<RunRecord> runs;
    public RunRecord current;

    public StatsPayload() {}
}
