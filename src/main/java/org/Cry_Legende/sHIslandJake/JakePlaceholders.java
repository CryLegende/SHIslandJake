package org.Cry_Legende.sHIslandJake;

import com.bgsoftware.superiorskyblock.api.island.Island;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

import java.util.Locale;

/**
 * %shislandjake_type%, %shislandjake_type_nom%, %shislandjake_nom%, %shislandjake_visible% : le Jake de l'île
 * du joueur ; %shislandjake_discret% : le réglage « Jake discret » du joueur ; %shislandjake_bonus_…% : le bonus
 * d'île de l'apparence posée, lu dans ce que {@link BonusIles} a rangé (jamais de calcul ici). Peut être appelé hors
 * du fil principal : seules des données immuables (ou concurrentes) sont lues.
 */
final class JakePlaceholders extends PlaceholderExpansion {

    private static final String BONUS = "bonus_";
    private static final String TEXTE = "_texte";

    private final SHIslandJake plugin;

    JakePlaceholders(SHIslandJake plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "shislandjake";
    }

    @Override
    public String getAuthor() {
        return "Cry_Legende";
    }

    @Override
    public String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        if (player == null) {
            return "";
        }
        if (params.equalsIgnoreCase("discret")) {
            return plugin.messages().text(plugin.discret().est(player.getUniqueId())
                    ? "placeholders.discret-oui" : "placeholders.discret-non");
        }
        String demande = params.toLowerCase(Locale.ROOT);
        if (demande.startsWith(BONUS)) {
            return bonus(player, demande.substring(BONUS.length()));
        }
        Island island = plugin.islands().of(player.getUniqueId());
        Jake jake = island == null ? null : plugin.registry().get(island.getUniqueId());
        if (jake == null) {
            return "";
        }
        JakeData d = jake.data();
        return switch (params.toLowerCase(Locale.ROOT)) {
            case "type" -> d.type();
            case "type_nom" -> plugin.messages().typeName(d.type());
            case "nom" -> plugin.messages().jakeName(d.type());
            case "visible" -> plugin.messages().text(d.visible() ? "placeholders.visible" : "placeholders.cache");
            default -> null;
        };
    }

    /**
     * bonus_effet, bonus_valeur, bonus_joueur, bonus_niveau : le bonus de l'apparence posée ; bonus_&lt;effet&gt; : le
     * bonus de l'île pour cet effet (0 si l'apparence posée ne le donne pas) ; bonus_&lt;effet&gt;_texte : sa forme de
     * messages.yml, vide quand il vaut 0. Sans île, sans Jake ou sans bonus : effet et joueur vides, nombres à 0.
     */
    private String bonus(OfflinePlayer player, String quoi) {
        Island island = plugin.islands().of(player.getUniqueId());
        BonusCalcul.Entree e = island == null ? null : plugin.bonus().entree(island.getUniqueId());
        switch (quoi) {
            case "effet" -> {
                return e == null ? "" : e.effet();
            }
            case "valeur" -> {
                return BonusCalcul.nombre(e == null ? 0 : e.valeur());
            }
            case "joueur" -> {
                return e == null ? "" : e.joueur();
            }
            case "niveau" -> {
                return BonusCalcul.nombre(e == null ? 0 : e.niveau());
            }
            default -> {
            }
        }
        boolean texte = quoi.endsWith(TEXTE);
        String effet = texte ? quoi.substring(0, quoi.length() - TEXTE.length()) : quoi;
        if (!BonusCalcul.effetValide(effet)) {
            return null;
        }
        double valeur = e != null && e.effet().equals(effet) ? e.valeur() : 0;
        if (!texte) {
            return BonusCalcul.nombre(valeur);
        }
        return valeur > 0 ? plugin.messages().text("placeholders.bonus-texte", "jake",
                plugin.messages().jakeName(e.apparence()), "valeur", BonusCalcul.affiche(valeur), "effet", effet) : "";
    }
}
