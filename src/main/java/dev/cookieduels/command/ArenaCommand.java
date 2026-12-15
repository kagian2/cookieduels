package dev.cookieduels.command;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.arena.Arena;
import dev.cookieduels.gui.Menu;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.util.ItemBuilder;
import dev.cookieduels.util.Text;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;

import java.util.List;
import java.util.Locale;

public final class ArenaCommand extends BaseCommand {
    public ArenaCommand(CookieDuelsPlugin pl) { super(pl); }

    @Override
    void run(CommandSender sender, String[] args) {
        if (args.length == 0) { help(sender); return; }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "wand" -> {
                Player p = player(sender);
                if (p == null) return;
                p.getInventory().addItem(pl.arenas().wand());
                Text.send(p, "<yellow>Left-click a block for corner 1, right-click for corner 2. Cover the whole arena incl. build height.");
            }
            case "create", "setregion" -> {
                Player p = player(sender);
                if (p == null) return;
                if (args.length < 2) { Text.send(p, "<red>/arena " + sub + " <name>"); return; }
                BoundingBox box = pl.arenas().selection(p);
                if (box == null) { Text.send(p, "<red>Select both corners with /arena wand first."); return; }
                Arena a = pl.arenas().get(args[1]);
                if (sub.equals("create")) {
                    if (a != null) { Text.send(p, "<red>That arena exists. Use /arena setregion to change its region."); return; }
                    if (!args[1].matches("[A-Za-z0-9_-]{1,32}")) { Text.send(p, "<red>Arena names: letters, numbers, _ and -."); return; }
                    a = pl.arenas().create(args[1]);
                } else if (a == null) { Text.send(p, "<red>Unknown arena."); return; }
                if (a.busy()) { Text.send(p, "<red>That arena is in use."); return; }
                a.setRegion(pl.arenas().selectionCorner(p).getWorld(), box);
                pl.arenas().save();
                Text.send(p, "<green>Region set for <white>" + a.name() + "</white> (" + (int) box.getWidthX() + "x" + (int) box.getHeight() + "x" + (int) box.getWidthZ()
                        + "). Now stand on each spawn and run <yellow>/arena setspawn " + a.name() + " 1</yellow> and <yellow>2</yellow>.");
            }
            case "setspawn" -> {
                Player p = player(sender);
                if (p == null) return;
                if (args.length < 3 || !(args[2].equals("1") || args[2].equals("2"))) { Text.send(p, "<red>/arena setspawn <name> <1|2>"); return; }
                Arena a = arena(p, args[1]);
                if (a == null) return;
                if (a.region() != null && !a.contains(p.getLocation())) Text.send(p, "<yellow>Warning: that spawn is outside the arena region.");
                a.setSpawn(Integer.parseInt(args[2]), p.getLocation());
                pl.arenas().save();
                Text.send(p, "<green>Spawn " + args[2] + " set for " + a.name() + "." + (a.ready() ? " <green>Arena is ready!" : " <gray>Still missing: " + a.missing()));
            }
            case "kits" -> {
                Player p = player(sender);
                if (p == null) return;
                if (args.length < 2) { Text.send(p, "<red>/arena kits <name>"); return; }
                Arena a = arena(p, args[1]);
                if (a != null) openKits(p, a);
            }
            case "toggle" -> {
                if (args.length < 2) { Text.send(sender, "<red>/arena toggle <name>"); return; }
                Arena a = arena(sender, args[1]);
                if (a == null) return;
                a.setEnabled(!a.enabled());
                pl.arenas().save();
                Text.send(sender, "<yellow>" + a.name() + " is now " + (a.enabled() ? "<green>enabled" : "<red>disabled") + ".");
            }
            case "delete" -> {
                if (args.length < 2) { Text.send(sender, "<red>/arena delete <name>"); return; }
                Arena a = arena(sender, args[1]);
                if (a == null) return;
                if (a.busy()) { Text.send(sender, "<red>That arena is in use."); return; }
                pl.arenas().delete(a);
                Text.send(sender, "<green>Deleted arena " + a.name() + ".");
            }
            case "tp" -> {
                Player p = player(sender);
                if (p == null || args.length < 2) return;
                Arena a = arena(p, args[1]);
                if (a == null) return;
                var s = a.spawn(0);
                if (s == null) { Text.send(p, "<red>Spawn 1 isn't set."); return; }
                p.teleport(s);
            }
            case "list" -> {
                if (pl.arenas().all().isEmpty()) { Text.send(sender, "<gray>No arenas yet. Start with /arena wand."); return; }
                Text.send(sender, "<yellow>Arenas:");
                for (Arena a : pl.arenas().all()) {
                    String status = !a.ready() ? "<red>missing " + a.missing() : !a.enabled() ? "<gray>disabled" : a.busy() ? "<gold>in use" : "<green>ready";
                    String kits = a.kits().isEmpty() ? "all kits" : String.join(", ", a.kits());
                    Text.raw(sender, " <white>" + a.name() + " <dark_gray>- " + status + " <dark_gray>- <gray>" + kits);
                }
            }
            default -> help(sender);
        }
    }

    private Arena arena(CommandSender s, String name) {
        Arena a = pl.arenas().get(name);
        if (a == null) Text.send(s, "<red>Unknown arena '" + Text.esc(name) + "'.");
        return a;
    }

    private void help(CommandSender s) {
        Text.send(s, "<yellow>Arena setup:\n"
                + "<gray>1. Build or paste your arena (any method).\n"
                + "<gray>2. <white>/arena wand</white> and select two opposite corners.\n"
                + "<gray>3. <white>/arena create <name>\n"
                + "<gray>4. <white>/arena setspawn <name> 1</white> and <white>2\n"
                + "<gray>Optional: <white>/arena kits <name></white> (limit kits), <white>/arena toggle|delete|tp|list|setregion");
    }

    private void openKits(Player p, Arena a) {
        Menu menu = new Menu(6, "<dark_gray>Kits allowed in " + Text.esc(a.name()));
        List<Kit> kits = pl.kits().all();
        for (int i = 0; i < kits.size() && i < 45; i++) {
            Kit k = kits.get(i);
            String key = k.name().toLowerCase(Locale.ROOT);
            boolean explicit = a.kits().contains(key);
            boolean allowed = a.allows(k.name());
            menu.set(i, new ItemBuilder(k.icon()).name(k.display())
                    .lore(allowed ? "<green>Allowed" : "<red>Not allowed", a.kits().isEmpty() ? "<gray>(no whitelist: every kit allowed)" : "", "<yellow>Click to toggle")
                    .glow(explicit).hideExtras().build(), e -> {
                if (!a.kits().remove(key)) a.kits().add(key);
                pl.arenas().save();
                openKits(p, a);
            });
        }
        menu.set(49, new ItemBuilder(org.bukkit.Material.BARRIER).name("<red>Clear whitelist").lore("<gray>Allow every kit").build(), e -> {
            a.kits().clear();
            pl.arenas().save();
            openKits(p, a);
        });
        menu.fill(45, 53);
        menu.open(p);
    }

    @Override
    List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) return List.of("wand", "create", "setregion", "setspawn", "kits", "toggle", "delete", "tp", "list");
        if (args.length == 2 && !args[0].equalsIgnoreCase("create") && !args[0].equalsIgnoreCase("wand"))
            return pl.arenas().all().stream().map(Arena::name).toList();
        if (args.length == 3 && args[0].equalsIgnoreCase("setspawn")) return List.of("1", "2");
        return List.of();
    }
}
