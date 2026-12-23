package org.Cry_Legende.sHIslandJake;

import java.util.UUID;

/**
 * Ce qui est enregistré d'un Jake : son île, sa place, son apparence (identifiant de « types »), s'il est visible, la
 * phrase que l'île lui fait dire aux visiteurs (vide : aucune) et le pseudo de qui l'a écrite. Immuable, donc lisible
 * depuis n'importe quel fil (placeholders, écriture du fichier).
 */
public record JakeData(UUID island, String world, double x, double y, double z, float yaw, float pitch,
                       String type, boolean visible, String phrase, String auteur) {

    public JakeData withPosition(String world, double x, double y, double z, float yaw, float pitch) {
        return new JakeData(island, world, x, y, z, yaw, pitch, type, visible, phrase, auteur);
    }

    public JakeData withType(String type) {
        return new JakeData(island, world, x, y, z, yaw, pitch, type, visible, phrase, auteur);
    }

    public JakeData withVisible(boolean visible) {
        return new JakeData(island, world, x, y, z, yaw, pitch, type, visible, phrase, auteur);
    }

    public JakeData withPhrase(String phrase, String auteur) {
        return new JakeData(island, world, x, y, z, yaw, pitch, type, visible, phrase, auteur);
    }
}
