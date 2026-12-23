package org.Cry_Legende.sHIslandJake;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaliersTest {

    private static final List<Integer> SEUILS = List.of(100, 50, 10, 3, 1);
    private static final long MINUTE = 60_000;
    private static final long HEURE = 60 * MINUTE;
    private static final long JOUR = 24 * HEURE;
    private static final UUID A = UUID.randomUUID();
    private static final UUID B = UUID.randomUUID();

    private Paliers paliers;
    private long maintenant;

    @BeforeEach
    void depart() {
        paliers = new Paliers();
        maintenant = 1_800_000_000_000L;
    }

    /** Un relevé par minute, « fois » fois de suite ; ce qui a été fêté. */
    private List<Paliers.Fete> releves(int fois, Object... ilesEtPlaces) {
        Map<UUID, Integer> places = new HashMap<>();
        for (int i = 0; i < ilesEtPlaces.length; i += 2) {
            places.put((UUID) ilesEtPlaces[i], (Integer) ilesEtPlaces[i + 1]);
        }
        List<Paliers.Fete> out = new java.util.ArrayList<>();
        for (int i = 0; i < fois; i++) {
            maintenant += MINUTE;
            out.addAll(paliers.relever(places, SEUILS, maintenant, HEURE, 30 * JOUR));
        }
        return out;
    }

    @Test
    void palierDUnePlace() {
        assertEquals(1, Paliers.palier(1, SEUILS));
        assertEquals(3, Paliers.palier(2, SEUILS));
        assertEquals(10, Paliers.palier(4, SEUILS));
        assertEquals(50, Paliers.palier(50, SEUILS));
        assertEquals(100, Paliers.palier(51, SEUILS));
        assertEquals(0, Paliers.palier(101, SEUILS));
        assertEquals(0, Paliers.palier(0, SEUILS));
    }

    @Test
    void lesPlacesDeDepartNeSontPasUneMontee() {
        assertTrue(releves(5, A, 1, B, 40).isEmpty());
        assertEquals(10, monte(B, 9));
    }

    @Test
    void entrerDansUnPalierSeFeteUneFois() {
        releves(2, A, 1);
        assertEquals(List.of(new Paliers.Fete(B, 100)), releves(3, A, 1, B, 98));
        // monter de quelques places dans le même palier ne se fête pas
        assertTrue(releves(3, A, 1, B, 60).isEmpty());
    }

    @Test
    void unePlaceLueUneSeuleFoisNeComptePas() {
        releves(2, A, 1);
        assertTrue(releves(1, A, 1, B, 100).isEmpty());
        assertTrue(releves(1, A, 1).isEmpty());
        assertTrue(releves(1, A, 1, B, 100).isEmpty());
        assertTrue(releves(3, A, 1).isEmpty());
    }

    @Test
    void allerEtVenirAutourDUnPalierNeRefetePas() {
        releves(2, A, 1);
        assertEquals(1, releves(2, A, 1, B, 100).size());
        for (int i = 0; i < 40; i++) {
            assertTrue(releves(70, A, 1).isEmpty());
            assertTrue(releves(70, A, 1, B, 100).isEmpty());
        }
        // bien plus tard, y revenir se fête de nouveau
        releves(2, A, 1);
        maintenant += 31 * JOUR;
        releves(2, A, 1);
        assertEquals(List.of(new Paliers.Fete(B, 100)), releves(2, A, 1, B, 100));
    }

    @Test
    void redescendrePuisRemonterMoinsHautNeSeFetePas() {
        releves(2, A, 1);
        assertEquals(List.of(new Paliers.Fete(B, 10)), releves(2, A, 1, B, 9));
        assertTrue(releves(100, A, 1, B, 70).isEmpty());
        assertTrue(releves(100, A, 1, B, 40).isEmpty());
        assertEquals(List.of(new Paliers.Fete(B, 3)), releves(2, A, 1, B, 2));
    }

    @Test
    void deuxPaliersDansLHeureAttendentLeurTour() {
        releves(2, A, 1);
        assertEquals(List.of(new Paliers.Fete(B, 100)), releves(2, A, 1, B, 90));
        assertTrue(releves(30, A, 1, B, 45).isEmpty());
        // l'heure passée, la meilleure place atteinte est fêtée
        assertEquals(List.of(new Paliers.Fete(B, 50)), releves(60, A, 1, B, 45));
    }

    @Test
    void redemarrageSansFausseMontee() {
        releves(2, A, 1);
        releves(2, A, 1, B, 9);
        Map<UUID, Paliers.Ile> gardees = Map.copyOf(paliers.iles());
        assertFalse(gardees.get(B).vue());

        paliers = new Paliers();
        paliers.reprendre(gardees, true);
        assertTrue(releves(5, A, 1, B, 9).isEmpty());
        // montée pendant l'arrêt : elle se fête
        paliers = new Paliers();
        paliers.reprendre(gardees, true);
        maintenant += 2 * HEURE;
        assertEquals(List.of(new Paliers.Fete(B, 3)), releves(2, A, 1, B, 3));
    }

    @Test
    void autresSeuilsRelusEnSilence() {
        releves(2, A, 1);
        releves(2, A, 1, B, 20);
        Map<UUID, Paliers.Ile> gardees = Map.copyOf(paliers.iles());
        paliers = new Paliers();
        paliers.reprendre(gardees, false);
        List<Integer> autres = List.of(100, 25);
        for (int i = 0; i < 100; i++) {
            maintenant += MINUTE;
            assertTrue(paliers.relever(Map.of(A, 1, B, 20), autres, maintenant, HEURE, 30 * JOUR).isEmpty());
        }
        assertEquals(25, paliers.iles().get(B).palier());
    }

    @Test
    void danseVueUneSeuleFoisNotee() {
        releves(2, A, 1);
        releves(2, A, 1, B, 9);
        assertTrue(paliers.vue(B));
        assertFalse(paliers.vue(B));
        // les places de départ n'attendent personne
        assertFalse(paliers.vue(A));
    }

    private int monte(UUID ile, int place) {
        List<Paliers.Fete> f = releves(2, A, 1, ile, place);
        return f.size() == 1 && f.getFirst().ile().equals(ile) ? f.getFirst().palier() : -1;
    }
}
