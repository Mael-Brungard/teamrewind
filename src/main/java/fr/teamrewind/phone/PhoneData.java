package fr.teamrewind.phone;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Les donnees du telephone (serialisees en JSON, hors du monde : elles survivent aux resets). */
public final class PhoneData {
    private PhoneData() {}

    public static final int KIND_TEXT = 0;
    public static final int KIND_IMAGE = 1;
    public static final int KIND_VOICE = 2;
    public static final int KIND_SYSTEM = 3;

    /** Un joueur : un numero fixe, un code facultatif, ses contacts. */
    public static final class Account {
        public String uuid = "";
        public String name = "";
        public String number = "";
        public String pin = "";
        public long created;
        public List<Contact> contacts = new ArrayList<>();
        /** chatId -> messages non lus */
        public Map<String, Integer> unread = new HashMap<>();

        public Contact contact(String number) {
            for (Contact c : contacts) if (c.number.equals(number)) return c;
            return null;
        }
    }

    public static final class Contact {
        public String number = "";
        public String alias = "";
        public boolean fav;
    }

    public static final class Chat {
        public String id = "";
        public boolean group;
        public String name = "";
        public String creator = "";
        public long created;
        public long lastTime;
        public List<String> members = new ArrayList<>();
        public List<String> admins = new ArrayList<>();
        public List<Msg> msgs = new ArrayList<>();
    }

    public static final class Msg {
        public long id;
        public String from = "";
        public long time;
        public int kind;
        public String text = "";
        public long ref;
        public int dur;
    }

    public static final class Photo {
        public long id;
        public String owner = "";
        public long time;
        public int w;
        public int h;
        public int bytes;
        public boolean fav;
        /** false = supprimee de la galerie, mais encore visible dans les conversations ou elle a ete envoyee. */
        public boolean gallery = true;
    }

    public static final class Voice {
        public long id;
        public String owner = "";
        public long time;
        public int bytes;
    }

    /** Le fichier JSON complet. */
    public static final class Root {
        public int version = 1;
        public long nextId = 1;
        public List<Account> accounts = new ArrayList<>();
        public List<Chat> chats = new ArrayList<>();
        public List<Photo> photos = new ArrayList<>();
        public List<Voice> voices = new ArrayList<>();
    }
}
