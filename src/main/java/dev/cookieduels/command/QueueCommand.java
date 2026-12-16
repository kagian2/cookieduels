package dev.cookieduels.command;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.queue.QueueMenu;
import dev.cookieduels.util.Text;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public final class QueueCommand extends BaseCommand {
    public QueueCommand(CookieDuelsPlugin pl) { super(pl); }

    @Override
    void run(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return;
        if (args.length == 0) { QueueMenu.open(pl, p); return; }
        String a0 = args[0].toLowerCase();
        if (a0.equals("leave") || a0.equals("l") || a0.equals("quit")) { pl.queue().leave(p); return; }
        Kit k = kit(sender, args[0]);
        if (k == null) return;
        pl.queue().join(p, k.name());
    }

    @Override
    List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            List<String> out = new ArrayList<>(List.of("leave"));
            out.addAll(kitNames());
            return out;
        }
        return List.of();
    }
}
