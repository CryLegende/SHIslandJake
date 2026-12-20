package org.Cry_Legende.sHIslandJake;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Annonces du bonus d'île (commandes de changement, message aux membres), regroupées par île : une seule annonce part
 * un délai après le dernier changement, et seulement si l'état final (effet, valeur) diffère du dernier état annoncé.
 * Un joueur qui change d'apparence en boucle ne lance donc qu'une annonce, ou aucune s'il revient au point de départ.
 * Sans toucher au serveur : le temps est donné en ticks. Fil principal.
 */
final class AnnoncesBonus {

    /** Une annonce à faire : l'état annoncé avant, l'état final, et les joueurs déjà prévenus autrement. */
    record Annonce(UUID ile, BonusCalcul.Entree avant, BonusCalcul.Entree apres, Set<UUID> auteurs) {
    }

    /** Où en est le premier calcul complet, pour « commandes-pret ». */
    enum Pret {
        /** Des îles attendent encore un niveau lisible, la limite n'est pas atteinte. */
        ATTENDRE,
        /** Toutes les îles sont calculées. */
        PRET,
        /** La limite d'attente est atteinte : on part quand même. */
        LIMITE
    }

    /** Dernier état annoncé de chaque île ; absente = aucun bonus (effet vide, 0). */
    private final Map<UUID, BonusCalcul.Entree> annoncees = new HashMap<>();
    /** Tick où part l'annonce en attente de chaque île. */
    private final Map<UUID, Integer> echeances = new HashMap<>();
    private final Map<UUID, Set<UUID>> auteurs = new HashMap<>();

    /** Avant la fin du premier calcul : l'état de l'île est pris pour annoncé (« commandes-pret » le couvre). */
    void sansAnnonce(UUID ile, BonusCalcul.Entree etat) {
        if (etat == null) {
            annoncees.remove(ile);
        } else {
            annoncees.put(ile, etat);
        }
    }

    /**
     * Le bonus rangé de l'île vient de changer : son annonce partira {@code delai} ticks après ce changement (le
     * précédent rendez-vous est repoussé). {@code auteur} (peut être null) a déjà été prévenu et ne recevra pas le
     * message commun.
     */
    void changement(UUID ile, int tick, int delai, UUID auteur) {
        echeances.put(ile, tick + Math.max(0, delai));
        Set<UUID> deja = auteurs.computeIfAbsent(ile, k -> new HashSet<>());
        if (auteur != null) {
            deja.add(auteur);
        }
    }

    /**
     * Les annonces dont le rendez-vous est passé à ce tick. {@code etat} donne l'état final de chaque île (null = aucun
     * bonus) ; une île revenue à son dernier état annoncé n'a pas d'annonce. L'état annoncé est retenu.
     */
    List<Annonce> echues(int tick, Function<UUID, BonusCalcul.Entree> etat) {
        List<Annonce> out = new ArrayList<>();
        Iterator<Map.Entry<UUID, Integer>> it = echeances.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> e = it.next();
            if (e.getValue() > tick) {
                continue;
            }
            it.remove();
            UUID ile = e.getKey();
            Set<UUID> prevenus = auteurs.remove(ile);
            BonusCalcul.Entree avant = annoncees.get(ile);
            BonusCalcul.Entree apres = etat.apply(ile);
            if (BonusCalcul.change(avant, apres)) {
                sansAnnonce(ile, apres);
                out.add(new Annonce(ile, avant, apres, prevenus == null ? Set.of() : Set.copyOf(prevenus)));
            }
        }
        return out;
    }

    /** Île dissoute : son annonce en attente est annulée, son dernier état oublié. */
    void oublier(UUID ile) {
        annoncees.remove(ile);
        echeances.remove(ile);
        auteurs.remove(ile);
    }

    /** Aucune annonce en attente. */
    boolean vide() {
        return echeances.isEmpty();
    }

    /** Arrêt du plugin : les annonces en attente sont abandonnées. */
    void abandonner() {
        echeances.clear();
        auteurs.clear();
    }

    /**
     * Le premier calcul complet est fini depuis {@code attendu} ticks et {@code inconnues} îles attendent encore un
     * niveau lisible : « commandes-pret » peut-il partir ?
     */
    static Pret pret(int inconnues, int attendu, int limite) {
        if (inconnues <= 0) {
            return Pret.PRET;
        }
        return attendu >= limite ? Pret.LIMITE : Pret.ATTENDRE;
    }
}
