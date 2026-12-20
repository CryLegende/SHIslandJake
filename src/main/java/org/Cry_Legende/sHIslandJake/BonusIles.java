package org.Cry_Legende.sHIslandJake;

import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Bonus d'île de l'apparence posée (types.&lt;ID&gt;.bonus), gardé par île. Le calcul lit le niveau de chaque membre
 * par PlaceholderAPI sur le fil principal ; le résultat est rangé dans une table concurrente, lue depuis n'importe
 * quel fil par les placeholders. Une île sans entrée n'a pas de bonus (effet vide, 0).
 * <p>
 * Toutes les îles sont relues au démarrage, au rechargement et toutes les « relecture-minutes », étalées sur plusieurs
 * ticks ; une île seule l'est à chaque changement d'apparence, de membres ou de chef, et à la connexion d'un membre.
 * Quand l'effet ou la valeur d'une île change, les commandes « commandes-changement » partent et les membres connectés
 * sont prévenus, sauf pendant le premier calcul après le démarrage, à la fin duquel partent les « commandes-pret ».
 */
final class BonusIles {

    private final SHIslandJake plugin;
    private final Map<UUID, BonusCalcul.Entree> cache = new ConcurrentHashMap<>();
    /** Îles qui restent à calculer dans le passage en cours (fil principal). */
    private final Deque<UUID> file = new ArrayDeque<>();
    private final Signalements erreurs = new Signalements();
    private BukkitTask passage;
    private BukkitTask relecture;
    /** Le premier calcul de toutes les îles est fini : les changements sont annoncés. */
    private boolean pret;
    private boolean papiSignale;

    BonusIles(SHIslandJake plugin) {
        this.plugin = plugin;
    }

    //CYCLE----------

    /**
     * Toutes les îles recalculées (étalé) et la relecture périodique planifiée : au démarrage (SuperiorSkyblock2
     * connaît alors les îles) et au rechargement (nouvelle période, nouveaux paliers).
     */
    void demarrer() {
        planifierRelecture();
        lancerPassage();
    }

    void arreter() {
        if (passage != null) {
            passage.cancel();
            passage = null;
        }
        if (relecture != null) {
            relecture.cancel();
            relecture = null;
        }
        file.clear();
    }

    private void planifierRelecture() {
        if (relecture != null) {
            relecture.cancel();
        }
        long periode = plugin.settings().bonusRelectureTicks;
        relecture = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (passage == null) {
                lancerPassage();
            }
        }, periode, periode);
    }

    /** Les îles dont l'apparence posée donne un bonus, et celles qui en avaient un : calculées par paquets, tick après tick. */
    private void lancerPassage() {
        Set<UUID> iles = new LinkedHashSet<>(cache.keySet());
        Settings s = plugin.settings();
        for (Jake jake : plugin.registry().all()) {
            if (s.apparence(jake.data().type()).bonus() != null) {
                iles.add(jake.island());
            }
        }
        file.clear();
        file.addAll(iles);
        if (passage == null) {
            passage = Bukkit.getScheduler().runTaskTimer(plugin, this::avancer, 1L, 1L);
        }
    }

    private void avancer() {
        for (int n = plugin.settings().bonusIlesParTick; n > 0 && !file.isEmpty(); n--) {
            UUID ile = file.poll();
            try {
                recalculer(ile, null);
            } catch (RuntimeException e) {
                signaler("passage", "Bonus de l'île " + ile + " impossible à calculer", e);
            }
        }
        if (!file.isEmpty()) {
            return;
        }
        passage.cancel();
        passage = null;
        if (!pret) {
            pret = true;
            for (String commande : plugin.settings().bonusCommandesPret) {
                console(commande);
            }
        }
    }

    //DÉCLENCHEURS----------

    /** Un membre est entré, parti ou a été exclu, ou le chef a changé : l'île est recalculée au tick suivant. */
    void membresChangent(UUID ile) {
        if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> recalculerSur(ile), 1L);
        }
    }

    /** Un joueur vient de se connecter : son île est recalculée après « delai-connexion-secondes ». */
    void connexion(Player player) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            Island island = plugin.islands().of(player);
            if (island != null) {
                recalculerSur(island.getUniqueId());
            }
        }, plugin.settings().bonusConnexionTicks);
    }

    /** Île dissoute : son bonus est oublié, sans commandes. */
    void oublier(UUID ile) {
        cache.remove(ile);
    }

    private void recalculerSur(UUID ile) {
        try {
            recalculer(ile, null);
        } catch (RuntimeException e) {
            signaler("recalcul", "Bonus de l'île " + ile + " impossible à calculer", e);
        }
    }

    //CALCUL----------

    /** Bonus de l'île en ce moment ; null = aucun. Depuis n'importe quel fil. */
    BonusCalcul.Entree entree(UUID ile) {
        return ile == null ? null : cache.get(ile);
    }

    /**
     * Recalcule le bonus de l'île (fil principal) et le range ; s'il a changé, les commandes partent et les membres
     * connectés sont prévenus (sauf {@code auteur}, qui l'apprend autrement). Renvoie le nouveau bonus, null = aucun.
     */
    BonusCalcul.Entree recalculer(UUID ile, UUID auteur) {
        Island island = plugin.islands().byId(ile);
        if (island == null) {
            cache.remove(ile);
            return null;
        }
        Jake jake = plugin.registry().get(ile);
        Settings.Apparence a = jake == null ? null : plugin.settings().apparence(jake.data().type());
        BonusCalcul.Entree nouvelle = a == null || a.bonus() == null ? null : calculer(island.getIslandMembers(true), a);
        BonusCalcul.Entree ancienne = nouvelle == null ? cache.remove(ile) : cache.put(ile, nouvelle);
        if (pret && BonusCalcul.change(ancienne, nouvelle)) {
            annoncer(island, ancienne, nouvelle, auteur);
        }
        return nouvelle;
    }

    /**
     * Ce que cette apparence donnerait avec ces membres (fil principal), sans rien ranger. L'apparence doit avoir un
     * bonus.
     */
    BonusCalcul.Entree calculer(List<SuperiorPlayer> membres, Settings.Apparence a) {
        BonusCalcul.Regle regle = a.bonus();
        boolean papi = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
        if (!papi && !papiSignale) {
            papiSignale = true;
            plugin.getLogger().warning("PlaceholderAPI absent : le niveau des membres ne peut pas être lu, tous les"
                    + " bonus d'île valent 0.");
        }
        List<BonusCalcul.Membre> lus = new ArrayList<>(membres.size());
        for (SuperiorPlayer membre : membres) {
            String lu = "";
            if (papi) {
                try {
                    lu = PlaceholderAPI.setPlaceholders(membre.asOfflinePlayer(), regle.niveau());
                } catch (RuntimeException e) {
                    // niveau illisible = 0, comme un texte qui n'est pas un nombre
                    signaler("niveau", "Lecture de « " + regle.niveau() + " » pour " + membre.getName() + " impossible", e);
                }
            }
            lus.add(new BonusCalcul.Membre(membre.getName(), lu));
        }
        return BonusCalcul.calculer(a.id(), regle, lus);
    }

    //ANNONCES----------

    private void annoncer(Island island, BonusCalcul.Entree ancienne, BonusCalcul.Entree nouvelle, UUID auteur) {
        SuperiorPlayer chef = island.getOwner();
        String nomChef = chef == null || chef.getName() == null ? "" : chef.getName();
        for (String commande : plugin.settings().bonusCommandesChangement) {
            console(Messages.replace(commande, "ile", island.getUniqueId().toString(), "chef", nomChef,
                    "effet", nouvelle == null ? "" : nouvelle.effet(),
                    "valeur", BonusCalcul.nombre(nouvelle == null ? 0 : nouvelle.valeur()),
                    "ancien-effet", ancienne == null ? "" : ancienne.effet(),
                    "ancienne-valeur", BonusCalcul.nombre(ancienne == null ? 0 : ancienne.valeur())));
        }
        if (nouvelle == null) {
            return;
        }
        String cle = nouvelle.valeur() > 0 ? "bonus-change" : "bonus-pause";
        String[] jetons = jetons(nouvelle);
        for (SuperiorPlayer membre : island.getIslandMembers(true)) {
            Player joueur = membre.isOnline() ? membre.asPlayer() : null;
            if (joueur != null && !joueur.getUniqueId().equals(auteur)) {
                plugin.messages().send(joueur, cle, jetons);
            }
        }
    }

    /**
     * Jetons des messages du bonus : {jake}, {type}, {texte} (types.&lt;ID&gt;.bonus-texte, sinon le nom de Jake),
     * {effet}, {valeur}, {joueur}, {niveau}, {metier} (types.&lt;ID&gt;.bonus-metier, sinon le nom de l'apparence),
     * {seuil} (niveau du premier palier).
     */
    String[] jetons(BonusCalcul.Entree e) {
        Messages m = plugin.messages();
        Settings.Apparence a = plugin.settings().types.get(e.apparence());
        String jake = m.jakeName(e.apparence());
        String texte = m.typeText(e.apparence(), "bonus-texte");
        String metier = m.typeText(e.apparence(), "bonus-metier");
        return new String[]{"jake", jake, "type", m.typeName(e.apparence()), "texte", texte.isEmpty() ? jake : texte,
                "effet", e.effet(), "valeur", BonusCalcul.affiche(e.valeur()), "joueur", e.joueur(),
                "niveau", BonusCalcul.affiche(e.niveau()), "metier", metier.isEmpty() ? m.typeName(e.apparence()) : metier,
                "seuil", a == null || a.bonus() == null ? "" : BonusCalcul.affiche(a.bonus().seuil())};
    }

    /**
     * Pose d'une apparence à bonus par ce joueur : la réaction « bonus.reaction » avec la réplique
     * types.&lt;ID&gt;.bonus-replique (sinon les répliques de la réaction), ou la réplique seule dans une bulle. Jouée
     * un peu après la pose, le temps que le nouveau corps soit dessiné ; avec les règles des réactions (portée, Jake
     * discret, menu ouvert : elle attend sa fermeture).
     */
    void reactionPose(Player player, Settings.Apparence a, BonusCalcul.Entree e) {
        Settings s = plugin.settings();
        // {joueur}, {nom} et {chef} sont ceux des réactions : remplacés au moment de la bulle
        String replique = plugin.messages().typeText(a.id(), "bonus-replique", "valeur",
                BonusCalcul.affiche(e == null ? 0 : e.valeur()));
        if (s.bonusReaction.isEmpty() && replique.isEmpty()) {
            return;
        }
        String reaction = s.bonusReaction;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            // comme les répliques des réactions : ses placeholders sont lus pour le joueur
            String ligne = replique;
            if (ligne.indexOf('%') >= 0 && Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
                ligne = PlaceholderAPI.setPlaceholders(player, ligne);
            }
            if (reaction.isEmpty()) {
                plugin.reactions().dire(player, ligne);
            } else {
                plugin.reactions().commande(player, reaction, ligne.isEmpty() ? null : ligne);
            }
        }, s.bonusReactionTicks);
    }

    //OUTILS----------

    private void console(String commande) {
        try {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), commande);
        } catch (RuntimeException e) {
            signaler("commande", "Commande du bonus d'île « " + commande + " » impossible", e);
        }
    }

    private void signaler(String contexte, String message, RuntimeException e) {
        if (erreurs.premiere(contexte, e)) {
            plugin.getLogger().log(Level.WARNING, message, e);
        }
    }
}
