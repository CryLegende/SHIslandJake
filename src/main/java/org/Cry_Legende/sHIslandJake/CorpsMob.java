package org.Cry_Legende.sHIslandJake;

import org.Cry_Legende.sHNPCHolograms.api.Affichages;
import org.Cry_Legende.sHNPCHolograms.api.Pnj;
import org.Cry_Legende.sHNPCHolograms.api.ReglagesPnj;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Corps de secours : une créature montrée par SHNPCHolograms, jamais écrite dans son fichier. Il choisit seul à qui la montrer
 * (distance, murs). Le regard par joueur est fait par le suivi ({@link JakeTracker}). Fil principal.
 */
final class CorpsMob implements Corps {

    private final SHIslandJake plugin;

    CorpsMob(SHIslandJake plugin) {
        this.plugin = plugin;
    }

    /** Dessine le Jake sous cette apparence (une apparence « mob »). */
    boolean montrer(Jake jake, Settings.Apparence apparence) {
        if (jake.handle() != null) {
            return true;
        }
        Location location = jake.location();
        if (location == null || apparence.mob() == null) {
            return false;
        }
        Settings settings = plugin.settings();
        Pnj handle = Affichages.pnj(plugin, "shislandjake-" + jake.data().island(), new ReglagesPnj(location).type(apparence.mob())
                .distance(settings.viewDistance).contour(settings.glowing ? settings.glowColor : null));
        handle.auClic((player, left) -> {
            if (!left || plugin.settings().leftClick) {
                plugin.sync(() -> plugin.listener().clickJake(player, jake));
            }
        });
        jake.setHandle(handle);
        return true;
    }

    @Override
    public void retirer(Jake jake) {
        Pnj handle = jake.handle();
        if (handle != null) {
            jake.setHandle(null);
            handle.retirer();
        }
    }

    @Override
    public void voir(Jake jake, Player joueur, boolean visible) {
    }

    @Override
    public boolean jouer(Jake jake, String animation, Player pour) {
        return false;
    }

    @Override
    public void arreter(Jake jake, Player pour) {
    }

    @Override
    public int duree(Jake jake, String animation) {
        return -1;
    }

    @Override
    public boolean vivant(Jake jake) {
        return jake.handle() != null;
    }
}
