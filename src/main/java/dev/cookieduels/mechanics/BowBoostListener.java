package dev.cookieduels.mechanics;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.kit.Rule;
import dev.cookieduels.match.Match;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * Vanilla bow boosting, made reliable. Vanilla lets an arrow hit its own shooter once it has left their hitbox,
 * but the hit is easy to miss server-side. We trace each tracked arrow's next movement step against the shooter's
 * (vanilla-inflated) hitbox one tick ahead and apply the hit ourselves: vanilla damage, vanilla knockback
 * (via a real arrow damage source), Punch and Flame.
 */
public final class BowBoostListener implements Listener {
    private static final class Tracked {
        final AbstractArrow arrow;
        final UUID shooter;
        final int punch;
        boolean leftOwner;
        int age;

        Tracked(AbstractArrow arrow, UUID shooter, int punch) {
            this.arrow = arrow;
            this.shooter = shooter;
            this.punch = punch;
        }
    }

    private final CookieDuelsPlugin pl;
    private final List<Tracked> tracked = new ArrayList<>();
    private final Random random = new Random();

    public BowBoostListener(CookieDuelsPlugin pl) {
        this.pl = pl;
        Bukkit.getScheduler().runTaskTimer(pl, this::tick, 1L, 1L);
    }

    private boolean enabledFor(Player p) {
        var cfg = pl.getConfig();
        if (!cfg.getBoolean("mechanics.bow-boost.enabled", true)) return false;
        Match m = pl.matches().get(p);
        if (m != null) return m.kit().rule(Rule.BOW_BOOST);
        return cfg.getBoolean("mechanics.bow-boost.outside-matches", true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p) || !(e.getProjectile() instanceof AbstractArrow arrow)) return;
        if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR || !enabledFor(p)) return;
        ItemStack bow = e.getBow();
        int punch = bow == null ? 0 : bow.getEnchantmentLevel(Enchantment.PUNCH);
        if (punch == 0 && pl.getConfig().getBoolean("mechanics.bow-boost.require-punch", false)) return;
        tracked.add(new Tracked(arrow, p.getUniqueId(), punch));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onHit(ProjectileHitEvent e) {
        // Vanilla got there first (or it hit something else) - stop tracking.
        tracked.removeIf(t -> t.arrow == e.getEntity());
    }

    private void tick() {
        if (tracked.isEmpty()) return;
        Iterator<Tracked> it = tracked.iterator();
        while (it.hasNext()) {
            Tracked t = it.next();
            AbstractArrow arrow = t.arrow;
            Player p = Bukkit.getPlayer(t.shooter);
            if (p == null || !arrow.isValid() || arrow.isInBlock() || ++t.age > 100 || p.getWorld() != arrow.getWorld() || p.isDead()) {
                it.remove();
                continue;
            }
            BoundingBox box = p.getBoundingBox().expand(0.3);
            if (!t.leftOwner) {
                // Same rule as vanilla: the arrow can't hit its owner until it has left them once.
                if (!box.overlaps(arrow.getBoundingBox())) t.leftOwner = true;
                continue;
            }
            Vector start = arrow.getLocation().toVector();
            Vector vel = arrow.getVelocity();
            double len = vel.length();
            if (len < 1.0E-4) continue;
            Vector dir = vel.clone().multiply(1.0 / len);
            boolean inside = box.contains(start);
            RayTraceResult r = inside ? null : box.rayTrace(start, dir, len);
            if (!inside && r == null) continue;
            double dist = inside ? 0 : r.getHitPosition().distance(start);
            if (dist > 0 && arrow.getWorld().rayTraceBlocks(arrow.getLocation(), dir, dist, FluidCollisionMode.NEVER, true) != null) continue;
            it.remove();
            hit(p, arrow, t.punch, vel);
        }
    }

    private void hit(Player p, AbstractArrow arrow, int punch, Vector vel) {
        if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) return;
        // Vanilla arrow damage: ceil(speed * base), crits add a random bonus.
        int dmg = (int) Math.ceil(Math.min(vel.length() * arrow.getDamage(), Integer.MAX_VALUE));
        if (arrow.isCritical()) dmg += random.nextInt(dmg / 2 + 2);
        double mult = pl.getConfig().getDouble("mechanics.bow-boost.self-damage-multiplier", 1.0);
        DamageSource src = DamageSource.builder(DamageType.ARROW).withCausingEntity(p).withDirectEntity(arrow).build();
        p.damage(dmg * mult, src);

        if (punch > 0) {
            var kbRes = p.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
            double resist = Math.max(0, 1 - (kbRes == null ? 0 : kbRes.getValue()));
            Vector horiz = vel.clone().setY(0);
            if (horiz.lengthSquared() > 1.0E-7) {
                horiz.normalize().multiply(punch * 0.6 * resist);
                p.setVelocity(p.getVelocity().add(new Vector(horiz.getX(), 0.1, horiz.getZ())));
            }
        }
        if (arrow.getFireTicks() > 0) p.setFireTicks(Math.max(p.getFireTicks(), 100));
        arrow.remove();
    }
}
