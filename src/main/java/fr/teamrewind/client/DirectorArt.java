package fr.teamrewind.client;

/**
 * Portrait pixel-art du Directeur de la Peur (24 x 30). GENERE par tools/gen_director_art.py : ne pas modifier a la main.
 * Chaque lettre est une couleur (voir {@link #color}), '.' = transparent.
 */
final class DirectorArt {
    private DirectorArt() {}

    static final int W = 24;
    static final int H = 30;

    /** Le visage, sans bouche ni pupilles. */
    static final String[] BASE = {
            "..................H.....",
            "...H...H.hmMm.h.H.H.H...",
            ".H.H.H.h.MWMMM..h.h.H...",
            ".H.h.HhSmWMKMMmh.hH.H.H.",
            ".H.H.HHSmMMKMMmssH..hHH.",
            "...HHmNmmMMMMMmmNmNHHh..",
            "H..HSNNNNmmMmmNNNNNHHHh.",
            ".HHhSSSSSSSSSSSsssKhHHHh",
            "..HHSKKSSSSSSSSsKKsHhH..",
            "HhHHSSSKKSSSSSKKsssHHhHH",
            "HHhHSSGGGKKSSGKLLGsHHHh.",
            "H.HSSGLLLGSSGLWWWLGsHH.h",
            "hHSSSGWWWLGGGWWWWKKssHH.",
            "..SSGGWWWWGSGWWWWWGGs.H.",
            ".H.SSGlWWlGSGWWWWLrs.Hh.",
            "HHH.SRGlGGSsSGLWKGrK.H..",
            "h..HRrsSSSSssSGGKsrKR...",
            "...H.SsSSSKssKSsKr.K....",
            ".....SSsSSSSSSSsKr.K....",
            "......SSSSSSSSSssr......",
            ".......SSSSSSSSs........",
            "........RSSSSSS.........",
            "........rSSSSS..........",
            "..........ssss..........",
            ".........PPNNRP.........",
            "......CCCPRNNrPRc.......",
            ".....CCRCNNNNNCrRc......",
            "...CCCCCCCNNNCCccRcc....",
            ".CCCCCCCCCCCRCCCcRcccc..",
            "CCCCCCCCCCCCCCCCCcRccccc"
    };

    /** Trois bouches : 0 = sourire fige, 1 = mi-ouverte, 2 = grande ouverte. Se dessinent par-dessus BASE. */
    static final String[][] MOUTH = {
        {
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            ".....K............K.....",
            "......KKKrrrrrrKKK......",
            ".......KYWYWYWYWK.......",
            "........KKKKKKKK........",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................"
        },
        {
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "......KKKKKKKKKKKK......",
            ".......rYWYWYWYWr.......",
            ".......rrRRRRRRrr.......",
            "........KKKKKKKK........",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................"
        },
        {
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "......KKKKKKKKKKKK......",
            "......K.YWYWYWYW.K......",
            "......KrrrrrrrrrrK......",
            ".......rrRRRRRRrr.......",
            ".......rrRRRRRRrr.......",
            ".......KKYKYKYKKK.......",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................",
            "........................"
        }
    };

    /** Couleur ARGB d'une lettre, 0 pour une lettre inconnue / transparente. */
    static int color(char c) {
        return switch (c) {
            case 'C' -> 0xFFCECABD;
            case 'E' -> 0xFFFF3A3A;
            case 'G' -> 0xFFBE9846;
            case 'H' -> 0xFFD6D2DE;
            case 'K' -> 0xFF0B080C;
            case 'L' -> 0xFF96D8C8;
            case 'M' -> 0xFFCED6E0;
            case 'N' -> 0xFF221C28;
            case 'P' -> 0xFF1E3C30;
            case 'R' -> 0xFFB3121B;
            case 'S' -> 0xFFB2C0A0;
            case 'W' -> 0xFFEDE4D0;
            case 'Y' -> 0xFFE2D082;
            case 'Z' -> 0xFF463C54;
            case 'c' -> 0xFF8A867E;
            case 'g' -> 0xFF785C28;
            case 'h' -> 0xFF8C869C;
            case 'l' -> 0xFF56968C;
            case 'm' -> 0xFF828C9C;
            case 'r' -> 0xFF5C0A11;
            case 's' -> 0xFF78866A;
            default -> 0;
        };
    }
}
