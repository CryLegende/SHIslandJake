package org.Cry_Legende.sHIslandJake;

import com.bgsoftware.superiorskyblock.api.SuperiorSkyblock;
import com.bgsoftware.superiorskyblock.api.commands.SuperiorCommand;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Sous-commande de /is (« sous-commandes-ile », /is jake et /is npc par défaut) : la même chose que /jake.
 */
final class IslandSubCommand implements SuperiorCommand {

    /** Assez de mots pour « /is jake phrase … ». */
    private static final int MAX_ARGS = 100;

    private final SHIslandJake plugin;
    private final List<String> aliases;

    IslandSubCommand(SHIslandJake plugin, List<String> aliases) {
        this.plugin = plugin;
        this.aliases = aliases;
    }

    @Override
    public List<String> getAliases() {
        return aliases;
    }

    @Override
    public String getPermission() {
        return "shislandjake.use";
    }

    @Override
    public String getUsage(Locale locale) {
        return aliases.getFirst();
    }

    @Override
    public String getDescription(Locale locale) {
        return plugin.messages().text("sous-commande-ile.description");
    }

    @Override
    public int getMinArgs() {
        return 1;
    }

    @Override
    public int getMaxArgs() {
        return MAX_ARGS;
    }

    @Override
    public boolean canBeExecutedByConsole() {
        return false;
    }

    @Override
    public boolean displayCommand() {
        return true;
    }

    @Override
    public void execute(SuperiorSkyblock superiorSkyblock, CommandSender sender, String[] args) {
        if (sender instanceof Player player) {
            String[] rest = after(args);
            plugin.sync(() -> {
                if (JakeCommands.ecritPhrase(rest)) {
                    // le texte d'un joueur passe toujours par /jake phrase, la commande que les filtres lisent
                    plugin.phrase().envoyer(player, String.join(" ", Arrays.copyOfRange(rest, 1, rest.length)));
                } else {
                    plugin.commands().playerCommand(player, rest);
                }
            });
        }
    }

    @Override
    public List<String> tabComplete(SuperiorSkyblock superiorSkyblock, CommandSender sender, String[] args) {
        String[] rest = after(args);
        return rest.length == 0 ? List.of() : plugin.commands().playerTab(sender, rest);
    }

    /** Ce qui suit « /is jake ». */
    private static String[] after(String[] args) {
        return args.length <= 1 ? new String[0] : Arrays.copyOfRange(args, 1, args.length);
    }
}
