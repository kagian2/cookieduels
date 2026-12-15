package dev.cookieduels.mechanics;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.kit.Rule;
import dev.cookieduels.match.Match;
import io.papermc.paper.event.player.PlayerShieldDisableEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Shield stun: after an attacker disables someone's shield, an uncharged hit from that attacker landing within
 * {@code window-ticks} (default 2) deals its damage and pops the defender {@code launch-height} (default 0.8) blocks up.
 */
public final class ShieldStunListener implements Listener {
    private record Break(UUID attacker, int tick) {}
    private record Swing(float charge, int tick) {}

    private final CookieDuelsPlugin pl;
    private final Map<UUID, Break> breaks = new HashMap<>();   // defender -> shield break
    private final Map<UUID, Swing> swings = new HashMap<>();   // attacker -> charge of their latest swing
    private double cachedHeight = -1, cachedVelocity;

    public ShieldStunListener(CookieDuelsPlugin pl) { this.pl = pl; }

    private boolean enabledFor(Player p) {
        var cfg = pl.getConfig();
        if (!cfg.getBoolean("mechanics.shield-stun.enabled", true)) return false;
        Match m = pl.matches().get(p);
        if (m != null) return m.kit().rule(Rule.SHIELD_STUN);
        return cfg.getBoolean("mechanics.shield-stun.outside-matches", true);
    }

    /** Attack charge must be read before the attack, because vanilla resets it during the swing. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPreAttack(PrePlayerAttackEntityEvent e) {
        swings.put(e.getPlayer().getUniqueId(), new Swing(e.getPlayer().getAttackCooldown(), Bukkit.getCurrentTick()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShieldDisable(PlayerShieldDisableEvent e) {
        if (e.getDamager() instanceof Player attacker) {
            breaks.put(e.getPlayer().getUniqueId(), new Break(attacker.getUniqueId(), Bukkit.getCurrentTick()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim) || !(e.getDamager() instanceof Player attacker)) return;
        Break b = breaks.get(victim.getUniqueId());
        if (b == null || !b.attacker().equals(attacker.getUniqueId())) return;
        int now = Bukkit.getCurrentTick();
        int window = pl.getConfig().getInt("mechanics.shield-stun.window-ticks", 2);
        int since = now - b.tick();
        if (since < 1) return; // the shield-breaking hit itself
        breaks.remove(victim.getUniqueId());
        if (since > window || !enabledFor(attacker)) return;
        Swing s = swings.get(attacker.getUniqueId());
        double maxCharge = pl.getConfig().getDouble("mechanics.shield-stun.max-charge", 0.848);
        if (s == null || s.tick() != now || s.charge() >= maxCharge) return;

        double vy = launchVelocity(pl.getConfig().getDouble("mechanics.shield-stun.launch-height", 0.8));
        // Apply after vanilla knockback has been set, keeping its horizontal part.
        Bukkit.getScheduler().runTask(pl, () -> {
            if (!victim.isOnline() || victim.isDead()) return;
            Vector v = victim.getVelocity();
            victim.setVelocity(new Vector(v.getX(), vy, v.getZ()));
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        breaks.remove(e.getPlayer().getUniqueId());
        swings.remove(e.getPlayer().getUniqueId());
    }

    /** Upward velocity that peaks at {@code height} blocks under player gravity (0.08/tick, 0.98 drag). */
    private double launchVelocity(double height) {
        if (height == cachedHeight) return cachedVelocity;
        double lo = 0, hi = 3;
        for (int i = 0; i < 60; i++) {
            double mid = (lo + hi) / 2;
            if (peak(mid) < height) lo = mid; else hi = mid;
        }
        cachedHeight = height;
        cachedVelocity = hi;
        return hi;
    }

    private static double peak(double v) {
        double y = 0, max = 0;
        for (int i = 0; i < 200 && v > 0; i++) {
            y += v;
            max = Math.max(max, y);
            v = (v - 0.08) * 0.98;
        }
        return max;
    }
}
