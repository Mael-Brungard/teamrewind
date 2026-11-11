package fr.teamrewind;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Les sons du mod. Les fichiers .ogg sont dans assets/teamrewind/sounds/ et declares dans sounds.json ;
 * les deux sont generes par tools/gen_sounds.py (synthese, aucun son externe).
 * Enregistres cote serveur ET client : le serveur peut en jouer (mort, depart, frayeurs).
 */
public final class ModSounds {
    private ModSounds() {}

    public static final DeferredRegister<SoundEvent> REGISTER =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, TeamRewind.MOD_ID);

    private static RegistryObject<SoundEvent> reg(String name) {
        return REGISTER.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(TeamRewind.MOD_ID, name)));
    }

    // ---- interface
    public static final RegistryObject<SoundEvent> UI_HOVER = reg("ui.hover");
    public static final RegistryObject<SoundEvent> UI_TICK = reg("ui.tick");
    public static final RegistryObject<SoundEvent> UI_CLICK = reg("ui.click");
    public static final RegistryObject<SoundEvent> UI_TAB = reg("ui.tab");
    public static final RegistryObject<SoundEvent> UI_BACK = reg("ui.back");
    public static final RegistryObject<SoundEvent> UI_QUEST = reg("ui.quest");
    public static final RegistryObject<SoundEvent> UI_FILTER = reg("ui.filter");
    public static final RegistryObject<SoundEvent> UI_VOTE = reg("ui.vote");
    public static final RegistryObject<SoundEvent> UI_VOTE_ALL = reg("ui.vote_all");
    public static final RegistryObject<SoundEvent> UI_PLAY = reg("ui.play");
    public static final RegistryObject<SoundEvent> UI_PAUSE = reg("ui.pause");
    public static final RegistryObject<SoundEvent> UI_SEEK = reg("ui.seek");
    public static final RegistryObject<SoundEvent> UI_SPEED = reg("ui.speed");
    public static final RegistryObject<SoundEvent> UI_TOAST = reg("ui.toast");
    public static final RegistryObject<SoundEvent> UI_ERROR = reg("ui.error");
    public static final RegistryObject<SoundEvent> UI_STAMP = reg("ui.stamp");
    public static final RegistryObject<SoundEvent> UI_STATIC = reg("ui.static");
    public static final RegistryObject<SoundEvent> UI_GLITCH = reg("ui.glitch");
    public static final RegistryObject<SoundEvent> UI_REC = reg("ui.rec");
    public static final RegistryObject<SoundEvent> UI_GRADE_GOOD = reg("ui.grade_good");
    public static final RegistryObject<SoundEvent> UI_GRADE_BAD = reg("ui.grade_bad");
    public static final RegistryObject<SoundEvent> UI_COUNTDOWN = reg("ui.countdown");

    // ---- ambiances
    public static final RegistryObject<SoundEvent> AMB_DREAD = reg("amb.dread");
    public static final RegistryObject<SoundEvent> AMB_HEARTBEAT = reg("amb.heartbeat");
    public static final RegistryObject<SoundEvent> AMB_BREATH = reg("amb.breath");
    public static final RegistryObject<SoundEvent> AMB_WHISPER = reg("amb.whisper");

    // ---- telephone
    public static final RegistryObject<SoundEvent> PHONE_RING = reg("phone.ring");
    public static final RegistryObject<SoundEvent> PHONE_RINGBACK = reg("phone.ringback");
    public static final RegistryObject<SoundEvent> PHONE_NOTIFY = reg("phone.notify");
    public static final RegistryObject<SoundEvent> PHONE_SEND = reg("phone.send");
    public static final RegistryObject<SoundEvent> PHONE_SHUTTER = reg("phone.shutter");
    public static final RegistryObject<SoundEvent> PHONE_PICKUP = reg("phone.pickup");
    public static final RegistryObject<SoundEvent> PHONE_HANGUP = reg("phone.hangup");
    public static final RegistryObject<SoundEvent> PHONE_KEY = reg("phone.key");

    // ---- frayeurs
    public static final RegistryObject<SoundEvent> SCARE_STINGER = reg("scare.stinger");
    public static final RegistryObject<SoundEvent> SCARE_SCREAM = reg("scare.scream");
    public static final RegistryObject<SoundEvent> SCARE_KNOCK = reg("scare.knock");
    public static final RegistryObject<SoundEvent> SCARE_STEPS = reg("scare.steps");
    public static final RegistryObject<SoundEvent> SCARE_DRAG = reg("scare.drag");
    public static final RegistryObject<SoundEvent> SCARE_MUSICBOX = reg("scare.musicbox");

    // ---- mort et monde
    public static final RegistryObject<SoundEvent> DEATH_FLATLINE = reg("death.flatline");
    public static final RegistryObject<SoundEvent> DEATH_STINGER = reg("death.stinger");
    public static final RegistryObject<SoundEvent> WORLD_AWAKEN = reg("world.awaken");
    public static final RegistryObject<SoundEvent> WORLD_RUMBLE = reg("world.rumble");

    // ---- le Directeur (voix, apparition)
    public static final RegistryObject<SoundEvent> DIRECTOR_BLIP = reg("director.blip");
    public static final RegistryObject<SoundEvent> DIRECTOR_LAUGH = reg("director.laugh");
    public static final RegistryObject<SoundEvent> DIRECTOR_APPEAR = reg("director.appear");
    public static final RegistryObject<SoundEvent> DIRECTOR_LEAVE = reg("director.leave");
}
