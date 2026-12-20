package org.Cry_Legende.sHIslandJake;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Calcul du bonus d'île, sans serveur : palier atteint, meilleur membre, nombres et textes. */
class BonusCalculTest {

    private static final BonusCalcul.Regle CULTURES = new BonusCalcul.Regle("cultures",
            "%shjobs_player_level_agriculteur%", new TreeMap<>(Map.of(25.0, 7.0, 10.0, 5.0, 50.0, 10.0)));

    private static BonusCalcul.Membre membre(String nom, String lu) {
        return new BonusCalcul.Membre(nom, lu);
    }

    @Test
    void plusHautPalierAtteint() {
        assertEquals(0, BonusCalcul.valeur(CULTURES.paliers(), 0));
        assertEquals(0, BonusCalcul.valeur(CULTURES.paliers(), 9.99), "sous le premier palier : en pause");
        assertEquals(5, BonusCalcul.valeur(CULTURES.paliers(), 10));
        assertEquals(5, BonusCalcul.valeur(CULTURES.paliers(), 24));
        assertEquals(7, BonusCalcul.valeur(CULTURES.paliers(), 25));
        assertEquals(10, BonusCalcul.valeur(CULTURES.paliers(), 50));
        assertEquals(10, BonusCalcul.valeur(CULTURES.paliers(), 119));
        assertEquals(10.0, CULTURES.seuil());
        // les paliers sont triés, quel que soit l'ordre d'écriture
        assertEquals(List.of(10.0, 25.0, 50.0), List.copyOf(CULTURES.paliers().keySet()));
    }

    @Test
    void palierDecimal() {
        BonusCalcul.Regle r = new BonusCalcul.Regle("peche", "%n%", new TreeMap<>(Map.of(10.0, 2.5, 30.0, 7.5)));
        assertEquals(2.5, BonusCalcul.valeur(r.paliers(), 29));
        assertEquals(7.5, BonusCalcul.valeur(r.paliers(), 30));
    }

    @Test
    void meilleurMembre() {
        BonusCalcul.Meilleur m = BonusCalcul.meilleur(List.of(membre("Chef", "12"), membre("Lou", "32"),
                membre("Ada", "illisible"), membre("Yvon", "32")));
        assertEquals("Lou", m.nom(), "à égalité, le premier de la liste reste");
        assertEquals(32, m.niveau());
        // un texte illisible vaut 0 ; « 1 234 » et « 2,5 » se lisent
        assertEquals("Ada", BonusCalcul.meilleur(List.of(membre("Chef", "%shjobs_player_level_agriculteur%"),
                membre("Ada", "1 234"))).nom());
        assertEquals(2.5, BonusCalcul.meilleur(List.of(membre("Chef", "2,5"))).niveau());
        BonusCalcul.Meilleur illisibles = BonusCalcul.meilleur(List.of(membre("Chef", ""), membre("Lou", "abc")));
        assertEquals("Chef", illisibles.nom());
        assertEquals(0, illisibles.niveau());
        BonusCalcul.Meilleur personne = BonusCalcul.meilleur(List.of());
        assertEquals("", personne.nom());
        assertEquals(0, personne.niveau());
    }

    @Test
    void entreeDeLIle() {
        BonusCalcul.Entree e = BonusCalcul.calculer("AGRICULTEUR", CULTURES,
                List.of(membre("Chef", "4"), membre("Capu", "27")));
        assertEquals(new BonusCalcul.Entree("AGRICULTEUR", "cultures", 7, "Capu", 27), e);
        // personne au premier palier : en pause, le meilleur membre est gardé
        BonusCalcul.Entree pause = BonusCalcul.calculer("AGRICULTEUR", CULTURES, List.of(membre("Chef", "9")));
        assertEquals(0, pause.valeur());
        assertEquals("Chef", pause.joueur());
        assertEquals(9, pause.niveau());
    }

    @Test
    void changementDEffetOuDeValeur() {
        BonusCalcul.Entree cinq = new BonusCalcul.Entree("AGRICULTEUR", "cultures", 5, "A", 12);
        assertFalse(BonusCalcul.change(null, null));
        assertFalse(BonusCalcul.change(cinq, new BonusCalcul.Entree("AGRICULTEUR", "cultures", 5, "B", 20)),
                "même effet, même valeur : rien ne change pour l'île");
        assertTrue(BonusCalcul.change(cinq, new BonusCalcul.Entree("AGRICULTEUR", "cultures", 7, "B", 25)));
        assertTrue(BonusCalcul.change(cinq, new BonusCalcul.Entree("BUCHERON", "arbres", 5, "A", 12)));
        assertTrue(BonusCalcul.change(cinq, null), "apparence sans bonus posée");
        assertTrue(BonusCalcul.change(null, new BonusCalcul.Entree("AGRICULTEUR", "cultures", 0, "A", 3)),
                "l'effet apparaît, même en pause");
    }

    @Test
    void nombres() {
        assertEquals("5", BonusCalcul.nombre(5));
        assertEquals("10", BonusCalcul.nombre(10.0));
        assertEquals("7.5", BonusCalcul.nombre(7.5));
        assertEquals("7.25", BonusCalcul.nombre(7.25));
        assertEquals("0", BonusCalcul.nombre(0));
        assertEquals("0", BonusCalcul.nombre(Double.NaN));
        assertEquals("7,5", BonusCalcul.affiche(7.5));
        assertEquals("119", BonusCalcul.affiche(119));
    }

    @Test
    void ligneDesPaliers() {
        assertEquals("niv. 10 +5 % · niv. 25 +7 % · niv. 50 +10 %",
                BonusCalcul.ligneDesPaliers(CULTURES.paliers(), "niv. {niveau} +{valeur} %", " · "));
        BonusCalcul.Regle r = new BonusCalcul.Regle("peche", "%n%", new TreeMap<>(Map.of(10.0, 2.5)));
        assertEquals("10:2,5", BonusCalcul.ligneDesPaliers(r.paliers(), "{niveau}:{valeur}", "|"));
    }

    @Test
    void nomsDEffet() {
        assertTrue(BonusCalcul.effetValide("cultures"));
        assertTrue(BonusCalcul.effetValide("vitesse-generateurs"));
        assertTrue(BonusCalcul.effetValide("niveau2"));
        // pris par %shislandjake_bonus_effet%, _valeur, _joueur, _niveau
        for (String pris : List.of("effet", "valeur", "joueur", "niveau")) {
            assertFalse(BonusCalcul.effetValide(pris), pris);
        }
        assertFalse(BonusCalcul.effetValide("Cultures"));
        assertFalse(BonusCalcul.effetValide("cultures_texte"), "« _ » couperait le placeholder _texte");
        assertFalse(BonusCalcul.effetValide(""));
        assertFalse(BonusCalcul.effetValide(null));
    }
}
