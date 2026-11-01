package fr.teamrewind.client;

import fr.teamrewind.RewindPhase;
import java.util.UUID;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Etat cote client, alimente par les paquets du serveur. */
public final class ClientState {
    private ClientState() {}

    public static RewindPhase phase = RewindPhase.PLAYING;
    public static int votes;
    public static int needed;
    public static boolean voted;
    public static int restartSeconds;

    public static UUID victim;
    public static String victimName = "";
    public static Component deathMessage = CommonComponents.EMPTY;
    /** Lieu de la mort (point de depart de la camera si personne n'est a l'image). */
    public static double deathX;
    public static double deathY;
    public static double deathZ;
    /** Instant (System.nanoTime) du message de mort : sert a la cinematique du replay. 0 = pas de mort. */
    public static long deathAt;
    /** La "mort" est en fait la victoire : le Dragon est tombe. */
    public static boolean victory;

    public static void resetVotes() {
        votes = 0;
        needed = 0;
        voted = false;
    }

    public static void reset() {
        phase = RewindPhase.PLAYING;
        restartSeconds = 0;
        victim = null;
        victimName = "";
        deathAt = 0L;
        victory = false;
        deathMessage = CommonComponents.EMPTY;
        resetVotes();
    }
}
