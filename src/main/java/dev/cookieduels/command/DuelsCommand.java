package dev.cookieduels.command;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.match.Match;
import dev.cookieduels.util.Text;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

public final class DuelsCommand extends BaseCommand {
    public DuelsCommand(CookieDuelsPlugin pl) { super(pl); }

    @Override
    void run(CommandSender sender, String[] args) {
        if (args.length >= 3 && args[0].equalsIgnoreCase("viewinv")) {
            Player p = player(sender);
            if (p == null) return;
            try {
                pl.summaries().open(p, UUID.fromString(args[1]), UUID.fromString(args[2]));
            } catch (IllegalArgumentException e) {
                Text.send(p, "<red>Invalid inventory link.");
            }
            return;
        }
        if (!sender.hasPermission("duels.admin")) {
            Text.send(sender, "<yellow>" + Text.esc(Text.name()) + ": <gray>/duel <player>, /layout, /party, /spectate <player>, /stats");
            return;
        }
        if (args.length == 0) { help(sender); return; }
        switch (args[0].toLowerCase()) {
            case "setlobby" -> {
                Player p = player(sender);
                if (p == null) return;
                pl.setLobby(p.getLocation());
                Text.send(p, "<green>Lobby set.");
            }
            case "reload" -> {
                pl.reload();
                if (pl.matches().all().isEmpty()) {
                    pl.arenas().load();
                    Text.send(sender, "<green>Config and arenas reloaded. <gray>(Kits live in the database and are always current.)");
                } else {
                    Text.send(sender, "<green>Config reloaded. <yellow>arenas.yml was not reloaded because matches are running.");
                }
            }
            case "matches" -> {
                if (pl.matches().all().isEmpty()) { Text.send(sender, "<gray>No matches running."); return; }
                for (Match m : pl.matches().all()) {
                    StringBuilder sb = new StringBuilder();
                    for (Match.Team t : m.teams()) {
                        if (sb.length() > 0) sb.append(" vs ");
                        sb.append(t.name());
                    }
                    Text.raw(sender, " <white>" + Text.esc(sb.toString()) + " <dark_gray>- <gray>" + Text.esc(m.kit().plainName())
                            + ", round " + m.round() + ", " + m.scoreText() + " @ " + Text.esc(m.arena().name()));
                }
            }
            case "end" -> {
                if (args.length < 2) { Text.send(sender, "<red>/duels end <player>"); return; }
                Player t = online(sender, args[1]);
                if (t == null) return;
                Match m = pl.matches().get(t);
                if (m == null) { Text.send(sender, "<red>They're not in a match."); return; }
                m.end(null, true);
                Text.send(sender, "<green>Match cancelled.");
            }
            default -> help(sender);
        }
    }

    private void help(CommandSender s) {
        Text.send(s, "<yellow>" + Text.esc(Text.name()) + " admin:\n<gray>/duels setlobby\n<gray>/duels reload\n<gray>/duels matches\n<gray>/duels end <player>\n"
                + "<gray>/kit <dark_gray>- kit editor, <gray>/arena <dark_gray>- arena setup");
    }

    @Override
    List<String> complete(CommandSender sender, String[] args) {
        if (!sender.hasPermission("duels.admin")) return List.of();
        if (args.length == 1) return List.of("setlobby", "reload", "matches", "end");
        if (args.length == 2 && args[0].equalsIgnoreCase("end")) return players();
        return List.of();
    }
}
