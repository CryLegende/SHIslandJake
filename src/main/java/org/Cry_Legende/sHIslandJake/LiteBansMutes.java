package org.Cry_Legende.sHIslandJake;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Joueur rendu muet par LiteBans, lu par son API (une requête en base : jamais sur le fil principal). Sans LiteBans,
 * personne n'est muet ici.
 */
final class LiteBansMutes {

    private final Logger logger;
    private final Method database;
    private final Method isPlayerMuted;

    LiteBansMutes(Logger logger, boolean liteBansEnabled) {
        this.logger = logger;
        Method get = null;
        Method muted = null;
        if (liteBansEnabled) {
            try {
                Class<?> api = Class.forName("litebans.api.Database");
                get = api.getMethod("get");
                muted = api.getMethod("isPlayerMuted", UUID.class, String.class);
            } catch (ReflectiveOperationException | LinkageError e) {
                logger.log(Level.WARNING, "API de LiteBans introuvable : un joueur muet peut encore écrire la phrase de Jake", e);
            }
        }
        this.database = get;
        this.isPlayerMuted = muted;
    }

    /** Vrai si les mutes de LiteBans se lisent sur ce serveur. */
    boolean active() {
        return isPlayerMuted != null;
    }

    /** Lit la base de LiteBans : à appeler hors du fil principal. Illisible : le joueur n'est pas tenu pour muet. */
    boolean isMuted(UUID player, String ip) {
        if (isPlayerMuted == null) {
            return false;
        }
        try {
            return (boolean) isPlayerMuted.invoke(database.invoke(null), player, ip);
        } catch (ReflectiveOperationException | RuntimeException e) {
            logger.log(Level.WARNING, "Lecture du mute de " + player + " impossible dans LiteBans", e);
            return false;
        }
    }
}
