package org.Cry_Legende.sHIslandJake;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JakeStoreTest {

    /** jakes.yml tel qu'il existe en production : VILLAGER, WITCH, une apparence qui n'existe plus, et une ligne de haut niveau avant « iles: ». */
    private static final String FICHIER_141 = """
            # SHIslandJake : le Jake de chaque île (identifiant SuperiorSkyblock2).
            # position : x y z yaw pitch. Fichier réécrit par le plugin.
            import-islandnpc: '2026-11-12 03:10 : 4121 repris, 0 déjà présents'
            iles:
              11111111-1111-1111-1111-111111111111:
                monde: 'SuperiorWorld'
                position: '1203.5 100.0 6.5 180.0 0.0'
                type: VILLAGER
                visible: true
              22222222-2222-2222-2222-222222222222:
                monde: 'SuperiorWorld'
                position: '-1196.5 100.0 1206.5 90.0 0.0'
                type: WITCH
                visible: false
              33333333-3333-3333-3333-333333333333:
                monde: 'SuperiorWorld'
                position: '0.5 100.0 2406.5 0.0 0.0'
                type: ZOMBIE_HORSE
                visible: true
            """;

    @Test
    void allerRetourDuFichierDeProduction(@TempDir Path dossier) throws Exception {
        Files.writeString(dossier.resolve("jakes.yml"), FICHIER_141, StandardCharsets.UTF_8);
        JakeStore store = new JakeStore(dossier.toFile(), Logger.getLogger("essai"));
        List<JakeData> lus = store.load().jakes();
        assertEquals(3, lus.size());
        assertEquals("VILLAGER", lus.get(0).type());
        assertEquals("WITCH", lus.get(1).type());
        assertFalse(lus.get(1).visible());
        assertEquals(90f, lus.get(1).yaw());
        // une apparence inconnue de la configuration est gardée telle quelle : rien n'est perdu
        assertEquals("ZOMBIE_HORSE", lus.get(2).type());

        // réécrit puis relu : identique, sans la ligne de haut niveau du fichier d'origine
        JakeRegistry registry = new JakeRegistry();
        lus.forEach(d -> registry.add(new Jake(d)));
        store.markDirty();
        store.close(registry);
        String ecrit = Files.readString(dossier.resolve("jakes.yml"), StandardCharsets.UTF_8);
        assertTrue(ecrit.contains("type: WITCH"));
        assertFalse(ecrit.contains("repris"));
        JakeStore relu = new JakeStore(dossier.toFile(), Logger.getLogger("essai"));
        List<JakeData> encore = relu.load().jakes();
        assertEquals(3, encore.size());
        assertTrue(encore.containsAll(lus), encore.toString());
    }

    @Test
    void ligneDeHautNiveauInconnueLueParLaVoieRapide(@TempDir Path dossier) throws Exception {
        // la ligne « import-islandnpc » de jakes.yml en production est ignorée : pas de repli sur le lecteur YAML
        JakeStore store = new JakeStore(dossier.toFile(), Logger.getLogger("essai"));
        JakeStore.Loaded rapide = store.readLines(FICHIER_141.lines().toList());
        assertTrue(rapide != null);
        assertEquals(3, rapide.jakes().size());
        // une ligne qui n'a pas la forme « clé: valeur » renvoie au lecteur YAML
        assertTrue(store.readLines(List.of("- liste", "iles:")) == null);
    }

    @Test
    void phraseDeLIleGardee(@TempDir Path dossier) throws Exception {
        Files.writeString(dossier.resolve("jakes.yml"), FICHIER_141, StandardCharsets.UTF_8);
        JakeStore store = new JakeStore(dossier.toFile(), Logger.getLogger("essai"));
        List<JakeData> lus = store.load().jakes();
        assertEquals("", lus.get(0).phrase());
        // apostrophe, deux-points, dièse et guillemets : la phrase revient telle quelle, par les deux lecteurs
        String phrase = "L'île: d'ici # {joueur}, \"prends\" l'escalier:";
        JakeRegistry registry = new JakeRegistry();
        registry.add(new Jake(lus.get(0).withPhrase(phrase, "Cry_Legende")));
        registry.add(new Jake(lus.get(1)));
        store.markDirty();
        store.ecrire("classement.yml", "seuils: 'x'\n");
        store.close(registry);
        assertEquals("seuils: 'x'\n", Files.readString(dossier.resolve("classement.yml"), StandardCharsets.UTF_8));

        List<String> lignes = Files.readAllLines(dossier.resolve("jakes.yml"), StandardCharsets.UTF_8);
        JakeStore relu = new JakeStore(dossier.toFile(), Logger.getLogger("essai"));
        JakeData jake = relu.readLines(lignes).jakes().stream().filter(d -> !d.phrase().isEmpty()).findFirst().orElseThrow();
        assertEquals(phrase, jake.phrase());
        assertEquals("Cry_Legende", jake.auteur());
        assertEquals(1, lignes.stream().filter(l -> l.contains("phrase-de:")).count(), "rien pour une île sans phrase");
        // un fichier touché à la main passe par le lecteur YAML
        Files.writeString(dossier.resolve("jakes.yml"), String.join("\n", lignes) + "\nautre:\n  - 1\n", StandardCharsets.UTF_8);
        assertTrue(relu.load().jakes().contains(jake));
    }

    @Test
    void remplacementsAuChargement(@TempDir Path dossier) throws Exception {
        Files.writeString(dossier.resolve("jakes.yml"), FICHIER_141, StandardCharsets.UTF_8);
        Remplacements r = new Remplacements(java.util.Map.of("VILLAGER", "AVENTURIER", "WITCH", "SORCIERE"));
        int[] changes = new int[1];
        // le chemin du démarrage : jakes.yml lu, puis la table appliquée à chaque Jake
        List<JakeData> lus = r.appliquer(new JakeStore(dossier.toFile(), Logger.getLogger("essai")).load().jakes(), changes);
        assertEquals(2, changes[0]);
        assertEquals(List.of("AVENTURIER", "SORCIERE", "ZOMBIE_HORSE"), lus.stream().map(JakeData::type).toList());
        // le reste des données ne bouge pas
        assertFalse(lus.get(1).visible());
        assertEquals(-1196.5, lus.get(1).x());
        // une table vide ne change rien
        int[] aucun = new int[1];
        new Remplacements(java.util.Map.of()).appliquer(lus, aucun);
        assertEquals(0, aucun[0]);
    }
}
