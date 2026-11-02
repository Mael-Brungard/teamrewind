package fr.teamrewind.server;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.teamrewind.Config;
import fr.teamrewind.ModSounds;
import fr.teamrewind.TeamRewind;
import fr.teamrewind.stats.StatsCodec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Le telephone du mod CrazyPhone ("crazyphone:crazy_phone"), sans dependance de compilation : on ne touche qu'a
 * son objet, a ses fichiers de donnees et a sa commande.
 *
 * <ul>
 *   <li><b>Obligatoire</b> : chaque joueur a toujours un telephone dans l'inventaire. S'il le perd, le Directeur lui en
 *       rend un, avec le meme numero.</li>
 *   <li><b>Garde au reset</b> : CrazyPhone range tout (numeros, contacts, groupes, conversations, photos) dans le dossier
 *       {@code data/} du monde, que le reset vide. Juste avant l'effacement on copie ces fichiers dans
 *       {@code teamrewind/crazyphone/}, et au demarrage du monde neuf (avant son chargement) on les remet.</li>
 *   <li><b>Numeros</b> : l'objet porte le numero ({@code number}) et le proprietaire ({@code uuid}) dans son NBT. On retient
 *       "joueur -> numero" dans {@code numbers.json}, et a defaut on lit le registre de CrazyPhone.</li>
 * </ul>
 */
public final class PhoneKeeper {
    private PhoneKeeper() {}

    private static final ResourceLocation PHONE_ID = new ResourceLocation("crazyphone", "crazy_phone");
    private static final String MOD_PREFIX = "crazyphone";
    private static final String DIR = "crazyphone";
    private static final String FILES = "files";
    private static final String NUMBERS_FILE = "numbers.json";
    private static final String RESTORE_MARKER = "restore.flag";

    /** Un telephone vole / perdu de trop : au-dela, on arrete de le rendre (securite contre une boucle d'objets). */
    private static final int MAX_RETURNS_PER_RUN = 4;
    private static final int CHECK_TICKS = 40;
    private static final int MISSING_SECONDS_BEFORE_RETURN = 10;

    static final class Store {
        public int version = 1;
        /** UUID du joueur (texte) -> numero de son telephone. */
        public Map<String, String> numbers = new LinkedHashMap<>();
        /** UUID du joueur (texte) -> copie exacte du telephone (NBT en texte : numero, nom, mot de passe, skin...). */
        public Map<String, String> tags = new LinkedHashMap<>();
    }

    private static Store store = new Store();
    private static boolean dirty;
    private static int sinceCheck;
    private static int sinceSave;
    private static MinecraftServer server;
    /** Secondes depuis lesquelles le joueur n'a pas de telephone. */
    private static final Map<UUID, Integer> MISSING = new HashMap<>();
    private static final Map<UUID, Integer> RETURNS = new HashMap<>();
    /** Les joueurs qui ont eu leur telephone au moins une fois pendant cette run (pour le texte : donne ou rendu). */
    private static final Set<UUID> HAD = new HashSet<>();

    // ------------------------------------------------------------------ disponibilite

    @Nullable
    static Item phoneItem() {
        return ForgeRegistries.ITEMS.containsKey(PHONE_ID) ? ForgeRegistries.ITEMS.getValue(PHONE_ID) : null;
    }

    /** CrazyPhone est installe et l'integration est activee. */
    public static boolean active() {
        return Config.PHONE_ENABLED.get() && phoneItem() != null;
    }

    private static Path root(Path serverDir) {
        return StatsStore.dir(serverDir).resolve(DIR);
    }

    // ------------------------------------------------------------------ cycle de vie

    /** Avant le chargement du monde : remet les donnees gardees au reset dans le dossier data/ du monde neuf. */
    static void onAboutToStart(MinecraftServer srv) {
        try {
            Path root = root(srv.getServerDirectory().toPath());
            Path marker = root.resolve(RESTORE_MARKER);
            if (!Files.isRegularFile(marker)) return;
            Path world = srv.getWorldPath(LevelResource.ROOT);
            Path files = root.resolve(FILES);
            // Un monde qui a deja son level.dat n'a pas ete vide (reset rate) : ses donnees sont les plus recentes.
            if (Config.PHONE_KEEP.get() && Files.isDirectory(files) && !Files.exists(world.resolve("level.dat"))) {
                Path data = world.resolve("data");
                Files.createDirectories(data);
                int n = 0;
                try (DirectoryStream<Path> entries = Files.newDirectoryStream(files)) {
                    for (Path entry : entries) {
                        copyTree(entry, data.resolve(entry.getFileName().toString()));
                        n++;
                    }
                }
                TeamRewind.LOGGER.info("[Team Rewind] Telephone : {} fichier(s) de CrazyPhone remis dans le monde neuf.", n);
            }
            Files.deleteIfExists(marker);
        } catch (IOException | RuntimeException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Telephone : restauration impossible ({}).", ex.toString());
        }
    }

    static void onServerStarting(MinecraftServer srv) {
        server = srv;
        MISSING.clear();
        RETURNS.clear();
        HAD.clear();
        sinceCheck = 0;
        sinceSave = 0;
        store = new Store();
        dirty = false;
        if (active()) {
            int n = registryCount(srv);
            TeamRewind.LOGGER.info("[Team Rewind] Telephone : le registre CrazyPhone de ce monde contient {} numero(s).", n);
        }
        Path file = root(srv.getServerDirectory().toPath()).resolve(NUMBERS_FILE);
        if (!Files.isRegularFile(file)) return;
        try {
            Store s = StatsCodec.fromJson(Files.readString(file, StandardCharsets.UTF_8), Store.class);
            if (s != null) {
                if (s.numbers == null) s.numbers = new LinkedHashMap<>();
                if (s.tags == null) s.tags = new LinkedHashMap<>();
                store = s;
            }
        } catch (IOException | RuntimeException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Telephone : numbers.json illisible, on repart de zero ({}).", ex.toString());
        }
    }

    /** Le serveur s'arrete (reset compris) : dernier releve des numeros, tant que les joueurs sont encore la. */
    static void onServerStopping(MinecraftServer srv) {
        if (!active()) return;
        Item item = phoneItem();
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
            if (p instanceof FakePlayer) continue;
            ItemStack phone = findPhone(p, item);
            if (phone != null) record(p, phone);
        }
        saveNumbers(srv.getServerDirectory().toPath());
        server = null;
    }

    /** Apres l'arret du monde, avant son effacement : copie les donnees de CrazyPhone hors du monde. Ne leve jamais d'exception. */
    static void backup(Path serverDir, Path worldDir) {
        if (!Config.PHONE_KEEP.get()) return;
        try {
            Path data = worldDir.resolve("data");
            if (!Files.isDirectory(data)) return;
            Path root = root(serverDir);
            Path files = root.resolve(FILES);
            deleteTree(files); // la sauvegarde precedente n'a plus d'interet
            Files.createDirectories(files);
            int n = 0;
            try (DirectoryStream<Path> entries = Files.newDirectoryStream(data)) {
                for (Path entry : entries) {
                    if (!entry.getFileName().toString().toLowerCase(Locale.ROOT).startsWith(MOD_PREFIX)) continue;
                    copyTree(entry, files.resolve(entry.getFileName().toString()));
                    n++;
                }
            }
            if (n > 0) {
                Files.writeString(root.resolve(RESTORE_MARKER), "restore", StandardCharsets.UTF_8);
                TeamRewind.LOGGER.info("[Team Rewind] Telephone : {} fichier(s) de CrazyPhone gardes avant le reset.", n);
            }
        } catch (IOException | RuntimeException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Telephone : sauvegarde impossible, le telephone repartira de zero ({}).", ex.toString());
        }
    }

    // ------------------------------------------------------------------ pendant la partie

    /** Un joueur vient d'arriver en pleine partie : son telephone lui est rendu dans les secondes qui suivent. */
    public static void onLogin(ServerPlayer p) {
        if (p instanceof FakePlayer) return;
        MISSING.put(p.getUUID(), MISSING_SECONDS_BEFORE_RETURN - 2);
    }

    /** Nouvelle run : tout le monde est verifie tout de suite et le compteur de telephones rendus repart de zero. */
    public static void onNewRun() {
        RETURNS.clear();
        HAD.clear();
        if (server != null) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (!(p instanceof FakePlayer)) MISSING.put(p.getUUID(), MISSING_SECONDS_BEFORE_RETURN);
            }
        }
        sinceCheck = CHECK_TICKS; // verification au prochain tick
    }

    /** A chaque tick de la partie. */
    public static void tick(MinecraftServer srv) {
        if (++sinceCheck < CHECK_TICKS) return;
        sinceCheck = 0;
        if (!active()) return;
        Item item = phoneItem();

        for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
            if (p instanceof FakePlayer || p.isSpectator() || !p.isAlive()) continue;
            ItemStack phone = findPhone(p, item);
            if (phone != null) {
                record(p, phone);
                MISSING.remove(p.getUUID());
                HAD.add(p.getUUID());
                continue;
            }
            if (!Config.PHONE_REQUIRED.get()) continue;
            int missing = MISSING.merge(p.getUUID(), 2, Integer::sum);
            if (missing < MISSING_SECONDS_BEFORE_RETURN) continue;
            MISSING.remove(p.getUUID());
            int returned = RETURNS.merge(p.getUUID(), 1, Integer::sum);
            if (returned > MAX_RETURNS_PER_RUN) continue;
            giveBack(srv, p, item, HAD.contains(p.getUUID()));
        }

        sinceSave += CHECK_TICKS;
        if (dirty && sinceSave >= 20 * 60) {
            sinceSave = 0;
            saveNumbers(srv.getServerDirectory().toPath());
        }
    }

    /** Cherche un telephone sur le joueur : inventaire, main gauche, armure, ou curseur. Celui qui est a lui passe en premier. */
    @Nullable
    private static ItemStack findPhone(ServerPlayer p, Item item) {
        Inventory inv = p.getInventory();
        ItemStack other = null;
        for (ItemStack s : inv.items) {
            if (!s.is(item)) continue;
            if (isMine(p, s)) return s;
            other = s;
        }
        for (ItemStack s : inv.offhand) {
            if (!s.is(item)) continue;
            if (isMine(p, s)) return s;
            other = s;
        }
        for (ItemStack s : inv.armor) {
            if (!s.is(item)) continue;
            if (isMine(p, s)) return s;
            other = s;
        }
        ItemStack carried = p.containerMenu.getCarried();
        if (carried.is(item)) {
            if (isMine(p, carried)) return carried;
            other = carried;
        }
        return other;
    }

    private static String norm(String uuid) {
        return uuid.replace("-", "").toLowerCase(Locale.ROOT);
    }

    /** Vrai si le telephone est a ce joueur, ou n'est a personne (telephone vierge). */
    private static boolean isMine(ServerPlayer p, ItemStack phone) {
        CompoundTag tag = phone.getTag();
        if (tag == null) return true;
        String owner = tag.getString("uuid");
        return owner.isEmpty() || norm(owner).equals(norm(p.getStringUUID()));
    }

    /** Retient le numero du telephone d'un joueur (seulement si le telephone est bien a lui). */
    private static void record(ServerPlayer p, ItemStack phone) {
        CompoundTag tag = phone.getTag();
        if (tag == null || !isMine(p, phone)) return;
        String number = tag.getString("number");
        if (number.isEmpty()) return;
        String old = store.numbers.put(p.getStringUUID(), number);
        String snapshot = tag.toString();
        String oldSnapshot = store.tags.put(p.getStringUUID(), snapshot);
        if (!number.equals(old) || !snapshot.equals(oldSnapshot)) dirty = true;
    }

    // ------------------------------------------------------------------ rendre le telephone

    /** Le numero de ce joueur : celui qu'on a retenu, a defaut celui du registre de CrazyPhone ; null si inconnu. */
    @Nullable
    private static String numberOf(MinecraftServer srv, ServerPlayer p) {
        String known = store.numbers.get(p.getStringUUID());
        if (known != null && !known.isEmpty()) return known;
        return scanRegistry(srv, p.getStringUUID());
    }

    /** Lit le registre de CrazyPhone (fichier du monde) pour trouver le telephone enregistre au nom de ce joueur. */
    @Nullable
    private static String scanRegistry(MinecraftServer srv, String uuid) {
        Path file = srv.getWorldPath(LevelResource.ROOT).resolve("data").resolve("crazyphone_registry.dat");
        if (!Files.isRegularFile(file)) return null;
        try {
            CompoundTag root = NbtIo.readCompressed(file.toFile());
            CompoundTag phones = root.getCompound("data").getCompound("phones");
            for (String number : phones.getAllKeys()) {
                if (norm(phones.getCompound(number).getString("uuid")).equals(norm(uuid))) return number;
            }
        } catch (IOException | RuntimeException ex) {
            TeamRewind.LOGGER.debug("[Team Rewind] Telephone : registre illisible ({}).", ex.toString());
        }
        return null;
    }

    /** Nombre de telephones enregistres dans le registre de CrazyPhone du monde (-1 : pas de registre). */
    private static int registryCount(MinecraftServer srv) {
        Path file = srv.getWorldPath(LevelResource.ROOT).resolve("data").resolve("crazyphone_registry.dat");
        if (!Files.isRegularFile(file)) return -1;
        try {
            CompoundTag root = NbtIo.readCompressed(file.toFile());
            return root.getCompound("data").getCompound("phones").getAllKeys().size();
        } catch (IOException | RuntimeException ex) {
            return -1;
        }
    }

    /** Un nombre "mot" que la commande de CrazyPhone accepte sans guillemets. */
    private static boolean isWord(String number) {
        if (number.isEmpty()) return false;
        for (int i = 0; i < number.length(); i++) {
            char c = number.charAt(i);
            boolean ok = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '_' || c == '-' || c == '.' || c == '+';
            if (!ok) return false;
        }
        return true;
    }

    /**
     * Donne au joueur son telephone, avec son numero. Trois essais, dans l'ordre :
     * <ol>
     *   <li>la commande de CrazyPhone ({@code /crazyphone give <numero>}), qui recharge les donnees du registre ; on verifie
     *       que le telephone obtenu porte bien ce numero (sinon le registre ne le connaissait pas : il est vierge et on le retire) ;</li>
     *   <li>la copie exacte du telephone qu'on avait retenue (meme numero, meme nom, meme mot de passe, meme skin) ;</li>
     *   <li>en dernier recours, un telephone vierge a configurer.</li>
     * </ol>
     */
    private static void giveBack(MinecraftServer srv, ServerPlayer p, Item item, boolean returning) {
        String number = numberOf(srv, p);
        String how = null;
        if (number != null && isWord(number)) {
            try {
                CommandSourceStack source = p.createCommandSourceStack().withPermission(4).withSuppressedOutput();
                srv.getCommands().getDispatcher().execute("crazyphone give " + number, source);
                ItemStack got = findPhone(p, item);
                CompoundTag gotTag = got != null ? got.getTag() : null;
                if (gotTag != null && number.equals(gotTag.getString("number"))) {
                    how = "commande";
                } else if (got != null) {
                    p.getInventory().removeItem(got); // telephone vierge : on n'en veut pas, la copie est meilleure
                }
            } catch (CommandSyntaxException | RuntimeException ex) {
                TeamRewind.LOGGER.warn("[Team Rewind] Telephone : /crazyphone give {} a echoue ({}).", number, ex.toString());
            }
        }
        if (how == null && giveSnapshot(p, item)) how = "copie";
        if (how == null) {
            Rewards.giveOrDrop(p, new ItemStack(item));
            how = "vierge";
        }
        TeamRewind.LOGGER.info("[Team Rewind] Telephone rendu a {} (numero {}, methode : {}).",
                p.getGameProfile().getName(), number != null ? number : "inconnu", how);
        p.playNotifySound(ModSounds.UI_TOAST.get(), SoundSource.MASTER, 0.8F, 1.0F);
        p.sendSystemMessage(Component.translatable(returning ? "teamrewind.phone.returned" : "teamrewind.phone.given")
                .withStyle(ChatFormatting.GRAY));
    }

    /** Redonne le telephone tel qu'on l'avait vu (copie du NBT). Faux s'il n'y en a pas ou si elle est illisible. */
    private static boolean giveSnapshot(ServerPlayer p, Item item) {
        String snapshot = store.tags.get(p.getStringUUID());
        if (snapshot == null || snapshot.isEmpty()) return false;
        try {
            CompoundTag tag = TagParser.parseTag(snapshot);
            if (tag.getString("number").isEmpty()) return false;
            ItemStack stack = new ItemStack(item);
            stack.setTag(tag);
            Rewards.giveOrDrop(p, stack);
            return true;
        } catch (CommandSyntaxException | RuntimeException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Telephone : copie illisible pour {} ({}).", p.getGameProfile().getName(), ex.toString());
            return false;
        }
    }

    // ------------------------------------------------------------------ fichiers

    private static void saveNumbers(Path serverDir) {
        dirty = false;
        try {
            Path dir = root(serverDir);
            Files.createDirectories(dir);
            Path file = dir.resolve(NUMBERS_FILE);
            Path tmp = file.resolveSibling(NUMBERS_FILE + ".tmp");
            Files.writeString(tmp, StatsCodec.toJson(store), StandardCharsets.UTF_8);
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicUnsupported) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Telephone : numbers.json non ecrit ({}).", ex.toString());
        }
    }

    /** Copie un fichier, ou un dossier et tout ce qu'il contient. */
    private static void copyTree(Path from, Path to) throws IOException {
        if (!Files.isDirectory(from)) {
            if (to.getParent() != null) Files.createDirectories(to.getParent());
            Files.copy(from, to, StandardCopyOption.REPLACE_EXISTING);
            return;
        }
        Files.walkFileTree(from, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Files.createDirectories(to.resolve(from.relativize(dir).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.copy(file, to.resolve(from.relativize(file).toString()), StandardCopyOption.REPLACE_EXISTING);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void deleteTree(Path path) throws IOException {
        if (!Files.exists(path)) return;
        Files.walkFileTree(path, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                if (exc != null) throw exc;
                Files.delete(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
