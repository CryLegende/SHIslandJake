package org.Cry_Legende.sHIslandJake;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Regroupement des annonces du bonus d'île et attente des « commandes-pret », sans serveur. */
class AnnoncesBonusTest {

    private static final UUID ILE = UUID.randomUUID();
    private static final UUID AUTRE = UUID.randomUUID();
    private static final UUID POSEUR = UUID.randomUUID();
    private static final BonusCalcul.Entree CAPUCINE = new BonusCalcul.Entree("AGRICULTEUR", "cultures", 5, "A", 12);
    private static final BonusCalcul.Entree SYLVAIN = new BonusCalcul.Entree("CHASSEUR", "spawners", 7, "A", 30);
    private static final BonusCalcul.Entree ARMAND = new BonusCalcul.Entree("BUCHERON", "arbres", 5, "B", 10);

    /** L'état rangé des îles, comme le cache de BonusIles. */
    private final Map<UUID, BonusCalcul.Entree> cache = new HashMap<>();
    private final AnnoncesBonus annonces = new AnnoncesBonus();

    private void change(UUID ile, BonusCalcul.Entree etat, int tick, UUID auteur) {
        if (etat == null) {
            cache.remove(ile);
        } else {
            cache.put(ile, etat);
        }
        annonces.changement(ile, tick, 40, auteur);
    }

    @Test
    void changementsEnBoucleUneSeuleAnnonce() {
        annonces.sansAnnonce(ILE, CAPUCINE);
        cache.put(ILE, CAPUCINE);
        change(ILE, SYLVAIN, 100, POSEUR);
        change(ILE, ARMAND, 110, POSEUR);
        change(ILE, SYLVAIN, 120, POSEUR);
        // 40 ticks après le premier changement : repoussé par les suivants
        assertTrue(annonces.echues(140, cache::get).isEmpty());
        assertTrue(annonces.echues(159, cache::get).isEmpty());
        List<AnnoncesBonus.Annonce> parties = annonces.echues(160, cache::get);
        assertEquals(1, parties.size());
        AnnoncesBonus.Annonce a = parties.get(0);
        assertEquals(CAPUCINE, a.avant(), "comparé au dernier état annoncé, pas au précédent du cache");
        assertEquals(SYLVAIN, a.apres());
        assertEquals(Set.of(POSEUR), a.auteurs());
        assertTrue(annonces.vide());
        // plus rien ensuite
        assertTrue(annonces.echues(500, cache::get).isEmpty());
    }

    @Test
    void retourAuDernierEtatAnnonceRienAAnnoncer() {
        annonces.sansAnnonce(ILE, CAPUCINE);
        cache.put(ILE, CAPUCINE);
        change(ILE, SYLVAIN, 100, POSEUR);
        change(ILE, CAPUCINE, 105, POSEUR);
        assertTrue(annonces.echues(200, cache::get).isEmpty());
        assertTrue(annonces.vide());
        // même valeur et même effet sous une autre apparence : rien non plus
        change(ILE, new BonusCalcul.Entree("AGRICULTEUR", "cultures", 5, "B", 40), 300, null);
        assertTrue(annonces.echues(400, cache::get).isEmpty());
    }

    @Test
    void sansBonusAvantEtApres() {
        // aucun état annoncé = aucun bonus ; une apparence à bonus posée puis retirée : rien
        change(ILE, CAPUCINE, 10, POSEUR);
        change(ILE, null, 20, POSEUR);
        assertTrue(annonces.echues(100, cache::get).isEmpty());
        // posée et gardée : une annonce, depuis « aucun bonus »
        change(ILE, CAPUCINE, 200, null);
        List<AnnoncesBonus.Annonce> parties = annonces.echues(240, cache::get);
        assertEquals(1, parties.size());
        assertNull(parties.get(0).avant());
        assertTrue(parties.get(0).auteurs().isEmpty());
        // retirée : l'annonce dit « aucun bonus », depuis Capucine
        change(ILE, null, 300, null);
        parties = annonces.echues(340, cache::get);
        assertEquals(CAPUCINE, parties.get(0).avant());
        assertNull(parties.get(0).apres());
    }

    @Test
    void chaqueIleASonRendezVous() {
        change(ILE, CAPUCINE, 100, null);
        change(AUTRE, SYLVAIN, 130, null);
        List<AnnoncesBonus.Annonce> parties = annonces.echues(140, cache::get);
        assertEquals(1, parties.size());
        assertEquals(ILE, parties.get(0).ile());
        assertFalse(annonces.vide());
        assertEquals(AUTRE, annonces.echues(170, cache::get).get(0).ile());
    }

    @Test
    void ileDissouteEtArret() {
        change(ILE, CAPUCINE, 100, null);
        annonces.oublier(ILE);
        cache.remove(ILE);
        assertTrue(annonces.vide());
        assertTrue(annonces.echues(500, cache::get).isEmpty());
        change(AUTRE, SYLVAIN, 100, null);
        annonces.abandonner();
        assertTrue(annonces.vide());
        assertTrue(annonces.echues(500, cache::get).isEmpty());
    }

    @Test
    void attenteDesCommandesPret() {
        assertEquals(AnnoncesBonus.Pret.PRET, AnnoncesBonus.pret(0, 0, 2400));
        assertEquals(AnnoncesBonus.Pret.ATTENDRE, AnnoncesBonus.pret(3, 100, 2400));
        assertEquals(AnnoncesBonus.Pret.LIMITE, AnnoncesBonus.pret(3, 2400, 2400));
        assertEquals(AnnoncesBonus.Pret.PRET, AnnoncesBonus.pret(0, 5000, 2400));
    }
}
