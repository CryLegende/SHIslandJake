package org.Cry_Legende.sHIslandJake;

import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.island.SortingType;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Jake danse pour les membres de l'île quand elle monte dans le classement de SuperiorSkyblock2 (config.yml, « danse »). Les
 * premières places sont relevées hors du fil principal ; {@link Paliers} dit quelles îles viennent de monter. Chaque
 * membre voit la danse une fois : tout de suite s'il est près de Jake, sinon à son retour près de lui, le jour même.
 */
final class Classement {

    private static final String FICHIER = "classement.yml";

    /** Une montée à montrer aux membres : le palier, le jour, et ceux qui l'ont vue. */
    private record Montee(int palier, LocalDate jour, Set<UUID> vus) {
    }

    private final SHIslandJake plugin;
    private final JakeStore store;
    private final Paliers paliers = new Paliers();
    private final Map<UUID, Montee> montees = new HashMap<>();
    /** Classement et seuils en cours ; null tant que classement.yml n'est pas lu. */
    private String seuils;
    private BukkitTask tache;
    private volatile boolean erreurDite;

    Classement(SHIslandJake plugin, JakeStore store) {
        this.plugin = plugin;
        this.store = store;
    }

    /** Démarrage et rechargement. */
    void demarrer() {
        arreter();
        Settings s = plugin.settings();
        if (!s.danceEnabled) {
            return;
        }
        if (seuils == null) {
            charger(s);
        } else if (!seuils.equals(seuils(s))) {
            // d'autres seuils : les îles déjà classées ne viennent pas de monter
            paliers.reprendre(Map.copyOf(paliers.iles()), false);
        }
        seuils = seuils(s);
        tache = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::relever, s.danceCheckTicks, s.danceCheckTicks);
    }

    void arreter() {
        if (tache != null) {
            tache.cancel();
            tache = null;
        }
    }

    //RELEVÉ----------

    /** Hors du fil principal : la liste triée de SuperiorSkyblock2 est déjà en mémoire, elle est copiée et lue. */
    private void relever() {
        Settings s = plugin.settings();
        Map<UUID, Integer> places = new HashMap<>();
        try {
            int place = 0;
            for (Island island : SuperiorSkyblockAPI.getGrid().getIslands(SortingType.getByName(s.danceRanking))) {
                if (++place > s.danceTiers.getFirst()) {
                    break;
                }
                places.put(island.getUniqueId(), place);
            }
        } catch (RuntimeException e) {
            if (!erreurDite) {
                erreurDite = true;
                plugin.getLogger().log(Level.WARNING, "Classement « " + s.danceRanking + " » illisible (danse.classement), Jake ne danse pas.", e);
            }
            return;
        }
        plugin.sync(() -> appliquer(places));
    }

    private void appliquer(Map<UUID, Integer> places) {
        Settings s = plugin.settings();
        if (tache == null) {
            return;
        }
        Map<UUID, Paliers.Ile> avant = Map.copyOf(paliers.iles());
        boolean connus = paliers.connus();
        for (Paliers.Fete f : paliers.relever(places, s.danceTiers, System.currentTimeMillis(), s.dancePauseMillis, s.danceAgainMillis)) {
            montees.put(f.ile(), new Montee(f.palier(), LocalDate.now(), new HashSet<>()));
        }
        montees.values().removeIf(m -> !m.jour().equals(LocalDate.now()));
        if (!montees.isEmpty()) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                Island island = plugin.islands().of(player);
                if (island != null) {
                    montrer(player, island.getUniqueId());
                }
            }
        }
        if (connus != paliers.connus() || !avant.equals(paliers.iles())) {
            sauver(s);
        }
    }

    /** Un joueur est près de ce Jake : la danse qu'il n'a pas encore vue. Vrai si elle part. */
    boolean montrer(Player player, UUID ile) {
        Montee m = montees.get(ile);
        if (m == null || !m.jour().equals(LocalDate.now()) || m.vus().contains(player.getUniqueId())
                || !plugin.reactions().feter(player, ile, m.palier())) {
            return false;
        }
        m.vus().add(player.getUniqueId());
        if (paliers.vue(ile)) {
            sauver(plugin.settings());
        }
        return true;
    }

    //FICHIER----------

    /** Les places déjà fêtées ; une montée d'aujourd'hui que personne n'a vue avant l'arrêt attend encore ses membres. */
    private void charger(Settings s) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), FICHIER));
        Map<UUID, Paliers.Ile> gardees = new HashMap<>();
        ConfigurationSection iles = yaml.getConfigurationSection("iles");
        if (iles != null) {
            for (String cle : iles.getKeys(false)) {
                String[] v = iles.getString(cle, "").split(" ");
                try {
                    Paliers.Ile ile = new Paliers.Ile(Integer.parseInt(v[0]), Integer.parseInt(v[1]), Long.parseLong(v[2]),
                            Boolean.parseBoolean(v[3]));
                    UUID id = UUID.fromString(cle);
                    gardees.put(id, ile);
                    LocalDate jour = Instant.ofEpochMilli(ile.quand()).atZone(ZoneId.systemDefault()).toLocalDate();
                    if (!ile.vue() && ile.fete() != 0 && jour.equals(LocalDate.now())) {
                        montees.put(id, new Montee(ile.fete(), jour, new HashSet<>()));
                    }
                } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException e) {
                    plugin.getLogger().warning(FICHIER + " : l'île « " + cle + " » est illisible, ignorée.");
                }
            }
        }
        paliers.reprendre(gardees, seuils(s).equals(yaml.getString("seuils")));
    }

    private void sauver(Settings s) {
        StringBuilder out = new StringBuilder("# SHIslandJake : places du classement déjà fêtées par Jake (config.yml, danse).\n"
                + "# île : palier en ce moment, dernier palier fêté, quand (ms), vu par un membre. Fichier réécrit par le plugin.\n");
        out.append("seuils: '").append(seuils(s)).append("'\niles:\n");
        paliers.iles().forEach((id, e) -> out.append("  ").append(id).append(": '").append(e.palier()).append(' ')
                .append(e.fete()).append(' ').append(e.quand()).append(' ').append(e.vue()).append("'\n"));
        store.ecrire(FICHIER, out.toString());
    }

    private static String seuils(Settings s) {
        return s.danceRanking + " " + s.danceTiers;
    }
}
