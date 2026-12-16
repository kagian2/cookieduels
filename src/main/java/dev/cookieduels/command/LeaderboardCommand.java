package dev.cookieduels.command;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.gui.Menu;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.rank.EloManager;
import dev.cookieduels.util.ItemBuilder;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

public final class LeaderboardCommand extends BaseCommand {
    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    public LeaderboardCommand(CookieDuelsPlugin pl) { super(pl); }

    @Override
    void run(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return;
        if (args.length >= 1) {
            Kit k = kit(sender, args[0]);
            if (k == null) return;
            chatTop(p, k);
            return;
        }
        openPicker(p);
    }

    private void openPicker(Player viewer) {
        Menu menu = new Menu(6, "<dark_gray>Ranked Leaderboards");
        List<Kit> kits = pl.kits().enabled();
        for (int i = 0; i < kits.size() && i < SLOTS.length; i++) {
            Kit k = kits.get(i);
            menu.set(SLOTS[i], new ItemBuilder(k.icon()).amount(1).name(k.display())
                    .lore("<gray>Click to view the top players", "<dark_gray>by ranked elo").hideExtras().build(), e -> openTop(viewer, k));
        }
        menu.fill(0, 53);
        menu.open(viewer);
    }

    private void openTop(Player viewer, Kit k) {
        pl.elo().top(k.name(), 10).thenAccept(list -> Bukkit.getScheduler().runTask(pl, () -> {
            if (!viewer.isOnline()) return;
            Menu menu = new Menu(6, "<dark_gray>Top — " + Text.plainMm(k.display()));
            menu.set(4, new ItemBuilder(k.icon()).amount(1).name("<gold><b>" + Text.plainMm(k.display()) + " — Top Ranked").hideExtras().build(), null);
            if (list == null || list.isEmpty()) {
                menu.set(22, new ItemBuilder(Material.PAPER).name("<gray>No ranked games yet").lore("<dark_gray>Queue ranked with /queue").build(), null);
            } else {
                int slot = 18;
                for (int i = 0; i < list.size() && slot < 54; i++) {
                    EloManager.Entry en = list.get(i);
                    Material icon = i == 0 ? Material.GOLD_INGOT : i == 1 ? Material.IRON_INGOT : i == 2 ? Material.COPPER_INGOT : Material.PAPER;
                    menu.set(slot++, new ItemBuilder(icon).name("<yellow>#" + (i + 1) + " <white>" + en.name())
                            .lore("<gray>Elo: <white>" + en.rating() + "</white> " + EloManager.tier(en.rating()),
                                    "<gray>Ranked games: <white>" + en.games()).hideExtras().build(), null);
                }
            }
            menu.fill(0, 17);
            menu.open(viewer);
        }));
    }

    private void chatTop(Player viewer, Kit k) {
        pl.elo().top(k.name(), 10).thenAccept(list -> Bukkit.getScheduler().runTask(pl, () -> {
            if (!viewer.isOnline()) return;
            Text.send(viewer, "<gold><b>Top " + Text.plainMm(k.display()) + "<gold> ranked:");
            if (list == null || list.isEmpty()) { Text.raw(viewer, "<gray>  No ranked games yet."); return; }
            for (int i = 0; i < list.size(); i++) {
                EloManager.Entry en = list.get(i);
                Text.raw(viewer, "<gray>  #" + (i + 1) + " <white>" + Text.esc(en.name()) + " <dark_gray>- <white>" + en.rating() + " " + EloManager.tier(en.rating()));
            }
        }));
    }

    @Override
    List<String> complete(CommandSender sender, String[] args) { return args.length == 1 ? kitNames() : List.of(); }
}
