package fr.teamrewind.stats;

/** Origine des dégâts subis : sert aux statistiques et aux couleurs des barres. */
public enum Cause {
    MOB("mob", 0xFFE5484D),
    PLAYER("player", 0xFFE056FD),
    PROJECTILE("projectile", 0xFFFF9F43),
    EXPLOSION("explosion", 0xFFFFD43B),
    FIRE("fire", 0xFFFF6B3D),
    FALL("fall", 0xFF4DABF7),
    DROWN("drown", 0xFF2EC4B6),
    VOID("void", 0xFF5B4B8A),
    STARVE("starve", 0xFF8BC34A),
    OTHER("other", 0xFF9AA3B2);

    public static final Cause[] VALUES = values();

    public final String key;
    public final int color;

    Cause(String key, int color) {
        this.key = key;
        this.color = color;
    }
}
