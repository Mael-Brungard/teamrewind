package fr.teamrewind.phone;

import javax.annotation.Nullable;

/** Point d'acces a la voix : reste null tant que Simple Voice Chat n'a pas initialise son plugin chez nous. */
public final class PhoneVoice {
    private PhoneVoice() {}

    @Nullable
    private static volatile VoiceBackend backend;

    @Nullable
    public static VoiceBackend get() {
        return backend;
    }

    static void set(@Nullable VoiceBackend b) {
        backend = b;
    }
}
