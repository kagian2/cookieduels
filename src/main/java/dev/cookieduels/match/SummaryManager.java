package dev.cookieduels.match;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.gui.Menu;
import dev.cookieduels.util.ItemBuilder;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.*;

/** Post-match chat summary with clickable inventory viewers. */
public final class SummaryManager {
    private record Summary(String kit, Map<UUID, InventorySnapshot> snaps, Set<UUID> winners, String counterLabel, long expires) {}

    private final CookieDuelsPlugin pl;
    private final Map<UUID, Summary> summaries = new HashMap<>();

    public SummaryManager(CookieDuelsPlugin pl) {
        this.pl = pl;
        Bukkit.getScheduler().runTaskTimer(pl, () -> {
            long now = System.currentTimeMillis();
            summaries.values().removeIf(s -> s.expires < now);
        }, 1200L, 1200L);
    }

    void publish(Match m, Match.Team winner, Map<UUID, InventorySnapshot> snaps, List<UUID> audience) {
        long ttl = pl.getConfig().getInt("summary-expire-minutes", 5) * 60_000L;
        Set<UUID> winners = winner == null ? Set.of() : new HashSet<>(winner.members());
        String label = m.kit().counterLabel();
        summaries.put(m.id(), new Summary(m.kit().plainName(), new LinkedHashMap<>(snaps), winners, label, System.currentTimeMillis() + ttl));

        StringBuilder sb = new StringBuilder();
        sb.append("<dark_gray><st>                                        </st>\n");
        if (winner != null) {
            sb.append("<gold><b>Winner:</b> <white>").append(Text.esc(winner.name())).append(" <gray>(").append(m.scoreText()).append(")");
        } else {
            sb.append("<gray>The match ended with no winner.");
        }
        sb.append("\n<gray>Inventories: ");
        for (Match.Team t : m.teams()) {
            for (UUID u : t.members()) {
                InventorySnapshot s = snaps.get(u);
                if (s == null) continue;
                String color = winners.contains(u) ? "green" : "red";
                sb.append("<click:run_command:'/duels viewinv ").append(m.id()).append(' ').append(u).append("'>")
                        .append("<hover:show_text:\"<gray>Click to view ").append(Text.esc(s.name())).append("'s inventory\">")
                        .append('<').append(color).append(">[").append(Text.esc(s.name())).append("]</").append(color).append(">")
                        .append("</hover></click> ");
            }
        }
        for (UUID u : winners) {
            InventorySnapshot s = snaps.get(u);
            if (s == null) continue;
            sb.append("\n<green>").append(Text.esc(s.name())).append(" <dark_gray>» <gray>Armor: <white>")
                    .append(s.armorDurability() < 0 ? "-" : Math.round(s.armorDurability()) + "%");
            if (label != null && s.counterCount() >= 0) sb.append(" <dark_gray>| <gray>").append(label).append(" left: <white>").append(s.counterCount());
            sb.append(" <dark_gray>| <gray>HP: <white>").append(String.format(Locale.ROOT, "%.1f", s.health() / 2.0)).append("<red>❤");
        }
        sb.append("\n<dark_gray><st>                                        </st>");
        var msg = Text.mm(sb.toString());
        for (UUID u : audience) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) p.sendMessage(msg);
        }
    }

    public void open(Player viewer, UUID matchId, UUID target) {
        Summary s = summaries.get(matchId);
        InventorySnapshot snap = s == null ? null : s.snaps.get(target);
        if (snap == null) {
            Text.send(viewer, "<red>That inventory is no longer available.");
            return;
        }
        Menu menu = new Menu(6, "<dark_gray>" + Text.esc(snap.name()) + "'s inventory");
        ItemStack[] c = snap.contents();
        // Rows 0-2: main storage (9-35), row 3: hotbar (0-8) - same as the player sees it.
        for (int i = 9; i < 36; i++) if (c[i] != null) menu.set(i - 9, c[i].clone(), null);
        for (int i = 0; i < 9; i++) if (c[i] != null) menu.set(27 + i, c[i].clone(), null);
        // Row 4: helmet, chest, legs, boots, offhand
        int[] armor = {39, 38, 37, 36, 40};
        for (int k = 0; k < armor.length; k++) if (armor[k] < c.length && c[armor[k]] != null) menu.set(36 + k, c[armor[k]].clone(), null);

        menu.set(45, new ItemBuilder(Material.GLISTERING_MELON_SLICE)
                .name("<red>Health: <white>" + String.format(Locale.ROOT, "%.1f / %.1f", snap.health() / 2, snap.maxHealth() / 2) + " ❤").build(), null);
        menu.set(46, new ItemBuilder(Material.COOKED_BEEF)
                .name("<gold>Hunger: <white>" + snap.food() + "/20").lore("<gray>Saturation: " + String.format(Locale.ROOT, "%.1f", snap.saturation())).build(), null);
        List<String> fx = new ArrayList<>();
        for (PotionEffect e : snap.effects()) {
            fx.add("<gray>" + e.getType().getKey().getKey().replace('_', ' ') + " " + (e.getAmplifier() + 1)
                    + " <dark_gray>(" + (e.isInfinite() ? "∞" : Text.time(e.getDuration() / 20)) + ")");
        }
        if (fx.isEmpty()) fx.add("<gray>None");
        menu.set(47, new ItemBuilder(Material.POTION).name("<light_purple>Effects").lore(fx).hideExtras().build(), null);
        menu.set(48, new ItemBuilder(Material.DIAMOND_CHESTPLATE)
                .name("<aqua>Avg armor durability: <white>" + (snap.armorDurability() < 0 ? "-" : Math.round(snap.armorDurability()) + "%")).hideExtras().build(), null);
        if (s.counterLabel != null && snap.counterCount() >= 0) {
            menu.set(49, new ItemBuilder(Material.TOTEM_OF_UNDYING).name("<yellow>" + s.counterLabel + " left: <white>" + snap.counterCount()).build(), null);
        }
        menu.set(53, new ItemBuilder(s.winners.contains(target) ? Material.LIME_DYE : Material.GRAY_DYE)
                .name(s.winners.contains(target) ? "<green>Winner" : "<red>Loser").lore("<gray>Kit: " + Text.esc(s.kit)).build(), null);
        menu.open(viewer);
    }
}
