package dev.cookieduels.command;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.match.Match;
import dev.cookieduels.util.Text;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class ForfeitCommand extends BaseCommand {
    public ForfeitCommand(CookieDuelsPlugin pl) { super(pl); }

    @Override
    void run(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return;
        Match m = pl.matches().get(p);
        if (m == null) { Text.send(p, "<red>You're not in a match."); return; }
        m.forfeit(p);
    }
}
