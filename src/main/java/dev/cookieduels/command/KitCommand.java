package dev.cookieduels.command;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.gui.Menu;
import dev.cookieduels.kit.EditSessionManager;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.kit.Rule;
import dev.cookieduels.util.ItemBuilder;
import dev.cookieduels.util.Ser;
import dev.cookieduels.util.Text;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class KitCommand extends BaseCommand {
    private static final int[] RULE_SLOTS = {19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    public KitCommand(CookieDuelsPlugin pl) { super(pl); }

    @Override
    void run(CommandSender sender, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player p) openList(p);
            else help(sender);
            return;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "list" -> {
                List<String> names = new ArrayList<>();
                for (Kit k : pl.kits().all()) names.add((k.enabled() ? "<green>" : "<red>") + Text.esc(k.name()));
                Text.send(sender, "<yellow>Kits: " + String.join("<gray>, ", names));
            }
            case "create" -> {
                if (args.length < 2) { Text.send(sender, "<red>/kit create <name>"); return; }
                if (pl.kits().get(args[1]) != null) { Text.send(sender, "<red>That kit already exists."); return; }
                if (!args[1].matches("[A-Za-z0-9_-]{1,24}")) { Text.send(sender, "<red>Kit names: letters, numbers, _ and -, max 24."); return; }
                Kit k = pl.kits().create(args[1]);
                Text.send(sender, "<green>Created kit <white>" + k.name() + "</white>. Use <yellow>/kit edit " + k.name() + "</yellow> to set its items.");
            }
            case "delete" -> {
                if (args.length < 2) { Text.send(sender, "<red>/kit delete <name>"); return; }
                Kit k = kit(sender, args[1]);
                if (k == null) return;
                pl.kits().delete(k);
                Text.send(sender, "<green>Deleted kit " + Text.esc(k.name()) + ".");
            }
            case "edit" -> {
                Player p = player(sender);
                if (p == null || args.length < 2) { if (p != null) Text.send(p, "<red>/kit edit <name>"); return; }
                Kit k = kit(p, args[1]);
                if (k != null) pl.edits().start(p, EditSessionManager.Type.KIT, k);
            }
            case "save" -> {
                Player p = player(sender);
                if (p == null) return;
                var s = pl.edits().get(p);
                if (s == null || s.type() != EditSessionManager.Type.KIT) { Text.send(p, "<red>You're not editing a kit."); return; }
                pl.edits().finish(p);
            }
            case "cancel" -> {
                Player p = player(sender);
                if (p == null) return;
                var s = pl.edits().get(p);
                if (s == null || s.type() != EditSessionManager.Type.KIT) { Text.send(p, "<red>You're not editing a kit."); return; }
                pl.edits().cancel(p);
            }
            case "settings" -> {
                Player p = player(sender);
                if (p == null || args.length < 2) { if (p != null) Text.send(p, "<red>/kit settings <name>"); return; }
                Kit k = kit(p, args[1]);
                if (k != null) openSettings(p, k);
            }
            case "rename" -> {
                if (args.length < 3) { Text.send(sender, "<red>/kit rename <old> <new>"); return; }
                Kit k = kit(sender, args[1]);
                if (k == null) return;
                if (pl.kits().get(args[2]) != null) { Text.send(sender, "<red>A kit with that name exists."); return; }
                if (!args[2].matches("[A-Za-z0-9_-]{1,24}")) { Text.send(sender, "<red>Kit names: letters, numbers, _ and -, max 24."); return; }
                pl.kits().rename(k, args[2]);
                pl.kits().save(k);
                Text.send(sender, "<green>Renamed to " + k.name() + ".");
            }
            case "display" -> {
                if (args.length < 3) { Text.send(sender, "<red>/kit display <name> <MiniMessage text>"); return; }
                Kit k = kit(sender, args[1]);
                if (k == null) return;
                k.setDisplay(join(args, 2));
                pl.kits().save(k);
                Text.send(sender, "<green>Display name set to " + k.display());
            }
            case "give" -> {
                if (args.length < 2) { Text.send(sender, "<red>/kit give <name> [player]"); return; }
                Kit k = kit(sender, args[1]);
                if (k == null) return;
                Player t = args.length >= 3 ? online(sender, args[2]) : player(sender);
                if (t == null) return;
                if (pl.isBusy(t)) { Text.send(sender, "<red>They're busy."); return; }
                pl.layouts().give(t, k);
                Text.send(sender, "<green>Gave " + Text.esc(k.name()) + " to " + t.getName() + ".");
            }
            default -> help(sender);
        }
    }

    private void help(CommandSender s) {
        Text.send(s, "<yellow>Kit commands:\n"
                + "<gray>/kit <dark_gray>- kit list GUI\n"
                + "<gray>/kit create|delete|edit|settings|give <name>\n"
                + "<gray>/kit save|cancel <dark_gray>- finish editing\n"
                + "<gray>/kit rename <old> <new>\n"
                + "<gray>/kit display <name> <MiniMessage>");
    }

    private void openList(Player p) {
        Menu menu = new Menu(6, "<dark_gray>Kits");
        List<Kit> kits = pl.kits().all();
        for (int i = 0; i < kits.size() && i < 45; i++) {
            Kit k = kits.get(i);
            menu.set(i, new ItemBuilder(k.icon()).name(k.display())
                    .lore(k.enabled() ? "<green>Enabled" : "<red>Disabled", "", "<yellow>Left-click <gray>settings", "<yellow>Right-click <gray>edit items",
                            "<yellow>Shift-click <gray>move earlier")
                    .hideExtras().build(), e -> {
                if (e.isShiftClick()) {
                    moveEarlier(k);
                    openList(p);
                } else if (e.isRightClick()) {
                    p.closeInventory();
                    pl.edits().start(p, EditSessionManager.Type.KIT, k);
                } else {
                    openSettings(p, k);
                }
            });
        }
        menu.set(49, new ItemBuilder(Material.BOOK).name("<yellow>Create a kit").lore("<gray>/kit create <name>").build(), null);
        menu.fill(45, 53);
        menu.open(p);
    }

    private void moveEarlier(Kit k) {
        List<Kit> all = pl.kits().all();
        int idx = all.indexOf(k);
        if (idx <= 0) return;
        Kit prev = all.get(idx - 1);
        int a = prev.sort(), b = k.sort();
        if (a == b) b = a + 1;
        prev.setSort(b);
        k.setSort(a);
        pl.kits().save(prev);
        pl.kits().save(k);
    }

    private void openSettings(Player p, Kit k) {
        Menu menu = new Menu(6, "<dark_gray>Kit: " + Text.esc(k.name()));
        menu.set(4, new ItemBuilder(k.icon()).name(k.display())
                .lore("<gray>Hold an item and click", "<gray>to make it this kit's icon.").hideExtras().build(), e -> {
            ItemStack hand = p.getInventory().getItemInMainHand();
            if (Ser.empty(hand)) { Text.send(p, "<red>Hold the item you want as the icon."); return; }
            k.setIcon(hand);
            save(p, k);
        });
        Rule[] rules = Rule.values();
        for (int i = 0; i < rules.length && i < RULE_SLOTS.length; i++) {
            Rule r = rules[i];
            boolean on = k.rule(r);
            menu.set(RULE_SLOTS[i], new ItemBuilder(r.icon).name((on ? "<green>" : "<red>") + r.label + ": " + (on ? "ON" : "OFF"))
                    .lore("<gray>" + r.description, "", "<yellow>Click to toggle").glow(on).hideExtras().build(), e -> {
                k.setRule(r, !k.rule(r));
                save(p, k);
            });
        }

        ItemStack counter = k.counter();
        menu.set(38, new ItemBuilder(counter == null ? Material.STRUCTURE_VOID : counter.getType())
                .name("<gold>Summary counter: <white>" + (counter == null ? "none" : k.counterLabel()))
                .lore("<gray>Shown at match end, e.g. pots or totems left.", "<yellow>Click <gray>with an item in hand to set",
                        "<yellow>Shift-click <gray>to clear").hideExtras().build(), e -> {
            if (e.isShiftClick()) k.setCounter(null);
            else {
                ItemStack hand = p.getInventory().getItemInMainHand();
                if (Ser.empty(hand)) { Text.send(p, "<red>Hold the item to count (e.g. a splash healing potion)."); return; }
                k.setCounter(hand);
            }
            save(p, k);
        });

        List<String> fx = new ArrayList<>();
        for (PotionEffect e : k.effects()) {
            fx.add("<white>" + e.getType().getKey().getKey().replace('_', ' ') + " " + (e.getAmplifier() + 1)
                    + " <dark_gray>(" + (e.isInfinite() ? "∞" : Text.time(e.getDuration() / 20)) + ")");
        }
        if (fx.isEmpty()) fx.add("<gray>None");
        fx.add("");
        fx.add("<yellow>Click <gray>to copy your current effects");
        fx.add("<yellow>Shift-click <gray>to clear");
        menu.set(40, new ItemBuilder(Material.POTION).name("<light_purple>Effects given each round").lore(fx).hideExtras().build(), e -> {
            if (e.isShiftClick()) k.setEffects(List.of());
            else k.setEffects(p.getActivePotionEffects());
            save(p, k);
        });

        menu.set(42, new ItemBuilder(k.enabled() ? Material.LIME_DYE : Material.GRAY_DYE)
                .name(k.enabled() ? "<green>Enabled" : "<red>Disabled").lore("<gray>Disabled kits are hidden from /duel", "<yellow>Click to toggle").build(), e -> {
            k.setEnabled(!k.enabled());
            save(p, k);
        });

        menu.set(48, new ItemBuilder(Material.ARROW).name("<gray>Back").build(), e -> openList(p));
        menu.set(49, new ItemBuilder(Material.CHEST).name("<yellow>Edit items").lore("<gray>Loads the kit into your inventory").build(), e -> {
            p.closeInventory();
            pl.edits().start(p, EditSessionManager.Type.KIT, k);
        });
        menu.set(50, new ItemBuilder(Material.ENDER_EYE).name("<aqua>Preview").lore("<gray>Get a copy of the kit").build(), e -> {
            if (pl.isBusy(p)) return;
            p.closeInventory();
            pl.layouts().give(p, k);
        });
        menu.fill(0, 53);
        menu.open(p);
    }

    private void save(Player p, Kit k) {
        pl.kits().save(k);
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.2f);
        openSettings(p, k);
    }

    @Override
    List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) return List.of("list", "create", "delete", "edit", "save", "cancel", "settings", "rename", "display", "give");
        if (args.length == 2 && !args[0].equalsIgnoreCase("create") && !args[0].equalsIgnoreCase("save") && !args[0].equalsIgnoreCase("cancel")) return kitNames();
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) return players();
        return List.of();
    }
}
