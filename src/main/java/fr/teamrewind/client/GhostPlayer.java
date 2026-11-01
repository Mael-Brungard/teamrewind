package fr.teamrewind.client;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.multiplayer.PlayerInfo;

/**
 * Joueur fantome du replay.
 *
 * Il a un UUID aleatoire (pour ne pas entrer en conflit avec le vrai joueur dans le monde client)
 * mais emprunte le skin du vrai joueur en allant chercher ses PlayerInfo avec l'UUID d'origine.
 */
final class GhostPlayer extends RemotePlayer {
    private final UUID skinUuid;

    GhostPlayer(ClientLevel level, GameProfile profile, UUID skinUuid) {
        super(level, profile);
        this.skinUuid = skinUuid;
    }

    @Nullable
    @Override
    protected PlayerInfo getPlayerInfo() {
        if (skinUuid == null) return null; // appele pendant la construction du parent
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        return connection == null ? null : connection.getPlayerInfo(skinUuid);
    }

    /**
     * Un fantome n'est JAMAIS un spectateur. Pendant le replay, le vrai joueur est en mode spectateur, et comme le
     * fantome emprunte ses infos (peau), le jeu le prenait pour un spectateur : il ne dessinait que sa tete.
     */
    @Override
    public boolean isSpectator() {
        return false;
    }

    @Override
    public boolean isCreative() {
        return false;
    }
}
