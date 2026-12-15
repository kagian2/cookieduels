package dev.cookieduels.command;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.gui.Menu;
import dev.cookieduels.kit.EditSessionManager;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.util.ItemBuilder;
import dev.cookieduels.util.Text;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public final class LayoutCommand extends BaseCommand {
    public LayoutCommand(CookieDuelsPlugin pl) { super(pl); }

    @Override
    void run(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return;
        if (args.length == 0) { openMenu(p); return; }
        var s = pl.edits().get(p);
        switch (args[0].toLowerCase()) {
            case "save" -> {
                if (s == null || s.type() != EditSessionManager.Type.LAYOUT) { Text.send(p, "<red>You're not editing a layout."); return; }
                pl.edits().finish(p);
            }
            case "cancel" -> {
                if (s == null || s.type() != EditSessionManager.Type.LAYOUT) { Text.send(p, "<red>You're not editing a layout."); return; }
                pl.edits().cancel(p);
            }
            case "reset" -> {
                if (args.length < 2) { Text.send(p, "<red>/layout reset <kit>"); return; }
                Kit k = kit(p, args[1]);
                if (k == null) return;
                pl.layouts().reset(p.getUniqueId(), k);
                Text.send(p, "<green>Layout for " + Text.esc(k.plainName()) + " reset to default.");
            }
            default -> {
                Kit k = kit(p, args[0]);
                if (k == null || !k.enabled()) return;
                pl.edits().start(p, EditSessionManager.Type.LAYOUT, k);
            }
        }
    }

    private void openMenu(Player p) {
        Menu menu = new Menu(6, "<dark_gray>Edit kit layouts");
        List<Kit> kits = pl.kits().enabled();
        for (int i = 0; i < kits.size() && i < 45; i++) {
            Kit k = kits.get(i);
            boolean custom = pl.layouts().hasLayout(p.getUniqueId(), k);
            menu.set(i, new ItemBuilder(k.icon()).name(k.display())
                    .lore(custom ? "<green>Custom layout saved" : "<gray>Using the default layout", "",
                            "<yellow>Click <gray>to edit", "<yellow>Right-click <gray>to reset")
                    .glow(custom).hideExtras().build(), e -> {
                if (e.isRightClick()) {
                    pl.layouts().reset(p.getUniqueId(), k);
                    Text.send(p, "<green>Layout for " + Text.esc(k.plainName()) + " reset.");
                    openMenu(p);
                } else {
                    p.closeInventory();
                    pl.edits().start(p, EditSessionManager.Type.LAYOUT, k);
                }
            });
        }
        menu.fill(45, 53);
        menu.open(p);
    }

    @Override
    List<String> complete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            List<String> out = new ArrayList<>(List.of("save", "cancel", "reset"));
            out.addAll(kitNames());
            return out;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("reset")) return kitNames();
        return List.of();
    }
}
