package dev.cookieduels.match;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.kit.Rule;
import dev.cookieduels.util.Text;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;

import java.util.List;
import java.util.Locale;

public final class MatchListener implements Listener {
    private final CookieDuelsPlugin pl;

    public MatchListener(CookieDuelsPlugin pl) { this.pl = pl; }

    private Match match(Player p) { return pl.matches().get(p); }

    /** Deaths never really happen in a match: the player becomes a spectator until the next round. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getPlayer();
        Match m = match(p);
        if (m == null) return;
        e.setCancelled(true);
        var attr = p.getAttribute(Attribute.MAX_HEALTH);
        e.setReviveHealth(attr == null ? 20 : attr.getValue());
        e.getDrops().clear();
        e.setDroppedExp(0);
        m.onDeath(p, p.getKiller());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Match m = match(p);
        if (m == null) return;
        if (m.state() != Match.State.FIGHTING || !m.isAlive(p.getUniqueId())) { e.setCancelled(true); return; }
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && !m.kit().rule(Rule.FALL_DAMAGE)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPvp(EntityDamageByEntityEvent e) {
        Player attacker = null;
        if (e.getDamager() instanceof Player p) attacker = p;
        else if (e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player p) attacker = p;
        if (attacker == null) return;
        Match am = match(attacker);
        if (e.getEntity() instanceof Player victim) {
            Match vm = match(victim);
            if (am == null && vm == null) return;
            if (am != vm) { e.setCancelled(true); return; } // no hitting into / out of matches
            if (attacker != victim && am.sameTeam(attacker.getUniqueId(), victim.getUniqueId())) e.setCancelled(true);
        } else if (am != null && am.state() != Match.State.FIGHTING) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Match m = match(e.getPlayer());
        if (m == null || !m.frozen() || !e.hasChangedPosition()) return;
        var to = e.getFrom().clone();
        to.setYaw(e.getTo().getYaw());
        to.setPitch(e.getTo().getPitch());
        e.setTo(to);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        Match m = match(e.getPlayer());
        if (m != null && m.state() != Match.State.FIGHTING) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent e) {
        if (e.getEntity().getShooter() instanceof Player p) {
            Match m = match(p);
            if (m != null && m.state() != Match.State.FIGHTING) e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        Match m = match(e.getPlayer());
        if (m != null && (!m.kit().rule(Rule.ITEM_DROPS) || m.state() != Match.State.FIGHTING)) e.setCancelled(true);
        if (pl.edits().inSession(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && pl.edits().inSession(p)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Match m = match(p);
        if (m == null) return;
        boolean draining = e.getFoodLevel() < p.getFoodLevel();
        if (draining && (!m.kit().rule(Rule.HUNGER) || m.state() != Match.State.FIGHTING)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRegen(EntityRegainHealthEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Match m = match(p);
        if (m == null || m.kit().rule(Rule.NATURAL_REGEN)) return;
        var r = e.getRegainReason();
        if (r == EntityRegainHealthEvent.RegainReason.SATIATED || r == EntityRegainHealthEvent.RegainReason.REGEN) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (match(p) == null || p.hasPermission("duels.admin")) return;
        String root = e.getMessage().substring(1).split(" ")[0].toLowerCase(Locale.ROOT);
        int colon = root.indexOf(':');
        if (colon >= 0) root = root.substring(colon + 1);
        List<String> allowed = pl.getConfig().getStringList("command-whitelist");
        if (!allowed.contains(root)) {
            e.setCancelled(true);
            Text.send(p, "<red>You can't use that command in a match. <gray>Use /forfeit to leave.");
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        pl.matches().handleQuit(p);
        pl.edits().handleQuit(p);
        pl.spectate().handleQuit(p);
        pl.requests().handleQuit(p);
        pl.parties().handleQuit(p);
        pl.queue().handleQuit(p);
        pl.tournaments().handleQuit(p);
        pl.combat().handleQuit(p);
        pl.scoreboard().handleQuit(p);
        pl.layouts().unload(p.getUniqueId());
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        pl.layouts().load(p.getUniqueId());
        pl.restore().restorePending(p);
    }
}
