package org.Cry_Legende.sHIslandJake;

import org.Cry_Legende.socle.FichierConfig;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;

/** Lecture d'un fichier de configuration : une erreur nomme le fichier refusé. */
final class FichiersConfig {

    /** Fichier refusé : l'ancienne configuration reste en place. */
    static final class FichierInvalide extends Exception {

        private final String fichier;

        FichierInvalide(String fichier, Throwable cause) {
            super(fichier + " : " + cause.getMessage(), cause);
            this.fichier = fichier;
        }

        String fichier() {
            return fichier;
        }
    }

    private FichiersConfig() {
    }

    /**
     * Fichier de réglages du plugin : créé depuis le jar s'il manque et complété par les options que le jar a en plus
     * (jamais dans les sections de contenu), avec les valeurs du jar par défaut.
     */
    static YamlConfiguration charger(JavaPlugin plugin, String nom, String... contenus) throws FichierInvalide {
        try {
            return FichierConfig.charger(plugin, nom, contenus);
        } catch (InvalidConfigurationException e) {
            // l'erreur d'origine : le nom du fichier est déjà donné par FichierInvalide
            throw new FichierInvalide(nom, e.getCause() != null ? e.getCause() : e);
        } catch (IOException e) {
            throw new FichierInvalide(nom, e);
        }
    }

    static YamlConfiguration lire(File dossier, String nom) throws FichierInvalide {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.load(new File(dossier, nom));
        } catch (IOException | InvalidConfigurationException e) {
            throw new FichierInvalide(nom, e);
        }
        return yaml;
    }
}
