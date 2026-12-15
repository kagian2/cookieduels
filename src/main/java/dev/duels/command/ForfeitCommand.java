package dev.duels.command;

import dev.duels.DuelsPlugin;
import dev.duels.match.Match;
import dev.duels.util.Text;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class ForfeitCommand extends BaseCommand {
    public ForfeitCommand(DuelsPlugin pl) { super(pl); }

    @Override
    void run(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return;
        Match m = pl.matches().get(p);
        if (m == null) { Text.send(p, "<red>You're not in a match."); return; }
        m.forfeit(p);
    }
}
