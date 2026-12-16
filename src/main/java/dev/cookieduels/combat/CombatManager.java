package dev.cookieduels.combat;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.match.Match;
import dev.cookieduels.util.Text;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Hit feel: swing-based CPS, hit combos, hit sounds and floating damage numbers. Scoreboard reads cps()/combo(). */
public final class CombatManager implements Listener {
    private final CookieDuelsPlugin pl;
    private final boolean hitSounds;
    private final boolean indicators;
    private final boolean comboMsgs;

    private final Map<UUID, Deque<Long>> clicks = new HashMap<>();
    private final Map<UUID, Integer> combo = new HashMap<>();

    public CombatManager(CookieDuelsPlugin pl) {
        this.pl = pl;
        this.hitSounds = pl.getConfig().getBoolean("combat.hit-sounds", true);
        this.indicators = pl.getConfig().getBoolean("combat.damage-indicators", true);
        this.comboMsgs = pl.getConfig().getBoolean("combat.combo-messages", true);
    }

    @EventHandler
    public void onSwing(PlayerAnimationEvent e) {
        if (e.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        Deque<Long> d = clicks.computeIfAbsent(e.getPlayer().getUniqueId(), k -> new ArrayDeque<>());
        long now = System.currentTimeMillis();
        d.addLast(now);
        while (!d.isEmpty() && now - d.peekFirst() > 1000) d.pollFirst();
        if (d.size() > 30) d.pollFirst();
    }

    public int cps(Player p) {
        Deque<Long> d = clicks.get(p.getUniqueId());
        if (d == null) return 0;
        long now = System.currentTimeMillis();
        int n = 0;
        for (Long t : d) if (now - t <= 1000) n++;
        return n;
    }

    public int combo(UUID u) { return combo.getOrDefault(u, 0); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;
        Player attacker = null;
        if (e.getDamager() instanceof Player p) attacker = p;
        else if (e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player p) attacker = p;
        if (attacker == null || attacker == victim) return;

        Match m = pl.matches().get(attacker);
        if (m == null || m != pl.matches().get(victim) || m.state() != Match.State.FIGHTING) return;
        if (m.sameTeam(attacker.getUniqueId(), victim.getUniqueId())) return;

        combo.put(victim.getUniqueId(), 0);
        int c = combo.merge(attacker.getUniqueId(), 1, Integer::sum);

        if (hitSounds) {
            float pitch = (float) Math.min(2.0, 0.9 + c * 0.08);
            attacker.playSound(attacker.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 1f, pitch);
            victim.playSound(victim.getLocation(), Sound.ENTITY_PLAYER_HURT, 0.9f, 1f);
        }
        if (indicators) spawnIndicator(victim, e.getFinalDamage());
        if (comboMsgs && c >= 5 && c % 5 == 0) {
            attacker.showTitle(Title.title(Text.mm(""), Text.mm("<gold><b>" + c + " hit combo!"),
                    Title.Times.times(Duration.ZERO, Duration.ofMillis(700), Duration.ofMillis(200))));
            attacker.playSound(attacker.getLocation(), Sound.BLOCK_NOTE_BLOCK_BELL, 0.8f, 1.6f);
        }
    }

    private void spawnIndicator(Player victim, double damage) {
        if (damage <= 0) return;
        Location base = victim.getLocation().add(
                ThreadLocalRandom.current().nextDouble(-0.4, 0.4),
                victim.getHeight() + 0.4,
                ThreadLocalRandom.current().nextDouble(-0.4, 0.4));
        TextDisplay td = victim.getWorld().spawn(base, TextDisplay.class, d -> {
            d.text(Text.mm("<red><b>-" + String.format(java.util.Locale.ROOT, "%.1f", damage)));
            d.setBillboard(Display.Billboard.CENTER);
            d.setSeeThrough(true);
            d.setShadowed(false);
            d.setDefaultBackground(false);
            d.setBackgroundColor(org.bukkit.Color.fromARGB(0, 0, 0, 0));
            d.setViewRange(0.25f);
            d.setBrightness(new Display.Brightness(15, 15));
        });
        final int[] ticks = {0};
        org.bukkit.Bukkit.getScheduler().runTaskTimer(pl, task -> {
            ticks[0]++;
            if (!td.isValid()) { task.cancel(); return; }
            td.teleport(td.getLocation().add(0, 0.04, 0));
            if (ticks[0] >= 16) { td.remove(); task.cancel(); }
        }, 1L, 1L);
    }

    public void handleQuit(Player p) {
        clicks.remove(p.getUniqueId());
        combo.remove(p.getUniqueId());
    }

    public void clear() {
        clicks.clear();
        combo.clear();
    }
}
