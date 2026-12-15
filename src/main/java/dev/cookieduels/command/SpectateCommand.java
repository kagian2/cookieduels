package dev.cookieduels.command;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.util.Text;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public final class SpectateCommand extends BaseCommand {
    public SpectateCommand(CookieDuelsPlugin pl) { super(pl); }

    @Override
    void run(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return;
        if (args.length == 0) { Text.send(p, "<yellow>/spectate <player> | leave | toggle"); return; }
        switch (args[0].toLowerCase()) {
            case "leave" -> {
                if (!pl.spectate().isSpectating(p)) { Text.send(p, "<red>You're not spectating."); return; }
                pl.spectate().stop(p);
            }
            case "toggle" -> {
                boolean allowed = pl.spectate().toggleAllow(p);
                Text.send(p, allowed ? "<green>Others can now spectate your matches." : "<yellow>Your matches are now closed to spectators.");
            }
            default -> {
                Player t = online(p, args[0]);
                if (t != null && t != p) pl.spectate().start(p, t);
            }
        }
    }

    @Override
    List<String> complete(CommandSender sender, String[] args) {
        if (args.length != 1) return List.of();
        List<String> out = new ArrayList<>(List.of("leave", "toggle"));
        for (Player p : sender.getServer().getOnlinePlayers()) if (pl.matches().get(p) != null) out.add(p.getName());
        return out;
    }
}
