package dev.cookieduels.tournament;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.arena.Arena;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.match.Match;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.*;

/** One single-elimination tournament at a time. Everything is driven by commands; matches run in the arena world. */
public final class TournamentManager {
    public enum Phase { GATHERING, RUNNING, DONE }

    private final CookieDuelsPlugin pl;
    private Tournament active;

    public TournamentManager(CookieDuelsPlugin pl) { this.pl = pl; }

    public boolean running() { return active != null; }
    public Tournament active() { return active; }

    public boolean isParticipant(Player p) {
        if (active == null) return false;
        UUID u = p.getUniqueId();
        return active.joined.contains(u) || active.remaining.contains(u) || active.inMatch.contains(u);
    }

    public final class Tournament {
        final UUID host;
        final Kit kit;
        final int firstTo;
        final int timeLimit;
        Phase phase = Phase.GATHERING;
        final List<UUID> joined = new ArrayList<>();
        final List<UUID> remaining = new ArrayList<>();
        final Deque<UUID[]> pending = new ArrayDeque<>();
        final List<UUID> winners = new ArrayList<>();
        final Set<UUID> inMatch = new HashSet<>();
        int round;
        int liveMatches;

        Tournament(UUID host, Kit kit, int firstTo, int timeLimit) {
            this.host = host;
            this.kit = kit;
            this.firstTo = firstTo;
            this.timeLimit = timeLimit;
        }

        public Phase phase() { return phase; }
        public Kit kit() { return kit; }
        public int round() { return round; }
        public List<UUID> joined() { return joined; }
        public List<UUID> remaining() { return remaining; }
    }

    // ---------- lifecycle ----------

    public void create(Player host, Kit kit, int firstTo) {
        if (active != null) { Text.send(host, "<red>A tournament is already running. <gray>/tournament info"); return; }
        if (pl.isBusy(host) || pl.queue().isQueued(host)) { Text.send(host, "<red>Leave your queue/match first."); return; }
        active = new Tournament(host.getUniqueId(), kit, Math.max(1, firstTo), Math.max(0, timeLimit()));
        active.joined.add(host.getUniqueId());
        String bo = firstTo == 1 ? "Best of 1" : "Best of " + (firstTo * 2 - 1);
        Bukkit.getServer().sendMessage(Text.mm(prefix() + "<gold><b>" + host.getName() + " started a " + Text.plainMm(kit.display())
                + " tournament! <yellow>" + bo + " <gray>— <click:run_command:'/tournament join'><hover:show_text:'<green>Join'><green><b>[JOIN]</b></green></hover></click> <gray>or <white>/tournament join"));
    }

    private int timeLimit() { return pl.getConfig().getInt("tournament.time-limit", 0); }

    public void join(Player p) {
        if (active == null) { Text.send(p, "<red>No tournament is open to join."); return; }
        if (active.phase != Phase.GATHERING) { Text.send(p, "<red>That tournament already started."); return; }
        if (active.joined.contains(p.getUniqueId())) { Text.send(p, "<yellow>You're already in."); return; }
        if (pl.isBusy(p) || pl.queue().isQueued(p)) { Text.send(p, "<red>Leave your queue/match first."); return; }
        active.joined.add(p.getUniqueId());
        Text.send(p, "<green>Joined the tournament. <gray>" + active.joined.size() + " players so far.");
        Player host = Bukkit.getPlayer(active.host);
        if (host != null && host != p) Text.send(host, "<gray>" + p.getName() + " joined (" + active.joined.size() + " players). <dark_gray>/tournament start");
    }

    public void leave(Player p) {
        if (active == null) { Text.send(p, "<gray>No tournament running."); return; }
        if (active.phase == Phase.GATHERING) {
            if (active.joined.remove(p.getUniqueId())) Text.send(p, "<yellow>Left the tournament.");
            else Text.send(p, "<gray>You weren't in it.");
            if (p.getUniqueId().equals(active.host)) { cancelInternal("<red>The host left - tournament cancelled."); }
        } else {
            Text.send(p, "<yellow>Use <white>/forfeit</white> to drop from your current tournament match.");
        }
    }

    public void start(Player host) {
        if (active == null) { Text.send(host, "<red>No tournament to start."); return; }
        if (!host.getUniqueId().equals(active.host) && !host.hasPermission("duels.admin")) { Text.send(host, "<red>Only the host can start it."); return; }
        if (active.phase != Phase.GATHERING) { Text.send(host, "<red>Already started."); return; }
        active.joined.removeIf(u -> Bukkit.getPlayer(u) == null);
        if (active.joined.size() < 2) { Text.send(host, "<red>Need at least 2 online players."); return; }
        if (pl.arenas().usable(active.kit).isEmpty()) { Text.send(host, "<red>No arenas are set up for " + active.kit.display() + "<red>."); return; }
        active.phase = Phase.RUNNING;
        active.remaining.clear();
        active.remaining.addAll(active.joined);
        Collections.shuffle(active.remaining);
        active.round = 0;
        broadcast("<gold><b>Tournament starting!</b> <yellow>" + active.remaining.size() + " players, "
                + (active.firstTo == 1 ? "Best of 1" : "Best of " + (active.firstTo * 2 - 1)) + ".");
        beginRound();
    }

    public void cancel(Player by) {
        if (active == null) { Text.send(by, "<gray>No tournament running."); return; }
        if (!by.getUniqueId().equals(active.host) && !by.hasPermission("duels.admin")) { Text.send(by, "<red>Only the host or an admin can cancel it."); return; }
        cancelInternal("<red>Tournament cancelled by " + by.getName() + ".");
    }

    private void cancelInternal(String why) {
        if (active == null) return;
        broadcast(why);
        active = null; // running matches finish on their own; their callback no-ops
    }

    // ---------- bracket ----------

    private void beginRound() {
        if (active == null) return;
        active.round++;
        active.winners.clear();
        active.pending.clear();
        List<UUID> pool = active.remaining;
        if (pool.size() <= 1) { finish(pool.isEmpty() ? null : pool.get(0)); return; }
        for (int i = 0; i + 1 < pool.size(); i += 2) active.pending.add(new UUID[]{pool.get(i), pool.get(i + 1)});
        if (pool.size() % 2 == 1) {
            UUID bye = pool.get(pool.size() - 1);
            active.winners.add(bye);
            Player bp = Bukkit.getPlayer(bye);
            if (bp != null) Text.send(bp, "<green>You get a bye this round.");
        }
        broadcast("<yellow><b>Round " + active.round + "</b> <gray>— " + active.pending.size() + " match(es).");
        pump();
    }

    private void pump() {
        if (active == null) return;
        while (!active.pending.isEmpty()) {
            UUID[] pair = active.pending.peekFirst();
            Player a = Bukkit.getPlayer(pair[0]), b = Bukkit.getPlayer(pair[1]);
            // walkovers if someone is offline
            if (a == null && b == null) { active.pending.pollFirst(); continue; }
            if (a == null) { active.pending.pollFirst(); advance(pair[1], pair[0]); continue; }
            if (b == null) { active.pending.pollFirst(); advance(pair[0], pair[1]); continue; }
            if (busy(a) || busy(b)) return; // a participant is tied up; retry on next match end
            Arena arena = pl.arenas().randomFree(active.kit);
            if (arena == null) return; // wait for a free arena
            active.pending.pollFirst();
            active.inMatch.add(a.getUniqueId());
            active.inMatch.add(b.getUniqueId());
            active.liveMatches++;
            List<List<Player>> teams = new ArrayList<>();
            teams.add(new ArrayList<>(List.of(a)));
            teams.add(new ArrayList<>(List.of(b)));
            Match m = pl.matches().start(active.kit, arena, teams, active.firstTo, active.timeLimit);
            if (m == null) {
                active.liveMatches--;
                active.inMatch.remove(a.getUniqueId());
                active.inMatch.remove(b.getUniqueId());
                active.pending.addLast(pair); // try again later
                return;
            }
            UUID ua = a.getUniqueId(), ub = b.getUniqueId();
            m.onEnd((match, winnerTeam) -> onMatchEnd(ua, ub, winnerTeam));
            broadcast("<gray>⚔ <white>" + a.getName() + " <gray>vs <white>" + b.getName() + " <dark_gray>(arena " + Text.esc(arena.name()) + ")");
        }
        checkRoundDone();
    }

    private boolean busy(Player p) {
        return pl.matches().get(p) != null || pl.edits().inSession(p) || pl.spectate().isSpectating(p);
    }

    private void onMatchEnd(UUID a, UUID b, Match.Team winnerTeam) {
        if (active == null || active.phase != Phase.RUNNING) return;
        if (!active.inMatch.remove(a) && !active.inMatch.remove(b)) return; // not ours
        active.inMatch.remove(a);
        active.inMatch.remove(b);
        active.liveMatches = Math.max(0, active.liveMatches - 1);
        UUID winner;
        if (winnerTeam != null && !winnerTeam.members().isEmpty()) winner = winnerTeam.members().get(0);
        else winner = Bukkit.getPlayer(a) != null ? a : b; // cancelled/draw: keep whoever's online
        UUID loser = winner.equals(a) ? b : a;
        advance(winner, loser);
        pump();
    }

    private void advance(UUID winner, UUID loser) {
        if (active == null) return;
        active.winners.add(winner);
        Player wp = Bukkit.getPlayer(winner), lp = Bukkit.getPlayer(loser);
        String wn = wp != null ? wp.getName() : "A player";
        if (wp != null) Text.send(wp, "<green>You advance to the next round!");
        if (lp != null) Text.send(lp, "<red>You were knocked out of the tournament. <gray>GG.");
        broadcast("<green>" + wn + " <gray>advances.");
    }

    private void checkRoundDone() {
        if (active == null) return;
        if (active.pending.isEmpty() && active.liveMatches == 0) {
            active.remaining.clear();
            active.remaining.addAll(active.winners);
            if (active.remaining.size() <= 1) finish(active.remaining.isEmpty() ? null : active.remaining.get(0));
            else Bukkit.getScheduler().runTaskLater(pl, this::beginRound, 60L);
        }
    }

    private void finish(UUID champion) {
        if (active == null) return;
        active.phase = Phase.DONE;
        if (champion != null) {
            Player c = Bukkit.getPlayer(champion);
            String name = c != null ? c.getName() : Bukkit.getOfflinePlayer(champion).getName();
            Bukkit.getServer().sendMessage(Text.mm(prefix() + "<gradient:#FFD700:#FF8C00><b>🏆 " + (name == null ? "?" : name)
                    + " wins the " + Text.plainMm(active.kit.display()) + " tournament!</b></gradient>"));
            if (c != null) {
                c.playSound(c.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
                for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 0.6f, 1.2f);
            }
        } else {
            broadcast("<yellow>Tournament ended with no champion.");
        }
        active = null;
    }

    public void handleQuit(Player p) {
        if (active == null) return;
        if (active.phase == Phase.GATHERING) {
            active.joined.remove(p.getUniqueId());
            if (p.getUniqueId().equals(active.host)) cancelInternal("<red>The host left - tournament cancelled.");
        } else {
            active.remaining.remove(p.getUniqueId());
        }
    }

    private void broadcast(String mm) {
        if (active == null) return;
        Set<UUID> all = new HashSet<>();
        all.addAll(active.joined);
        all.addAll(active.remaining);
        all.addAll(active.inMatch);
        all.add(active.host);
        for (UUID u : all) {
            Player p = Bukkit.getPlayer(u);
            if (p != null) Text.send(p, mm);
        }
    }

    private String prefix() { return pl.getConfig().getString("prefix", ""); }
}
