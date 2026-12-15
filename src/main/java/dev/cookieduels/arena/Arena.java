package dev.cookieduels.arena;

import dev.cookieduels.match.Match;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.*;
import org.bukkit.util.BoundingBox;

import java.util.*;

public final class Arena {
    private final String name;
    private String world;
    private BoundingBox region; // block coords, inclusive min / exclusive max
    private Location spawn1, spawn2;
    private final Set<String> kits = new LinkedHashSet<>(); // lowercase; empty = all kits
    private boolean enabled = true;

    private transient Match match;
    /** Original states of every block changed while in use, keyed by packed position. */
    private final Map<Long, BlockState> changed = new HashMap<>();

    public Arena(String name) { this.name = name; }

    public String name() { return name; }
    public String worldName() { return world; }
    public World world() { return world == null ? null : Bukkit.getWorld(world); }
    public BoundingBox region() { return region == null ? null : region.clone(); }

    public void setRegion(World w, BoundingBox box) {
        this.world = w.getName();
        this.region = box.clone();
    }

    public Location spawn(int index) {
        Location l = index % 2 == 0 ? spawn1 : spawn2;
        return l == null ? null : l.clone();
    }

    public void setSpawn(int which, Location l) {
        if (which == 1) spawn1 = l.clone(); else spawn2 = l.clone();
    }

    public Set<String> kits() { return kits; }
    public boolean allows(String kit) { return kits.isEmpty() || kits.contains(kit.toLowerCase(Locale.ROOT)); }
    public boolean enabled() { return enabled; }
    public void setEnabled(boolean e) { enabled = e; }
    public Match match() { return match; }
    public void setMatch(Match m) { match = m; }
    public boolean busy() { return match != null; }

    public boolean ready() {
        return world() != null && region != null && spawn1 != null && spawn2 != null && spawn1.getWorld() != null && spawn2.getWorld() != null;
    }

    public String missing() {
        List<String> m = new ArrayList<>();
        if (region == null) m.add("region");
        else if (world() == null) m.add("world '" + world + "' not loaded");
        if (spawn1 == null) m.add("spawn 1");
        if (spawn2 == null) m.add("spawn 2");
        return String.join(", ", m);
    }

    public boolean contains(Location l) {
        return region != null && l.getWorld() != null && l.getWorld().getName().equals(world)
                && region.contains(l.getX(), l.getY(), l.getZ());
    }

    public boolean contains(Block b) {
        return region != null && b.getWorld().getName().equals(world)
                && region.contains(b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5);
    }

    private static long pack(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | ((y + 2048) & 0xFFF);
    }

    /** Remember a block's original state (first change only). */
    public void record(Block b) {
        if (!contains(b)) return;
        changed.computeIfAbsent(pack(b.getX(), b.getY(), b.getZ()), k -> b.getState());
    }

    public void record(BlockState s) {
        if (!contains(s.getBlock())) return;
        changed.putIfAbsent(pack(s.getX(), s.getY(), s.getZ()), s);
    }

    /** True if this block was air/replaceable before the match (i.e. a player placed it). */
    public boolean wasPlaced(Block b) {
        BlockState s = changed.get(pack(b.getX(), b.getY(), b.getZ()));
        return s != null && (s.getType().isAir() || !s.getType().isSolid());
    }

    /** Puts every changed block back and removes match leftovers (items, arrows, crystals, carts...). */
    public void rollback() {
        World w = world();
        if (w == null) { changed.clear(); return; }
        for (BlockState s : changed.values()) s.update(true, false);
        changed.clear();
        for (Entity e : w.getNearbyEntities(region.clone().expand(2))) {
            if (e instanceof Item || e instanceof Projectile || e instanceof EnderCrystal || e instanceof Minecart
                    || e instanceof ExperienceOrb || e instanceof FallingBlock || e instanceof TNTPrimed
                    || e instanceof AreaEffectCloud) {
                e.remove();
            }
        }
    }

    // ---- persistence helpers used by ArenaManager ----
    void load(String world, BoundingBox region, Location s1, Location s2, Collection<String> kits, boolean enabled) {
        this.world = world;
        this.region = region;
        this.spawn1 = s1;
        this.spawn2 = s2;
        this.kits.clear();
        for (String k : kits) this.kits.add(k.toLowerCase(Locale.ROOT));
        this.enabled = enabled;
    }

    Location rawSpawn(int which) { return which == 1 ? spawn1 : spawn2; }
}
