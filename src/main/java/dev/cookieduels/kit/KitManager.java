package dev.cookieduels.kit;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.util.Ser;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.*;

public final class KitManager {
    private final CookieDuelsPlugin pl;
    private final Map<String, Kit> kits = new LinkedHashMap<>();

    public KitManager(CookieDuelsPlugin pl) { this.pl = pl; }

    public void load() {
        List<Kit> loaded = pl.db().query(c -> {
            List<Kit> out = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT name, display, icon, contents, effects, rules, counter, enabled, sort FROM kits");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Kit k = new Kit(rs.getString(1));
                    k.setDisplay(rs.getString(2));
                    var icon = Ser.item(rs.getBytes(3));
                    if (icon != null) k.setIcon(icon);
                    k.setContents(Ser.items(rs.getBytes(4)));
                    k.setEffects(Ser.effects(rs.getString(5)));
                    k.parseRules(rs.getString(6));
                    k.setCounter(Ser.item(rs.getBytes(7)));
                    k.setEnabled(rs.getInt(8) != 0);
                    k.setSort(rs.getInt(9));
                    out.add(k);
                }
            }
            return out;
        }).join();
        kits.clear();
        if (loaded == null || loaded.isEmpty()) {
            pl.getLogger().info("No kits found - creating the default MCTiers kits.");
            for (Kit k : DefaultKits.create()) {
                kits.put(key(k.name()), k);
                save(k);
            }
        } else {
            loaded.sort(Comparator.comparingInt(Kit::sort));
            for (Kit k : loaded) kits.put(key(k.name()), k);
        }
    }

    private static String key(String name) { return name.toLowerCase(Locale.ROOT); }

    public Kit get(String name) { return name == null ? null : kits.get(key(name)); }

    public List<Kit> all() {
        List<Kit> list = new ArrayList<>(kits.values());
        list.sort(Comparator.comparingInt(Kit::sort));
        return list;
    }

    public List<Kit> enabled() { return all().stream().filter(Kit::enabled).toList(); }

    public Kit create(String name) {
        Kit k = new Kit(name);
        k.setSort(kits.values().stream().mapToInt(Kit::sort).max().orElse(0) + 1);
        kits.put(key(name), k);
        save(k);
        return k;
    }

    public void delete(Kit k) {
        kits.remove(key(k.name()));
        String name = k.name();
        pl.db().update(c -> {
            for (String table : new String[]{"kits", "layouts", "stats"}) {
                String col = table.equals("kits") ? "name" : "kit";
                try (PreparedStatement ps = c.prepareStatement("DELETE FROM " + table + " WHERE " + col + " = ?")) {
                    ps.setString(1, name);
                    ps.executeUpdate();
                }
            }
        });
        pl.layouts().forgetKit(name);
    }

    public void rename(Kit k, String newName) {
        String old = k.name();
        kits.remove(key(old));
        k.setName(newName);
        kits.put(key(newName), k);
        pl.db().update(c -> {
            for (String table : new String[]{"kits", "layouts", "stats"}) {
                String col = table.equals("kits") ? "name" : "kit";
                try (PreparedStatement ps = c.prepareStatement("UPDATE " + table + " SET " + col + " = ? WHERE " + col + " = ?")) {
                    ps.setString(1, newName);
                    ps.setString(2, old);
                    ps.executeUpdate();
                }
            }
        });
        pl.layouts().renameKit(old, newName);
        pl.arenas().renameKit(old, newName);
    }

    public void save(Kit k) {
        String name = k.name(), display = k.display(), effects = Ser.effects(k.effects()), rules = k.rulesString();
        byte[] icon = Ser.item(k.icon()), contents = Ser.items(k.contents()), counter = Ser.item(k.counter());
        int enabled = k.enabled() ? 1 : 0, sort = k.sort();
        pl.db().update(c -> {
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT OR REPLACE INTO kits(name, display, icon, contents, effects, rules, counter, enabled, sort) VALUES(?,?,?,?,?,?,?,?,?)")) {
                ps.setString(1, name);
                ps.setString(2, display);
                ps.setBytes(3, icon);
                ps.setBytes(4, contents);
                ps.setString(5, effects);
                ps.setString(6, rules);
                ps.setBytes(7, counter);
                ps.setInt(8, enabled);
                ps.setInt(9, sort);
                ps.executeUpdate();
            }
        });
    }
}
