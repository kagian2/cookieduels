package dev.cookieduels.command;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;

abstract class BaseCommand implements TabExecutor {
    protected final CookieDuelsPlugin pl;

    BaseCommand(CookieDuelsPlugin pl) { this.pl = pl; }

    abstract void run(CommandSender sender, String[] args);

    List<String> complete(CommandSender sender, String[] args) { return List.of(); }

    @Override
    public final boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, String @NotNull [] args) {
        run(sender, args);
        return true;
    }

    @Override
    public final List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, String @NotNull [] args) {
        List<String> all = complete(sender, args);
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String s : all) if (s.toLowerCase(Locale.ROOT).startsWith(last)) out.add(s);
        return out;
    }

    Player player(CommandSender s) {
        if (s instanceof Player p) return p;
        Text.send(s, "<red>Players only.");
        return null;
    }

    Player online(CommandSender s, String name) {
        Player p = Bukkit.getPlayerExact(name);
        if (p == null) Text.send(s, "<red>Player '" + Text.esc(name) + "' is not online.");
        return p;
    }

    Kit kit(CommandSender s, String name) {
        Kit k = pl.kits().get(name);
        if (k == null) Text.send(s, "<red>Unknown kit '" + Text.esc(name) + "'.");
        return k;
    }

    List<String> players() { return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(); }

    List<String> kitNames() { return pl.kits().all().stream().map(Kit::name).toList(); }

    static String join(String[] args, int from) { return String.join(" ", Arrays.copyOfRange(args, from, args.length)); }
}
