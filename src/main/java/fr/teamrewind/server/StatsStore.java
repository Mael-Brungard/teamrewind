package fr.teamrewind.server;

import fr.teamrewind.TeamRewind;
import fr.teamrewind.stats.RunRecord;
import fr.teamrewind.stats.StatsCodec;
import fr.teamrewind.stats.StatsPayload;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Fichiers de l'historique, dans {@code <dossier du serveur>/teamrewind/}, donc HORS du dossier du monde :
 * ils survivent à la suppression du monde.
 *
 * history.json : toutes les runs terminées ; current.json : la run en cours (reprise si le serveur redémarre en pleine run).
 */
final class StatsStore {
    private StatsStore() {}

    static final int MAX_STORED_RUNS = 500;

    static Path dir(Path serverDir) {
        return serverDir.resolve("teamrewind");
    }

    static List<RunRecord> loadHistory(Path dir) {
        Path file = dir.resolve("history.json");
        if (!Files.isRegularFile(file)) return new ArrayList<>();
        try {
            StatsPayload p = StatsCodec.fromJson(Files.readString(file, StandardCharsets.UTF_8), StatsPayload.class);
            List<RunRecord> runs = p.runs == null ? new ArrayList<>() : new ArrayList<>(p.runs);
            for (RunRecord r : runs) r.sanitize();
            return runs;
        } catch (IOException | RuntimeException ex) {
            TeamRewind.LOGGER.error("[Team Rewind] Historique illisible ({}), copie conservee en .broken : {}", file, ex.toString());
            try {
                Files.move(file, dir.resolve("history.broken.json"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // tant pis
            }
            return new ArrayList<>();
        }
    }

    static void saveHistory(Path dir, List<RunRecord> runs) {
        StatsPayload p = new StatsPayload();
        p.history = true;
        p.runs = runs.size() > MAX_STORED_RUNS ? runs.subList(runs.size() - MAX_STORED_RUNS, runs.size()) : runs;
        write(dir.resolve("history.json"), StatsCodec.toJson(p));
    }

    static RunRecord loadCurrent(Path dir) {
        Path file = dir.resolve("current.json");
        if (!Files.isRegularFile(file)) return null;
        try {
            long age = System.currentTimeMillis() - Files.getLastModifiedTime(file).toMillis();
            if (age > 24L * 3600L * 1000L) return null; // trop vieux : c'etait une autre session
            RunRecord r = StatsCodec.fromJson(Files.readString(file, StandardCharsets.UTF_8), RunRecord.class);
            if (r != null) r.sanitize();
            return r;
        } catch (IOException | RuntimeException ex) {
            TeamRewind.LOGGER.warn("[Team Rewind] Run en cours illisible, on repart de zero : {}", ex.toString());
            return null;
        }
    }

    static void saveCurrent(Path dir, RunRecord run) {
        write(dir.resolve("current.json"), StatsCodec.toJson(run));
    }

    static void deleteCurrent(Path dir) {
        try {
            Files.deleteIfExists(dir.resolve("current.json"));
        } catch (IOException ignored) {
            // rien de plus a faire
        }
    }

    /** Ecrit dans un fichier temporaire puis le renomme : jamais de fichier a moitie ecrit. */
    private static void write(Path file, String content) {
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, content, StandardCharsets.UTF_8);
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicUnsupported) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            TeamRewind.LOGGER.error("[Team Rewind] Ecriture de {} impossible : {}", file, ex.toString());
        }
    }
}
