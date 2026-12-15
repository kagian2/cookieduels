package dev.cookieduels.command;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.duel.DuelRequestManager;
import dev.cookieduels.duel.DuelSetupMenu;
import dev.cookieduels.party.PartyManager;
import dev.cookieduels.util.Text;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public final class DuelCommand extends BaseCommand {
    public DuelCommand(CookieDuelsPlugin pl) { super(pl); }

    @Override
    void run(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return;
        if (args.length == 0) {
            Text.send(p, "<yellow>/duel <player> <gray>- open the duel menu\n<yellow>/duel accept|deny <player>");
            return;
        }
        if ((args[0].equalsIgnoreCase("accept") || args[0].equalsIgnoreCase("deny")) && args.length >= 2) {
            Player from = online(p, args[1]);
            if (from == null) return;
            if (args[0].equalsIgnoreCase("accept")) {
                if (pl.isBusy(p)) { Text.send(p, "<red>You're busy right now."); return; }
                pl.requests().accept(p, from);
            } else {
                pl.requests().deny(p, from);
            }
            return;
        }
        Player target = online(p, args[0]);
        if (target == null) return;
        if (target == p) { Text.send(p, "<red>You can't duel yourself."); return; }
        if (pl.isBusy(p)) { Text.send(p, "<red>You're busy right now."); return; }
        if (pl.isBusy(target)) { Text.send(p, "<red>" + target.getName() + " is busy right now."); return; }
        if (pl.kits().enabled().isEmpty()) { Text.send(p, "<red>There are no enabled kits."); return; }

        PartyManager.Party mine = pl.parties().get(p), theirs = pl.parties().get(target);
        boolean party = false;
        if (mine != null && mine.members().size() > 1) {
            if (!pl.parties().isLeader(p)) { Text.send(p, "<red>Only your party leader can send duels."); return; }
            if (theirs == null || !pl.parties().isLeader(target)) {
                Text.send(p, "<red>" + target.getName() + " isn't a party leader. Leave your party to duel 1v1.");
                return;
            }
            if (theirs == mine) { Text.send(p, "<red>Use /party ffa or /party split to fight your own party."); return; }
            party = true;
        }
        new DuelSetupMenu(pl, p, new DuelRequestManager.Setup(p.getUniqueId(), target.getUniqueId(), party)).open();
    }

    @Override
    List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            List<String> out = new ArrayList<>(players());
            out.add("accept");
            out.add("deny");
            return out;
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("accept") || args[0].equalsIgnoreCase("deny"))) return players();
        return List.of();
    }
}
