package org.Cry_Legende.sHIslandJake;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Quand une île monte vraiment dans le classement : elle entre dans un palier (top 100, 50, 10, 3, 1), lu deux relevés de
 * suite. Un palier déjà fêté depuis peu, ou un moins bon, ne se refête pas : une île qui va et vient entre la 100e et la
 * 101e place danse une fois. Ne touche pas au serveur. Fil principal.
 */
final class Paliers {

    /**
     * Ce qui est retenu d'une île. {@code palier} : le sien en ce moment (0 : aucun) ; {@code fete} : le dernier fêté
     * (0 : aucun), à {@code quand} ; {@code vue} : un membre a vu la danse.
     */
    record Ile(int palier, int fete, long quand, boolean vue) {
    }

    record Fete(UUID ile, int palier) {
    }

    private final Map<UUID, Ile> iles = new HashMap<>();
    /** Paliers du relevé d'avant ; null avant le premier. */
    private Map<UUID, Integer> avant;
    /** Faux tant que les paliers de départ ne sont pas connus : les îles déjà classées ne viennent pas de monter. */
    private boolean connus;

    /** Le meilleur palier de cette place, 0 si elle n'en atteint aucun. */
    static int palier(int place, List<Integer> seuils) {
        int meilleur = 0;
        for (int seuil : seuils) {
            if (place > 0 && place <= seuil && mieux(seuil, meilleur)) {
                meilleur = seuil;
            }
        }
        return meilleur;
    }

    private static boolean mieux(int palier, int autre) {
        return palier != 0 && (autre == 0 || palier < autre);
    }

    /**
     * Un relevé : place de chaque île classée. Rend les îles qui viennent de monter d'un palier.
     *
     * @param pause millisecondes au moins entre deux danses d'une île ; la suivante attend son tour
     * @param deja  millisecondes pendant lesquelles un palier fêté, ou un moins bon, ne l'est pas de nouveau
     */
    List<Fete> relever(Map<UUID, Integer> places, List<Integer> seuils, long maintenant, long pause, long deja) {
        Map<UUID, Integer> lus = new HashMap<>();
        places.forEach((ile, place) -> {
            int palier = palier(place, seuils);
            if (palier != 0) {
                lus.put(ile, palier);
            }
        });
        Map<UUID, Integer> precedents = avant;
        avant = lus;
        List<Fete> fetes = new ArrayList<>();
        if (precedents == null) {
            return fetes;
        }
        Set<UUID> toutes = new HashSet<>(lus.keySet());
        toutes.addAll(iles.keySet());
        for (UUID id : toutes) {
            int lu = lus.getOrDefault(id, 0);
            Ile e = iles.getOrDefault(id, new Ile(0, 0, 0, true));
            if (lu != precedents.getOrDefault(id, 0) || lu == e.palier()) {
                continue;
            }
            boolean monte = connus && mieux(lu, e.palier());
            if (monte && e.fete() != 0 && maintenant - e.quand() < deja && !mieux(lu, e.fete())) {
                monte = false;
            }
            if (monte && e.fete() != 0 && maintenant - e.quand() < pause) {
                continue;
            }
            if (monte) {
                iles.put(id, new Ile(lu, lu, maintenant, false));
                fetes.add(new Fete(id, lu));
            } else {
                iles.put(id, new Ile(lu, e.fete(), e.quand(), e.vue()));
            }
        }
        iles.values().removeIf(e -> e.palier() == 0 && (e.fete() == 0 || maintenant - e.quand() >= deja));
        connus = true;
        return fetes;
    }

    /** Un membre a vu la danse de cette île. Vrai s'il est le premier. */
    boolean vue(UUID ile) {
        Ile e = iles.get(ile);
        if (e == null || e.vue()) {
            return false;
        }
        iles.put(ile, new Ile(e.palier(), e.fete(), e.quand(), true));
        return true;
    }

    /** L'état gardé d'un démarrage à l'autre ; « connus » faux : les seuils ont changé, les paliers sont relus en silence. */
    void reprendre(Map<UUID, Ile> gardees, boolean connus) {
        iles.clear();
        iles.putAll(gardees);
        this.connus = connus;
        avant = null;
    }

    boolean connus() {
        return connus;
    }

    Map<UUID, Ile> iles() {
        return iles;
    }
}
