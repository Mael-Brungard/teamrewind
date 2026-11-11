package fr.teamrewind.client;

import fr.teamrewind.Config;
import fr.teamrewind.ModSounds;
import fr.teamrewind.phone.PhoneProto;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.registries.RegistryObject;

/** Sonneries : la sonnerie d'un appel entrant, et la tonalite d'attente de celui qui appelle. */
final class PhoneAudio {
    private PhoneAudio() {}

    private static Loop ring;
    private static Loop back;

    /** A rappeler quand l'etat de l'appel change. */
    static void update() {
        ClientPhone.CallInfo c = ClientPhone.call;
        ring = sync(ring, c != null && c.view == PhoneProto.VIEW_INCOMING, ModSounds.PHONE_RING, 1.0F);
        back = sync(back, c != null && c.view == PhoneProto.VIEW_OUTGOING, ModSounds.PHONE_RINGBACK, 0.7F);
    }

    private static Loop sync(Loop cur, boolean want, RegistryObject<SoundEvent> sound, float volume) {
        if (want) {
            if (cur == null || cur.isStopped()) {
                cur = new Loop(sound.get(), volume);
                Minecraft.getInstance().getSoundManager().play(cur);
            }
        } else if (cur != null) {
            cur.kill();
            cur = null;
        }
        return cur;
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        private boolean dead;

        Loop(SoundEvent event, float volume) {
            super(event, SoundSource.MASTER, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = volume * Math.max(0.35F, Config.UI_VOLUME.get().floatValue());
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        void kill() {
            dead = true;
        }

        @Override
        public void tick() {
            if (dead) stop();
        }
    }
}
