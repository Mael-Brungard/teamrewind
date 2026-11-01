package fr.teamrewind.client;

import fr.teamrewind.Config;
import fr.teamrewind.ModSounds;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.registries.RegistryObject;

/**
 * Sons d'interface : clics, survol, tampon, cloche... et la nappe angoissante qui tourne pendant les menus.
 * Tout passe par ici pour respecter les volumes de la config client.
 */
public final class UiSound {
    private UiSound() {}

    private static Object lastHover;
    private static AmbientLoop loop;

    // ------------------------------------------------------------------ sons ponctuels

    /** Joue un son d'interface (volume 0..1 avant le reglage de l'utilisateur). */
    public static void play(RegistryObject<SoundEvent> sound, float volume, float pitch) {
        float v = volume * Config.UI_VOLUME.get().floatValue();
        if (v <= 0.001F) return;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound.get(), pitch, Math.min(2.0F, v)));
    }

    public static void play(RegistryObject<SoundEvent> sound) {
        play(sound, 1.0F, 1.0F);
    }

    /** La voix du Directeur : meme chose que {@link #play}, avec en plus son propre reglage de volume. */
    public static void voice(RegistryObject<SoundEvent> sound, float volume, float pitch) {
        play(sound, volume * Config.DIRECTOR_VOLUME.get().floatValue(), pitch);
    }

    /** Pitch aleatoire autour de 1 : evite l'effet "meme son en boucle". */
    public static float jitter(float spread) {
        return 1.0F + (float) ((Math.random() * 2.0 - 1.0) * spread);
    }

    public static void click() {
        play(ModSounds.UI_CLICK, 0.9F, jitter(0.06F));
    }

    public static void tab() {
        play(ModSounds.UI_TAB, 0.8F, jitter(0.05F));
    }

    public static void back() {
        play(ModSounds.UI_BACK, 0.7F, jitter(0.04F));
    }

    public static void tick() {
        play(ModSounds.UI_TICK, 0.5F, jitter(0.2F));
    }

    // ------------------------------------------------------------------ survol

    /**
     * A appeler a chaque image avec une cle qui identifie l'element sous la souris (ou null).
     * Un petit tic est joue seulement quand la cle change.
     */
    public static void hover(Object key) {
        if (Objects.equals(key, lastHover)) return;
        lastHover = key;
        if (key != null) play(ModSounds.UI_HOVER, 0.5F, jitter(0.1F));
    }

    public static void resetHover() {
        lastHover = null;
    }

    // ------------------------------------------------------------------ nappe d'ambiance

    /** Lance (ou relance) la nappe : elle monte doucement. */
    public static void startAmbience() {
        if (Config.AMBIENCE_VOLUME.get() <= 0.001) return;
        if (loop != null && !loop.isStopped()) {
            loop.fade(false);
            return;
        }
        loop = new AmbientLoop();
        Minecraft.getInstance().getSoundManager().play(loop);
    }

    /** Fait disparaitre la nappe en fondu. */
    public static void stopAmbience() {
        if (loop != null) loop.fade(true);
    }

    private static final class AmbientLoop extends AbstractTickableSoundInstance {
        private boolean fadingOut;

        AmbientLoop() {
            super(ModSounds.AMB_DREAD.get(), SoundSource.MASTER, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0F;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        void fade(boolean out) {
            this.fadingOut = out;
        }

        @Override
        public void tick() {
            float target = fadingOut ? 0.0F : Config.AMBIENCE_VOLUME.get().floatValue();
            float step = fadingOut ? 0.03F : 0.012F;
            if (volume < target) volume = Math.min(target, volume + step);
            else if (volume > target) volume = Math.max(target, volume - step);
            if (fadingOut && volume <= 0.002F) stop();
        }
    }
}
