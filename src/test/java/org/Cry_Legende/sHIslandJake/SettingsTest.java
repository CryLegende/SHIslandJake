package org.Cry_Legende.sHIslandJake;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lecture des apparences de config.yml (la partie qui ne touche pas au serveur : {@link Settings} ne fait ensuite que
 * vérifier les noms de mob et d'objet auprès de lui).
 */
class SettingsTest {

    private static Map<String, ApparencesLues.Brute> lire(String yaml, List<String> avertissements) throws Exception {
        YamlConfiguration c = new YamlConfiguration();
        c.loadFromString(yaml);
        return ApparencesLues.lire(c.getConfigurationSection("types"), avertissements::add);
    }

    @Test
    void anciensTypesSansMob() throws Exception {
        List<String> avertissements = new ArrayList<>();
        // forme des versions 1.x : l'identifiant est le type Minecraft, sans « mob »
        Map<String, ApparencesLues.Brute> types = lire("""
                types:
                  VILLAGER:
                    icone: VILLAGER_SPAWN_EGG
                    hauteur: 2.1
                    permission: shislandjake.type.villager
                  witch:
                    icone: WITCH_SPAWN_EGG
                    hauteur: 2.55
                    permission: shislandjake.type.witch
                """, avertissements);
        assertEquals(List.of("VILLAGER", "WITCH"), List.copyOf(types.keySet()));
        assertEquals("WITCH", types.get("WITCH").mob());
        assertFalse(types.get("WITCH").estModele());
        assertEquals(2.55, types.get("WITCH").hauteur());
        assertEquals("defaut", types.get("VILLAGER").caractere());
        assertEquals("shislandjake.type.villager", types.get("VILLAGER").permission());
        assertTrue(types.get("VILLAGER").scenes().isEmpty());
        assertTrue(types.get("VILLAGER").vie().isEmpty());
        assertTrue(avertissements.isEmpty(), avertissements.toString());
    }

    @Test
    void modelesEtSons() throws Exception {
        List<String> avertissements = new ArrayList<>();
        Map<String, ApparencesLues.Brute> types = lire("""
                types:
                  AVENTURIER:
                    modele: JAKE_aventurier
                    taille: 1.2
                    icone: SPYGLASS
                    caractere: aventurier
                    scenes:
                      - carte
                      - sac
                      - somnole
                    vie:
                      - respire
                      - " respire2 "
                      - ""
                    sons:
                      bonjour: ENTITY_VILLAGER_YES
                      joie: entity.villager.celebrate
                  VILLAGER:
                    mob: villager
                """, avertissements);
        ApparencesLues.Brute a = types.get("AVENTURIER");
        assertTrue(a.estModele());
        assertEquals("JAKE_aventurier", a.modele());
        assertEquals(1.2f, a.taille(), 1e-6);
        assertTrue(Double.isNaN(a.hauteur()), "hauteur d'après le dessin du modèle");
        assertTrue(Double.isNaN(a.zoneLargeur()));
        assertEquals(List.of("carte", "sac", "somnole"), a.scenes());
        assertEquals(List.of("respire", "respire2"), a.vie());
        // un son en majuscules n'est pas un nom de son : retiré, avec un avertissement
        assertFalse(a.sons().containsKey("bonjour"));
        assertEquals("entity.villager.celebrate", a.sons().get("joie"));
        assertTrue(avertissements.stream().anyMatch(m -> m.contains("ENTITY_VILLAGER_YES")), avertissements.toString());
        assertEquals("VILLAGER", types.get("VILLAGER").mob());
    }

    @Test
    void remplacementsFiltres() throws Exception {
        List<String> avertissements = new ArrayList<>();
        YamlConfiguration c = new YamlConfiguration();
        c.loadFromString("""
                apparences:
                  remplacements:
                    VILLAGER: AVENTURIER
                    WITCH: INEXISTANTE
                """);
        Remplacements r = ApparencesLues.filtrer(Remplacements.lire(c.getConfigurationSection("apparences.remplacements")),
                java.util.Set.of("AVENTURIER", "VILLAGER", "WITCH"), "", avertissements::add);
        assertEquals("AVENTURIER", r.appliquer("VILLAGER"));
        // cible absente de « types » : ignorée
        assertEquals("WITCH", r.appliquer("WITCH"));
        assertTrue(avertissements.stream().anyMatch(m -> m.contains("INEXISTANTE")), avertissements.toString());
        // identifiant remplacé resté dans « types » sans servir : signalé
        assertTrue(avertissements.stream().anyMatch(m -> m.contains("reste dans « types »")), avertissements.toString());
    }

    @Test
    void leSecoursPeutEtreRemplaceSansEtreMontreNiPerdu() throws Exception {
        List<String> avertissements = new ArrayList<>();
        YamlConfiguration c = new YamlConfiguration();
        c.loadFromString("""
                apparences:
                  remplacements:
                    VILLAGER: AVENTURIER
                    EVOKER: AVENTURIER
                """);
        java.util.Set<String> ids = java.util.Set.of("AVENTURIER", "VILLAGER");
        Remplacements r = ApparencesLues.filtrer(Remplacements.lire(c.getConfigurationSection("apparences.remplacements")),
                ids, "VILLAGER", avertissements::add);
        // les Jake passent à l'Aventurier, le secours reste dans « types » sans avertissement
        assertEquals("AVENTURIER", r.appliquer("VILLAGER"));
        assertEquals("AVENTURIER", r.appliquer("EVOKER"));
        assertTrue(avertissements.isEmpty(), avertissements.toString());
        // un Jake resté VILLAGER (secours caché) ou d'une apparence disparue est dessiné avec jake.type
        assertEquals("AVENTURIER", ApparencesLues.resolue("villager", ids, "AVENTURIER", "VILLAGER"));
        assertEquals("AVENTURIER", ApparencesLues.resolue("WITCH", ids, "AVENTURIER", "VILLAGER"));
        // sans secours nommé, VILLAGER reste une apparence comme les autres
        assertEquals("VILLAGER", ApparencesLues.resolue("VILLAGER", ids, "AVENTURIER", ""));
    }

    @Test
    void obtentionLue() throws Exception {
        List<String> avertissements = new ArrayList<>();
        Map<String, ApparencesLues.Brute> types = lire("""
                types:
                  ARBRE:
                    modele: JAKE_arbre
                    icone: texture-35e7109b3cbc8500ef2d63c4cf10b56b14d359ca4d97cc82bc585de665bff88c
                    obtention:
                      - "%shjobs_player_level_bucheron% >= 10"
                      - "illisible"
                    obtention-valeur: " %shjobs_player_level_bucheron% "
                  AVENTURIER:
                    modele: JAKE_aventurier
                """, avertissements);
        ApparencesLues.Brute a = types.get("ARBRE");
        assertEquals(List.of("%shjobs_player_level_bucheron% >= 10", "illisible"), a.obtention());
        assertEquals("%shjobs_player_level_bucheron%", a.obtentionValeur());
        assertEquals("texture-35e7109b3cbc8500ef2d63c4cf10b56b14d359ca4d97cc82bc585de665bff88c", a.icone());
        // une condition illisible est gardée (fausse) et signalée : l'apparence n'est jamais donnée à tous
        assertTrue(avertissements.stream().anyMatch(m -> m.contains("illisible")), avertissements.toString());
        assertTrue(types.get("AVENTURIER").obtention().isEmpty());
    }

    @Test
    void bonusEtDroitDUsageParApparence() throws Exception {
        List<String> avertissements = new ArrayList<>();
        Map<String, ApparencesLues.Brute> types = lire("""
                types:
                  AGRICULTEUR:
                    modele: JAKE_agriculteur
                    obtention:
                      - "%shjobs_player_level_agriculteur% >= 10"
                    permission-usage: ""
                    bonus:
                      effet: CULTURES
                      niveau: "%shjobs_player_level_agriculteur%"
                      paliers:
                        50: 10
                        10: 5
                        25: 7.5
                  ARTISAN:
                    modele: JAKE_artisan
                    permission-usage: shislandjake.artisan
                  AVENTURIER:
                    modele: JAKE_aventurier
                """, avertissements);
        assertTrue(avertissements.isEmpty(), avertissements.toString());
        ApparencesLues.Brute a = types.get("AGRICULTEUR");
        // écrite vide : l'obtention suffit, sans le droit commun
        assertEquals("", a.permissionUsage());
        assertEquals("cultures", a.bonus().effet(), "l'effet est mis en minuscules");
        assertEquals("%shjobs_player_level_agriculteur%", a.bonus().niveau());
        assertEquals(List.of(10.0, 25.0, 50.0), List.copyOf(a.bonus().paliers().keySet()));
        assertEquals(7.5, a.bonus().paliers().get(25.0));
        assertEquals("shislandjake.artisan", types.get("ARTISAN").permissionUsage());
        assertEquals(null, types.get("ARTISAN").bonus());
        // absente : le droit commun (apparences.permission-usage)
        assertEquals(null, types.get("AVENTURIER").permissionUsage());
        assertEquals(null, types.get("AVENTURIER").bonus());
        // le droit d'usage vide de l'apparence : obtenue = utilisable
        assertEquals(Settings.Etat.DISPONIBLE, Obtention.etat("", a.obtention(), d -> false,
                t -> t.replace("%shjobs_player_level_agriculteur%", "10"), a.permissionUsage()));
    }

    @Test
    void bonusMalEcritNommeEtRefuse() throws Exception {
        List<String> avertissements = new ArrayList<>();
        Map<String, ApparencesLues.Brute> types = lire("""
                types:
                  RESERVE:
                    modele: A
                    bonus:
                      effet: valeur
                      niveau: "%n%"
                      paliers:
                        10: 5
                  ESPACE:
                    modele: B
                    bonus:
                      effet: "pousse rapide"
                      niveau: "%n%"
                      paliers:
                        10: 5
                  SANSNIVEAU:
                    modele: C
                    bonus:
                      effet: peche
                      paliers:
                        10: 5
                  PALIERS:
                    modele: D
                    bonus:
                      effet: fours
                      niveau: "%n%"
                      paliers:
                        dix: 5
                        20: beaucoup
                        30: -2
                        40: 8
                  VIDE:
                    modele: E
                    bonus:
                      effet: arbres
                      niveau: "%n%"
                  PASSECTION:
                    modele: F
                    bonus: 5
                """, avertissements);
        assertEquals(null, types.get("RESERVE").bonus());
        assertTrue(avertissements.stream().anyMatch(m -> m.contains("types.RESERVE.bonus.effet")), avertissements.toString());
        assertEquals(null, types.get("ESPACE").bonus());
        assertTrue(avertissements.stream().anyMatch(m -> m.contains("types.ESPACE.bonus.effet")), avertissements.toString());
        assertEquals(null, types.get("SANSNIVEAU").bonus());
        assertTrue(avertissements.stream().anyMatch(m -> m.contains("types.SANSNIVEAU.bonus.niveau")), avertissements.toString());
        // les paliers illisibles sont nommés et ignorés, le bon reste
        assertEquals(Map.of(40.0, 8.0), types.get("PALIERS").bonus().paliers());
        assertTrue(avertissements.stream().anyMatch(m -> m.contains("types.PALIERS.bonus.paliers.dix")), avertissements.toString());
        assertTrue(avertissements.stream().anyMatch(m -> m.contains("types.PALIERS.bonus.paliers.20")), avertissements.toString());
        assertTrue(avertissements.stream().anyMatch(m -> m.contains("types.PALIERS.bonus.paliers.30")), avertissements.toString());
        assertEquals(null, types.get("VIDE").bonus());
        assertTrue(avertissements.stream().anyMatch(m -> m.contains("types.VIDE.bonus.paliers")), avertissements.toString());
        assertEquals(null, types.get("PASSECTION").bonus());
        assertTrue(avertissements.stream().anyMatch(m -> m.contains("types.PASSECTION.bonus")), avertissements.toString());
        // l'apparence elle-même reste
        assertTrue(types.containsKey("RESERVE"));
    }

    @Test
    void messagesDuJarPourLeBonus() {
        YamlConfiguration m = YamlConfiguration.loadConfiguration(new InputStreamReader(
                SettingsTest.class.getResourceAsStream("/messages.yml"), StandardCharsets.UTF_8));
        for (String etat : List.of("actuel", "disponible", "non-obtenue", "reserve")) {
            List<String> lignes = m.getStringList("menu.types.type." + etat);
            int i = lignes.indexOf("{bonus}");
            assertTrue(i >= 0, etat);
            // la ligne vide qui suit disparaît avec lui pour une apparence sans bonus
            assertEquals("", lignes.get(i + 1), etat);
        }
        for (String cle : List.of("lignes", "palier", "separateur", "donne", "donnerait", "pause", "pause-autre",
                "inconnu")) {
            assertTrue(m.contains("menu.types.bonus." + cle), cle);
        }
        for (String cle : List.of("type-bonus", "type-bonus-pause", "bonus-change", "bonus-pause", "info-bonus",
                "info-bonus-pause", "info-bonus-aucun", "info-bonus-inconnu")) {
            assertTrue(m.contains("chat." + cle), cle);
        }
        assertEquals("{jake} +{valeur} %", m.getString("placeholders.bonus-texte"));
    }

    @Test
    void boutonsDuMenuDesVisiteurs() throws Exception {
        YamlConfiguration c = new YamlConfiguration();
        c.loadFromString("""
                warps:
                  si:
                    - "{warps} >= 1"
                  icone: ENDER_PEARL
                  commande: "/is warps {chef}"
                casse:
                  si:
                    - "sans operateur"
                  commande: "is"
                vide:
                  icone: STONE
                autre:
                  commande: "is warps"
                """);
        List<Settings.Bouton> boutons = Settings.boutons(c, java.util.logging.Logger.getLogger("essai"));
        assertEquals(List.of("warps", "autre"), boutons.stream().map(Settings.Bouton::cle).toList());
        assertEquals("is warps {chef}", boutons.getFirst().commande());
        assertEquals("PAPER", boutons.get(1).icone());
        assertTrue(boutons.get(1).si().isEmpty());
        assertTrue(Settings.boutons(null, java.util.logging.Logger.getLogger("essai")).isEmpty());
    }

    @Test
    void paliersDuClassement() {
        assertEquals(List.of(100, 50, 3), Settings.seuils(List.of(3, 100, 50, 3, -1, 0)));
        // rien à fêter : un palier qu'aucune place n'atteint
        assertEquals(0, Paliers.palier(1, Settings.seuils(List.of())));
    }

    @Test
    void sectionsNeuvesDuJar() {
        YamlConfiguration c = YamlConfiguration.loadConfiguration(new InputStreamReader(
                SettingsTest.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
        YamlConfiguration m = YamlConfiguration.loadConfiguration(new InputStreamReader(
                SettingsTest.class.getResourceAsStream("/messages.yml"), StandardCharsets.UTF_8));
        for (String cle : List.of("phrase.reaction", "danse.reaction")) {
            assertTrue(c.isConfigurationSection("reactions." + c.getString(cle)), cle);
        }
        assertEquals("visiteurs", c.getString("reactions." + c.getString("phrase.reaction") + ".pour"));
        assertEquals(List.of(100, 50, 10, 3, 1), c.getIntegerList("danse.seuils"));
        assertTrue(Condition.valide(c.getString("phrase.dialogue-si")));
        for (Settings.Bouton b : Settings.boutons(c.getConfigurationSection("menu.visiteur.boutons"), java.util.logging.Logger.getLogger("essai"))) {
            assertTrue(!m.getString("menu.visiteur.boutons." + b.cle() + ".nom", "").isEmpty(), b.cle());
            assertTrue(m.isList("menu.visiteur.boutons." + b.cle() + ".description"), b.cle());
        }
        assertTrue(m.isList("repliques.defaut." + c.getString("reactions.danse.repliques")));
    }

    @Test
    void configurationDuJar() {
        List<String> avertissements = new ArrayList<>();
        YamlConfiguration c = YamlConfiguration.loadConfiguration(new InputStreamReader(
                SettingsTest.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
        Map<String, ApparencesLues.Brute> types = ApparencesLues.lire(c.getConfigurationSection("types"), avertissements::add);
        assertTrue(avertissements.isEmpty(), avertissements.toString());
        assertTrue(types.containsKey(c.getString("jake.type")));
        assertTrue(types.containsKey(c.getString("apparences.secours")));
        assertTrue(c.getConfigurationSection("ambiance") != null);
        // l'Aventurier est le Jake de tout le monde : sans obtention
        assertEquals("AVENTURIER", c.getString("jake.type"));
        assertTrue(types.get("AVENTURIER").obtention().isEmpty() && types.get("AVENTURIER").permission().isEmpty());
        assertEquals(List.of("respire", "respire2"), types.get("AVENTURIER").vie());
        // l'Aventurier ne donne pas de bonus ; la section « bonus » a ses réglages
        assertEquals(null, types.get("AVENTURIER").bonus());
        assertTrue(c.getInt("bonus.relecture-minutes") > 0);
        assertTrue(c.getInt("bonus.iles-par-tick") > 0);
        assertEquals(40, c.getInt("bonus.regroupement-ticks"));
        assertEquals(10, c.getInt("bonus.nouvel-essai-secondes"));
        assertEquals(120, c.getInt("bonus.attente-pret-secondes"));
        assertTrue(c.getStringList("bonus.commandes-changement").isEmpty(), "exemple public : aucune commande");
        // la réaction de la pose existe
        assertTrue(c.getConfigurationSection("reactions." + c.getString("bonus.reaction")) != null);
    }
}
