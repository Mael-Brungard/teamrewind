package fr.teamrewind.server;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Vide (ou archive) le contenu du dossier du monde, avec des garde-fous pour ne jamais effacer autre chose.
 * Le dossier du monde lui-meme est conserve, ainsi que les sous-dossiers "preserves" (datapacks, serverconfig...).
 */
final class WorldWiper {
    private WorldWiper() {}

    static void wipe(Path serverDir, Path worldDir, boolean archive, Collection<? extends String> preserved) throws IOException {
        Path root = serverDir.toAbsolutePath().normalize();
        Path world = worldDir.toAbsolutePath().normalize();

        if (world.equals(root) || !world.startsWith(root)) {
            throw new IOException("Refus : le dossier du monde (" + world + ") n'est pas un sous-dossier du serveur (" + root + ")");
        }
        if (!Files.isRegularFile(world.resolve("level.dat"))) {
            throw new IOException("Refus : pas de level.dat dans " + world + ", ce n'est pas un monde Minecraft");
        }

        Set<String> keep = new HashSet<>();
        for (String name : preserved) {
            if (isSafeName(name)) keep.add(name.toLowerCase(Locale.ROOT));
        }

        // On liste d'abord : on ne supprime pas pendant qu'on parcourt le dossier.
        List<Path> targets = new ArrayList<>();
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(world)) {
            for (Path entry : entries) {
                if (!keep.contains(entry.getFileName().toString().toLowerCase(Locale.ROOT))) targets.add(entry);
            }
        }

        Path dest = null;
        if (archive) {
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
            dest = root.resolve("rewind-archive").resolve(world.getFileName() + "-" + stamp);
            Files.createDirectories(dest);
        }

        for (Path target : targets) {
            if (archive) {
                Files.move(target, dest.resolve(target.getFileName().toString()));
            } else {
                deleteRecursively(target);
            }
        }
    }

    /** Un nom de dossier simple : pas de separateur, pas de "." ni "..". */
    private static boolean isSafeName(String name) {
        return name != null
                && !name.isBlank()
                && !name.equals(".")
                && !name.equals("..")
                && name.indexOf('/') < 0
                && name.indexOf('\\') < 0;
    }

    private static void deleteRecursively(Path path) throws IOException {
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
