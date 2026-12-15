package dev.cookieduels.match;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.arena.Arena;
import dev.cookieduels.kit.Kit;
import dev.cookieduels.util.Text;
import org.bukkit.entity.Player;

import java.util.*;

public final class MatchManager {
    private final CookieDuelsPlugin pl;
    private final Map<UUID, Match> byPlayer = new HashMap<>();
    private final Set<Match> matches = new LinkedHashSet<>();

    public MatchManager(CookieDuelsPlugin pl) { this.pl = pl; }

    public Match get(Player p) { return byPlayer.get(p.getUniqueId()); }

    public Match get(UUID u) { return byPlayer.get(u); }

    public Collection<Match> all() { return Collections.unmodifiableSet(matches); }

    /**
     * Starts a match. Every player must be online and not busy; arena must be free.
     * @return the match, or null if something was invalid (players are told why).
     */
    public Match start(Kit kit, Arena arena, List<List<Player>> teams, int firstTo, int timeLimit) {
        List<Player> everyone = teams.stream().flatMap(List::stream).toList();
        for (Player p : everyone) {
            if (!p.isOnline() || pl.isBusy(p)) {
                for (Player o : everyone) Text.send(o, "<red>" + p.getName() + " is not available, match cancelled.");
                return null;
            }
        }
        if (teams.stream().filter(t -> !t.isEmpty()).count() < 2) return null;
        if (arena == null || arena.busy() || !arena.ready()) {
            for (Player o : everyone) Text.send(o, "<red>No free arena is available for " + Text.esc(kit.plainName()) + " right now.");
            return null;
        }
        pl.requests().clearFor(everyone);
        Match m = new Match(pl, kit, arena, teams, firstTo, timeLimit);
        matches.add(m);
        for (Player p : everyone) byPlayer.put(p.getUniqueId(), m);
        m.start();
        return m;
    }

    void unregister(UUID u) { byPlayer.remove(u); }

    void remove(Match m) {
        matches.remove(m);
        byPlayer.values().removeIf(x -> x == m);
    }

    public void handleQuit(Player p) {
        Match m = byPlayer.remove(p.getUniqueId());
        if (m != null) m.handleQuit(p);
    }

    public void shutdown() {
        for (Match m : new ArrayList<>(matches)) m.end(null, true);
    }
}
