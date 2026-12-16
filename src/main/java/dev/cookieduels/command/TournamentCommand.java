package dev.cookieduels.command;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.gui.Menu;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.tournament.TournamentManager;
import dev.cookieduels.util.ItemBuilder;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class TournamentCommand extends BaseCommand {
    public TournamentCommand(CookieDuelsPlugin pl) { super(pl); }

    @Override
    void run(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return;
        if (args.length == 0) {
            if (pl.tournaments().running()) openInfo(p);
            else Text.send(p, "<yellow>Tournaments: <gray>/tournament create <kit> [bo3] <dark_gray>| <gray>join <dark_gray>| <gray>start <dark_gray>| <gray>leave <dark_gray>| <gray>info");
            return;
        }
        switch (args[0].toLowerCase()) {
            case "create", "host" -> {
                if (args.length < 2) { Text.send(p, "<red>/tournament create <kit> [bo1|bo3|bo5|bo7]"); return; }
                Kit k = kit(sender, args[1]);
                if (k == null) return;
                int firstTo = pl.getConfig().getInt("tournament.default-first-to", 2);
                if (args.length >= 3) {
                    try {
                        int bo = Integer.parseInt(args[2].toLowerCase().replace("bo", ""));
                        if (bo >= 1) firstTo = (bo + 1) / 2;
                    } catch (NumberFormatException ignored) {}
                }
                pl.tournaments().create(p, k, firstTo);
            }
            case "join" -> pl.tournaments().join(p);
            case "leave", "quit" -> pl.tournaments().leave(p);
            case "start", "begin" -> pl.tournaments().start(p);
            case "cancel" -> pl.tournaments().cancel(p);
            case "info", "bracket" -> {
                if (pl.tournaments().running()) openInfo(p);
                else Text.send(p, "<gray>No tournament is running.");
            }
            default -> Text.send(p, "<yellow>/tournament create|join|start|leave|cancel|info");
        }
    }

    private void openInfo(Player viewer) {
        TournamentManager.Tournament t = pl.tournaments().active();
        if (t == null) { Text.send(viewer, "<gray>No tournament is running."); return; }
        String phase = switch (t.phase()) {
            case GATHERING -> "<yellow>Open to join";
            case RUNNING -> "<green>Round " + t.round();
            case DONE -> "<gray>Finished";
        };
        Menu menu = new Menu(6, "<dark_gray>Tournament — " + Text.plainMm(t.kit().display()));
        menu.set(4, new ItemBuilder(t.kit().icon()).amount(1).name("<gold><b>" + Text.plainMm(t.kit().display()) + " Tournament")
                .lore("<gray>Status: " + phase,
                        "<gray>Players: <white>" + (t.phase() == TournamentManager.Phase.GATHERING ? t.joined().size() : t.remaining().size()),
                        "<dark_gray>Single elimination").hideExtras().build(), null);
        List<UUID> show = t.phase() == TournamentManager.Phase.GATHERING ? t.joined() : t.remaining();
        int slot = 18;
        for (UUID u : show) {
            if (slot >= 54) break;
            String name = Bukkit.getOfflinePlayer(u).getName();
            boolean online = Bukkit.getPlayer(u) != null;
            menu.set(slot++, new ItemBuilder(online ? Material.LIME_DYE : Material.GRAY_DYE)
                    .name((online ? "<white>" : "<gray>") + (name == null ? "?" : name))
                    .lore(t.phase() == TournamentManager.Phase.RUNNING ? "<green>Still in" : "<gray>Entered").build(), null);
        }
        menu.fill(0, 17);
        menu.open(viewer);
    }

    @Override
    List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) return List.of("create", "join", "start", "leave", "cancel", "info");
        if (args.length == 2 && args[0].equalsIgnoreCase("create")) return kitNames();
        if (args.length == 3 && args[0].equalsIgnoreCase("create")) return List.of("bo1", "bo3", "bo5", "bo7");
        return new ArrayList<>();
    }
}
