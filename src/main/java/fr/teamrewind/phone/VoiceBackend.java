package fr.teamrewind.phone;

import java.util.UUID;

/**
 * La voix des appels. L'implementation (SvcPlugin) s'appuie sur Simple Voice Chat et n'est chargee que si ce mod est la :
 * le reste du telephone ne connait que cette interface.
 */
public interface VoiceBackend {
    /** Met le joueur dans le canal vocal de l'appel. Faux si son client de chat vocal n'est pas connecte. */
    boolean join(UUID player, long callId, int mode, String label);

    void leave(UUID player, long callId);

    /** Change le type de canal (ferme / normal / ouvert) en gardant tout le monde dedans. */
    void changeMode(long callId, int mode, String label);

    /** L'appel est fini : le canal disparait. */
    void end(long callId);

    /** Indique si le joueur est connecte au chat vocal (pour le prevenir sinon). */
    boolean connected(UUID player);
}
