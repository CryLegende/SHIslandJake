package org.Cry_Legende.sHIslandJake;

import com.bgsoftware.superiorskyblock.api.SuperiorSkyblockAPI;
import org.Cry_Legende.socle.NomsJeu;
import org.Cry_Legende.socle.Rideau;
import org.Cry_Legende.socle.Socle;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.util.List;
import java.util.logging.Level;

public final class SHIslandJake extends JavaPlugin {

    private static final long SAVE_TICKS = 100L;
    private static final long CLEAN_TICKS = 6000L;
    private static final long ENGINE_TICKS = 600L;
    /** Sections de config.yml dont les clés sont des entrées : jamais complétées depuis le jar. */
    private static final String[] CONTENUS_CONFIG = {"reactions", "types", "ambiance.durees",
            "apparences.remplacements", "menu.principal.retours", "menu.visiteur.boutons"};
    /** Sections de messages.yml dont les clés sont des entrées : répliques par caractère, textes par apparence. */
    private static final String[] CONTENUS_MESSAGES = {"repliques", "types", "menu.visiteur.boutons"};

    private volatile Settings settings;
    private volatile Messages messages;
    private Islands islands;
    private AlertCondition alerts;
    private JakeRegistry registry;
    private JakeStore store;
    private Textes textes;
    private JakeDisplay display;
    private JakeManager manager;
    private JakeTracker tracker;
    private final JakeListener listener = new JakeListener(this);
    private Reactions reactions;
    private Classement classement;
    private Phrase phrase;
    private Discret discret;
    private MoveSessions moves;
    private JakeCommands commands;
    private BonusIles bonus;
    private IslandSubCommand islandCommand;
    private BukkitTask saveTask;
    private BukkitTask cleanTask;
    private BukkitTask engineTask;
    private JakePlaceholders placeholders;
    private Thread mainThread;
    private long loadMillis;
    private final Mesures mesures = new Mesures();

    @Override
    public void onEnable() {
        Socle.demarrer(this);
        // ce que montre le plugin n'est plus dessiné derrière un mur
        Rideau.tirer(this);
        mainThread = Thread.currentThread();
        poserGuide();
        try {
            settings = new Settings(readConfig(), getLogger());
            messages = new Messages(readMessages());
        } catch (FichiersConfig.FichierInvalide e) {
            getLogger().log(Level.SEVERE, "Configuration illisible, SHIslandJake s'arrête : " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        verifierSons();

        islands = new Islands();
        alerts = new AlertCondition(this);
        registry = new JakeRegistry();
        store = new JakeStore(getDataFolder(), getLogger());
        long start = System.nanoTime();
        int replaced = 0;
        try {
            int[] changes = new int[1];
            for (JakeData data : settings.remplacements.appliquer(store.load().jakes(), changes)) {
                registry.add(new Jake(data));
            }
            replaced = changes[0];
            loadMillis = (System.nanoTime() - start) / 1_000_000;
        } catch (IOException | InvalidConfigurationException e) {
            // Mieux vaut ne rien dessiner que réécrire le fichier sans les Jake qu'on n'a pas su lire
            getLogger().log(Level.SEVERE, "jakes.yml illisible, SHIslandJake s'arrête sans y toucher : " + e.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        if (replaced > 0) {
            store.markDirty();
            getLogger().info("apparences.remplacements : " + replaced + " Jake ont changé d'apparence.");
        }
        discret = new Discret(this);
        bonus = new BonusIles(this);
        textes = new Textes(this);
        display = new JakeDisplay(this, registry, textes);
        manager = new JakeManager(this, registry, store, display, islands);
        tracker = new JakeTracker(this, registry, display, textes);
        display.setTracker(tracker);
        manager.setTracker(tracker);
        reactions = new Reactions(this);
        classement = new Classement(this, store);
        phrase = new Phrase(this);
        moves = new MoveSessions(this);
        commands = new JakeCommands(this);

        getServer().getPluginManager().registerEvents(listener, this);
        PluginCommand jake = getCommand("jake");
        jake.setExecutor(commands.player());
        jake.setTabCompleter(commands.player());
        PluginCommand admin = getCommand("shislandjake");
        admin.setExecutor(commands.admin());
        admin.setTabCompleter(commands.admin());
        if (!settings.islandSubCommands.isEmpty()) {
            islandCommand = new IslandSubCommand(this, settings.islandSubCommands);
            SuperiorSkyblockAPI.registerCommand(islandCommand);
        }
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            placeholders = new JakePlaceholders(this);
            placeholders.register();
        }
        // rechargement à chaud : les joueurs déjà là gardent leur réglage « discret »
        for (Player player : Bukkit.getOnlinePlayers()) {
            discret.charger(player);
        }

        tracker.start();
        display.signalerDurees(false);
        saveTask = getServer().getScheduler().runTaskTimer(this, () -> store.flush(registry), SAVE_TICKS, SAVE_TICKS);
        cleanTask = getServer().getScheduler().runTaskTimer(this, () -> reactions.nettoyer(), CLEAN_TICKS, CLEAN_TICKS);
        // un « /bdc reload » peut rallumer ou éteindre le rendu du moteur sans activer ni arrêter le plugin
        engineTask = getServer().getScheduler().runTaskTimer(this, () -> display.moteurChange(), ENGINE_TICKS, ENGINE_TICKS);
        // Une fois le serveur lancé, SuperiorSkyblock2 connaît toutes les îles
        getServer().getScheduler().runTask(this, () -> {
            int removed = manager.pruneOrphans();
            if (removed > 0) {
                getLogger().info(removed + " Jake d'îles supprimées retirés.");
            }
            bonus.demarrer();
            classement.demarrer();
        });
        getLogger().info(registry.size() + " Jake chargés (jakes.yml lu en " + loadMillis + " ms), "
                + settings.reactions.toutes().size() + " réactions.");
    }

    @Override
    public void onDisable() {
        // un menu resté ouvert ne serait plus protégé des clics
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof MenuDeJake) {
                player.closeInventory();
            }
        }
        if (saveTask != null) {
            saveTask.cancel();
        }
        if (cleanTask != null) {
            cleanTask.cancel();
        }
        if (engineTask != null) {
            engineTask.cancel();
        }
        if (bonus != null) {
            bonus.arreter();
        }
        if (classement != null) {
            classement.arreter();
        }
        if (phrase != null) {
            phrase.arreter();
        }
        if (placeholders != null) {
            try {
                placeholders.unregister();
            } catch (RuntimeException | LinkageError ignored) {
                // PlaceholderAPI déjà arrêté
            }
        }
        // tout ce qui a été envoyé en paquets est détruit chez les joueurs (textes, bulles, zones)
        if (tracker != null) {
            tracker.stop();
        }
        if (textes != null) {
            textes.arreter();
        }
        if (moves != null) {
            moves.clear();
        }
        if (islandCommand != null) {
            try {
                SuperiorSkyblockAPI.getCommands().unregisterCommand(islandCommand);
            } catch (RuntimeException ignored) {
                // SSB2 déjà arrêté
            }
        }
        if (display != null) {
            display.releaseAll();
        }
        if (store != null && registry != null) {
            store.close(registry);
        }
    }

    //RECHARGEMENT----------

    /** Le guide du staff (LISEZ-MOI.txt) est réécrit à côté de config.yml : il suit toujours la version du jar. */
    private void poserGuide() {
        saveResource("LISEZ-MOI.txt", true);
    }

    /** Relit config.yml (réactions comprises) et messages.yml ; un fichier invalide laisse l'ancienne configuration. */
    void reload(CommandSender sender) {
        poserGuide();
        Settings newSettings;
        Messages newMessages;
        try {
            newSettings = new Settings(readConfig(), getLogger());
            newMessages = new Messages(readMessages());
        } catch (FichiersConfig.FichierInvalide e) {
            getLogger().warning(e.fichier() + " invalide, rechargement annulé : " + e.getCause().getMessage());
            messages.send(sender, "recharge-erreur", "fichier", e.fichier());
            return;
        }
        if (!newSettings.islandSubCommands.equals(settings.islandSubCommands)) {
            getLogger().info("sous-commandes-ile ne change qu'au prochain démarrage.");
        }
        tracker.stop();
        textes.arreter();
        display.releaseAll();
        settings = newSettings;
        messages = newMessages;
        verifierSons();
        reactions.recharge();
        phrase.recharge();
        classement.demarrer();
        int replaced = manager.applyReplacements(newSettings.remplacements);
        if (replaced > 0) {
            getLogger().info("apparences.remplacements : " + replaced + " Jake ont changé d'apparence.");
        }
        // nouvelles apparences, nouveaux paliers : toutes les îles sont recalculées
        bonus.demarrer();
        tracker.start();
        display.signalerDurees(true);
        messages.send(sender, "recharge", "reactions", String.valueOf(newSettings.reactions.toutes().size()));
    }

    /**
     * config.yml, complété par les options nouvelles du jar. Settings donne lui-même la valeur d'une option absente :
     * aucune valeur du jar n'entre en douce dans une réaction ou une apparence du serveur.
     */
    private YamlConfiguration readConfig() throws FichiersConfig.FichierInvalide {
        YamlConfiguration yaml = FichiersConfig.charger(this, "config.yml", CONTENUS_CONFIG);
        yaml.setDefaults(new YamlConfiguration());
        return yaml;
    }

    /** messages.yml, complété par les textes nouveaux du jar ; le jar sert de valeurs par défaut. */
    private YamlConfiguration readMessages() throws FichiersConfig.FichierInvalide {
        return FichiersConfig.charger(this, "messages.yml", CONTENUS_MESSAGES);
    }

    //OUTILS----------

    /**
     * Exécute la tâche sur le fil principal, tout de suite si on y est déjà. Avec les mondes en parallèle
     * (DivineMC), les événements d'un joueur arrivent sur le fil de son monde et Bukkit.isPrimaryThread() y répond
     * vrai : on compare donc au fil relevé dans onEnable. Les tâches du fil principal ne tournent jamais en même
     * temps que les mondes.
     */
    void sync(Runnable task) {
        if (Thread.currentThread() == mainThread) {
            task.run();
        } else if (isEnabled()) {
            Bukkit.getScheduler().runTask(this, task);
        }
    }

    /**
     * Joue au joueur seul « nom [volume [pitch]] » (volume et pitch valent 1 s'ils manquent) ; vide ou « none » = aucun son. Un nom
     * que le jeu ne connaît pas est dit dans la console et ne joue rien : il n'arrête jamais l'action en cours.
     */
    void sound(Player player, String sound) {
        if (sound == null || sound.isBlank() || sound.trim().equalsIgnoreCase("none")) {
            return;
        }
        Sound son = son(sound);
        String[] parts = sound.trim().split("\\s+");
        float volume = 1f;
        float pitch = 1f;
        try {
            if (parts.length > 1) {
                volume = Float.parseFloat(parts[1].replace(',', '.'));
            }
            if (parts.length > 2) {
                pitch = Float.parseFloat(parts[2].replace(',', '.'));
            }
        } catch (NumberFormatException e) {
            getLogger().warning("Son illisible dans la config (« nom volume pitch » attendu) : " + sound);
            return;
        }
        if (son != null) {
            player.playSound(player.getLocation(), son, volume, pitch);
        }
    }

    /** Le son écrit au début de « nom volume pitch » ; null pour un nom que le jeu ne connaît pas, dit dans la console. */
    private Sound son(String ecrit) {
        return NomsJeu.son(ecrit.trim().split("\\s+")[0], getLogger(), "config.yml, sons");
    }

    /** Au chargement, dit tout de suite les sons mal écrits plutôt qu'au premier clic d'un joueur. */
    private void verifierSons() {
        for (String ecrit : List.of(settings.soundClick, settings.soundMenu, settings.soundNavigation, settings.soundSuccess,
                settings.soundRefusal)) {
            if (!ecrit.isBlank() && !ecrit.trim().equalsIgnoreCase("none")) {
                son(ecrit);
            }
        }
    }

    Settings settings() {
        return settings;
    }

    Messages messages() {
        return messages;
    }

    Islands islands() {
        return islands;
    }

    AlertCondition alerts() {
        return alerts;
    }

    JakeRegistry registry() {
        return registry;
    }

    JakeManager manager() {
        return manager;
    }

    JakeDisplay display() {
        return display;
    }

    JakeListener listener() {
        return listener;
    }

    JakeTracker tracker() {
        return tracker;
    }

    Textes textes() {
        return textes;
    }

    Reactions reactions() {
        return reactions;
    }

    Classement classement() {
        return classement;
    }

    Phrase phrase() {
        return phrase;
    }

    Discret discret() {
        return discret;
    }

    MoveSessions moves() {
        return moves;
    }

    JakeCommands commands() {
        return commands;
    }

    BonusIles bonus() {
        return bonus;
    }

    Mesures mesures() {
        return mesures;
    }
}
