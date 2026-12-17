package dev.cookieduels.hud;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.match.Match;
import dev.cookieduels.rank.EloManager;
import dev.cookieduels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.*;

/** A per-player sidebar shown only while in a match. Flicker-free: lines are team prefixes on fixed entries. */
public final class ScoreboardManager {
    private final CookieDuelsPlugin pl;
    private final Map<UUID, Board> boards = new HashMap<>();
    private BukkitTask task;
    private final boolean enabled;

    public ScoreboardManager(CookieDuelsPlugin pl) {
        this.pl = pl;
        this.enabled = pl.getConfig().getBoolean("scoreboard.enabled", true);
    }

    public void start() {
        if (!enabled) return;
        task = Bukkit.getScheduler().runTaskTimer(pl, this::tick, 20L, 8L);
    }

    public void shutdown() {
        if (task != null) task.cancel();
        for (UUID u : new ArrayList<>(boards.keySet())) clear(u);
    }

    private void tick() {
        Set<UUID> active = new HashSet<>();
        for (Match m : pl.matches().all()) {
            for (UUID u : m.participants()) {
                Player p = Bukkit.getPlayer(u);
                if (p == null) continue;
                active.add(u);
                Board b = boards.computeIfAbsent(u, k -> new Board());
                p.setScoreboard(b.sb);
                b.update(lines(p, m));
            }
        }
        for (UUID u : new ArrayList<>(boards.keySet())) if (!active.contains(u)) clear(u);
    }

    private void clear(UUID u) {
        boards.remove(u);
        Player p = Bukkit.getPlayer(u);
        if (p != null) p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
    }

    public void handleQuit(Player p) { boards.remove(p.getUniqueId()); }

    private List<String> lines(Player p, Match m) {
        List<String> out = new ArrayList<>();
        out.add("<dark_gray>" + dash());
        out.add("<gray>Kit <white>" + Text.plainMm(m.kit().display()));
        out.add("<gray>Round <white>" + m.round() + " <dark_gray>(ft " + m.firstTo() + ")");
        out.add("<gray>Score <white>" + m.scoreText());

        Match.Team mine = m.teamOf(p.getUniqueId());
        String oppName = null;
        double oppHp = 0;
        for (Match.Team t : m.teams()) {
            if (t == mine) continue;
            for (UUID u : t.members()) {
                Player op = Bukkit.getPlayer(u);
                if (op != null) { oppName = op.getName(); oppHp = op.getHealth(); break; }
            }
            if (oppName != null) break;
        }
        out.add("");
        if (oppName != null) {
            out.add("<gray>Opponent <white>" + oppName);
            out.add("<gray>Their HP <red>" + (Math.round(oppHp * 10) / 10.0) + " ❤");
        }
        out.add("<gray>Your CPS <white>" + pl.combat().cps(p));
        int combo = pl.combat().combo(p.getUniqueId());
        if (combo >= 2) out.add("<gray>Combo <gold>x" + combo);
        if (m.ranked()) {
            int elo = pl.elo().cached(p.getUniqueId(), m.kit().name());
            out.add("<gray>Ranked <white>" + elo + " " + EloManager.tier(elo));
        }
        out.add("<dark_gray>" + dash());
        return out;
    }

    private static String dash() { return "━━━━━━━━━━━"; }

    /** One sidebar for a player, lines rendered as team prefixes on invisible fixed entries (no flicker). */
    private static final class Board {
        final Scoreboard sb;
        final Objective obj;
        int lineCount;

        Board() {
            sb = Bukkit.getScoreboardManager().getNewScoreboard();
            obj = sb.registerNewObjective("cdhud", Criteria.DUMMY, Text.mm("<gradient:#FFC24B:#B7FF3A><b>"
                    + Text.esc(Text.name().toUpperCase(java.util.Locale.ROOT)) + "</b></gradient>"));
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        }

        void update(List<String> lines) {
            int max = Math.min(lines.size(), ChatColor.values().length);
            for (int i = 0; i < max; i++) {
                String entry = ChatColor.values()[i].toString();
                Team team = sb.getTeam("l" + i);
                if (team == null) {
                    team = sb.registerNewTeam("l" + i);
                    team.addEntry(entry);
                }
                team.prefix(Text.mm(lines.get(i)));
                obj.getScore(entry).setScore(max - i);
            }
            for (int i = max; i < lineCount; i++) {
                String entry = ChatColor.values()[i].toString();
                sb.resetScores(entry);
                Team t = sb.getTeam("l" + i);
                if (t != null) t.unregister();
            }
            lineCount = max;
        }
    }
}
