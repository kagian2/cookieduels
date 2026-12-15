package dev.cookieduels.command;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.gui.Menu;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.stats.StatsManager.Stat;
import dev.cookieduels.util.ItemBuilder;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class StatsCommand extends BaseCommand {
    public StatsCommand(CookieDuelsPlugin pl) { super(pl); }

    @Override
    void run(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return;
        OfflinePlayer target = p;
        if (args.length >= 1) {
            Player online = Bukkit.getPlayerExact(args[0]);
            target = online != null ? online : Bukkit.getOfflinePlayerIfCached(args[0]);
            if (target == null) { Text.send(p, "<red>Unknown player."); return; }
        }
        OfflinePlayer t = target;
        String name = t.getName() == null ? args[0] : t.getName();
        pl.stats().load(t.getUniqueId()).thenAccept(map -> Bukkit.getScheduler().runTask(pl, () -> {
            if (map != null && p.isOnline()) open(p, name, map);
        }));
    }

    private static List<String> lore(Stat s) {
        int games = s.wins() + s.losses();
        String wr = games == 0 ? "-" : Math.round(100.0 * s.wins() / games) + "%";
        String kd = s.deaths() == 0 ? String.valueOf(s.kills()) : String.format(Locale.ROOT, "%.2f", (double) s.kills() / s.deaths());
        return List.of("<gray>Wins: <green>" + s.wins(), "<gray>Losses: <red>" + s.losses(), "<gray>Win rate: <white>" + wr,
                "<gray>Kills: <white>" + s.kills() + " <dark_gray>| <gray>Deaths: <white>" + s.deaths() + " <dark_gray>| <gray>K/D: <white>" + kd,
                "<gray>Win streak: <gold>" + s.streak() + " <dark_gray>(best " + s.best() + ")");
    }

    private void open(Player viewer, String name, Map<String, Stat> map) {
        Menu menu = new Menu(6, "<dark_gray>" + Text.esc(name) + "'s stats");
        Stat total = Stat.EMPTY;
        for (Stat s : map.values()) total = total.plus(s);
        menu.set(4, new ItemBuilder(Material.NETHER_STAR).name("<gold><b>Overall").lore(lore(total).subList(0, 4)).build(), null);
        List<Kit> kits = pl.kits().all();
        int slot = 18;
        for (Kit k : kits) {
            if (slot >= 54) break;
            Stat s = map.getOrDefault(k.name().toLowerCase(Locale.ROOT), Stat.EMPTY);
            menu.set(slot++, new ItemBuilder(k.icon()).amount(1).name(k.display()).lore(lore(s)).hideExtras().build(), null);
        }
        menu.fill(0, 17);
        menu.open(viewer);
    }

    @Override
    List<String> complete(CommandSender sender, String[] args) { return args.length == 1 ? players() : List.of(); }
}
