package dev.cookieduels.kit;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.util.Ser;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Per-player kit layouts: same items as the kit, but arranged however the player likes. */
public final class LayoutManager {
    private final CookieDuelsPlugin pl;
    private final Map<UUID, Map<String, ItemStack[]>> cache = new ConcurrentHashMap<>();

    public LayoutManager(CookieDuelsPlugin pl) { this.pl = pl; }

    private static String key(String kit) { return kit.toLowerCase(Locale.ROOT); }

    public void load(UUID id) {
        pl.db().query(c -> {
            Map<String, ItemStack[]> map = new ConcurrentHashMap<>();
            try (PreparedStatement ps = c.prepareStatement("SELECT kit, contents FROM layouts WHERE uuid = ?")) {
                ps.setString(1, id.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) map.put(key(rs.getString(1)), Ser.items(rs.getBytes(2)));
                }
            }
            return map;
        }).thenAccept(map -> { if (map != null) cache.put(id, map); });
    }

    public void unload(UUID id) { cache.remove(id); }

    /** Slots a layout is allowed to rearrange: storage + offhand. Armor always comes from the kit. */
    private static boolean layoutSlot(int i) { return i < 36 || i == Kit.OFFHAND; }

    /** Contents to give this player for the kit: their layout if it still matches the kit, else the kit default. */
    public ItemStack[] contentsFor(UUID id, Kit kit) {
        ItemStack[] base = kit.contents();
        Map<String, ItemStack[]> map = cache.get(id);
        ItemStack[] layout = map == null ? null : map.get(key(kit.name()));
        if (layout == null || !matches(base, layout)) return base;
        for (int i = 0; i < Kit.SIZE; i++) {
            if (layoutSlot(i)) base[i] = i < layout.length && !Ser.empty(layout[i]) ? layout[i].clone() : null;
        }
        return base;
    }

    public boolean hasLayout(UUID id, Kit kit) {
        Map<String, ItemStack[]> map = cache.get(id);
        return map != null && map.containsKey(key(kit.name()));
    }

    /** Gives the kit (in the player's layout) and its effects. */
    public void give(Player p, Kit kit) {
        p.getInventory().setContents(contentsFor(p.getUniqueId(), kit));
        for (PotionEffect e : kit.effects()) p.addPotionEffect(e);
        p.updateInventory();
    }

    /** True if both contain exactly the same items (ignoring positions) in the layout slots. */
    public static boolean matches(ItemStack[] kit, ItemStack[] layout) {
        return count(kit).equals(count(layout));
    }

    private static Map<ItemKey, Integer> count(ItemStack[] items) {
        Map<ItemKey, Integer> out = new HashMap<>();
        for (int i = 0; i < Math.min(items.length, Kit.SIZE); i++) {
            if (!layoutSlot(i) || Ser.empty(items[i])) continue;
            out.merge(new ItemKey(items[i]), items[i].getAmount(), Integer::sum);
        }
        return out;
    }

    /** Wraps an item so equal-but-different-amount stacks collide in a map. */
    private static final class ItemKey {
        private final ItemStack one;

        ItemKey(ItemStack it) {
            one = it.clone();
            one.setAmount(1);
        }

        @Override
        public boolean equals(Object o) { return o instanceof ItemKey k && one.isSimilar(k.one); }

        @Override
        public int hashCode() { return one.getType().hashCode(); }
    }

    public void save(UUID id, Kit kit, ItemStack[] contents) {
        ItemStack[] copy = Ser.cloneAll(contents);
        cache.computeIfAbsent(id, k -> new ConcurrentHashMap<>()).put(key(kit.name()), copy);
        byte[] data = Ser.items(copy);
        String kitName = kit.name();
        pl.db().update(c -> {
            try (PreparedStatement ps = c.prepareStatement("INSERT OR REPLACE INTO layouts(uuid, kit, contents) VALUES(?,?,?)")) {
                ps.setString(1, id.toString());
                ps.setString(2, kitName);
                ps.setBytes(3, data);
                ps.executeUpdate();
            }
        });
    }

    public void reset(UUID id, Kit kit) {
        Map<String, ItemStack[]> map = cache.get(id);
        if (map != null) map.remove(key(kit.name()));
        String kitName = kit.name();
        pl.db().update(c -> {
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM layouts WHERE uuid = ? AND kit = ?")) {
                ps.setString(1, id.toString());
                ps.setString(2, kitName);
                ps.executeUpdate();
            }
        });
    }

    public void forgetKit(String kit) {
        for (Map<String, ItemStack[]> m : cache.values()) m.remove(key(kit));
    }

    public void renameKit(String old, String now) {
        for (Map<String, ItemStack[]> m : cache.values()) {
            ItemStack[] v = m.remove(key(old));
            if (v != null) m.put(key(now), v);
        }
    }
}
