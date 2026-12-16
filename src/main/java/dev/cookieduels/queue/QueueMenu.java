package dev.cookieduels.queue;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.gui.Menu;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.rank.EloManager;
import dev.cookieduels.util.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.List;

/** Pick a kit to join the ranked queue, with your live elo/tier and the number waiting. */
public final class QueueMenu {
    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    private QueueMenu() {}

    public static void open(CookieDuelsPlugin pl, Player viewer) {
        Menu menu = new Menu(6, "<dark_gray>Ranked Queue");
        List<Kit> kits = pl.kits().enabled();
        String queuedKit = pl.queue().queuedKit(viewer.getUniqueId());
        for (int i = 0; i < kits.size() && i < SLOTS.length; i++) {
            Kit k = kits.get(i);
            int elo = pl.elo().cached(viewer.getUniqueId(), k.name());
            int waiting = pl.queue().queued(k.name());
            int arenas = pl.arenas().usable(k).size();
            boolean here = k.name().equalsIgnoreCase(queuedKit);
            menu.set(SLOTS[i], new ItemBuilder(k.icon()).amount(1).name(k.display())
                    .lore("<gray>Your elo: <white>" + elo + "</white> " + EloManager.tier(elo),
                            "<gray>In queue: <white>" + waiting,
                            arenas == 0 ? "<red>No arenas set up" : "<dark_gray>" + arenas + " arena(s)",
                            "",
                            here ? "<green>▶ In queue — click to leave" : "<yellow>Click to join ranked")
                    .glow(here).hideExtras().build(), e -> {
                if (here) pl.queue().leave(viewer); else pl.queue().join(viewer, k.name());
                viewer.playSound(viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.2f);
                viewer.closeInventory();
            });
        }
        if (pl.queue().isQueued(viewer)) {
            menu.set(49, new ItemBuilder(Material.BARRIER).name("<red><b>Leave queue").build(), e -> {
                pl.queue().leave(viewer);
                viewer.closeInventory();
            });
        } else {
            menu.set(49, new ItemBuilder(Material.PAPER).name("<gray>Pick a kit to queue ranked")
                    .lore("<dark_gray>You'll be pulled into a free arena", "<dark_gray>when an opponent is found.").build(), null);
        }
        menu.fill(0, 53);
        menu.open(viewer);
    }
}
