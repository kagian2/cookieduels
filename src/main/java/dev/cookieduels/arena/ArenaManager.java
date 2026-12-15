package dev.cookieduels.arena;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.util.ItemBuilder;
import dev.cookieduels.util.Ser;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** Arenas are built/pasted by the server owner; this only registers regions + spawns (stored in arenas.yml). */
public final class ArenaManager {
    private final CookieDuelsPlugin pl;
    private final File file;
    private final Map<String, Arena> arenas = new LinkedHashMap<>();
    private final Map<UUID, Location[]> selections = new HashMap<>();
    private final NamespacedKey wandKey;
    private final Random random = new Random();

    public ArenaManager(CookieDuelsPlugin pl) {
        this.pl = pl;
        this.file = new File(pl.getDataFolder(), "arenas.yml");
        this.wandKey = new NamespacedKey(pl, "arena_wand");
    }

    private static String key(String n) { return n.toLowerCase(Locale.ROOT); }

    public void load() {
        arenas.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection sec = y.getConfigurationSection("arenas");
        if (sec == null) return;
        for (String name : sec.getKeys(false)) {
            ConfigurationSection a = sec.getConfigurationSection(name);
            if (a == null) continue;
            Arena arena = new Arena(name);
            BoundingBox box = null;
            String min = a.getString("min"), max = a.getString("max");
            if (min != null && max != null) {
                double[] mn = parse(min), mx = parse(max);
                box = new BoundingBox(mn[0], mn[1], mn[2], mx[0], mx[1], mx[2]);
            }
            arena.load(a.getString("world"), box, Ser.loc(a.getString("spawn1")), Ser.loc(a.getString("spawn2")),
                    a.getStringList("kits"), a.getBoolean("enabled", true));
            arenas.put(key(name), arena);
        }
    }

    private static double[] parse(String s) {
        String[] f = s.split(",");
        return new double[]{Double.parseDouble(f[0]), Double.parseDouble(f[1]), Double.parseDouble(f[2])};
    }

    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Arena a : arenas.values()) {
            String p = "arenas." + a.name() + ".";
            y.set(p + "world", a.worldName());
            BoundingBox b = a.region();
            if (b != null) {
                y.set(p + "min", (int) b.getMinX() + "," + (int) b.getMinY() + "," + (int) b.getMinZ());
                y.set(p + "max", (int) b.getMaxX() + "," + (int) b.getMaxY() + "," + (int) b.getMaxZ());
            }
            y.set(p + "spawn1", Ser.loc(a.rawSpawn(1)));
            y.set(p + "spawn2", Ser.loc(a.rawSpawn(2)));
            y.set(p + "kits", new ArrayList<>(a.kits()));
            y.set(p + "enabled", a.enabled());
        }
        try {
            y.save(file);
        } catch (IOException e) {
            pl.getLogger().severe("Could not save arenas.yml: " + e.getMessage());
        }
    }

    public Arena get(String name) { return name == null ? null : arenas.get(key(name)); }

    public Collection<Arena> all() { return arenas.values(); }

    public Arena create(String name) {
        Arena a = new Arena(name);
        arenas.put(key(name), a);
        return a;
    }

    public void delete(Arena a) {
        arenas.remove(key(a.name()));
        save();
    }

    /** Arenas that can host this kit (ready + enabled + whitelisted), busy or not. */
    public List<Arena> usable(Kit kit) {
        List<Arena> out = new ArrayList<>();
        for (Arena a : arenas.values()) if (a.ready() && a.enabled() && a.allows(kit.name())) out.add(a);
        return out;
    }

    public Arena randomFree(Kit kit) {
        List<Arena> free = usable(kit).stream().filter(a -> !a.busy()).toList();
        return free.isEmpty() ? null : free.get(random.nextInt(free.size()));
    }

    /** The in-use arena containing this block, if any. */
    public Arena activeAt(Block b) {
        for (Arena a : arenas.values()) if (a.busy() && a.contains(b)) return a;
        return null;
    }

    public void renameKit(String old, String now) {
        boolean dirty = false;
        for (Arena a : arenas.values()) {
            if (a.kits().remove(key(old))) {
                a.kits().add(key(now));
                dirty = true;
            }
        }
        if (dirty) save();
    }

    // ---- selection wand ----

    public ItemStack wand() {
        ItemStack it = new ItemBuilder(Material.BLAZE_ROD).name("<gold>Arena Wand")
                .lore("<gray>Left-click: position 1", "<gray>Right-click: position 2").glow(true).build();
        var meta = it.getItemMeta();
        meta.getPersistentDataContainer().set(wandKey, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(meta);
        return it;
    }

    public boolean isWand(ItemStack it) {
        return it != null && it.hasItemMeta() && it.getItemMeta().getPersistentDataContainer().has(wandKey, PersistentDataType.BYTE);
    }

    public void select(Player p, int which, Location l) {
        selections.computeIfAbsent(p.getUniqueId(), k -> new Location[2])[which - 1] = l.clone();
    }

    /** Selection as a block-aligned box, or null if incomplete / different worlds. */
    public BoundingBox selection(Player p) {
        Location[] s = selections.get(p.getUniqueId());
        if (s == null || s[0] == null || s[1] == null || s[0].getWorld() != s[1].getWorld()) return null;
        return BoundingBox.of(s[0].getBlock(), s[1].getBlock());
    }

    public Location selectionCorner(Player p) {
        Location[] s = selections.get(p.getUniqueId());
        return s == null ? null : s[0];
    }
}
