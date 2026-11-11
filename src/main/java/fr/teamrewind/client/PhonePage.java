package fr.teamrewind.client;

import net.minecraft.client.gui.GuiGraphics;

/** Une page de l'ecran du telephone. Les coordonnees sont celles de la page : (0,0) en haut a gauche, largeur {@link PhoneScreen#PW}. */
abstract class PhonePage {
    /** Titre dans la barre d'en-tete ; null = la page dessine son en-tete elle-meme. */
    abstract String title();

    /** Appelee quand la page s'affiche (premiere fois ou retour). */
    void opened(PhoneScreen s) { }

    /** Appelee quand la page est quittee (fermeture ou autre page poussee dessus). */
    void closed(PhoneScreen s) { }

    abstract void render(PhoneScreen s, GuiGraphics g, int mx, int my);

    boolean key(PhoneScreen s, int keyCode) {
        return false;
    }

    /** Caractere tape alors qu'aucun champ n'a le focus (clavier numerique, par exemple). */
    boolean typed(PhoneScreen s, char c) {
        return false;
    }

    boolean scroll(PhoneScreen s, double mx, double my, double delta) {
        return false;
    }

    /** Les donnees du serveur ont change : la page peut se remettre a jour. */
    void refresh(PhoneScreen s) { }

    /** Page "racine" : le bouton retour ramene a l'accueil et non a la page precedente. */
    boolean isRoot() {
        return false;
    }
}
