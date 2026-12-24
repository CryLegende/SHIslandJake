package org.Cry_Legende.sHIslandJake;

import net.kyori.adventure.text.format.NamedTextColor;
import org.Cry_Legende.socle.NomsJeu;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Display;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.logging.Logger;

/**
 * Réglages lus dans config.yml, figés jusqu'au prochain reload.
 */
public final class Settings {

    /**
     * Une apparence de Jake. {@code modele} non vide = un modèle de BlockDisplayCreator ({@code taille} = son échelle),
     * sinon {@code mob} = le corps de secours dessiné par FancyNpcs. {@code hauteur} et la zone cliquable valent NaN
     * quand elles doivent venir du dessin du modèle. {@code permissionUsage} null = apparences.permission-usage ;
     * {@code bonus} null = l'apparence ne donne pas de bonus d'île.
     */
    public record Apparence(String id, String modele, float taille, EntityType mob, String icone, double hauteur,
                            double zoneLargeur, double zoneHauteur, String permission, String caractere,
                            Map<String, String> sons, List<String> scenes, List<String> vie, List<String> obtention,
                            String obtentionValeur, String permissionUsage, BonusCalcul.Regle bonus) {

        public boolean estModele() {
            return !modele.isEmpty();
        }

        /** L'apparence s'obtient (droit ou conditions) : elle demande aussi le droit d'usage. */
        public boolean aObtention() {
            return !permission.isEmpty() || !obtention.isEmpty();
        }
    }

    /** Ce qu'un joueur peut faire d'une apparence dans le menu Apparence. */
    public enum Etat {
        DISPONIBLE,
        /** Il n'a pas le droit d'obtention de l'apparence. */
        NON_OBTENUE,
        /** Obtenue, mais son grade ne permet pas de l'utiliser. */
        RESERVE
    }

    /** Cadre d'un menu : lignes, vitres du bord et de l'accent, objet des autres cases (null = vides), tête de Jake. */
    public record Frame(int rows, Material fill, Material ring, List<Integer> ringSlots, Material accent,
                        List<Integer> accentSlots, int headSlot, String headIcon) {

        public int size() {
            return rows * 9;
        }
    }

    /** Bouton du menu des visiteurs : conditions lues pour le chef de l'île, commande lancée par le visiteur. */
    public record Bouton(String cle, List<String> si, String icone, String commande) {
    }

    /** Apparence de secours quand la configuration n'en a aucune dessinable par FancyNpcs. */
    private static final Apparence VILLAGEOIS = new Apparence("VILLAGER", "", 1f, EntityType.VILLAGER,
            "VILLAGER_SPAWN_EGG", 2.1, Double.NaN, Double.NaN, "", "defaut", Map.of(), List.of(), List.of(), List.of(), "",
            null, null);

    public final String defaultType;
    public final boolean defaultVisible;
    public final boolean createWithIsland;
    public final Vector offset;
    public final float yaw;
    public final float pitch;

    public final int viewDistance;
    public final int trackerInterval;
    /** Un joueur qui n'a pas bougé de plus que ça (carré, en blocs²) et pour qui rien n'a changé est sauté. */
    public final double moveThresholdSquared;
    /** Un passage complet au moins toutes ces ticks, même pour un joueur immobile. */
    public final int fullPassTicks;
    /** Appartenance à l'île relue toutes ces ticks. */
    public final int memberCheckTicks;
    /** Le moteur est interrogé sur un modèle montré (encore là ?) toutes ces ticks, et à chaque arrivée d'un joueur. */
    public final int modelCheckTicks;
    public final long forgetMillis;
    public final boolean lookAtPlayers;
    public final int lookDistance;
    public final int lookIntervalTicks;
    public final double lookSpeed;
    public final double lookMinAngle;
    public final double lookMaxPitch;
    public final boolean glowing;
    public final NamedTextColor glowColor;

    public final boolean hologram;
    public final byte billboard;
    /** Couleur ARGB du fond du nom et de l'alerte ; null = fond gris de Minecraft. */
    public final Integer background;
    public final boolean textShadow;
    public final int lineWidth;
    public final double defaultHeight;
    /** Textes abaissés sous un bloc qui occupe leur place : hauteur minimale, place des paroles, rythme de lecture. */
    public final boolean textsUnderBlocks;
    public final double textsMinHeight;
    public final double speechSpace;
    public final int blocksCheckTicks;

    public final Integer bubbleBackground;
    public final int bubbleLineWidth;
    public final int ticksPerWord;
    public final double bubbleBaseSeconds;
    public final double bubblePerCharacter;
    public final int bubbleGrowTicks;

    public final String clickCommand;
    public final boolean leftClick;
    public final boolean sneakOpensMenu;
    public final boolean membersCanClick;
    public final long clickDelayMillis;
    public final String clickAnimation;

    public final String noArgCommand;
    /** /jake avec un argument que le plugin ne connaît pas ; {arguments} = ce que le joueur a tapé. Vide = l'utilisation. */
    public final String unknownCommand;
    public final List<String> unknownSuggestions;

    public final boolean alertEnabled;
    public final String alertPlaceholder;
    public final String alertValue;
    public final double alertOffset;
    public final int alertCheckTicks;

    public final int moveSeconds;
    public final List<String> islandSubCommands;

    /** Apparences, dans l'ordre du menu, par identifiant en majuscules. */
    public final Map<String, Apparence> types;
    /** Apparence dessinée par FancyNpcs quand un modèle manque. */
    public final Apparence secours;
    public final String usagePermission;
    /** Identifiant de l'apparence de secours nommée dans apparences.secours (jamais proposée) ; vide = aucune. */
    public final String secoursCache;
    public final Remplacements remplacements;
    public final double defaultZoneWidth;
    public final double defaultZoneHeight;
    public final double maxZoneWidth;
    /** Marge entre le haut du dessin d'un modèle et le bas du nom. */
    public final double textMargin;
    /** Un Jake resté en secours alors que son apparence a un modèle réessaie le modèle toutes ces ticks. */
    public final int modelRetryTicks;

    public final boolean ambianceEnabled;
    /** Animations de vie (types.<ID>.vie) enchaînées pour le joueur qui regarde Jake ; aussi pour un joueur discret. */
    public final boolean vieEnabled;
    public final boolean vieSiDiscret;
    public final double ambianceDistance;
    /** Cosinus de « angle-vue » : Jake est devant le joueur quand le cosinus de l'angle est au moins celui-là. */
    public final double ambianceCosine;
    public final int ambiancePauseMinTicks;
    public final int ambiancePauseMaxTicks;
    public final int defaultAnimationTicks;
    /** Durée de chaque animation de chaque modèle (ambiance.durees.<modèle>.<animation>), en ticks. */
    public final Map<String, Map<String, Integer>> animationTicks;

    public final ReglagesReactions reactions;

    public final int closeTicks;
    public final Frame mainFrame;
    public final int typeSlot;
    public final int visibilitySlot;
    public final Material visibleMaterial;
    public final Material hiddenMaterial;
    public final int positionSlot;
    public final Material positionMaterial;
    public final int discreetSlot;
    public final Material discreetMaterial;
    public final Material talkativeMaterial;
    public final int phraseSlot;
    public final Material phraseMaterial;
    public final int backSlot;
    public final Material backMaterial;
    public final String backCommand;
    /** Retour selon d'où le menu a été ouvert : /jake reglages <origine> ; une origine inconnue garde backCommand. */
    public final Map<String, String> backByOrigin;
    public final Frame typesFrame;
    public final int typesBackSlot;
    public final Material typesBackMaterial;
    public final int typesPreviousSlot;
    public final int typesNextSlot;
    public final Material typesPageMaterial;

    /** Un visiteur qui clique sur Jake voit ce que l'île lui ouvre ; faux : son clic est refusé. */
    public final boolean visitorMenu;
    public final Frame visitorFrame;
    public final List<Bouton> visitorButtons;
    /** Noms de warps écrits au plus sous un bouton ({liste-warps}). */
    public final int visitorWarps;

    public final boolean phraseEnabled;
    public final int phraseMax;
    /** Réaction dont la phrase de l'île remplace la réplique, pour un visiteur ; aussi celle du clic d'un visiteur. */
    public final String phraseReaction;
    /** Un joueur muet ne peut pas la changer. */
    public final boolean phraseMuted;
    public final String phraseDialogIf;
    public final boolean phraseBlind;

    public final boolean danceEnabled;
    public final String danceRanking;
    /** Paliers fêtés, du plus grand au plus petit. */
    public final List<Integer> danceTiers;
    public final String danceReaction;
    public final long dancePauseMillis;
    public final long danceAgainMillis;
    public final long danceCheckTicks;

    public final String soundClick;
    public final String soundMenu;
    public final String soundNavigation;
    public final String soundSuccess;
    public final String soundRefusal;

    /** Relecture des îles dont l'apparence posée donne un bonus, en ticks. */
    public final long bonusRelectureTicks;
    /** Délai entre la connexion d'un membre et le recalcul du bonus de son île, en ticks. */
    public final long bonusConnexionTicks;
    /** Îles calculées par tick quand toutes sont relues (démarrage, rechargement, relecture). */
    public final int bonusIlesParTick;
    public final List<String> bonusCommandesChangement;
    public final List<String> bonusCommandesPret;
    /** Réaction jouée à la pose d'une apparence à bonus ; vide = aucune. */
    public final String bonusReaction;
    public final long bonusReactionTicks;
    /** L'annonce d'un changement de bonus part ces ticks après le dernier changement de l'île. */
    public final int bonusRegroupementTicks;
    /** Nouvel essai d'une île dont un niveau de membre était illisible, en ticks. */
    public final long bonusEssaiTicks;
    /** Attente au plus des îles au niveau illisible avant les « commandes-pret », en ticks. */
    public final int bonusAttentePretTicks;

    Settings(FileConfiguration c, Logger log) {
        types = Collections.unmodifiableMap(readTypes(c.getConfigurationSection("types"), log));
        String type = Remplacements.id(c.getString("jake.type", "VILLAGER"));
        if (!types.containsKey(type)) {
            String first = types.isEmpty() ? VILLAGEOIS.id() : types.keySet().iterator().next();
            log.warning("jake.type « " + type + " » absent de « types » : " + first + " est utilisé.");
            type = first;
        }
        defaultType = type;
        defaultVisible = c.getBoolean("jake.visible", true);
        createWithIsland = c.getBoolean("jake.creation-avec-ile", true);
        offset = new Vector(c.getDouble("jake.position.x", 3), c.getDouble("jake.position.y", 0),
                c.getDouble("jake.position.z", 6));
        yaw = (float) c.getDouble("jake.position.yaw", 180);
        pitch = (float) c.getDouble("jake.position.pitch", 0);

        String fallback = Remplacements.id(c.getString("apparences.secours", ""));
        Apparence secoursLu = types.get(fallback);
        if (secoursLu == null || secoursLu.estModele()) {
            secoursLu = null;
            for (Apparence a : types.values()) {
                if (!a.estModele()) {
                    secoursLu = a;
                    break;
                }
            }
            if (!fallback.isEmpty()) {
                log.warning("apparences.secours « " + fallback + " » n'est pas une apparence « mob » de « types » : "
                        + (secoursLu == null ? VILLAGEOIS.id() : secoursLu.id()) + " est utilisée.");
            }
        }
        secours = secoursLu == null ? VILLAGEOIS : secoursLu;
        // nommée dans apparences.secours : jamais proposée, ne sert qu'à la place d'un modèle qui manque
        secoursCache = secoursLu != null && secoursLu.id().equals(fallback) ? fallback : "";
        usagePermission = c.getString("apparences.permission-usage", "").trim();
        remplacements = ApparencesLues.filtrer(Remplacements.lire(c.getConfigurationSection("apparences.remplacements")),
                types.keySet(), secoursCache, log::warning);
        defaultZoneWidth = Math.max(0.1, c.getDouble("apparences.zone-clic.largeur", 1.0));
        defaultZoneHeight = Math.max(0.1, c.getDouble("apparences.zone-clic.hauteur", 2.0));
        maxZoneWidth = Math.max(0.1, c.getDouble("apparences.zone-clic.largeur-max", 1.5));
        textMargin = c.getDouble("apparences.marge-texte", 0.25);
        modelRetryTicks = (int) Math.max(20, Math.round(c.getDouble("apparences.reessai-modele-secondes", 60) * 20));

        ambianceEnabled = c.getBoolean("ambiance.actif", true);
        vieEnabled = c.getBoolean("ambiance.vie-actif", true);
        vieSiDiscret = c.getBoolean("ambiance.vie-si-discret", true);
        ambianceDistance = Math.max(1, c.getDouble("ambiance.distance", 10));
        ambianceCosine = Math.cos(Math.toRadians(Math.min(180, Math.max(0, c.getDouble("ambiance.angle-vue", 70)))));
        ambiancePauseMinTicks = (int) Math.round(Math.max(0, c.getDouble("ambiance.pause-min-secondes", 15)) * 20);
        ambiancePauseMaxTicks = (int) Math.round(Math.max(0, c.getDouble("ambiance.pause-max-secondes", 30)) * 20);
        defaultAnimationTicks = (int) Math.max(1, Math.round(c.getDouble("ambiance.duree-defaut-secondes", 8) * 20));
        Map<String, Map<String, Integer>> durees = new HashMap<>();
        ConfigurationSection d = c.getConfigurationSection("ambiance.durees");
        if (d != null) {
            for (String model : d.getKeys(false)) {
                ConfigurationSection m = d.getConfigurationSection(model);
                if (m == null) {
                    log.warning("ambiance.durees." + model + " : une durée se donne par modèle (ambiance.durees.<modèle>.<animation>), ignorée.");
                    continue;
                }
                Map<String, Integer> parAnimation = new HashMap<>();
                for (String anim : m.getKeys(false)) {
                    parAnimation.put(anim, (int) Math.max(1, Math.round(m.getDouble(anim) * 20)));
                }
                durees.put(model, Map.copyOf(parAnimation));
            }
        }
        animationTicks = Map.copyOf(durees);

        viewDistance = Math.max(1, c.getInt("affichage.distance", 32));
        trackerInterval = Math.max(1, c.getInt("affichage.intervalle-ticks", 10));
        double move = Math.max(0, c.getDouble("affichage.mouvement-minimum", 0.25));
        moveThresholdSquared = move * move;
        fullPassTicks = (int) Math.max(trackerInterval, Math.round(c.getDouble("affichage.passage-complet-secondes", 5) * 20));
        memberCheckTicks = (int) Math.max(20, Math.round(c.getDouble("affichage.verification-membre-secondes", 10) * 20));
        modelCheckTicks = (int) Math.max(trackerInterval, Math.round(c.getDouble("affichage.verification-modele-secondes", 5) * 20));
        forgetMillis = Math.max(1, c.getInt("affichage.oubli-minutes", 10)) * 60_000L;
        lookAtPlayers = c.getBoolean("affichage.regarder-joueurs", true);
        lookDistance = Math.max(1, c.getInt("affichage.distance-regard", 6));
        lookIntervalTicks = Math.min(20, Math.max(1, c.getInt("affichage.intervalle-regard-ticks", 2)));
        lookSpeed = Math.max(0, c.getDouble("affichage.vitesse-regard", 180));
        lookMinAngle = Math.max(0.1, c.getDouble("affichage.angle-regard-minimum", 2));
        lookMaxPitch = Math.min(90, Math.max(0, c.getDouble("affichage.inclinaison-regard-max", 40)));
        glowing = c.getBoolean("affichage.brillance", false);
        NamedTextColor color = NamedTextColor.NAMES.value(c.getString("affichage.couleur-brillance", "BLUE").toLowerCase(Locale.ROOT));
        if (color == null) {
            log.warning("affichage.couleur-brillance inconnue : BLUE est utilisée.");
            color = NamedTextColor.BLUE;
        }
        glowColor = color;

        hologram = c.getBoolean("hologramme.active", true);
        billboard = billboard(c.getString("hologramme.orientation", "VERTICAL"), log);
        background = color(c.getString("hologramme.fond", "transparent"), "hologramme.fond", log);
        textShadow = c.getBoolean("hologramme.ombre-texte", true);
        lineWidth = Math.max(10, c.getInt("hologramme.largeur-ligne", 200));
        defaultHeight = c.getDouble("hologramme.hauteur", 2.1);
        textsUnderBlocks = c.getBoolean("hologramme.sous-les-blocs.actif", true);
        textsMinHeight = c.getDouble("hologramme.sous-les-blocs.hauteur-minimale", 1.6);
        speechSpace = Math.max(0, c.getDouble("hologramme.sous-les-blocs.place-paroles", 0.4));
        blocksCheckTicks = (int) Math.max(20, Math.round(c.getDouble("hologramme.sous-les-blocs.verification-secondes", 30) * 20));

        bubbleBackground = color(c.getString("bulle.fond", "transparent"), "bulle.fond", log);
        bubbleLineWidth = Math.max(10, c.getInt("bulle.largeur-ligne", 150));
        ticksPerWord = Math.max(0, c.getInt("bulle.ticks-par-mot", 2));
        bubbleBaseSeconds = Math.max(0, c.getDouble("bulle.duree-base-secondes", 2.5));
        bubblePerCharacter = Math.max(0, c.getDouble("bulle.duree-par-caractere", 0.06));
        bubbleGrowTicks = Math.max(0, c.getInt("bulle.apparition-ticks", 3));

        clickCommand = stripSlash(c.getString("clic.commande", ""));
        leftClick = c.getBoolean("clic.clic-gauche", true);
        sneakOpensMenu = c.getBoolean("clic.accroupi-ouvre-menu", true);
        membersCanClick = c.getBoolean("clic.membres", true);
        clickDelayMillis = Math.max(0, c.getLong("clic.delai-ms", 500));
        clickAnimation = c.getString("clic.animation", "clic").trim();

        noArgCommand = stripSlash(c.getString("jake-sans-argument.commande", ""));
        unknownCommand = stripSlash(c.getString("jake-argument-inconnu.commande", ""));
        unknownSuggestions = List.copyOf(c.getStringList("jake-argument-inconnu.suggestions"));

        alertEnabled = c.getBoolean("alerte.actif", false);
        alertPlaceholder = c.getString("alerte.placeholder", "");
        alertValue = c.getString("alerte.valeur", "oui");
        alertOffset = c.getDouble("alerte.decalage", 0.6);
        alertCheckTicks = Math.max(1, c.getInt("alerte.verification-ticks", 20));

        reactions = ReglagesReactions.lire(c.getConfigurationSection("reactions"), log::warning, Settings::particuleValide);

        moveSeconds = Math.max(1, c.getInt("deplacement.temps-secondes", 15));
        List<String> sub = new ArrayList<>();
        for (String name : c.getStringList("sous-commandes-ile")) {
            if (!name.isBlank()) {
                sub.add(name.trim().toLowerCase(Locale.ROOT));
            }
        }
        islandSubCommands = List.copyOf(sub);

        closeTicks = Math.max(0, c.getInt("menu.fermeture-ticks", 6));
        mainFrame = frame(c, "menu.principal", 5, log);
        typeSlot = c.getInt("menu.principal.type", 20);
        visibilitySlot = c.getInt("menu.principal.visibilite", 22);
        visibleMaterial = material(c, "menu.principal.materiau-visible", Material.LIME_DYE, log);
        hiddenMaterial = material(c, "menu.principal.materiau-cache", Material.GRAY_DYE, log);
        positionSlot = c.getInt("menu.principal.position", 24);
        positionMaterial = material(c, "menu.principal.position-materiau", Material.COMPASS, log);
        discreetSlot = c.getInt("menu.principal.discret", 30);
        discreetMaterial = material(c, "menu.principal.materiau-discret", Material.GRAY_DYE, log);
        talkativeMaterial = material(c, "menu.principal.materiau-bavard", Material.WRITABLE_BOOK, log);
        phraseSlot = c.getInt("menu.principal.phrase", 32);
        phraseMaterial = material(c, "menu.principal.phrase-materiau", Material.NAME_TAG, log);
        backSlot = c.getInt("menu.principal.retour", 36);
        backMaterial = material(c, "menu.principal.retour-materiau", Material.PAPER, log);
        backCommand = stripSlash(c.getString("menu.principal.retour-commande", ""));
        Map<String, String> origins = new HashMap<>();
        ConfigurationSection retours = c.getConfigurationSection("menu.principal.retours");
        if (retours != null) {
            for (String k : retours.getKeys(false)) {
                origins.put(k.toLowerCase(Locale.ROOT), stripSlash(retours.getString(k, "")));
            }
        }
        backByOrigin = Map.copyOf(origins);
        visitorMenu = c.getBoolean("visiteur.menu", true);
        visitorFrame = frame(c, "menu.visiteur", 3, log);
        visitorWarps = Math.max(1, c.getInt("menu.visiteur.warps-max", 5));
        visitorButtons = boutons(c.getConfigurationSection("menu.visiteur.boutons"), log);

        phraseEnabled = c.getBoolean("phrase.actif", true);
        phraseMax = Math.max(10, c.getInt("phrase.longueur-max", 80));
        phraseReaction = reaction(c, "phrase.reaction", "visiteur", phraseEnabled || visitorMenu, log);
        phraseMuted = c.getBoolean("phrase.refuser-muets", true);
        phraseDialogIf = c.getString("phrase.dialogue-si", "").trim();
        phraseBlind = c.getBoolean("phrase.aveugler-pendant-dialogue", true);

        danceEnabled = c.getBoolean("danse.actif", true);
        danceRanking = c.getString("danse.classement", "LEVEL").trim().toUpperCase(Locale.ROOT);
        danceTiers = seuils(c.isList("danse.seuils") ? c.getIntegerList("danse.seuils") : List.of(100, 50, 10, 3, 1));
        danceReaction = reaction(c, "danse.reaction", "danse", danceEnabled, log);
        dancePauseMillis = Math.round(Math.max(0, c.getDouble("danse.pause-minutes", 60)) * 60_000);
        danceAgainMillis = Math.round(Math.max(0, c.getDouble("danse.deja-fete-jours", 30)) * 86_400_000);
        danceCheckTicks = Math.max(20, Math.round(c.getDouble("danse.verification-secondes", 60) * 20));

        typesFrame = frame(c, "menu.types", 5, log);
        typesBackSlot = c.getInt("menu.types.retour", 36);
        typesBackMaterial = material(c, "menu.types.retour-materiau", Material.PAPER, log);
        typesPreviousSlot = c.getInt("menu.types.page-precedente", 39);
        typesNextSlot = c.getInt("menu.types.page-suivante", 41);
        typesPageMaterial = material(c, "menu.types.page-materiau", Material.ARROW, log);

        soundClick = c.getString("sons.clic", "");
        soundMenu = c.getString("sons.menu", "");
        soundNavigation = c.getString("sons.navigation", "item.book.page_turn 0.8 1.0");
        soundSuccess = c.getString("sons.succes", "");
        soundRefusal = c.getString("sons.refus", "");

        bonusRelectureTicks = Math.max(1200L, Math.round(c.getDouble("bonus.relecture-minutes", 5) * 1200));
        bonusConnexionTicks = Math.max(1L, Math.round(c.getDouble("bonus.delai-connexion-secondes", 5) * 20));
        bonusIlesParTick = Math.max(1, c.getInt("bonus.iles-par-tick", 10));
        bonusCommandesChangement = commandes(c.getStringList("bonus.commandes-changement"));
        bonusCommandesPret = commandes(c.getStringList("bonus.commandes-pret"));
        String reaction = c.getString("bonus.reaction", "").trim();
        if (!reaction.isEmpty() && reactions.get(reaction) == null) {
            log.warning("bonus.reaction « " + reaction + " » n'est pas une réaction de « reactions » : aucune réaction"
                    + " à la pose d'une apparence à bonus.");
            reaction = "";
        }
        bonusReaction = reaction;
        bonusReactionTicks = Math.max(1L, c.getLong("bonus.reaction-delai-ticks", 10));
        bonusRegroupementTicks = Math.max(0, c.getInt("bonus.regroupement-ticks", 40));
        bonusEssaiTicks = Math.max(20L, Math.round(c.getDouble("bonus.nouvel-essai-secondes", 10) * 20));
        bonusAttentePretTicks = (int) Math.max(0, Math.round(c.getDouble("bonus.attente-pret-secondes", 120) * 20));
    }

    /** Nom d'une réaction écrit dans « path » ; signalée si elle n'est pas dans « reactions ». */
    private String reaction(FileConfiguration c, String path, String defaut, boolean utile, Logger log) {
        String nom = c.getString(path, defaut).trim();
        if (utile && reactions.get(nom) == null) {
            log.warning(path + " « " + nom + " » n'est pas une réaction de « reactions » : rien ne sera joué.");
        }
        return nom;
    }

    /** Paliers du classement, sans double, du plus grand au plus petit ; une liste vide en donne un qu'aucune île n'atteint. */
    static List<Integer> seuils(List<Integer> lus) {
        List<Integer> out = lus.stream().filter(n -> n > 0).distinct().sorted(Comparator.reverseOrder()).toList();
        return out.isEmpty() ? List.of(0) : out;
    }

    /** Boutons du menu des visiteurs, dans l'ordre du fichier ; un bouton mal écrit est signalé et laissé de côté. */
    static List<Bouton> boutons(ConfigurationSection section, Logger log) {
        List<Bouton> out = new ArrayList<>();
        for (String cle : section == null ? List.<String>of() : List.copyOf(section.getKeys(false))) {
            ConfigurationSection b = section.getConfigurationSection(cle);
            String commande = b == null ? "" : stripSlash(b.getString("commande", ""));
            String faute = commande.isEmpty() ? "commande manquante" : null;
            for (String si : b == null ? List.<String>of() : b.getStringList("si")) {
                if (!Condition.valide(si)) {
                    faute = "condition « " + si + " » illisible";
                }
            }
            if (faute != null) {
                log.warning("menu.visiteur.boutons." + cle + " : " + faute + ", bouton ignoré.");
            } else {
                out.add(new Bouton(cle, List.copyOf(b.getStringList("si")), b.getString("icone", "PAPER"), commande));
            }
        }
        return List.copyOf(out);
    }

    /** Commandes de console, sans « / » devant ni lignes vides. */
    private static List<String> commandes(List<String> lues) {
        List<String> out = new ArrayList<>();
        for (String commande : lues) {
            String c = stripSlash(commande);
            if (!c.isEmpty()) {
                out.add(c);
            }
        }
        return List.copyOf(out);
    }

    /** Particule connue du serveur (identifiant du jeu ou ancien nom), qui se montre sans données (couleur, bloc...). */
    static boolean particuleValide(String name) {
        Particle particle = NomsJeu.particule(name, null, null);
        return particle != null && particle.getDataType() == Void.class;
    }

    /** Durée d'une animation d'un modèle selon la configuration (ambiance.durees, sinon duree-defaut-secondes), en ticks. */
    /** La durée de cette animation est-elle écrite dans ambiance.durees ? */
    public boolean dureeEcrite(String modele, String animation) {
        Map<String, Integer> m = animationTicks.get(modele);
        return m != null && m.containsKey(animation);
    }

    public int animationTicks(String modele, String animation) {
        Map<String, Integer> m = animationTicks.get(modele);
        Integer t = m == null ? null : m.get(animation);
        return t == null ? defaultAnimationTicks : t;
    }

    /** Un identifiant remplacé (apparences.remplacements) n'est plus proposé ni accepté. */
    public boolean remplacee(String id) {
        return remplacements.table().containsKey(Remplacements.id(id));
    }

    /** Proposée aux joueurs (menu, /jake type, Tab) : ni remplacée, ni l'apparence de secours nommée. */
    public boolean proposee(Apparence a) {
        return !remplacee(a.id()) && !a.id().equals(secoursCache);
    }

    /**
     * Apparence dessinée pour cet identifiant ; une apparence inconnue (retirée de la configuration) ou l'apparence de
     * secours cachée prend celle de jake.type.
     */
    public Apparence apparence(String id) {
        Apparence a = types.get(ApparencesLues.resolue(id, types.keySet(), defaultType, secoursCache));
        return a == null ? secours : a;
    }

    /**
     * Ce que ce joueur peut faire de cette apparence (conditions d'obtention lues pour lui) : sans obtention, elle est à
     * tout le monde ; sinon droit et conditions d'obtention, puis le droit d'usage (types.<ID>.permission-usage, sinon
     * apparences.permission-usage).
     */
    public Etat etat(CommandSender who, Apparence a) {
        UnaryOperator<String> lecteur = who instanceof Player p ? Reactions.lecteur(p) : UnaryOperator.identity();
        return Obtention.etat(a.permission(), a.obtention(), who::hasPermission, lecteur, usage(a));
    }

    /** Droit d'usage de cette apparence : le sien s'il est écrit (vide = l'obtention suffit), sinon le droit commun. */
    public String usage(Apparence a) {
        return a.permissionUsage() != null ? a.permissionUsage() : usagePermission;
    }

    /** Cadre du menu « path » ; sans cases écrites, le bord est le tour du menu et l'accent les colonnes 2 et 8. */
    private static Frame frame(FileConfiguration c, String path, int lignes, Logger log) {
        int rows = Math.min(6, Math.max(1, c.getInt(path + ".lignes", lignes)));
        List<Integer> ring = new ArrayList<>();
        List<Integer> accent = new ArrayList<>();
        for (int slot = 0; slot < rows * 9; slot++) {
            int row = slot / 9;
            int column = slot % 9;
            if (row == 0 || row == rows - 1 || column == 0 || column == 8) {
                ring.add(slot);
            } else if (column == 1 || column == 7) {
                accent.add(slot);
            }
        }
        if (c.isList(path + ".contour-cases")) {
            ring = c.getIntegerList(path + ".contour-cases");
        }
        if (c.isList(path + ".accent-cases")) {
            accent = c.getIntegerList(path + ".accent-cases");
        }
        return new Frame(rows, pane(c, path + ".remplissage", null, log),
                pane(c, "menu.contour", Material.BLACK_STAINED_GLASS_PANE, log), List.copyOf(ring),
                pane(c, "menu.accent", Material.CYAN_STAINED_GLASS_PANE, log), List.copyOf(accent),
                c.getInt(path + ".jake", 4), c.getString("menu.jake-objet", "PLAYER_HEAD"));
    }

    /** Objet facultatif : null quand la clé est vide. */
    private static Material pane(FileConfiguration c, String path, Material fallback, Logger log) {
        String name = c.getString(path);
        return name != null && name.isBlank() ? null : material(c, path, fallback, log);
    }

    private static Map<String, Apparence> readTypes(ConfigurationSection section, Logger log) {
        Map<String, Apparence> result = new LinkedHashMap<>();
        for (ApparencesLues.Brute b : ApparencesLues.lire(section, log::warning).values()) {
            EntityType mob = null;
            if (!b.estModele()) {
                mob = entityType(b.mob(), log, "types." + b.id() + ".mob");
                if (mob == null) {
                    continue;
                }
            }
            String icone = b.icone().trim();
            String lower = icone.toLowerCase(Locale.ROOT);
            if (!lower.startsWith("hdb-") && !lower.startsWith("basehead-")) {
                Material icon = Material.matchMaterial(icone);
                if (icon == null || !icon.isItem()) {
                    log.warning("types." + b.id() + ".icone « " + icone + " » inconnue : VILLAGER_SPAWN_EGG est utilisée.");
                    icone = "VILLAGER_SPAWN_EGG";
                }
            }
            result.put(b.id(), new Apparence(b.id(), b.modele(), b.taille(), mob, icone, b.hauteur(), b.zoneLargeur(),
                    b.zoneHauteur(), b.permission(), b.caractere(), b.sons(), b.scenes(), b.vie(), b.obtention(),
                    b.obtentionValeur(), b.permissionUsage(), b.bonus()));
        }
        if (result.isEmpty()) {
            log.warning("Aucune apparence lisible dans « types » : seul VILLAGER est proposé.");
            result.put(VILLAGEOIS.id(), VILLAGEOIS);
        }
        return result;
    }

    /** Type d'entité que FancyNpcs sait dessiner sans skin ; null s'il est inconnu. */
    static EntityType entityType(String name, Logger log, String where) {
        EntityType type = NomsJeu.entite(name, null, null);
        if (type != null && type != EntityType.PLAYER && type != EntityType.UNKNOWN && type.isAlive()) {
            return type;
        }
        if (log != null) {
            log.warning(where + " : type « " + name + " » inconnu ou non vivant, ignoré.");
        }
        return null;
    }

    /** Orientation des textes, en octet du protocole : FIXED 0, VERTICAL 1, HORIZONTAL 2, CENTER 3. */
    private static byte billboard(String name, Logger log) {
        try {
            return switch (Display.Billboard.valueOf(name.trim().toUpperCase(Locale.ROOT))) {
                case FIXED -> 0;
                case VERTICAL -> 1;
                case HORIZONTAL -> 2;
                case CENTER -> 3;
            };
        } catch (IllegalArgumentException e) {
            log.warning("hologramme.orientation inconnue : VERTICAL est utilisée.");
            return 1;
        }
    }

    /** transparent, default (null : fond gris de Minecraft) ou #AARRGGBB. */
    private static Integer color(String value, String path, Logger log) {
        if (value == null || value.equalsIgnoreCase("transparent")) {
            return 0;
        }
        if (value.equalsIgnoreCase("default")) {
            return null;
        }
        try {
            String hex = value.startsWith("#") ? value.substring(1) : value;
            return (int) Long.parseLong(hex, 16);
        } catch (NumberFormatException e) {
            log.warning(path + " « " + value + " » illisible : fond transparent.");
            return 0;
        }
    }

    private static Material material(FileConfiguration c, String path, Material fallback, Logger log) {
        String name = c.getString(path);
        if (name == null) {
            return fallback;
        }
        Material material = Material.matchMaterial(name);
        if (material == null || !material.isItem()) {
            log.warning(path + " : objet « " + name + " » inconnu"
                    + (fallback == null ? "." : ", " + fallback.name() + " est utilisé."));
            return fallback;
        }
        return material;
    }

    private static String stripSlash(String command) {
        command = command == null ? "" : command.trim();
        return command.startsWith("/") ? command.substring(1) : command;
    }
}
