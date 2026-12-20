package org.Cry_Legende.sHIslandJake;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Bonus d'île d'une apparence (types.&lt;ID&gt;.bonus), sans toucher au serveur : choix du membre au meilleur niveau,
 * palier atteint, écriture des nombres. Le serveur ne fait que lire les niveaux ({@link BonusIles}).
 */
final class BonusCalcul {

    /** Noms pris par les autres placeholders %shislandjake_bonus_…% : un effet ne peut pas les porter. */
    static final Set<String> NOMS_RESERVES = Set.of("effet", "valeur", "joueur", "niveau");
    private static final Pattern EFFET = Pattern.compile("[a-z0-9-]+");

    /**
     * Ce que donne une apparence : un effet (identifiant libre), le placeholder du niveau lu pour chaque membre, et
     * les paliers (niveau minimum → bonus en %), triés.
     */
    record Regle(String effet, String niveau, NavigableMap<Double, Double> paliers) {

        Regle {
            paliers = Collections.unmodifiableNavigableMap(new TreeMap<>(paliers));
        }

        /** Niveau du premier palier : en dessous, le bonus est en pause. */
        double seuil() {
            return paliers.firstKey();
        }
    }

    /**
     * Un membre de l'île : son pseudo et le texte lu pour lui. Un texte qui n'est pas un nombre (« Chargement... »,
     * placeholder rendu tel quel, null) est un niveau inconnu.
     */
    record Membre(String nom, String lu) {
    }

    /** Le membre retenu parmi ceux dont le niveau est connu (pseudo vide si aucun), son niveau, et les inconnus. */
    record Meilleur(String nom, double niveau, int inconnus) {
    }

    /**
     * Résultat d'un calcul : le bonus, et s'il est décidé. Il ne l'est pas quand un niveau est inconnu et que les
     * membres connus restent sous le plus haut palier (l'inconnu pourrait donner plus) : il faut relire plus tard.
     */
    record Calcul(Entree entree, boolean decide, int inconnus) {
    }

    /**
     * Bonus d'une île, immuable : lisible depuis n'importe quel fil. {@code valeur} vaut 0 quand aucun membre n'atteint
     * le premier palier (bonus en pause) ; {@code joueur} et {@code niveau} restent ceux du meilleur membre.
     */
    record Entree(String apparence, String effet, double valeur, String joueur, double niveau) {
    }

    private BonusCalcul() {
    }

    /** Effet utilisable dans un placeholder : a-z, 0-9 et « - », et pas un des noms réservés. */
    static boolean effetValide(String effet) {
        return effet != null && EFFET.matcher(effet).matches() && !NOMS_RESERVES.contains(effet);
    }

    /**
     * Le membre au plus haut niveau parmi ceux dont le niveau se lit ; à égalité le premier de la liste reste. Les
     * niveaux illisibles sont comptés à part.
     */
    static Meilleur meilleur(List<Membre> membres) {
        String nom = "";
        double niveau = 0;
        boolean trouve = false;
        int inconnus = 0;
        for (Membre m : membres) {
            OptionalDouble lu = Num.parse(m.lu());
            if (lu.isEmpty()) {
                inconnus++;
                continue;
            }
            double n = lu.getAsDouble();
            if (!trouve || n > niveau) {
                nom = m.nom() == null ? "" : m.nom();
                niveau = n;
                trouve = true;
            }
        }
        return new Meilleur(nom, niveau, inconnus);
    }

    /** Bonus du plus haut palier atteint par ce niveau ; 0 sous le premier palier. */
    static double valeur(NavigableMap<Double, Double> paliers, double niveau) {
        Map.Entry<Double, Double> palier = paliers.floorEntry(niveau);
        return palier == null ? 0 : palier.getValue();
    }

    /**
     * Le bonus d'une île pour cette apparence, d'après ce qui a été lu pour chacun de ses membres. Décidé si tous les
     * niveaux sont connus, ou si un membre connu atteint déjà le plus haut palier.
     */
    static Calcul calculer(String apparence, Regle regle, List<Membre> membres) {
        Meilleur m = meilleur(membres);
        boolean decide = m.inconnus() == 0 || m.niveau() >= regle.paliers().lastKey();
        return new Calcul(new Entree(apparence, regle.effet(), valeur(regle.paliers(), m.niveau()), m.nom(), m.niveau()),
                decide, m.inconnus());
    }

    /** L'effet ou la valeur a changé (une entrée absente vaut un effet vide et 0). */
    static boolean change(Entree avant, Entree apres) {
        String effetAvant = avant == null ? "" : avant.effet();
        String effetApres = apres == null ? "" : apres.effet();
        double valeurAvant = avant == null ? 0 : avant.valeur();
        double valeurApres = apres == null ? 0 : apres.valeur();
        return !Objects.equals(effetAvant, effetApres) || Double.compare(valeurAvant, valeurApres) != 0;
    }

    /** Un nombre pour les placeholders et les commandes : « 5 », « 7.5 », « 0 ». */
    static String nombre(double n) {
        if (!Double.isFinite(n)) {
            return "0";
        }
        if (n == Math.rint(n) && Math.abs(n) < 1e15) {
            return Long.toString((long) n);
        }
        return BigDecimal.valueOf(n).stripTrailingZeros().toPlainString();
    }

    /** Un nombre comme on l'écrit dans un texte : « 5 », « 7,5 ». */
    static String affiche(double n) {
        return nombre(n).replace('.', ',');
    }

    /**
     * Les paliers sur une ligne : chacun écrit avec {@code forme} ({niveau}, {valeur}), séparés par {@code separateur}.
     */
    static String ligneDesPaliers(NavigableMap<Double, Double> paliers, String forme, String separateur) {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<Double, Double> p : paliers.entrySet()) {
            if (!out.isEmpty()) {
                out.append(separateur);
            }
            out.append(forme.replace("{niveau}", affiche(p.getKey())).replace("{valeur}", affiche(p.getValue())));
        }
        return out.toString();
    }
}
