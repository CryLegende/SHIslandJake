<div align="center">

<img src="assets/logo.png" alt="SkyHand" width="140">

# SHIslandJake

*Jake, le PNJ de chaque île SuperiorSkyblock2, qui parle, réagit à ce que fait le joueur et lance une commande au clic.*

<img src="https://img.shields.io/badge/Paper-26.3-f2a900?style=for-the-badge" alt="Paper 26.3"> <img src="https://img.shields.io/badge/Java-25-e76f00?style=for-the-badge" alt="Java 25"> <img src="https://img.shields.io/badge/SkyHand-Opale-3aa655?style=for-the-badge" alt="SkyHand Opale">

</div>

---

## Présentation

Jake, le PNJ de chaque île SuperiorSkyblock2, qui parle, réagit à ce que fait le joueur et lance une commande au clic.

Chaque île SuperiorSkyblock2 a son Jake, posé près du centre à la création de l'île, avec son nom au-dessus de lui. Un membre de l'île qui clique sur Jake lance la commande `clic.commande` (le guide, SHGuide, sur Opale) ; accroupi, il ouvre les réglages de Jake. Un visiteur voit ce que l'île lui ouvre, et Jake l'accueille avec la phrase que l'île a écrite.

Utilisé sur : **Opale**.

### Le corps de Jake

Le corps vient de l'apparence de Jake (`types`) :

- **un modèle de BlockDisplayCreator** (`modele`, `taille`) : rien n'est écrit dans le monde, le moteur le montre aux joueurs proches, avec son regard, son sommeil et ses animations. Une zone cliquable (entité « interaction » envoyée en paquets) prend les clics, à la taille du dessin ou de `zone-clic` ;
- **un mob dessiné par FancyNpcs** (`mob`), le corps de secours : il se tourne vers chaque joueur qui s'approche (`affichage.regarder-joueurs`), et seulement pour lui.

Si le modèle d'une apparence manque (BlockDisplayCreator absent, fichier introuvable), Jake est dessiné avec l'apparence `apparences.secours` et un avertissement est écrit en console, une fois par apparence : il n'y a jamais d'île sans Jake. Un modèle que le moteur connaît mais n'a pas encore lu (premier dessin demandé depuis une commande) est redemandé au tick suivant, sans passer par le secours. Un Jake resté en secours réessaie son modèle toutes les `apparences.reessai-modele-secondes`, et tous reprennent leur modèle quand BlockDisplayCreator revient. Le nom se pose au-dessus du dessin du modèle (`apparences.marge-texte`), la zone cliquable à sa largeur (au plus `apparences.zone-clic.largeur-max`). `apparences.remplacements` fait passer toutes les îles d'une apparence à une autre (« VILLAGER: AVENTURIER »), au démarrage et au rechargement.

### Ce que Jake dit

Au-dessus de Jake, envoyés en paquets à chaque joueur (packetevents) :

- **le nom** (`hologramme` de `messages.yml`) ;
- au-dessus, **la parole** : la ligne d'alerte de ce joueur (`alerte`, un membre de l'île seulement, quand `alerte.placeholder` vaut `alerte.valeur` pour lui), ou **une bulle** quand Jake lui parle. La bulle apparaît en grossissant, s'écrit mot par mot (`bulle.ticks-par-mot`), reste le temps de la lire (`bulle.duree-base-secondes` + `bulle.duree-par-caractere` par caractère) puis disparaît ; l'alerte revient ensuite. Une seule bulle par joueur : une nouvelle remplace l'ancienne.

Fond transparent, ombre du texte et orientation `VERTICAL` par défaut (`hologramme`, `bulle`).

### Les réactions

Une réaction (`reactions` de `config.yml`) est vue par le seul joueur concerné : une animation du modèle, une réplique tirée au hasard dans une liste de `messages.yml` (jamais deux fois de suite la même, selon le caractère de l'apparence), un son, des particules. Elle se lance :

- **par commande**, depuis un autre plugin, un menu, une quête : `/shislandjake react <joueur> <réaction> [texte]` ;
- **à l'arrivée du joueur près de Jake** (`approche: true`, `reactions.distance`) : la réaction possible de plus haute priorité gagne, une seule par arrivée.

Conditions (`si`, placeholders lus pour le joueur, seulement à l'arrivée et pour une commande), public (`pour` : membres, visiteurs, tous) et pause par joueur (`pause-secondes` ; pour un visiteur, île par île). Une réaction demandée loin de tout Jake (`reactions.portee-commande`) est abandonnée sans un mot. Un joueur qui a un menu ouvert attend sa fermeture. Un son n'est joué qu'avec un geste, une bulle ou des particules.

### L'accueil des visiteurs

Un joueur qui n'est pas membre de l'île et clique sur Jake ouvre un petit menu (`visiteur.menu`, `menu.visiteur`) : ce que l'île ouvre à tous. Ses boutons sont dans `config.yml` (`menu.visiteur.boutons`) : des conditions, une icône, et une commande que le visiteur lance comme s'il la tapait, avec `{chef}` pour le chef de l'île. Les placeholders des conditions et des descriptions sont lus pour le chef, même absent ; `{warps}` est le nombre de warps publics de l'île et `{liste-warps}` leurs noms : un warp privé n'est ni compté ni montré. Le menu s'ouvre si au moins un bouton qui a des conditions est montré ; une île qui n'a rien à montrer n'a pas de menu, Jake dit seulement bonjour (dans le chat à un joueur qui a rendu Jake discret).

Les membres de l'île écrivent **la phrase que Jake dit aux visiteurs** (`phrase`), à la place des répliques de la réaction `phrase.reaction` : bouton « Accueil des visiteurs » des réglages ou `/jake phrase`, qui ouvrent une fenêtre, ou `/jake phrase <texte>`. Dans tous les cas le texte passe par cette commande, comme si le joueur l'avait tapée : un filtre de commandes le lit avant Jake. Il est nettoyé (ni couleur ni caractère invisible), borné à `phrase.longueur-max` caractères, et `{joueur}` y devient le pseudo du visiteur ; un placeholder n'y est jamais lu. Un joueur rendu muet par LiteBans ne peut pas la changer (`phrase.refuser-muets`). La phrase et son auteur sont gardés dans `jakes.yml` ; `/shislandjake info <joueur>` les montre, `/shislandjake clearphrase <joueur>` la retire.

### La danse

Jake danse pour les membres quand leur île entre dans un palier du classement de SuperiorSkyblock2 (`danse` : top 100, 50, 10, 3, 1), avec la réaction `danse.reaction`. Le classement, déjà trié en mémoire par SuperiorSkyblock2, est lu hors du fil principal toutes les `danse.verification-secondes`, et une place doit être lue deux fois de suite pour compter. Un membre près de Jake voit la danse tout de suite, un autre à son retour près de Jake le jour même, chacun une seule fois. Une île ne danse pas deux fois en moins de `danse.pause-minutes`, et un palier déjà fêté, ou un moins bon, ne l'est pas de nouveau avant `danse.deja-fete-jours` : une île qui va et vient entre la 100e et la 101e place danse une fois. Au premier démarrage, et quand les seuils changent, les places sont relevées en silence. Tout est gardé dans `classement.yml`, une danse que personne n'a vue avant un redémarrage attend encore ses membres.

### La vie et les scènes d'ambiance

Un personnage n'a aucune boucle permanente du moteur : loin des regards il est immobile (aucun paquet). Pour le joueur qui le regarde, il vit par des animations de vie et de courtes scènes (`types.<ID>.scenes`, animations « par commande » de son modèle). Une scène est jouée pour un joueur seul quand il est à moins de `ambiance.distance` blocs d'un Jake dessiné par un modèle, qu'il a Jake devant lui (`ambiance.angle-vue`), qu'il n'est pas discret et que rien ne se passe pour lui (bulle, réaction en cours ou en attente). Une scène au hasard, jamais deux fois de suite la même, puis une pause tirée entre `ambiance.pause-min-secondes` et `ambiance.pause-max-secondes`. Une réaction passe devant une scène ; une scène n'interrompt rien. La durée d'une animation vient du moteur s'il sait la donner, sinon de `ambiance.durees`, sinon de `ambiance.duree-defaut-secondes`.

Les animations de vie (`types.<ID>.vie` : respirer, petits mouvements, qui partent de la pose de repos et y reviennent) s'enchaînent pour ce joueur sans trou tant qu'il a Jake devant lui, à moins de `ambiance.distance` blocs : à la fin exacte de l'une, la suivante part au même tick (une tâche planifiée à la fin de chaque animation, pour les seuls joueurs qui regardent un Jake ; le test « de face » reste dans le passage du suivi). Tirées au hasard, jamais deux fois de suite la même ; seule, elle se répète. Une scène ou le geste d'une réaction la remplace, la vie reprend à sa fin ; la pause entre deux scènes compte pendant la vie. Quand le joueur se détourne ou s'éloigne, l'animation en cours finit et rien n'est relancé ; ça repart quand il regarde de nouveau Jake. `ambiance.vie-actif` l'éteint ; une animation de vie absente du modèle est signalée en console, une fois.

Chaque joueur peut rendre Jake **discret** (`/jake discret`, bouton des réglages) : ni bulle, ni geste, ni scène, ni son ; l'alerte reste, et la vie aussi (`ambiance.vie-si-discret`).

### Les apparences

Réglages de Jake (`/jake reglages`, accroupi + clic, ou `/jake` quand `jake-sans-argument` est vide) :

| Bouton | Effet |
|---|---|
| Apparence | Menu Apparence (`/jake type`), voir plus bas. |
| Visibilité | Cache Jake (et ses textes) à tout le monde, ou le remontre. |
| Position | Le prochain clic sur un bloc de son île y pose Jake, tourné vers le joueur. |
| Parole | Jake discret, ou qui parle, pour ce joueur seul. |
| Accueil des visiteurs | La phrase que Jake dit aux visiteurs de l'île, voir plus haut. |
| Retour | Commande `menu.principal.retour-commande` (le guide sur Opale), ou celle de `menu.principal.retours` selon d'où vient le joueur (`/jake reglages <origine>`). |

Le menu Apparence suit la charte des menus de SkyHand (mêmes vitres et même tête que les réglages) : une carte par apparence proposée, dans l'ordre de `types`, centrée dans les lignes du milieu (cinq au plus par ligne), avec une page de plus seulement si les cartes ne tiennent pas. Chaque carte montre l'icône de l'apparence (`types.<ID>.icone` : matériau, `hdb-…` ou `basehead-…`), son nom et sa phrase de caractère (`types.<ID>.description` de `messages.yml`), et son état : actuelle (marquée), utilisable, pas encore obtenue (avec `types.<ID>.obtention-texte` et, si `obtention-valeur` est donnée, où en est le joueur : « niveau 4 / 10 »), ou obtenue mais réservée aux grades VIP et plus. L'apparence de secours nommée dans `apparences.secours` et les apparences remplacées ne sont jamais montrées.

Les apparences s'obtiennent en jouant : `types.<ID>.obtention` est une liste de conditions lues pour le joueur (écrites comme les `si` des réactions), au dessin du menu et au moment du choix, avec `types.<ID>.permission` en plus si elle est donnée. Une apparence qui s'obtient demande aussi un droit d'usage : `apparences.permission-usage` (`shislandjake.personnages`, donné aux grades VIP et plus), ou le sien, `types.<ID>.permission-usage`, écrit vide pour qu'elle s'utilise dès qu'elle est obtenue. Une apparence sans obtention (l'Aventurier) est à tout le monde. Une apparence déjà choisie n'est jamais retirée. Un Jake dont l'apparence n'est plus dans `types`, ou qui a l'apparence de secours, est dessiné avec `jake.type`.

### Le bonus d'île des personnages

Un personnage posé sur une île peut donner un bonus à toute l'île (`types.<ID>.bonus`) : un `effet` (identifiant libre, par exemple `cultures`), le placeholder du `niveau` d'un joueur, et des `paliers` (niveau minimum → bonus en %, décimales permises). Le niveau est lu pour chaque membre de l'île, chef compris, connectés ou non ; le meilleur donne le plus haut palier atteint. Sous le premier palier, le bonus est en pause (0) et le personnage reste posé.

Le bonus de chaque île est gardé en mémoire et calculé sur le fil principal ; les placeholders `%shislandjake_bonus_…%` le lisent depuis n'importe quel fil, sans rien recalculer : d'autres plugins s'en servent pour accélérer ce qui va avec. Il est recalculé quand l'apparence change (choix du joueur, `apparences.remplacements`, Jake retiré ou reposé), quand un membre entre, part ou est exclu, quand le chef change, à la connexion d'un membre (après `bonus.delai-connexion-secondes`), toutes les `bonus.relecture-minutes`, au démarrage et au rechargement (ces trois derniers étalés, `bonus.iles-par-tick`). Une île dissoute est oubliée.

Quand l'effet ou la valeur d'une île change, les commandes `bonus.commandes-changement` partent de la console (`{ile}`, `{chef}`, `{effet}`, `{valeur}`, et `{ancien-effet}`, `{ancienne-valeur}` = le dernier annoncé) et les membres connectés reçoivent `bonus-change` ou `bonus-pause` (vides = rien). Cette annonce est regroupée par île : elle part `bonus.regroupement-ticks` après le dernier changement, et seulement si l'état final diffère du dernier annoncé (un joueur qui essaie les personnages l'un après l'autre ne lance qu'une annonce). Le bonus, ses placeholders et le message au joueur qui pose restent immédiats. Une île dissoute annule son annonce ; à l'arrêt du plugin, les annonces en attente sont abandonnées (le démarrage suivant remet tout d'accord avec `bonus.commandes-pret`). Rien n'est annoncé pendant le premier calcul après le démarrage : à sa fin, `bonus.commandes-pret` part une fois.

Un niveau illisible (pas encore chargé, placeholder rendu tel quel) est inconnu, jamais 0. Si les autres membres ne suffisent pas à décider (aucun n'atteint le plus haut palier), l'île garde son bonus d'avant, rien n'est annoncé et l'île est relue après `bonus.nouvel-essai-secondes`. `bonus.commandes-pret` attend qu'aucune île n'en soit là, au plus `bonus.attente-pret-secondes`, puis part quand même avec un avertissement qui dit combien d'îles restent à lire.

Dans le menu Apparence, la ligne `{bonus}` d'une carte se déplie (`menu.types.bonus` de `messages.yml`) : ce que fait le bonus (`types.<ID>.bonus-texte`), ses paliers sur une ligne, et ce qu'il donne à l'île du joueur avec le membre retenu et son niveau, ou ce qu'il lui donnerait pour un personnage qui n'est pas posé, ou ce qui manque (« aucun membre Agriculteur niv. 10 »). Pour une apparence sans bonus, elle disparaît. À la pose d'un personnage à bonus, un message en plus de `type-change` donne le bonus (ou dit qu'il est en pause), et Jake joue la réaction `bonus.reaction` avec la réplique `types.<ID>.bonus-replique`. Sans PlaceholderAPI, tous les bonus valent 0 (un avertissement en console).

### Performances

Le plugin garde lui-même ses Jake (`jakes.yml`) ; ils ne sont dessinés que là où un joueur passe. Le suivi ne regarde que la grille autour de chaque joueur, toutes les `affichage.intervalle-ticks` ticks : le nombre d'îles n'entre pas en compte, et ce qu'un joueur a reçu n'est renvoyé que s'il change. Un joueur qui n'a pas bougé de plus de `affichage.mouvement-minimum` bloc, pour qui aucun Jake n'a changé et dont l'alerte n'est pas à relire est sauté (seule son ambiance est regardée). Le moteur n'est interrogé sur un modèle montré que toutes les `affichage.verification-modele-secondes` et à l'arrivée d'un joueur. L'état « près de Jake » survit à un rechargement ou à un Jake redessiné : seule une vraie arrivée déclenche une réaction. Les placeholders ne sont lus qu'à l'arrivée, pour une commande et pour l'alerte (une fois par `alerte.verification-ticks`). Un joueur immobile ne coûte rien au regard du corps de secours. Les paquets d'un joueur partent ensemble ; tout ce qui a été envoyé est détruit au départ du joueur, au changement de monde, à la réapparition, au retrait du Jake et à l'arrêt du plugin. Avec les mondes en parallèle de DivineMC, tout passe par le fil principal. `/shislandjake stats` donne la durée des tâches sur la dernière minute.

## Dépendances

- Obligatoires : `SuperiorSkyblock2`, `FancyNpcs` (corps de secours), `packetevents` (textes, bulles, zone cliquable)
- Optionnelles : `BlockDisplayCreator` (corps « modèle » ; sans lui, le corps de secours), `PlaceholderAPI` (alerte, conditions, placeholders, niveaux du bonus d'île), `HeadDatabase` (tête de Jake `hdb-<id>` dans les menus), `LiteBans` (un joueur muet n'écrit pas la phrase des visiteurs)

## Commandes

| Commande | Alias | Description | Permission |
|---|---|---|---|
| `/jake` | `/jack`, `/is jake`, `/is npc` | La commande `jake-sans-argument.commande`, ou les réglages de Jake si elle est vide. | `shislandjake.use` |
| `/jake reglages [origine]` | — | Réglages de Jake. | `shislandjake.use` |
| `/jake <autre chose>` | — | La commande `jake-argument-inconnu.commande` (`{arguments}` = ce que le joueur a tapé), ou la liste des commandes si elle est vide. | — |
| `/jake deplacer` | — | Clic sur un bloc de son île pour y placer Jake. | `shislandjake.deplacer` |
| `/jake visibilite` | — | Cache ou montre Jake. | `shislandjake.visibilite` |
| `/jake type [apparence]` | — | Choix de l'apparence. | `shislandjake.use` et les droits de l'apparence |
| `/jake discret` | — | Jake discret pour soi, ou qui parle de nouveau. | `shislandjake.use` |
| `/jake phrase [texte]` | — | Écrit la phrase de Jake pour les visiteurs de l'île (fenêtre sans texte) ; `/jake phrase normale` lui rend ses répliques. | `shislandjake.phrase` |
| `/shislandjake reload` | — | Recharge `config.yml` (réactions comprises) et `messages.yml` ; un fichier invalide est refusé et nommé. | `shislandjake.admin.reload` |
| `/shislandjake info [joueur]` | — | Nombre de Jake, ou le Jake de l'île d'un joueur (et ce qui le dessine), avec le calcul de son bonus d'île fait sur le moment (apparence, effet, membre retenu, niveau, bonus). | `shislandjake.admin.info` |
| `/shislandjake delete [joueur]` | — | Retire le Jake de l'île où l'on est (ou d'un joueur) ; il revient au prochain `/jake`. | `shislandjake.admin.delete` |
| `/shislandjake clearphrase <joueur>` | — | Retire la phrase écrite pour les visiteurs sur l'île de ce joueur. | `shislandjake.admin.clearphrase` |
| `/shislandjake stats` | — | Durée des tâches de Jake sur la dernière minute (suivi, regard, réactions, bulles ; le temps des réactions d'approche et des scènes est compté aussi dans « suivi »). | `shislandjake.admin.stats` |
| `/shislandjake react <joueur> <réaction> [texte]` | — | Joue une réaction pour ce joueur ; le texte remplace la réplique. Ne répond rien, qu'elle joue ou soit abandonnée. | `shislandjake.admin.react` |
| `/shislandjake say <joueur> <texte>` | — | Jake dit ce texte dans une bulle, à ce joueur seul. | `shislandjake.admin.say` |

Les alias de `/jake` valent pour toutes ses sous-commandes. Derrière `/jake`, les formes `location`, `visibility` et `mob` sont aussi acceptées, ainsi que les sous-commandes d'administration `reload`, `about`, `delete` et `info` (par exemple `/jake reload`).

Le texte donné à `react` ou `say` est pris tel quel (l'appelant lit ses placeholders) ; seuls `{joueur}`, `{nom}` et `{chef}` y sont remplacés. Les répliques de `messages.yml` passent une fois par PlaceholderAPI, avant ces jetons : ce qui vient d'un joueur n'est jamais relu.

## Permissions

| Permission | Description | Par défaut |
|---|---|---|
| `shislandjake.use` | Ouvrir Jake et ses réglages (`/jake`, `/is jake`), choisir son apparence, rendre Jake discret. | `true` |
| `shislandjake.deplacer` | Déplacer Jake sur son île (`/jake deplacer`). | `true` |
| `shislandjake.visibilite` | Cacher ou montrer Jake (`/jake visibilite`). | `true` |
| `shislandjake.phrase` | Écrire la phrase que Jake dit aux visiteurs de son île (`/jake phrase`). | `true` |
| `shislandjake.type.*` | Toutes les apparences de la configuration par défaut (parent des six suivantes). | `op` |
| `shislandjake.type.villager` | Jake en villageois. | `op` |
| `shislandjake.type.evoker` | Jake en évocateur. | `op` |
| `shislandjake.type.pillager` | Jake en pillard. | `op` |
| `shislandjake.type.vindicator` | Jake en vindicateur. | `op` |
| `shislandjake.type.wandering_trader` | Jake en marchand ambulant. | `op` |
| `shislandjake.type.witch` | Jake en sorcière (Jakie). | `op` |
| `shislandjake.personnages` | Utiliser les apparences obtenues (`apparences.permission-usage`), donné aux grades VIP et plus ; une apparence qui a son propre `types.<ID>.permission-usage` ne le demande pas. | `op` |
| `shislandjake.bypass` | Cliquer sur le Jake de n'importe quelle île comme un membre, quand le menu des visiteurs est coupé (`visiteur.menu`). | `op` |
| `shislandjake.admin` | Toutes les sous-commandes de `/shislandjake`, `shislandjake.bypass` et `shislandjake.type.*` (parent des sept suivantes). | `op` |
| `shislandjake.admin.reload` | `/shislandjake reload`. | `op` |
| `shislandjake.admin.info` | `/shislandjake info`. | `op` |
| `shislandjake.admin.delete` | `/shislandjake delete`. | `op` |
| `shislandjake.admin.clearphrase` | `/shislandjake clearphrase`. | `op` |
| `shislandjake.admin.stats` | `/shislandjake stats`. | `op` |
| `shislandjake.admin.react` | `/shislandjake react`. | `op` |
| `shislandjake.admin.say` | `/shislandjake say`. | `op` |

Les droits des apparences sont `op` par défaut : les joueurs les reçoivent par leur groupe.

## Placeholders

`%shislandjake_type%`, `%shislandjake_type_nom%`, `%shislandjake_nom%`, `%shislandjake_visible%` : le Jake de l'île du joueur. `%shislandjake_discret%` : `oui` si le joueur a rendu Jake discret.

Bonus d'île, pour l'île du joueur (connecté ou non), lus dans la mémoire du plugin :

| Placeholder | Valeur |
|---|---|
| `%shislandjake_bonus_<effet>%` | Bonus en % de l'île pour cet effet : `5`, `7.5`, `0` (l'apparence posée ne le donne pas, bonus en pause, pas d'île). |
| `%shislandjake_bonus_<effet>_texte%` | Sa forme de `messages.yml` (`placeholders.bonus-texte`, par exemple « Capucine +5 % ») ; vide à 0. |
| `%shislandjake_bonus_effet%` | Effet de l'apparence posée (vide si elle n'en donne pas). |
| `%shislandjake_bonus_valeur%` | Son bonus en %. |
| `%shislandjake_bonus_joueur%` | Le membre au meilleur niveau. |
| `%shislandjake_bonus_niveau%` | Son niveau. |

Un effet ne peut pas s'appeler `effet`, `valeur`, `joueur` ni `niveau` (refusé au chargement, avec un avertissement).

## Configuration

Fichiers par défaut, avec des valeurs d'exemple. Cliquez sur un fichier pour l'ouvrir :

<pre>
plugins/SHIslandJake/
├── <a href="src/main/resources/config.yml">config.yml</a>     place de départ, affichage, textes et bulles, clic, visiteurs, phrase, danse, réactions, ambiance, apparences, bonus d'île, menus, sons
├── <a href="src/main/resources/messages.yml">messages.yml</a>   messages du chat, nom et alerte, format des bulles, répliques, menus, noms des apparences
├── <a href="src/main/resources/LISEZ-MOI.txt">LISEZ-MOI.txt</a>  guide du staff, réécrit à chaque démarrage : ajouter un personnage, une réaction, faire réagir Jake, basculer les îles, bonus d'île, visiteurs, danse
├── jakes.yml       le Jake de chaque île et sa phrase pour les visiteurs (écrit par le plugin)
└── classement.yml  les places du classement déjà fêtées (écrit par le plugin)
</pre>

## Compilation

Java 25 et Maven :

```bash
mvn clean package
```

Le jar est généré dans `target/`.

---

<div align="center">

<sub>Développé par <b>Cry_Legende</b> pour le serveur <b>SkyHand</b> · Tous droits réservés</sub>

</div>
