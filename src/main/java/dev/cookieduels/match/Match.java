package dev.cookieduels.match;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.arena.Arena;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.storage.PlayerState;
import dev.cookieduels.util.Text;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

public final class Match {
    public enum State { COUNTDOWN, FIGHTING, ROUND_END, ENDED }

    public static final class Team {
        final List<UUID> members;
        final String name;
        int score;

        Team(String name, List<UUID> members) {
            this.name = name;
            this.members = members;
        }

        public String name() { return name; }
        public int score() { return score; }
        public List<UUID> members() { return members; }
    }

    private static final Material[] COOLDOWN_ITEMS = {Material.ENDER_PEARL, Material.CHORUS_FRUIT, Material.SHIELD,
            Material.WIND_CHARGE, Material.GOLDEN_APPLE, Material.ENCHANTED_GOLDEN_APPLE, Material.MACE};

    private final CookieDuelsPlugin pl;
    private final UUID id = UUID.randomUUID();
    private final Kit kit;
    private final Arena arena;
    private final List<Team> teams;
    private final int firstTo;
    private final int timeLimit;

    private State state = State.COUNTDOWN;
    private int round;
    private int secondsLeft;
    private final Set<UUID> alive = new HashSet<>();
    private final Set<UUID> quit = new HashSet<>();
    private final Map<UUID, Integer> kills = new HashMap<>();
    private final Map<UUID, Integer> deaths = new HashMap<>();
    private final Map<UUID, PlayerState> saved = new HashMap<>();
    private final Map<UUID, InventorySnapshot> snapshots = new LinkedHashMap<>();
    private final Set<UUID> spectators = new HashSet<>();
    private final List<BukkitTask> tasks = new ArrayList<>();

    private boolean ranked;
    private java.util.function.BiConsumer<Match, Team> onEnd;

    Match(CookieDuelsPlugin pl, Kit kit, Arena arena, List<List<Player>> teamPlayers, int firstTo, int timeLimit) {
        this.pl = pl;
        this.kit = kit;
        this.arena = arena;
        this.firstTo = Math.max(1, firstTo);
        this.timeLimit = Math.max(0, timeLimit);
        this.teams = new ArrayList<>();
        for (List<Player> tp : teamPlayers) {
            String name = tp.size() == 1 ? tp.get(0).getName() : tp.get(0).getName() + "'s team";
            teams.add(new Team(name, tp.stream().map(Player::getUniqueId).collect(Collectors.toCollection(ArrayList::new))));
        }
    }

    // ---------- accessors ----------

    public UUID id() { return id; }
    public Kit kit() { return kit; }
    public Arena arena() { return arena; }
    public boolean ranked() { return ranked; }
    public Match ranked(boolean r) { this.ranked = r; return this; }
    public Match onEnd(java.util.function.BiConsumer<Match, Team> cb) { this.onEnd = cb; return this; }
    public int timeLimit() { return timeLimit; }
    public State state() { return state; }
    public int round() { return round; }
    public int firstTo() { return firstTo; }
    public List<Team> teams() { return teams; }
    public Set<UUID> spectators() { return spectators; }
    public boolean frozen() { return state == State.COUNTDOWN; }
    public boolean isAlive(UUID u) { return alive.contains(u); }

    public List<UUID> participants() {
        List<UUID> out = new ArrayList<>();
        for (Team t : teams) out.addAll(t.members);
        return out;
    }

    public Team teamOf(UUID u) {
        for (Team t : teams) if (t.members.contains(u)) return t;
        return null;
    }

    public boolean sameTeam(UUID a, UUID b) {
        Team t = teamOf(a);
        return t != null && t.members.contains(b);
    }

    private List<Player> online() {
        List<Player> out = new ArrayList<>();
        for (UUID u : participants()) {
            if (quit.contains(u)) continue;
            Player p = Bukkit.getPlayer(u);
            if (p != null) out.add(p);
        }
        return out;
    }

    private List<Player> audience() {
        List<Player> out = online();
        for (UUID u : spectators) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) out.add(p);
        }
        return out;
    }

    public void broadcast(String mm) { for (Player p : audience()) Text.send(p, mm); }

    private void title(String title, String sub, int stayTicks) {
        Title t = Title.title(Text.mm(title), Text.mm(sub),
                Title.Times.times(Duration.ZERO, Duration.ofMillis(stayTicks * 50L), Duration.ofMillis(250)));
        for (Player p : audience()) p.showTitle(t);
    }

    private void sound(Sound s, float pitch) { for (Player p : audience()) p.playSound(p.getLocation(), s, 1f, pitch); }

    private String scoreLine() {
        return teams.stream().map(t -> String.valueOf(t.score)).collect(Collectors.joining(" <gray>-</gray> "));
    }

    // ---------- lifecycle ----------

    void start() {
        arena.setMatch(this);
        for (Player p : online()) {
            PlayerState st = PlayerState.capture(p);
            saved.put(p.getUniqueId(), st);
            pl.restore().save(p.getUniqueId(), st);
        }
        String vs = teams.stream().map(t -> "<white>" + Text.esc(t.name) + "</white>").collect(Collectors.joining(" <gray>vs</gray> "));
        broadcast("<yellow>Match starting: " + vs + " <gray>| " + kit.display() + " <gray>| First to <white>" + firstTo
                + "<gray> | Arena <white>" + Text.esc(arena.name()) + (timeLimit > 0 ? "<gray> | <white>" + Text.time(timeLimit) + "</white> per round" : ""));
        startRound();
    }

    private void startRound() {
        if (state == State.ENDED) return;
        round++;
        arena.rollback();
        alive.clear();
        for (int i = 0; i < teams.size(); i++) {
            Location spawn = arena.spawn(i);
            for (UUID u : teams.get(i).members) {
                if (quit.contains(u)) continue;
                Player p = Bukkit.getPlayer(u);
                if (p == null) continue;
                p.teleport(spawn);
                resetPlayer(p);
                pl.layouts().give(p, kit);
                alive.add(u);
            }
        }
        state = State.COUNTDOWN;
        int[] n = {pl.getConfig().getInt("countdown-seconds", 3)};
        tasks.add(new BukkitRunnable() {
            @Override
            public void run() {
                if (state != State.COUNTDOWN) { cancel(); return; }
                if (n[0] <= 0) {
                    cancel();
                    state = State.FIGHTING;
                    title("<green><b>FIGHT!", "<gray>Round " + round, 15);
                    sound(Sound.ENTITY_ENDER_DRAGON_GROWL, 1.6f);
                    startRoundTimers();
                    return;
                }
                title("<yellow><b>" + n[0], "<gray>Round " + round + " <dark_gray>| " + scoreLine(), 22);
                sound(Sound.BLOCK_NOTE_BLOCK_PLING, 1f);
                n[0]--;
            }
        }.runTaskTimer(pl, 0L, 20L));
    }

    /** Fresh state for a round: full health, 20 hunger but <b>zero saturation</b>, no effects/cooldowns. */
    private void resetPlayer(Player p) {
        p.closeInventory();
        p.setItemOnCursor(null);
        p.setGameMode(GameMode.SURVIVAL);
        p.setAllowFlight(false);
        p.setFlying(false);
        for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
        for (Material m : COOLDOWN_ITEMS) p.setCooldown(m, 0);
        p.setFireTicks(0);
        p.setFreezeTicks(0);
        p.setMaximumNoDamageTicks(pl.getConfig().getInt("combat.no-damage-ticks", 0));
        p.setNoDamageTicks(0);
        p.setFallDistance(0);
        p.setVelocity(new Vector());
        p.setArrowsInBody(0);
        var attr = p.getAttribute(Attribute.MAX_HEALTH);
        p.setHealth(attr == null ? 20 : attr.getValue());
        p.setFoodLevel(20);
        p.setSaturation(0f);
        p.setExhaustion(0f);
        p.setLevel(0);
        p.setExp(0f);
        p.setRemainingAir(p.getMaximumAir());
        p.getInventory().clear();
    }

    private void startRoundTimers() {
        secondsLeft = timeLimit;
        tasks.add(Bukkit.getScheduler().runTaskTimer(pl, () -> {
            if (state != State.FIGHTING) return;
            String time = timeLimit > 0 ? " <dark_gray>| <white>" + Text.time(Math.max(0, secondsLeft)) : "";
            var bar = Text.mm("<gold>" + Text.plainMm(kit.display()) + " <dark_gray>| <gray>Round <white>" + round
                    + " <dark_gray>| <white>" + scoreLine() + time);
            for (Player p : audience()) p.sendActionBar(bar);
        }, 0L, 10L));
        if (timeLimit > 0) {
            tasks.add(Bukkit.getScheduler().runTaskTimer(pl, () -> {
                if (state != State.FIGHTING) return;
                secondsLeft--;
                if (secondsLeft == 30 || secondsLeft == 10) broadcast("<yellow>" + secondsLeft + " seconds left in this round.");
                if (secondsLeft <= 0) timeout();
            }, 20L, 20L));
        }
    }

    private void cancelTasks() {
        for (BukkitTask t : tasks) t.cancel();
        tasks.clear();
    }

    /** Time ran out: the team with the higher health percentage takes the round; a tie replays it. */
    private void timeout() {
        Team best = null;
        double bestPct = -1;
        boolean tie = false;
        for (Team t : teams) {
            double hp = 0, max = 0;
            for (UUID u : t.members) {
                Player p = Bukkit.getPlayer(u);
                if (p == null || !alive.contains(u)) continue;
                hp += p.getHealth();
                var attr = p.getAttribute(Attribute.MAX_HEALTH);
                max += attr == null ? 20 : attr.getValue();
            }
            if (max <= 0) continue;
            double pct = hp / max;
            if (pct > bestPct + 1e-9) { best = t; bestPct = pct; tie = false; }
            else if (Math.abs(pct - bestPct) <= 1e-9) tie = true;
        }
        if (best == null || tie) {
            broadcast("<yellow>Time's up - it's a draw on health. Replaying the round.");
            endRound(null);
        } else {
            broadcast("<yellow>Time's up! <white>" + Text.esc(best.name) + "</white> had more health (" + Math.round(bestPct * 100) + "%).");
            endRound(best);
        }
    }

    void onDeath(Player p, Player killer) {
        UUID u = p.getUniqueId();
        if (!alive.remove(u)) return;
        deaths.merge(u, 1, Integer::sum);
        snapshots.put(u, InventorySnapshot.of(p, kit));
        if (killer != null && killer != p && teamOf(killer.getUniqueId()) != null) {
            kills.merge(killer.getUniqueId(), 1, Integer::sum);
            broadcast("<red>" + p.getName() + " <gray>was killed by <green>" + killer.getName());
        } else {
            broadcast("<red>" + p.getName() + " <gray>died.");
        }
        p.setGameMode(GameMode.SPECTATOR);
        p.setFireTicks(0);
        if (state == State.FIGHTING) checkRoundEnd();
    }

    private void checkRoundEnd() {
        List<Team> remaining = teams.stream().filter(t -> t.members.stream().anyMatch(alive::contains)).toList();
        if (remaining.size() <= 1) endRound(remaining.isEmpty() ? null : remaining.get(0));
    }

    /** winner == null means nobody scores and the round is replayed. */
    private void endRound(Team winner) {
        if (state == State.ROUND_END || state == State.ENDED) return;
        state = State.ROUND_END;
        cancelTasks();
        for (Player p : online()) if (alive.contains(p.getUniqueId())) snapshots.put(p.getUniqueId(), InventorySnapshot.of(p, kit));
        long delay = pl.getConfig().getInt("round-end-delay-seconds", 3) * 20L;
        if (winner == null) {
            round--;
            tasks.add(Bukkit.getScheduler().runTaskLater(pl, this::startRound, delay));
            return;
        }
        winner.score++;
        sound(Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.2f);
        if (winner.score >= firstTo) {
            title("<gold><b>" + Text.esc(winner.name) + " wins!", "<white>" + scoreLine(), 50);
            tasks.add(Bukkit.getScheduler().runTaskLater(pl, () -> end(winner, false), delay));
        } else {
            title("<yellow>" + Text.esc(winner.name) + " won round " + round, "<white>" + scoreLine(), 40);
            broadcast("<yellow>" + Text.esc(winner.name) + " <gray>won round " + round + ". <white>" + scoreLine());
            tasks.add(Bukkit.getScheduler().runTaskLater(pl, this::startRound, delay));
        }
    }

    void handleQuit(Player p) {
        if (state == State.ENDED) return;
        UUID u = p.getUniqueId();
        quit.add(u);
        alive.remove(u);
        broadcast("<red>" + p.getName() + " <gray>left the match and forfeits.");
        List<Team> active = teams.stream().filter(t -> t.members.stream().anyMatch(m -> !quit.contains(m))).toList();
        if (active.size() <= 1) {
            for (Player o : online()) if (alive.contains(o.getUniqueId())) snapshots.put(o.getUniqueId(), InventorySnapshot.of(o, kit));
            end(active.isEmpty() ? null : active.get(0), false);
            return;
        }
        if (state == State.FIGHTING) checkRoundEnd();
    }

    public void forfeit(Player p) {
        if (state == State.ENDED) return;
        Team t = teamOf(p.getUniqueId());
        if (t == null) return;
        broadcast("<red>" + p.getName() + " <gray>forfeited.");
        List<Team> others = teams.stream().filter(o -> o != t).toList();
        if (teams.size() == 2) {
            for (Player o : online()) snapshots.put(o.getUniqueId(), InventorySnapshot.of(o, kit));
            end(others.get(0), false);
        } else {
            // FFA: they just drop out of the match.
            quit.add(p.getUniqueId());
            alive.remove(p.getUniqueId());
            restore(p);
            pl.matches().unregister(p.getUniqueId());
            List<Team> active = teams.stream().filter(o -> o.members.stream().anyMatch(m -> !quit.contains(m))).toList();
            if (active.size() <= 1) end(active.isEmpty() ? null : active.get(0), false);
            else if (state == State.FIGHTING) checkRoundEnd();
        }
    }

    private void restore(Player p) {
        p.setMaximumNoDamageTicks(20); // back to vanilla iframes outside the match
        PlayerState st = saved.get(p.getUniqueId());
        if (st != null) st.apply(p, pl.lobby(), true);
        else {
            p.getInventory().clear();
            p.setGameMode(GameMode.SURVIVAL);
            Location lobby = pl.lobby();
            if (lobby != null) p.teleport(lobby);
        }
        pl.restore().delete(p.getUniqueId());
    }

    /** Ends the match. {@code cancelled} = admin/shutdown: no stats, no summary. */
    public void end(Team winner, boolean cancelled) {
        if (state == State.ENDED) return;
        state = State.ENDED;
        cancelTasks();
        List<UUID> audience = audienceIds();

        if (!cancelled && winner != null) {
            for (Team t : teams) {
                for (UUID u : t.members) {
                    pl.stats().record(u, kit.name(), t == winner, kills.getOrDefault(u, 0), deaths.getOrDefault(u, 0));
                }
            }
        }

        if (!cancelled && winner != null && ranked && teams.size() == 2
                && teams.get(0).members.size() == 1 && teams.get(1).members.size() == 1) {
            UUID w = winner.members.get(0);
            UUID l = (winner == teams.get(0) ? teams.get(1) : teams.get(0)).members.get(0);
            pl.elo().recordMatch(w, l, kit.name()).thenAccept(res -> Bukkit.getScheduler().runTask(pl, () -> {
                if (res == null) return;
                Player wp = Bukkit.getPlayer(w), lp = Bukkit.getPlayer(l);
                if (wp != null) Text.send(wp, "<green>Ranked <gray>» <white>+" + res[2] + "</white> elo → <white>" + res[0]
                        + "</white> " + dev.cookieduels.rank.EloManager.tier(res[0]));
                if (lp != null) Text.send(lp, "<red>Ranked <gray>» <white>" + res[3] + "</white> elo → <white>" + res[1]
                        + "</white> " + dev.cookieduels.rank.EloManager.tier(res[1]));
            }));
        }

        for (UUID u : participants()) {
            pl.matches().unregister(u);
            if (quit.contains(u)) continue; // their restore row stays and is applied when they rejoin
            Player p = Bukkit.getPlayer(u);
            if (p != null) restore(p);
        }
        pl.spectate().stopAll(this);
        arena.rollback();
        arena.setMatch(null);
        pl.matches().remove(this);

        if (!cancelled) pl.summaries().publish(this, winner, snapshots, audience);
        else broadcastTo(audience, "<red>The match was cancelled.");

        if (onEnd != null) {
            java.util.function.BiConsumer<Match, Team> cb = onEnd;
            onEnd = null;
            Bukkit.getScheduler().runTask(pl, () -> cb.accept(this, cancelled ? null : winner));
        }
    }

    private List<UUID> audienceIds() {
        List<UUID> out = new ArrayList<>(participants());
        out.addAll(spectators);
        return out;
    }

    private static void broadcastTo(List<UUID> ids, String mm) {
        for (UUID u : ids) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) Text.send(p, mm);
        }
    }

    public String scoreText() { return Text.plainMm(scoreLine()); }
}
