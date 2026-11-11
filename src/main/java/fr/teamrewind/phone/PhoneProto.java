package fr.teamrewind.phone;

import io.netty.buffer.Unpooled;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Le protocole du telephone : un seul paquet par sens ({@link PhonePackets}) qui porte un code d'operation et ses donnees.
 * Les deux cotes (serveur : {@link PhoneService}, client : ClientPhone) s'appuient sur les constantes ci-dessous.
 */
public final class PhoneProto {
    private PhoneProto() {}

    // ---- client -> serveur
    public static final int C_OPEN = 1;
    public static final int C_CLOSE = 2;
    public static final int C_UNLOCK = 3;          // pin
    public static final int C_SET_PIN = 4;         // pin ("" = aucun)
    public static final int C_CONTACT_ADD = 5;     // numero ou nom, alias
    public static final int C_CONTACT_DEL = 6;     // numero
    public static final int C_CONTACT_EDIT = 7;    // numero, alias, favori
    public static final int C_DM_OPEN = 8;         // numero
    public static final int C_CHAT_OPEN = 9;       // chatId
    public static final int C_CHAT_OLDER = 10;     // chatId, id du plus ancien message connu
    public static final int C_CHAT_READ = 11;      // chatId
    public static final int C_SEND_TEXT = 12;      // chatId, texte
    public static final int C_SEND_PHOTO = 13;     // chatId, photoId
    public static final int C_VOICE_BEGIN = 14;    // chatId, octets au total
    public static final int C_VOICE_CHUNK = 15;    // octets
    public static final int C_VOICE_END = 16;
    public static final int C_VOICE_GET = 17;      // voiceId
    public static final int C_GROUP_NEW = 18;      // nom, numeros
    public static final int C_GROUP_ADD = 19;      // chatId, numero
    public static final int C_GROUP_KICK = 20;     // chatId, numero
    public static final int C_GROUP_LEAVE = 21;    // chatId
    public static final int C_GROUP_RENAME = 22;   // chatId, nom
    public static final int C_GROUP_ADMIN = 23;    // chatId, numero, admin
    public static final int C_PHOTO_BEGIN = 24;    // octets au total, largeur, hauteur
    public static final int C_PHOTO_CHUNK = 25;    // octets
    public static final int C_PHOTO_END = 26;
    public static final int C_PHOTO_GET = 27;      // photoId
    public static final int C_PHOTO_DEL = 28;      // photoId
    public static final int C_PHOTO_FAV = 29;      // photoId
    public static final int C_CALL_START = 30;     // numero (appel prive) ou chatId (groupe)
    public static final int C_CALL_ANSWER = 31;    // callId
    public static final int C_CALL_DECLINE = 32;   // callId
    public static final int C_CALL_HANGUP = 33;    // callId
    public static final int C_CALL_MODE = 34;      // callId, mode
    public static final int C_CALL_JOIN = 35;      // callId
    public static final int C_MSG_DEL = 36;        // chatId, msgId
    public static final int C_GROUP_CONTACTS = 37; // chatId : ajoute tous les membres du groupe aux contacts

    // ---- serveur -> client
    public static final int S_SNAP = 1;
    public static final int S_CHAT = 2;
    public static final int S_CHAT_MORE = 3;
    public static final int S_MSG = 4;
    public static final int S_PHOTO_DATA = 5;
    public static final int S_VOICE_DATA = 6;
    public static final int S_CALL = 7;
    public static final int S_TOAST = 8;
    public static final int S_PRESENCE = 9;
    public static final int S_MSG_GONE = 10;
    public static final int S_PHOTO_SAVED = 11;
    public static final int S_VOICE_SENT = 12;

    // ---- vue d'un appel (S_CALL)
    public static final int VIEW_NONE = 0;
    public static final int VIEW_INCOMING = 1;
    public static final int VIEW_OUTGOING = 2;
    public static final int VIEW_ACTIVE = 3;
    public static final int VIEW_JOINABLE = 4;

    // ---- etat d'un participant
    public static final int P_RINGING = 0;
    public static final int P_IN = 1;
    public static final int P_DECLINED = 2;
    public static final int P_LEFT = 3;
    public static final int P_MISSED = 4;

    // ---- modes de voix
    public static final int MODE_CLOSED = 0;
    public static final int MODE_NORMAL = 1;
    public static final int MODE_OPEN = 2;

    // ---- drapeaux de fonctionnalites (SNAP)
    public static final int F_CALLS = 1;
    public static final int F_GROUPS = 2;
    public static final int F_PHOTOS = 4;
    public static final int F_VOICE_MSG = 8;
    public static final int F_SVC = 16;

    /** Taille max d'un bloc de donnees dans un paquet client -> serveur (la limite vanilla est 32767 octets). */
    public static final int CHUNK = 24_000;
    public static final int MAX_TEXT = 300;
    public static final int MAX_NAME = 24;

    public static byte[] write(Consumer<FriendlyByteBuf> body) {
        FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.buffer());
        try {
            body.accept(b);
            byte[] out = new byte[b.readableBytes()];
            b.readBytes(out);
            return out;
        } finally {
            b.release();
        }
    }

    public static FriendlyByteBuf read(byte[] data) {
        return new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
    }
}
