package dev.cookieduels.duel;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.arena.Arena;
import dev.cookieduels.gui.Menu;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.util.ItemBuilder;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * The chest GUI opened by /duel &lt;player&gt;:
 * rows 0-2 kits, row 4 rounds / arena / time limit, row 5 cancel + send.
 */
public final class DuelSetupMenu {
    private static final int[] ROUND_OPTIONS = {1, 2, 3, 4}; // first to N -> Bo1/Bo3/Bo5/Bo7
    private static final Material[] ROUND_ICONS = {Material.LIME_DYE, Material.YELLOW_DYE, Material.ORANGE_DYE, Material.RED_DYE};

    private final CookieDuelsPlugin pl;
    private final Player viewer;
    private final DuelRequestManager.Setup setup;
    private final Menu menu;

    public DuelSetupMenu(CookieDuelsPlugin pl, Player viewer, DuelRequestManager.Setup setup) {
        this.pl = pl;
        this.viewer = viewer;
        this.setup = setup;
        Player target = Bukkit.getPlayer(setup.target);
        this.menu = new Menu(6, "<dark_gray>Duel " + (target == null ? "?" : target.getName()) + (setup.party ? " (party)" : ""));
        if (setup.kit == null) {
            List<Kit> kits = pl.kits().enabled();
            if (!kits.isEmpty()) setup.kit = kits.get(0).name();
        }
    }

    public void open() {
        render();
        menu.open(viewer);
    }

    private void click() { viewer.playSound(viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.2f); }

    private void render() {
        menu.clear();
        List<Kit> kits = pl.kits().enabled();
        for (int i = 0; i < kits.size() && i < 27; i++) {
            Kit k = kits.get(i);
            boolean sel = k.name().equalsIgnoreCase(setup.kit);
            int arenas = pl.arenas().usable(k).size();
            menu.set(i, new ItemBuilder(k.icon()).amount(1).name(k.display())
                    .lore(sel ? "<green>▶ Selected" : "<gray>Click to select",
                            arenas == 0 ? "<red>No arenas set up for this kit" : "<dark_gray>" + arenas + " arena(s)")
                    .glow(sel).hideExtras().build(), e -> {
                setup.kit = k.name();
                Arena a = setup.arena == null ? null : pl.arenas().get(setup.arena);
                if (a != null && !a.allows(k.name())) setup.arena = null;
                click();
                render();
            });
        }
        menu.fill(27, 35);

        for (int i = 0; i < ROUND_OPTIONS.length; i++) {
            int ft = ROUND_OPTIONS[i];
            boolean sel = setup.firstTo == ft;
            String label = ft == 1 ? "Best of 1" : "Best of " + (ft * 2 - 1);
            menu.set(37 + i, new ItemBuilder(ROUND_ICONS[i]).amount(ft * 2 - 1).name((sel ? "<green>" : "<yellow>") + label)
                    .lore("<gray>First to <white>" + ft + "</white> round" + (ft > 1 ? "s" : ""), sel ? "<green>▶ Selected" : "<gray>Click to select")
                    .glow(sel).build(), e -> {
                setup.firstTo = ft;
                click();
                render();
            });
        }

        menu.set(42, new ItemBuilder(Material.FILLED_MAP).name("<aqua>Arena: <white>" + (setup.arena == null ? "Random" : Text.esc(setup.arena)))
                .lore("<gray>Click to choose an arena").hideExtras().build(), e -> {
            click();
            openArenaPicker();
        });

        List<Integer> limits = pl.getConfig().getIntegerList("time-limits");
        if (limits.isEmpty()) limits = List.of(0, 180, 300, 600);
        List<Integer> finalLimits = limits;
        List<String> lore = new ArrayList<>();
        for (int l : limits) lore.add((l == setup.timeLimit ? "<green>▶ " : "<gray>  ") + (l == 0 ? "No limit" : Text.time(l) + " per round"));
        lore.add("");
        lore.add("<dark_gray>Time up: higher health % wins the round");
        menu.set(43, new ItemBuilder(Material.CLOCK).name("<gold>Time limit: <white>" + (setup.timeLimit == 0 ? "None" : Text.time(setup.timeLimit)))
                .lore(lore).build(), e -> {
            int idx = finalLimits.indexOf(setup.timeLimit);
            setup.timeLimit = finalLimits.get((idx + (e.isRightClick() ? finalLimits.size() - 1 : 1)) % finalLimits.size());
            click();
            render();
        });

        menu.set(45, new ItemBuilder(Material.BARRIER).name("<red>Cancel").build(), e -> viewer.closeInventory());
        Kit kit = pl.kits().get(setup.kit);
        String rounds = setup.firstTo == 1 ? "Best of 1" : "Best of " + (setup.firstTo * 2 - 1);
        menu.set(49, new ItemBuilder(Material.LIME_CONCRETE).name("<green><b>Send Duel Request")
                .lore("<gray>Kit: " + (kit == null ? "<red>none" : kit.display()), "<gray>Rounds: <white>" + rounds,
                        "<gray>Arena: <white>" + (setup.arena == null ? "Random" : Text.esc(setup.arena)),
                        "<gray>Time limit: <white>" + (setup.timeLimit == 0 ? "None" : Text.time(setup.timeLimit))).build(), e -> {
            viewer.closeInventory();
            pl.requests().send(viewer, setup);
        });
        menu.fill(36, 53);
    }

    private void openArenaPicker() {
        Kit kit = pl.kits().get(setup.kit);
        Menu picker = new Menu(6, "<dark_gray>Choose an arena");
        picker.set(0, new ItemBuilder(Material.COMPASS).name("<yellow>Random").lore("<gray>Any free arena for this kit").glow(setup.arena == null).build(), e -> {
            setup.arena = null;
            open();
        });
        int slot = 1;
        if (kit != null) {
            for (Arena a : pl.arenas().usable(kit)) {
                if (slot >= 45) break;
                boolean sel = a.name().equalsIgnoreCase(setup.arena);
                picker.set(slot++, new ItemBuilder(a.busy() ? Material.RED_TERRACOTTA : Material.GRASS_BLOCK)
                        .name((sel ? "<green>" : "<white>") + Text.esc(a.name()))
                        .lore(a.busy() ? "<red>In use right now" : "<green>Free", sel ? "<green>▶ Selected" : "<gray>Click to select")
                        .glow(sel).build(), e -> {
                    setup.arena = a.name();
                    open();
                });
            }
        }
        picker.set(49, new ItemBuilder(Material.ARROW).name("<gray>Back").build(), e -> open());
        picker.open(viewer);
    }
}
