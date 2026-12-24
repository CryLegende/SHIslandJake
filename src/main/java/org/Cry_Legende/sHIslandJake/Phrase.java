package org.Cry_Legende.sHIslandJake;

import com.bgsoftware.superiorskyblock.api.island.Island;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.action.DialogActionCallback;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.Cry_Legende.socle.DialogBlindness;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.regex.Pattern;

/**
 * La phrase que Jake dit aux visiteurs d'une île (config.yml, « phrase »). Un membre l'écrit dans une fenêtre, ou tape
 * /jake phrase suivi de son texte : dans les deux cas elle passe par cette commande, comme si le joueur l'avait tapée,
 * et un filtre de commandes la lit avant Jake. Un joueur muet ne peut pas la changer. Fil principal.
 */
final class Phrase {

    private static final String CHAMP = "phrase";
    private static final int LARGEUR = 300;
    /** Mots qui, seuls après /jake phrase, rendent à Jake ses répliques. */
    private static final Set<String> NORMALE = Set.of("normale", "effacer", "reset");
    /** Les codes que lit l'affichage (Couleurs du socle), lettres en majuscules comprises, et tout « § ». */
    private static final Pattern CODE = Pattern.compile("[&§]#[0-9a-fA-F]{6}|&[0-9a-fk-orxA-FK-ORX]|§.?");

    private final SHIslandJake plugin;
    /** Bien plus que la plus longue phrase permise : le reste d'un texte envoyé par un client modifié n'est pas lu. */
    private static final int LU_AU_PLUS = 512;

    private final DialogBlindness aveuglement;
    private final LiteBansMutes mutes;
    /** Joueurs dont la phrase nettoyée repasse par les filtres. */
    private final Set<UUID> renvois = ConcurrentHashMap.newKeySet();

    Phrase(SHIslandJake plugin) {
        this.plugin = plugin;
        this.aveuglement = new DialogBlindness(plugin, plugin.settings().phraseBlind);
        this.mutes = new LiteBansMutes(plugin.getLogger(), Bukkit.getPluginManager().isPluginEnabled("LiteBans"));
    }

    void recharge() {
        aveuglement.setEnabled(plugin.settings().phraseBlind);
    }

    void arreter() {
        aveuglement.shutdown();
    }

    //TEXTE----------

    /**
     * Une ligne, sans caractère invisible ni aucun des codes que l'affichage lit ({@code &c}, {@code &C}, {@code &#rrggbb}),
     * les espaces en trop retirées. Un « & » qui n'est pas suivi d'un code reste écrit.
     */
    static String nettoyer(String texte) {
        String propre = texte == null ? "" : texte.substring(0, Math.min(texte.length(), LU_AU_PLUS));
        // retirer un code peut en former un autre (« &&aa ») : jusqu'à ce que plus rien ne change
        for (String avant = null; !propre.equals(avant); ) {
            avant = propre;
            propre = CODE.matcher(propre).replaceAll("").replaceAll("[\\p{C}\\s]+", " ").strip();
        }
        return propre;
    }

    /** Le texte sur plusieurs lignes de « max » caractères au plus, coupé entre deux mots (un mot trop long est coupé). */
    static List<String> couper(String texte, int max) {
        List<String> lignes = new ArrayList<>();
        StringBuilder ligne = new StringBuilder();
        for (String mot : texte.split(" ")) {
            while (mot.length() > max) {
                int place = ligne.isEmpty() ? max : max - ligne.length() - 1;
                if (place > 0) {
                    ligne.append(ligne.isEmpty() ? "" : " ").append(mot, 0, place);
                    mot = mot.substring(place);
                }
                lignes.add(ligne.toString());
                ligne.setLength(0);
            }
            if (!ligne.isEmpty() && ligne.length() + 1 + mot.length() > max) {
                lignes.add(ligne.toString());
                ligne.setLength(0);
            }
            ligne.append(ligne.isEmpty() ? "" : " ").append(mot);
        }
        if (!ligne.isEmpty()) {
            lignes.add(ligne.toString());
        }
        return lignes;
    }

    /** Une phrase entre guillemets, en lignes de description d'un objet de menu (messages.yml, menu.phrase). */
    static List<String> description(Messages m, String texte, int max) {
        List<String> lignes = couper(texte, max);
        for (int i = 0; i < lignes.size(); i++) {
            lignes.set(i, m.text(i == 0 ? "menu.phrase.debut" : "menu.phrase.suite") + lignes.get(i)
                    + (i == lignes.size() - 1 ? m.text("menu.phrase.fin") : ""));
        }
        return lignes;
    }

    //FENÊTRE----------

    /** Ouvre la fenêtre ; un jeu trop ancien pour elle apprend la commande à taper. « retour » : après « Annuler ». */
    void demander(Player player, Jake jake, Runnable retour) {
        Settings s = plugin.settings();
        String nom = nom(jake);
        if (!s.phraseEnabled) {
            refuser(player, "phrase-fermee", "nom", nom);
            return;
        }
        boolean fenetre = !s.phraseDialogIf.isEmpty() && Condition.vraie(s.phraseDialogIf, Reactions.lecteur(player));
        if (!fenetre || !ouvrir(player, jake, retour)) {
            player.closeInventory();
            plugin.messages().send(player, "phrase-ecrire", "nom", nom, "max", String.valueOf(s.phraseMax));
        }
    }

    private boolean ouvrir(Player player, Jake jake, Runnable retour) {
        Messages m = plugin.messages();
        int max = plugin.settings().phraseMax;
        try {
            UUID id = player.getUniqueId();
            UUID ile = jake.island();
            String nom = nom(jake);
            List<DialogBody> corps = new ArrayList<>();
            for (String cle : List.of("fenetre-phrase.titre", "fenetre-phrase.texte")) {
                for (String ligne : m.lines(cle, "nom", nom, "max", String.valueOf(max))) {
                    corps.add(DialogBody.plainMessage(Messages.item(ligne), LARGEUR));
                }
            }
            String actuelle = jake.data().phrase();
            DialogInput champ = DialogInput.text(CHAMP, Messages.item(m.text("fenetre-phrase.champ", "nom", nom, "max", String.valueOf(max))))
                    .width(LARGEUR).maxLength(max)
                    .initial(actuelle.length() <= max ? actuelle : actuelle.substring(0, max)).build();
            ActionButton enregistrer = bouton("enregistrer", nom, (reponse, joueur) -> present(id, p -> {
                String texte = nettoyer(reponse.getText(CHAMP));
                if (texte.isEmpty()) {
                    retour.run();
                } else {
                    envoyer(p, texte);
                }
            }));
            ActionButton normale = bouton("normale", nom, (reponse, joueur) -> present(id, p -> {
                Jake j = plugin.registry().get(ile);
                if (j != null && permis(p, ile)) {
                    effacer(p, j);
                }
            }));
            // Échap fait la même chose que ce bouton
            ActionButton annuler = bouton("annuler", nom, (reponse, joueur) -> present(id, p -> retour.run()));
            DialogBase base = DialogBase.builder(Component.empty()).canCloseWithEscape(true)
                    .afterAction(DialogBase.DialogAfterAction.CLOSE).body(corps).inputs(List.of(champ)).build();
            DialogType boutons = actuelle.isEmpty() ? DialogType.confirmation(enregistrer, annuler)
                    : DialogType.multiAction(List.of(enregistrer, normale), annuler, 2);
            Dialog fenetre = Dialog.create(f -> f.empty().base(base).type(boutons));
            player.closeInventory();
            aveuglement.show(player, fenetre);
            return true;
        } catch (RuntimeException | LinkageError e) {
            plugin.getLogger().log(Level.WARNING, "Fenêtre de la phrase impossible pour " + player.getName()
                    + ", elle s'écrit avec /jake phrase.", e);
            return false;
        }
    }

    private ActionButton bouton(String cle, String nom, DialogActionCallback action) {
        return ActionButton.builder(Messages.item(plugin.messages().text("fenetre-phrase." + cle, "nom", nom))).width(145)
                .action(DialogAction.customClick(action, ClickCallback.Options.builder().uses(1)
                        .lifetime(Duration.ofMinutes(10)).build())).build();
    }

    //ENREGISTREMENT----------

    /** Le texte repart dans la commande du joueur : les filtres de commandes la lisent, puis elle revient à {@link #ecrire}. */
    void envoyer(Player player, String texte) {
        player.chat("/jake phrase " + nettoyer(texte));
    }

    /** /jake phrase suivi d'un texte. */
    void ecrire(Player player, Jake jake, String brut) {
        Settings s = plugin.settings();
        String texte = nettoyer(brut);
        if (!texte.isEmpty() && !texte.equals(brut.strip()) && renvois.add(player.getUniqueId())) {
            // les filtres ont lu le texte avec ses codes : ils relisent celui que Jake dira
            try {
                envoyer(player, texte);
            } finally {
                renvois.remove(player.getUniqueId());
            }
            return;
        }
        if (texte.isEmpty() || NORMALE.contains(texte.toLowerCase(Locale.ROOT))) {
            effacer(player, jake);
        } else if (!s.phraseEnabled) {
            refuser(player, "phrase-fermee", "nom", nom(jake));
        } else if (texte.length() > s.phraseMax) {
            refuser(player, "phrase-longue", "max", String.valueOf(s.phraseMax));
        } else if (texte.equals(jake.data().phrase())) {
            plugin.messages().send(player, "phrase-deja", "nom", nom(jake));
        } else if (!s.phraseMuted || !mutes.active()) {
            poser(player, jake, texte);
        } else {
            UUID id = player.getUniqueId();
            UUID ile = jake.island();
            InetSocketAddress adresse = player.getAddress();
            String ip = adresse == null || adresse.getAddress() == null ? null : adresse.getAddress().getHostAddress();
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                boolean muet = mutes.isMuted(id, ip);
                present(id, p -> {
                    // le temps de cette lecture, le joueur a pu quitter l'île ou Jake disparaître
                    Jake j = plugin.registry().get(ile);
                    if (j == null || !permis(p, ile)) {
                        return;
                    }
                    if (muet) {
                        refuser(p, "phrase-muet", "nom", nom(j));
                    } else {
                        poser(p, j, texte);
                    }
                });
            });
        }
    }

    private void poser(Player player, Jake jake, String texte) {
        plugin.manager().setPhrase(jake, texte, player.getName());
        plugin.getLogger().info("Phrase de Jake pour les visiteurs, île " + jake.island() + ", écrite par "
                + player.getName() + " : " + texte);
        plugin.sound(player, plugin.settings().soundSuccess);
        plugin.messages().send(player, "phrase-change", "nom", nom(jake), "phrase", texte);
    }

    /** Jake reprend ses répliques à lui. */
    private void effacer(Player player, Jake jake) {
        plugin.manager().setPhrase(jake, "", "");
        plugin.sound(player, plugin.settings().soundSuccess);
        plugin.messages().send(player, "phrase-normale", "nom", nom(jake));
    }

    //OUTILS----------

    private boolean permis(Player player, UUID ile) {
        Island island = plugin.islands().byId(ile);
        return island != null && plugin.islands().canUse(player, island, true) && player.hasPermission("shislandjake.phrase");
    }

    private void refuser(Player player, String cle, String... jetons) {
        plugin.sound(player, plugin.settings().soundRefusal);
        plugin.messages().send(player, cle, jetons);
    }

    private String nom(Jake jake) {
        return plugin.messages().jakeName(jake.data().type());
    }

    private void present(UUID id, Consumer<Player> action) {
        if (plugin.isEnabled()) {
            plugin.sync(() -> {
                Player player = Bukkit.getPlayer(id);
                if (player != null) {
                    action.accept(player);
                }
            });
        }
    }
}
