package fr.teamrewind;

/** Phases globales de la partie, synchronisees serveur -> clients. */
public enum RewindPhase {
    /** Partie normale. */
    PLAYING,
    /** L'equipe est morte : replay cote client + vote. Le monde est fige. */
    DEAD,
    /** Tout le monde a vote : compte a rebours puis arret du serveur + suppression du monde. */
    RESTARTING,
    /** Nouveau monde : on attend que tous les joueurs soient reconnectes pour demarrer en meme temps. */
    WAITING
}
