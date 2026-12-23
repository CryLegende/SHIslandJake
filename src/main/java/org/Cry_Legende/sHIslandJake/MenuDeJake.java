package org.Cry_Legende.sHIslandJake;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;

/** Un menu du plugin : l'écouteur annule ses clics et les lui passe, sur le fil principal. */
interface MenuDeJake extends InventoryHolder {

    void click(Player player, int slot);

    /** Une commande vient de partir : le menu qu'elle ouvre remplace celui-ci ; si elle n'en ouvre pas, celui-ci se ferme. */
    static void suite(SHIslandJake plugin, Player player, MenuDeJake menu) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (player.isOnline() && player.getOpenInventory().getTopInventory().getHolder(false) == menu) {
                player.closeInventory();
            }
        }, plugin.settings().closeTicks);
    }
}
