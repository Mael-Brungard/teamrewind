package fr.teamrewind.server;

import fr.teamrewind.Config;
import fr.teamrewind.ModSounds;
import fr.teamrewind.net.Net;
import fr.teamrewind.net.Packets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.RegistryObject;

/**
 * Le Directeur de la Peur : pendant la partie, il glisse de petites frayeurs a chaque joueur, au hasard.
 * Plus la vie de l'equipe est basse, plus elles sont frequentes. AUCUNE ne fait de degats :
 * bruits dans le dos, coups, boite a musique, ecran qui gresille, yeux dans le noir, faux messages, noirceur.
 * Tout est regle dans config/teamrewind-common.toml, section [horror].
 */
public final class FearDirector {
    private FearDirector() {}

    private static final Random RND = new Random();
    /** Tick (de PLAYING) de la prochaine frayeur de chaque joueur. */
    private static final Map<UUID, Long> NEXT = new HashMap<>();
    private static final Map<UUID, Integer> LAST = new HashMap<>();
    private static long clock;

    @FunctionalInterface
    private interface Action {
        void run(ServerPlayer p);
    }

    /** Une sorte de frayeur : intensite minimale, poids dans le tirage, et si elle depend des sons / du chat / de la noirceur. */
    private record Kind(int minIntensity, double weight, boolean needsSounds, boolean needsChat, boolean needsDark, Action action) {}

    private static final List<Kind> KINDS = new ArrayList<>();

    static {
        KINDS.add(new Kind(1, 3.0, true, false, false, p -> behind(p, ModSounds.SCARE_STEPS, 5.0 + RND.nextDouble() * 3.0, 1.0F, 1.0F)));
        KINDS.add(new Kind(1, 3.0, true, false, false, p -> behind(p, ModSounds.SCARE_KNOCK, 3.0 + RND.nextDouble() * 3.0, 1.0F, 0.95F + RND.nextFloat() * 0.1F)));
        KINDS.add(new Kind(1, 2.0, true, false, false, p -> behind(p, ModSounds.SCARE_DRAG, 7.0 + RND.nextDouble() * 3.0, 0.9F, 1.0F)));
        KINDS.add(new Kind(1, 2.0, true, false, false, p -> behind(p, ModSounds.SCARE_MUSICBOX, 9.0 + RND.nextDouble() * 3.0, 0.8F, 1.0F)));
        KINDS.add(new Kind(1, 2.0, false, false, false, p -> visual(p, Packets.ScareMsg.WHISPER, RND.nextInt(10))));
        KINDS.add(new Kind(1, 2.0, false, true, false, FearDirector::fakeChat));
        KINDS.add(new Kind(2, 2.0, false, false, false, p -> visual(p, Packets.ScareMsg.FLICKER, 0)));
        KINDS.add(new Kind(2, 2.0, false, false, false, p -> visual(p, Packets.ScareMsg.EYES, 0)));
        KINDS.add(new Kind(2, 1.5, false, false, false, p -> visual(p, Packets.ScareMsg.STATIC, 0)));
        KINDS.add(new Kind(2, 1.5, false, false, true, FearDirector::darkness));
        KINDS.add(new Kind(2, 1.0, false, false, false, p -> visual(p, Packets.ScareMsg.SHAKE, 0)));
        KINDS.add(new Kind(2, 1.0, true, false, false, p -> behind(p, ModSounds.SCARE_SCREAM, 11.0 + RND.nextDouble() * 3.0, 0.7F, 0.85F + RND.nextFloat() * 0.2F)));
        KINDS.add(new Kind(3, 1.2, false, false, false, p -> visual(p, Packets.ScareMsg.JUMP, 0)));
    }

    /** Nouvelle run ou fin de run : on repart de zero. */
    public static void reset() {
        NEXT.clear();
        LAST.clear();
        clock = 0L;
    }

    /** A appeler a chaque tick serveur pendant la partie. */
    public static void tick(MinecraftServer server) {
        if (!Config.SCARES_ENABLED.get()) return;
        clock++;
        if (clock % 20L != 0L) return;

        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) return;
        double frac = teamFraction(players);
        long now = clock;
        NEXT.keySet().removeIf(id -> players.stream().noneMatch(p -> p.getUUID().equals(id)));

        for (ServerPlayer p : players) {
            if (!eligible(p)) continue;
            Long due = NEXT.get(p.getUUID());
            if (due == null) { // premiere frayeur : jamais dans la minute qui suit le depart
                NEXT.put(p.getUUID(), now + 20L * 60L + delay(frac));
                continue;
            }
            if (now < due) continue;
            NEXT.put(p.getUUID(), now + delay(frac));
            scare(p);
        }
    }

    // ------------------------------------------------------------------ declenchement a la main

    /** Les frayeurs que /rewind scare sait declencher ("random" en tire une au hasard parmi les discretes). */
    public static final List<String> TYPES = List.of("screamer", "steps", "knock", "drag", "musicbox", "scream",
            "whisper", "chat", "flicker", "eyes", "static", "darkness", "shake", "random");

    /**
     * /rewind scare : declenche une frayeur precise sur un joueur, sans attendre le tirage au sort et quels que soient les
     * reglages de frayeurs de la config (c'est un op qui decide). Cote client, le screamer reste coupe par l'option
     * d'accessibilite reduceFlashing et par jumpscares = false.
     *
     * @return false si le type est inconnu
     */
    public static boolean trigger(ServerPlayer p, String type) {
        switch (type) {
            case "screamer" -> { // l'image-choc, un cri tout pres, et le sol qui tremble
                visual(p, Packets.ScareMsg.JUMP, 0);
                behind(p, ModSounds.SCARE_SCREAM, 1.5, 1.0F, 0.95F);
                visual(p, Packets.ScareMsg.SHAKE, 0);
            }
            case "steps" -> behind(p, ModSounds.SCARE_STEPS, 4.0, 1.0F, 1.0F);
            case "knock" -> behind(p, ModSounds.SCARE_KNOCK, 3.0, 1.0F, 1.0F);
            case "drag" -> behind(p, ModSounds.SCARE_DRAG, 6.0, 1.0F, 1.0F);
            case "musicbox" -> behind(p, ModSounds.SCARE_MUSICBOX, 8.0, 1.0F, 1.0F);
            case "scream" -> behind(p, ModSounds.SCARE_SCREAM, 9.0, 1.0F, 0.9F);
            case "whisper" -> visual(p, Packets.ScareMsg.WHISPER, RND.nextInt(10));
            case "chat" -> fakeChat(p);
            case "flicker" -> visual(p, Packets.ScareMsg.FLICKER, 0);
            case "eyes" -> visual(p, Packets.ScareMsg.EYES, 0);
            case "static" -> visual(p, Packets.ScareMsg.STATIC, 0);
            case "darkness" -> darkness(p);
            case "shake" -> visual(p, Packets.ScareMsg.SHAKE, 0);
            case "random" -> {
                String[] soft = {"steps", "knock", "drag", "musicbox", "whisper", "chat", "flicker", "eyes", "static", "shake"};
                return trigger(p, soft[RND.nextInt(soft.length)]);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ tirage

    private static boolean eligible(ServerPlayer p) {
        return !(p instanceof FakePlayer) && p.isAlive() && !p.isSpectator() && !p.isCreative();
    }

    /** Vie restante de l'equipe, entre 0 et 1. */
    private static double teamFraction(List<ServerPlayer> players) {
        if (SharedHealth.enabled() && SharedHealth.max() > 0.0F) {
            return Math.max(0.0, Math.min(1.0, SharedHealth.pool() / SharedHealth.max()));
        }
        double low = 1.0;
        for (ServerPlayer p : players) {
            if (p.getMaxHealth() > 0.0F) low = Math.min(low, p.getHealth() / p.getMaxHealth());
        }
        return Math.max(0.0, Math.min(1.0, low));
    }

    /** Delai (ticks) avant la prochaine frayeur : de {@code max} (vie pleine) a {@code min} (vie presque nulle). */
    private static long delay(double frac) {
        int min = Config.SCARE_MIN_SECONDS.get();
        int max = Math.max(min, Config.SCARE_MAX_SECONDS.get());
        double seconds = min + (max - min) * frac;
        seconds *= 0.65 + RND.nextDouble() * 0.7; // jamais deux fois le meme rythme
        if (Config.SCARE_INTENSITY.get() >= 3) seconds *= 0.7;
        return Math.max(20L * 15L, (long) (seconds * 20.0));
    }

    private static void scare(ServerPlayer p) {
        int intensity = Config.SCARE_INTENSITY.get();
        boolean sounds = Config.SCARE_SOUNDS.get();
        boolean chat = Config.SCARE_FAKE_CHAT.get();
        boolean dark = Config.SCARE_DARKNESS.get();

        List<Integer> pool = new ArrayList<>();
        double total = 0.0;
        for (int i = 0; i < KINDS.size(); i++) {
            Kind k = KINDS.get(i);
            if (k.minIntensity() > intensity) continue;
            if (k.needsSounds() && !sounds) continue;
            if (k.needsChat() && !chat) continue;
            if (k.needsDark() && !dark) continue;
            if (LAST.getOrDefault(p.getUUID(), -1) == i) continue; // pas deux fois la meme de suite
            pool.add(i);
            total += k.weight();
        }
        if (pool.isEmpty()) return;

        double roll = RND.nextDouble() * total;
        int chosen = pool.get(pool.size() - 1);
        for (int i : pool) {
            roll -= KINDS.get(i).weight();
            if (roll <= 0.0) {
                chosen = i;
                break;
            }
        }
        LAST.put(p.getUUID(), chosen);
        KINDS.get(chosen).action().run(p);
    }

    // ------------------------------------------------------------------ effets

    private static void visual(ServerPlayer p, int type, int param) {
        Net.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Packets.ScareMsg(type, param));
    }

    /** Un son positionnel derriere le joueur (avec un petit decalage de cote), jamais plus loin que la portee du son. */
    private static void behind(ServerPlayer p, RegistryObject<SoundEvent> sound, double dist, float volume, float pitch) {
        Vec3 look = p.getLookAngle();
        Vec3 flat = new Vec3(look.x, 0.0, look.z);
        if (flat.lengthSqr() < 1.0e-4) flat = new Vec3(0.0, 0.0, 1.0);
        flat = flat.normalize();
        Vec3 right = new Vec3(-flat.z, 0.0, flat.x);
        Vec3 pos = p.position().subtract(flat.scale(dist)).add(right.scale((RND.nextDouble() - 0.5) * 3.0));
        p.connection.send(new ClientboundSoundPacket(Holder.direct(sound.get()), SoundSource.AMBIENT,
                pos.x, pos.y + 0.3, pos.z, volume, pitch, RND.nextLong()));
    }

    private static void fakeChat(ServerPlayer p) {
        Component line = Component.translatable("teamrewind.scare.chat." + RND.nextInt(8)).withStyle(ChatFormatting.WHITE);
        Component name = Component.literal("???").withStyle(ChatFormatting.OBFUSCATED);
        p.sendSystemMessage(Component.translatable("chat.type.text", name, line));
    }

    /** La noirceur du Warden, quelques secondes, et jamais quand un monstre rode a proximite. */
    private static void darkness(ServerPlayer p) {
        boolean hostile = !p.level().getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(24.0), Monster::isAlive).isEmpty();
        if (hostile) {
            visual(p, Packets.ScareMsg.FLICKER, 0); // a defaut : un simple vacillement
            return;
        }
        int ticks = 80 + RND.nextInt(80) + (Config.SCARE_INTENSITY.get() >= 3 ? 100 : 0);
        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, ticks, 0, false, false, false));
        visual(p, Packets.ScareMsg.WHISPER, RND.nextInt(10));
    }
}
