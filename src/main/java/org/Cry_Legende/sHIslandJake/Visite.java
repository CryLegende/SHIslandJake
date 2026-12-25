package org.Cry_Legende.sHIslandJake;

import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.island.warps.IslandWarp;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import org.Cry_Legende.socle.Icones;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Ce que l'île ouvre à un visiteur qui clique sur son Jake (warps publics, shops…) : un menu dont les boutons sont dans
 * config.yml (menu.visiteur.boutons). Une île qui n'a rien à montrer n'a pas de menu : Jake dit seulement bonjour. Fil
 * principal.
 */
final class Visite implements MenuDeJake {

    /** Caractères par ligne de la phrase de l'île sous la tête de Jake. */
    private static final int LARGEUR_PHRASE = 34;

    private final SHIslandJake plugin;
    private final Map<Integer, String> commandes = new HashMap<>();
    private Inventory inventory;

    private Visite(SHIslandJake plugin) {
        this.plugin = plugin;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    /** Un visiteur vient de cliquer sur ce Jake. */
    static void accueillir(SHIslandJake plugin, Player player, Jake jake, Island island) {
        Settings s = plugin.settings();
        SuperiorPlayer owner = island.getOwner();
        String chef = owner == null || owner.getName() == null ? "" : owner.getName();
        List<String> warps = warpsOuverts(island);
        // les placeholders d'un bouton sont lus pour le chef : c'est son île qu'on montre, pas celle du visiteur
        UnaryOperator<String> lu = owner == null ? UnaryOperator.identity() : Reactions.lecteur(owner.asOfflinePlayer());
        String nombre = String.valueOf(warps.size());
        List<Settings.Bouton> boutons = new ArrayList<>();
        boolean contenu = false;
        for (Settings.Bouton b : s.visitorButtons) {
            if (Condition.toutes(b.si(), t -> lu.apply(Messages.replace(t, "warps", nombre)))) {
                boutons.add(b);
                contenu |= !b.si().isEmpty();
            }
        }
        if (contenu) {
            Visite menu = new Visite(plugin);
            menu.build(player, jake, island, chef, warps, boutons, lu);
            player.openInventory(menu.inventory);
        } else if (!plugin.reactions().saluer(player, jake)) {
            plugin.messages().send(player, "visiteur-bonjour", "nom", plugin.messages().jakeName(jake.data().type()),
                    "chef", chef);
        }
    }

    /** Noms des warps que tout le monde peut prendre, dans l'ordre alphabétique. */
    private static List<String> warpsOuverts(Island island) {
        List<String> noms = new ArrayList<>();
        for (IslandWarp warp : island.getIslandWarps().values()) {
            if (!warp.hasPrivateFlag()) {
                noms.add(Phrase.nettoyer(warp.getName()));
            }
        }
        noms.sort(String.CASE_INSENSITIVE_ORDER);
        return noms;
    }

    private void build(Player player, Jake jake, Island island, String chef, List<String> warps,
                       List<Settings.Bouton> boutons, UnaryOperator<String> lu) {
        Messages m = plugin.messages();
        Settings.Frame frame = plugin.settings().visitorFrame;
        String nom = m.jakeName(jake.data().type());
        String titre = Phrase.nettoyer(island.getStrippedName());
        boolean nommee = !titre.isEmpty() && !titre.equalsIgnoreCase(chef);
        String[] jetons = {"nom", nom, "chef", chef, "joueur", player.getName(), "warps", String.valueOf(warps.size()),
                "ile", titre};
        inventory = Bukkit.createInventory(this, frame.size(), Messages.chat(m.text("menu.visiteur.titre", jetons)));
        JakeMenu.cadre(inventory, frame);
        if (frame.headSlot() >= 0) {
            String phrase = plugin.settings().phraseEnabled ? jake.data().phrase() : "";
            if (phrase.isEmpty()) {
                phrase = m.text("menu.visiteur.jake.sans-phrase");
            }
            List<String> dite = Phrase.description(m, Messages.replace(phrase, jetons), LARGEUR_PHRASE);
            JakeMenu.put(inventory, frame.headSlot(), JakeMenu.item(Icones.objet(frame.headIcon(), Material.PAPER),
                    m.text("menu.visiteur.jake.nom", jetons),
                    lignes(m, "menu.visiteur.jake.description", lu, nommee, "phrase", dite, jetons)));
        }
        List<String> liste = new ArrayList<>();
        int max = plugin.settings().visitorWarps;
        warps.stream().limit(max).forEach(w -> liste.add(m.text("menu.visiteur.warp", "warp", w)));
        if (warps.size() > max) {
            liste.add(m.text("menu.visiteur.warps-suite", "n", String.valueOf(warps.size() - max)));
        }
        List<Integer> cases = DispositionCartes.cases(boutons.size(), frame.rows(), 0);
        for (int i = 0; i < cases.size(); i++) {
            Settings.Bouton b = boutons.get(i);
            String base = "menu.visiteur.boutons." + b.cle() + ".";
            JakeMenu.put(inventory, cases.get(i), JakeMenu.item(Icones.objet(b.icone(), Material.PAPER), m.text(base + "nom", jetons),
                    lignes(m, base + "description", lu, nommee, "liste-warps", liste, jetons)));
            commandes.put(cases.get(i), Messages.replace(b.commande(), jetons));
        }
    }

    /**
     * Lignes d'une description : les placeholders sont lus d'abord, ce qui vient d'un joueur (noms, phrase) n'est jamais
     * relu. Une ligne {@code {cle}} devient toutes les lignes de « bloc » ; une ligne avec {ile} disparaît quand l'île n'a
     * pas de nom à elle.
     */
    private static List<String> lignes(Messages m, String chemin, UnaryOperator<String> lu, boolean nommee, String cle,
                                       List<String> bloc, String... jetons) {
        List<String> out = new ArrayList<>();
        for (String ligne : m.lines(chemin)) {
            if (ligne.equals("{" + cle + "}")) {
                out.addAll(bloc);
            } else if (nommee || !ligne.contains("{ile}")) {
                out.add(Messages.replace(lu.apply(ligne), jetons));
            }
        }
        return out;
    }

    @Override
    public void click(Player player, int slot) {
        String commande = commandes.get(slot);
        if (commande != null) {
            plugin.sound(player, plugin.settings().soundNavigation);
            // comme si le visiteur la tapait : un plugin qui prend une commande avant son propriétaire la voit
            player.chat("/" + commande);
            MenuDeJake.suite(plugin, player, this);
        }
    }
}
