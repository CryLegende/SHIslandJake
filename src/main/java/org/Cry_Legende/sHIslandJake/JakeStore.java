package org.Cry_Legende.sHIslandJake;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * jakes.yml : un Jake par île. Le fichier est réécrit en entier, hors du fil principal, quelques secondes après
 * une modification ; on passe par un fichier temporaire renommé, un arrêt brutal laisse donc l'ancienne version. Les
 * autres petits fichiers du plugin s'écrivent sur le même fil, de la même façon ({@link #ecrire}).
 */
final class JakeStore {

    /** Contenu lu au démarrage. */
    record Loaded(List<JakeData> jakes) {
    }

    private final File file;
    private final Logger log;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "SHIslandJake-ecriture");
        thread.setDaemon(true);
        return thread;
    });
    private boolean dirty;

    JakeStore(File folder, Logger log) {
        this.file = new File(folder, "jakes.yml");
        this.log = log;
    }

    /**
     * Le fichier est lu ligne par ligne tant qu'il a la forme que le plugin écrit (quelques millisecondes pour des
     * milliers d'îles) ; une forme différente, après une modification à la main, passe par le lecteur YAML.
     */
    Loaded load() throws IOException, InvalidConfigurationException {
        if (!file.exists()) {
            return new Loaded(new ArrayList<>());
        }
        List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        Loaded loaded = readLines(lines);
        if (loaded == null) {
            loaded = readYaml(String.join("\n", lines));
        }
        return loaded;
    }

    /** Rend null si le fichier n'a pas la forme écrite par le plugin. */
    Loaded readLines(List<String> lines) {
        List<JakeData> jakes = new ArrayList<>();
        String island = null;
        Map<String, String> entry = new HashMap<>();
        int invalid = 0;
        boolean inIslands = false;
        for (String raw : lines) {
            if (raw.isBlank() || raw.startsWith("#")) {
                continue;
            }
            if (!inIslands) {
                if (raw.equals("iles:")) {
                    inIslands = true;
                } else if (!raw.startsWith(" ") && raw.indexOf(": ") > 0) {
                    // une ligne « clé: valeur » de haut niveau avant « iles: » (écrite par une autre version) est ignorée
                    continue;
                } else {
                    return null;
                }
            } else if (raw.startsWith("  ") && !raw.startsWith("   ") && raw.endsWith(":")) {
                if (island != null && !added(jakes, island, entry)) {
                    invalid++;
                }
                island = raw.substring(2, raw.length() - 1);
                entry.clear();
            } else if (raw.startsWith("    ") && island != null && raw.indexOf(": ") > 4) {
                int colon = raw.indexOf(": ");
                entry.put(raw.substring(4, colon), unquote(raw.substring(colon + 2)));
            } else {
                return null;
            }
        }
        if (island != null && !added(jakes, island, entry)) {
            invalid++;
        }
        warnInvalid(invalid);
        return new Loaded(jakes);
    }

    /** Ajoute l'entrée ; faux si elle est illisible. */
    private boolean added(List<JakeData> jakes, String island, Map<String, String> entry) {
        JakeData data = parse(island, entry.get("monde"), entry.get("position"), entry.get("type"), entry.get("visible"),
                entry.get("phrase"), entry.get("phrase-de"));
        if (data != null) {
            jakes.add(data);
        }
        return data != null;
    }

    private Loaded readYaml(String content) throws InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(content);
        List<JakeData> jakes = new ArrayList<>();
        ConfigurationSection islands = yaml.getConfigurationSection("iles");
        int invalid = 0;
        if (islands != null) {
            for (String key : islands.getKeys(false)) {
                ConfigurationSection e = islands.getConfigurationSection(key);
                JakeData data = e == null ? null : parse(key, e.getString("monde"), e.getString("position"),
                        e.getString("type"), e.getString("visible"), e.getString("phrase"), e.getString("phrase-de"));
                if (data == null) {
                    invalid++;
                } else {
                    jakes.add(data);
                }
            }
        }
        warnInvalid(invalid);
        return new Loaded(jakes);
    }

    private void warnInvalid(int invalid) {
        if (invalid > 0) {
            log.warning(invalid + " entrée(s) illisible(s) dans jakes.yml, ignorée(s).");
        }
    }

    private static JakeData parse(String key, String world, String position, String typeName, String visible,
                                  String phrase, String auteur) {
        try {
            UUID island = UUID.fromString(key);
            String[] p = position == null ? new String[0] : position.trim().split("\\s+");
            String type = Remplacements.id(typeName == null ? "VILLAGER" : typeName);
            if (world == null || p.length != 5 || type.isEmpty()) {
                return null;
            }
            return new JakeData(island, world, Double.parseDouble(p[0]), Double.parseDouble(p[1]),
                    Double.parseDouble(p[2]), Float.parseFloat(p[3]), Float.parseFloat(p[4]), type,
                    !"false".equalsIgnoreCase(visible == null ? "" : visible.trim()), phrase == null ? "" : phrase,
                    auteur == null ? "" : auteur);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Valeur YAML simple : 'texte' (avec '' pour une apostrophe) ou texte nu. */
    private static String unquote(String value) {
        value = value.trim();
        if (value.length() >= 2 && value.startsWith("'") && value.endsWith("'")) {
            return value.substring(1, value.length() - 1).replace("''", "'");
        }
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    void markDirty() {
        dirty = true;
    }

    /**
     * Fil principal : écrit plus tard si quelque chose a changé. Seule la liste des données (immuables) est copiée
     * ici, le texte du fichier est construit sur le fil d'écriture.
     */
    void flush(JakeRegistry registry) {
        if (!dirty) {
            return;
        }
        dirty = false;
        List<JakeData> snapshot = registry.snapshot();
        writer.execute(() -> write(file.toPath(), render(snapshot)));
    }

    /** Écrit un autre petit fichier du plugin, à côté de jakes.yml, hors du fil principal. */
    void ecrire(String nom, String contenu) {
        writer.execute(() -> write(file.toPath().resolveSibling(nom), contenu));
    }

    /** Arrêt du plugin : dernière écriture, attendue. */
    void close(JakeRegistry registry) {
        flush(registry);
        writer.shutdown();
        try {
            if (!writer.awaitTermination(20, TimeUnit.SECONDS)) {
                log.severe("jakes.yml n'a pas fini d'être écrit à l'arrêt.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String render(List<JakeData> jakes) {
        StringBuilder out = new StringBuilder(jakes.size() * 160 + 256);
        out.append("# SHIslandJake : le Jake de chaque île (identifiant SuperiorSkyblock2).\n");
        out.append("# position : x y z yaw pitch. Fichier réécrit par le plugin.\n");
        out.append("iles:\n");
        for (JakeData d : jakes) {
            out.append("  ").append(d.island()).append(":\n");
            out.append("    monde: '").append(d.world().replace("'", "''")).append("'\n");
            out.append("    position: '").append(d.x()).append(' ').append(d.y()).append(' ').append(d.z())
                    .append(' ').append(d.yaw()).append(' ').append(d.pitch()).append("'\n");
            out.append("    type: ").append(d.type()).append('\n');
            out.append("    visible: ").append(d.visible()).append('\n');
            if (!d.phrase().isEmpty()) {
                out.append("    phrase: '").append(d.phrase().replace("'", "''")).append("'\n");
                out.append("    phrase-de: '").append(d.auteur().replace("'", "''")).append("'\n");
            }
        }
        return out.toString();
    }

    private void write(Path target, String content) {
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(tmp, content, StandardCharsets.UTF_8);
            try {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            log.log(Level.SEVERE, "Écriture de " + target.getFileName() + " impossible", e);
        }
    }
}
